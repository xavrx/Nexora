BEGIN;

CREATE TABLE IF NOT EXISTS creator_upload_intents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    draft_id UUID NOT NULL REFERENCES creator_drafts(id) ON DELETE CASCADE,
    creator_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    object_key TEXT NOT NULL UNIQUE,
    original_filename TEXT NOT NULL,
    content_type TEXT NOT NULL,
    expected_bytes BIGINT NOT NULL CHECK (expected_bytes > 0),
    consumed_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS creator_upload_intents_owner_idx
    ON creator_upload_intents(creator_id, expires_at);

CREATE TABLE IF NOT EXISTS game_reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    game_id UUID NOT NULL REFERENCES published_games(id),
    reporter_id UUID NOT NULL REFERENCES users(id),
    reason TEXT NOT NULL CHECK (length(reason) BETWEEN 3 AND 1000),
    status TEXT NOT NULL DEFAULT 'open'
        CHECK (status IN ('open', 'reviewing', 'resolved', 'dismissed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (game_id, reporter_id, status)
);

CREATE TABLE IF NOT EXISTS marketplace_assets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id UUID NOT NULL REFERENCES users(id),
    title TEXT NOT NULL CHECK (length(title) BETWEEN 1 AND 80),
    description TEXT NOT NULL DEFAULT '',
    object_key TEXT NOT NULL,
    package_sha256 CHAR(64) NOT NULL CHECK (package_sha256 ~ '^[a-f0-9]{64}$'),
    price_nx BIGINT NOT NULL DEFAULT 0 CHECK (price_nx >= 0),
    status TEXT NOT NULL DEFAULT 'pending'
        CHECK (status IN ('pending', 'approved', 'rejected', 'suspended')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS marketplace_purchases (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    buyer_id UUID NOT NULL REFERENCES users(id),
    asset_id UUID NOT NULL REFERENCES marketplace_assets(id),
    transaction_id UUID NOT NULL REFERENCES nx_transactions(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (buyer_id, asset_id)
);

CREATE TABLE IF NOT EXISTS game_versions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    game_id UUID NOT NULL REFERENCES published_games(id),
    submission_id UUID NOT NULL UNIQUE REFERENCES submissions(id),
    version_label TEXT NOT NULL,
    release_notes TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (game_id, version_label)
);

CREATE TABLE IF NOT EXISTS event_judging (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id UUID NOT NULL REFERENCES community_events(id),
    entry_id UUID NOT NULL REFERENCES event_entries(id),
    judge_id UUID NOT NULL REFERENCES users(id),
    score NUMERIC(8,2) NOT NULL CHECK (score >= 0),
    notes TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (entry_id, judge_id)
);

CREATE INDEX IF NOT EXISTS event_entries_event_idx
    ON event_entries(event_id, created_at);


CREATE TABLE IF NOT EXISTS friendships (
    user_a UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_b UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    requested_by UUID NOT NULL REFERENCES users(id),
    status TEXT NOT NULL DEFAULT 'pending' CHECK (status IN ('pending','accepted','blocked')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_a,user_b),
    CHECK (user_a < user_b),
    CHECK (requested_by = user_a OR requested_by = user_b)
);
CREATE INDEX IF NOT EXISTS friendships_user_b_idx ON friendships(user_b,status);

CREATE TABLE IF NOT EXISTS game_purchases (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    buyer_id UUID NOT NULL REFERENCES users(id),
    game_id UUID NOT NULL REFERENCES published_games(id),
    transaction_id UUID NOT NULL REFERENCES nx_transactions(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (buyer_id, game_id)
);


ALTER TABLE community_events
    ADD COLUMN IF NOT EXISTS created_by UUID REFERENCES users(id),
    ADD COLUMN IF NOT EXISTS finalized_at TIMESTAMPTZ;

-- A locked, non-login treasury account backs server-authorized promotional
-- grants and contest payouts. Never expose its credentials or session.
INSERT INTO users(id,username,email,password_hash,role,status)
VALUES ('00000000-0000-4000-8000-000000000099',
        'nexora_treasury','treasury@nexora.invalid',
        'DISABLED_SYSTEM_ACCOUNT','administrator','locked')
ON CONFLICT (id) DO NOTHING;
INSERT INTO nx_wallets(user_id,balance_nx)
VALUES ('00000000-0000-4000-8000-000000000099',9000000000000000000)
ON CONFLICT (user_id) DO NOTHING;


CREATE TABLE IF NOT EXISTS game_rooms (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    game_id UUID NOT NULL REFERENCES published_games(id),
    host_id UUID NOT NULL REFERENCES users(id),
    join_code TEXT NOT NULL UNIQUE,
    max_players SMALLINT NOT NULL DEFAULT 4 CHECK (max_players BETWEEN 2 AND 8),
    status TEXT NOT NULL DEFAULT 'waiting' CHECK (status IN ('waiting','running','closed')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    closed_at TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS game_rooms_game_status_idx ON game_rooms(game_id,status,created_at DESC);
CREATE TABLE IF NOT EXISTS game_room_players (
    room_id UUID NOT NULL REFERENCES game_rooms(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    is_connected BOOLEAN NOT NULL DEFAULT false,
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (room_id,user_id)
);
CREATE TABLE IF NOT EXISTS game_room_events (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    room_id UUID NOT NULL REFERENCES game_rooms(id) ON DELETE CASCADE,
    user_id UUID NOT NULL REFERENCES users(id),
    event_type TEXT NOT NULL CHECK (event_type IN ('input','chat','system')),
    payload JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS game_room_events_history_idx ON game_room_events(room_id,id DESC);


ALTER TABLE community_events
    ADD COLUMN IF NOT EXISTS recurrence_key TEXT,
    ADD COLUMN IF NOT EXISTS judging_ends_at TIMESTAMPTZ;
CREATE UNIQUE INDEX IF NOT EXISTS community_events_recurrence_key_idx
    ON community_events(recurrence_key) WHERE recurrence_key IS NOT NULL;


CREATE TABLE IF NOT EXISTS game_cloud_saves (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    game_id UUID NOT NULL REFERENCES published_games(id) ON DELETE CASCADE,
    save_data JSONB NOT NULL,
    revision BIGINT NOT NULL DEFAULT 1 CHECK (revision > 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id,game_id),
    CHECK (octet_length(save_data::text) <= 32768)
);


CREATE TABLE IF NOT EXISTS game_report_reviews (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    report_id UUID NOT NULL REFERENCES game_reports(id),
    reviewer_id UUID NOT NULL REFERENCES users(id),
    decision TEXT NOT NULL CHECK (decision IN ('dismiss','resolve','remove_game')),
    explanation TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS game_report_reviews_report_idx
    ON game_report_reviews(report_id,created_at DESC);

COMMIT;
