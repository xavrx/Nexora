-- Nexora PostgreSQL foundation schema.
-- Specification-backed starter schema; it is not deployed by this repository.
BEGIN;

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE TABLE IF NOT EXISTS users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    username TEXT NOT NULL UNIQUE CHECK (username ~ '^[A-Za-z0-9_]{3,24}$'),
    email TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    role TEXT NOT NULL DEFAULT 'player'
        CHECK (role IN ('player', 'moderator', 'administrator')),
    status TEXT NOT NULL DEFAULT 'active'
        CHECK (status IN ('active', 'locked', 'closed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS auth_sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash BYTEA NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (octet_length(token_hash) >= 32)
);
CREATE INDEX IF NOT EXISTS auth_sessions_user_active_idx
    ON auth_sessions(user_id, expires_at) WHERE revoked_at IS NULL;

CREATE TABLE IF NOT EXISTS creator_drafts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id UUID NOT NULL REFERENCES users(id),
    title TEXT NOT NULL CHECK (length(title) BETWEEN 1 AND 80),
    description TEXT NOT NULL DEFAULT '' CHECK (length(description) <= 4000),
    genre TEXT NOT NULL CHECK (length(genre) BETWEEN 1 AND 40),
    target_platform TEXT NOT NULL DEFAULT '3ds',
    metadata JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS creator_drafts_owner_updated_idx
    ON creator_drafts(creator_id, updated_at DESC);

CREATE TABLE IF NOT EXISTS submissions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    draft_id UUID NOT NULL REFERENCES creator_drafts(id),
    creator_id UUID NOT NULL REFERENCES users(id),
    version INTEGER NOT NULL CHECK (version > 0),
    package_sha256 CHAR(64) NOT NULL CHECK (package_sha256 ~ '^[a-f0-9]{64}$'),
    package_bytes BIGINT NOT NULL CHECK (package_bytes > 0),
    package_object_key TEXT NOT NULL,
    state TEXT NOT NULL DEFAULT 'uploaded'
        CHECK (state IN ('uploaded', 'automated_checks', 'content_review',
                         'needs_human_review', 'approved', 'rejected',
                         'appealed', 'published', 'suspended')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (draft_id, version)
);
CREATE INDEX IF NOT EXISTS submissions_package_digest_idx
    ON submissions(package_sha256);
CREATE INDEX IF NOT EXISTS submissions_creator_created_idx
    ON submissions(creator_id, created_at DESC);

CREATE TABLE IF NOT EXISTS moderation_reviews (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    submission_id UUID NOT NULL REFERENCES submissions(id),
    reviewer_id UUID REFERENCES users(id),
    decision TEXT NOT NULL
        CHECK (decision IN ('approve', 'reject', 'needs_human_review')),
    rule_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    evidence JSONB NOT NULL DEFAULT '[]'::jsonb,
    scanner_version TEXT NOT NULL,
    explanation TEXT NOT NULL,
    appeal_of UUID REFERENCES moderation_reviews(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS moderation_reviews_submission_idx
    ON moderation_reviews(submission_id, created_at DESC);

CREATE TABLE IF NOT EXISTS published_games (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    submission_id UUID NOT NULL UNIQUE REFERENCES submissions(id),
    creator_id UUID NOT NULL REFERENCES users(id),
    slug TEXT NOT NULL UNIQUE,
    title TEXT NOT NULL,
    price_nx BIGINT NOT NULL DEFAULT 0 CHECK (price_nx >= 0),
    visibility TEXT NOT NULL DEFAULT 'public'
        CHECK (visibility IN ('public', 'unlisted', 'suspended')),
    published_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS nx_wallets (
    user_id UUID PRIMARY KEY REFERENCES users(id),
    balance_nx BIGINT NOT NULL DEFAULT 0 CHECK (balance_nx >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS nx_transactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    idempotency_key TEXT NOT NULL UNIQUE,
    actor_id UUID NOT NULL REFERENCES users(id),
    reason TEXT NOT NULL,
    related_object_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS nx_ledger_entries (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    transaction_id UUID NOT NULL REFERENCES nx_transactions(id),
    user_id UUID NOT NULL REFERENCES users(id),
    delta_nx BIGINT NOT NULL CHECK (delta_nx <> 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS nx_ledger_user_history_idx
    ON nx_ledger_entries(user_id, created_at DESC, id DESC);


-- A transaction header cannot be committed without at least two balanced
-- postings. This deferred check also catches headers with zero ledger rows.
CREATE OR REPLACE FUNCTION ensure_nx_transaction_has_postings()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    posting_count BIGINT;
    transaction_total BIGINT;
BEGIN
    SELECT COUNT(*), COALESCE(SUM(delta_nx), 0)
      INTO posting_count, transaction_total
      FROM nx_ledger_entries
     WHERE transaction_id = NEW.id;

    IF posting_count < 2 OR transaction_total <> 0 THEN
        RAISE EXCEPTION
            'NX transaction % requires at least two balanced postings (count=%, sum=%)',
            NEW.id, posting_count, transaction_total;
    END IF;
    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS nx_transaction_requires_postings ON nx_transactions;
CREATE CONSTRAINT TRIGGER nx_transaction_requires_postings
AFTER INSERT ON nx_transactions
DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW EXECUTE FUNCTION ensure_nx_transaction_has_postings();

-- Every ledger row updates its cached wallet balance atomically.
CREATE OR REPLACE FUNCTION apply_nx_ledger_entry()
RETURNS TRIGGER LANGUAGE plpgsql AS $apply_nx_ledger_entry$
DECLARE
    wallet_exists BOOLEAN;
BEGIN
    UPDATE nx_wallets
       SET balance_nx = balance_nx + NEW.delta_nx,
           updated_at = now()
     WHERE user_id = NEW.user_id
       AND balance_nx + NEW.delta_nx >= 0;

    IF FOUND THEN
        RETURN NEW;
    END IF;

    SELECT EXISTS (
        SELECT 1 FROM nx_wallets WHERE user_id = NEW.user_id
    ) INTO wallet_exists;

    IF wallet_exists OR NEW.delta_nx < 0 THEN
        RAISE EXCEPTION 'insufficient NX balance for user %', NEW.user_id;
    END IF;

    INSERT INTO nx_wallets(user_id, balance_nx)
    VALUES (NEW.user_id, NEW.delta_nx);

    RETURN NEW;
END;
$apply_nx_ledger_entry$;

DROP TRIGGER IF EXISTS nx_ledger_apply_balance ON nx_ledger_entries;
CREATE TRIGGER nx_ledger_apply_balance
AFTER INSERT ON nx_ledger_entries
FOR EACH ROW EXECUTE FUNCTION apply_nx_ledger_entry();


-- Each completed transaction must balance to zero across all participating
-- wallets. Deferred validation permits inserting both sides in one DB txn.
CREATE OR REPLACE FUNCTION ensure_nx_transaction_balanced()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    transaction_total BIGINT;
BEGIN
    SELECT COALESCE(SUM(delta_nx), 0)
      INTO transaction_total
      FROM nx_ledger_entries
     WHERE transaction_id = NEW.transaction_id;

    IF transaction_total <> 0 THEN
        RAISE EXCEPTION 'NX transaction % is not balanced (sum=%)',
            NEW.transaction_id, transaction_total;
    END IF;
    RETURN NULL;
END;
$$;

DROP TRIGGER IF EXISTS nx_transaction_balanced ON nx_ledger_entries;
CREATE CONSTRAINT TRIGGER nx_transaction_balanced
AFTER INSERT ON nx_ledger_entries
DEFERRABLE INITIALLY DEFERRED
FOR EACH ROW EXECUTE FUNCTION ensure_nx_transaction_balanced();

-- Ledger history is immutable. Corrections must be compensating entries.
CREATE OR REPLACE FUNCTION prevent_nx_ledger_mutation()
RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'NX ledger entries are append-only';
END;
$$;

DROP TRIGGER IF EXISTS nx_ledger_no_update ON nx_ledger_entries;
CREATE TRIGGER nx_ledger_no_update
BEFORE UPDATE OR DELETE ON nx_ledger_entries
FOR EACH ROW EXECUTE FUNCTION prevent_nx_ledger_mutation();

CREATE TABLE IF NOT EXISTS community_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title TEXT NOT NULL,
    rules JSONB NOT NULL,
    timezone TEXT NOT NULL,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ NOT NULL,
    reward_pool_nx BIGINT NOT NULL DEFAULT 0 CHECK (reward_pool_nx >= 0),
    CHECK (ends_at > starts_at)
);

CREATE TABLE IF NOT EXISTS event_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id UUID NOT NULL REFERENCES community_events(id),
    creator_id UUID NOT NULL REFERENCES users(id),
    submission_id UUID NOT NULL REFERENCES submissions(id),
    judging_result JSONB,
    reward_transaction_id UUID REFERENCES nx_transactions(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (event_id, creator_id),
    UNIQUE (event_id, submission_id)
);

COMMIT;
