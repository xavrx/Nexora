# Nexora backend foundation

This folder contains the first PostgreSQL schema draft for Nexora's online platform.

## Contents

- `schema/001_initial.sql`: users, hashed-session storage, creator drafts, immutable submission versions, moderation decisions, published catalog entries, NX wallets and append-only ledger, and community events.
- `tests/ledger_smoke.sql`: PostgreSQL smoke test for a balanced transfer and the resulting wallet balances.

## Intended deployment

Use PostgreSQL 15 or newer. Apply migrations through a controlled migration runner in a private backend environment. Do not execute this schema from a 3DS, Android or Windows client. The SQL file is a starting migration, not a deployed service or a complete production migration system.

## Important transaction rule

NX changes must be performed inside one database transaction:

1. Insert one `nx_transactions` row with a unique idempotency key.
2. Insert all corresponding `nx_ledger_entries` rows.
3. The trigger updates wallet balances atomically.
4. A deferred constraint trigger rejects a transaction whose ledger deltas do not sum to zero.
5. Commit only after all authorization, balance, purchase and policy checks pass.

Ledger rows cannot be updated or deleted. Corrections use compensating entries. The application must still enforce actor permissions, purchase ownership, gift limits, idempotency semantics and rate limits. Database triggers are not a substitute for API authorization.

## Automated validation

The `Validate Nexora backend schema` GitHub Actions workflow starts a disposable PostgreSQL 16 service, applies the schema, verifies a balanced NX transfer, and confirms that an unbalanced transaction is rejected and rolled back. This checks the database foundation only; it does not deploy a production backend.

## Security notes

- `users.password_hash` stores an adaptive password hash, never a raw password.
- `auth_sessions.token_hash` stores a hash of a high-entropy session token, not the bearer token.
- Uploaded package objects live in private object storage; `package_object_key` is not a public URL.
- The API must verify ownership and roles for every requested object.
- The public 3DS client must never receive database credentials or privileged signing secrets.

## Status

Schema foundation only. No API server, database instance, migration deployment, object storage, payment provider or moderation worker is included or live yet. See [the API contract](../docs/PLATFORM_API_CONTRACT.md) for endpoint behavior and launch acceptance tests.
