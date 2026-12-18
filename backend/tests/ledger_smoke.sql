\set ON_ERROR_STOP on

INSERT INTO users (id, username, email, password_hash)
VALUES
  ('00000000-0000-4000-8000-000000000001', 'ci_sender', 'sender@example.invalid', 'test-only-hash'),
  ('00000000-0000-4000-8000-000000000002', 'ci_receiver', 'receiver@example.invalid', 'test-only-hash');

-- Seed balances for an isolated smoke test. Production balances must be
-- initialized through audited ledger transactions.
INSERT INTO nx_wallets (user_id, balance_nx)
VALUES
  ('00000000-0000-4000-8000-000000000001', 1000),
  ('00000000-0000-4000-8000-000000000002', 0);

BEGIN;
INSERT INTO nx_transactions (idempotency_key, actor_id, reason)
VALUES (
  'ci-valid-transfer-001',
  '00000000-0000-4000-8000-000000000001',
  'ci-smoke-test'
)
RETURNING id AS transfer_id \gset

INSERT INTO nx_ledger_entries (transaction_id, user_id, delta_nx)
VALUES
  (:'transfer_id', '00000000-0000-4000-8000-000000000001', -125),
  (:'transfer_id', '00000000-0000-4000-8000-000000000002',  125);
COMMIT;

DO $$
BEGIN
  IF (SELECT balance_nx FROM nx_wallets
      WHERE user_id = '00000000-0000-4000-8000-000000000001') <> 875 THEN
    RAISE EXCEPTION 'sender balance did not update to 875 NX';
  END IF;
  IF (SELECT balance_nx FROM nx_wallets
      WHERE user_id = '00000000-0000-4000-8000-000000000002') <> 125 THEN
    RAISE EXCEPTION 'receiver balance did not update to 125 NX';
  END IF;
END;
$$;
