-- Case-insensitive uniqueness: "Player", "player" and "PLAYER" are the same handle.
CREATE UNIQUE INDEX IF NOT EXISTS users_username_casefold_unique
  ON users (lower(username));

-- Only the owner wallet may be marked infinite. The bootstrap script sets this flag.
ALTER TABLE nx_wallets
  ADD COLUMN IF NOT EXISTS is_infinite BOOLEAN NOT NULL DEFAULT FALSE;

-- Ensure the canonical owner wallet is unlimited if it already exists.
UPDATE nx_wallets w
   SET is_infinite = TRUE
  FROM users u
 WHERE u.id = w.user_id
   AND lower(u.username) = 'xavrx'
   AND u.role = 'administrator';

-- Database-level guard: no non-owner account can become an infinite wallet.
ALTER TABLE nx_wallets
  DROP CONSTRAINT IF EXISTS nx_wallet_infinite_owner_only;
ALTER TABLE nx_wallets
  ADD CONSTRAINT nx_wallet_infinite_owner_only
  CHECK (
    NOT is_infinite
    OR user_id IN (SELECT id FROM users WHERE lower(username)='xavrx' AND role='administrator')
  ) NOT VALID;

-- Infinite owner wallets participate in the immutable balanced ledger, but
-- debit/credit postings do not alter their displayed finite balance.
CREATE OR REPLACE FUNCTION apply_nx_ledger_entry()
RETURNS TRIGGER LANGUAGE plpgsql AS $apply_nx_ledger_entry$
DECLARE
    wallet_exists BOOLEAN;
    wallet_infinite BOOLEAN;
BEGIN
    SELECT is_infinite INTO wallet_infinite
      FROM nx_wallets WHERE user_id = NEW.user_id FOR UPDATE;

    IF wallet_infinite THEN
        UPDATE nx_wallets SET updated_at = now() WHERE user_id = NEW.user_id;
        RETURN NEW;
    END IF;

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
