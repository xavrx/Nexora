\set ON_ERROR_STOP on

-- The canonical owner is the only account allowed to hold an infinite wallet.
INSERT INTO users (id, username, email, password_hash, role)
VALUES ('00000000-0000-4000-8000-000000000003',
        'xavrx', 'owner@example.invalid', 'test-only-hash', 'administrator');

INSERT INTO nx_wallets (user_id, balance_nx, is_infinite)
VALUES ('00000000-0000-4000-8000-000000000003', 0, TRUE);

-- A ledger debit against the finite player and credit to the owner must not
-- change the owner's displayed finite balance.
BEGIN;
INSERT INTO nx_transactions (idempotency_key, actor_id, reason, related_object_id)
VALUES ('ci-owner-infinite-001',
        '00000000-0000-4000-8000-000000000001',
        'ci-owner-wallet-test',
        '00000000-0000-4000-8000-000000000003')
RETURNING id AS owner_tx \gset

INSERT INTO nx_ledger_entries (transaction_id, user_id, delta_nx)
VALUES
  (:'owner_tx', '00000000-0000-4000-8000-000000000001', -25),
  (:'owner_tx', '00000000-0000-4000-8000-000000000003',  25);
COMMIT;

DO $$
BEGIN
  IF NOT (SELECT is_infinite FROM nx_wallets
          WHERE user_id = '00000000-0000-4000-8000-000000000003') THEN
    RAISE EXCEPTION 'owner wallet lost its infinite flag';
  END IF;
  IF (SELECT balance_nx FROM nx_wallets
      WHERE user_id = '00000000-0000-4000-8000-000000000003') <> 0 THEN
    RAISE EXCEPTION 'owner infinite wallet finite balance changed';
  END IF;
  IF (SELECT balance_nx FROM nx_wallets
      WHERE user_id = '00000000-0000-4000-8000-000000000001') <> 850 THEN
    RAISE EXCEPTION 'finite sender balance did not decrease to 850 NX';
  END IF;
END;
$$;
