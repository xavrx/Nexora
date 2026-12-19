# Nexora backend

The backend is a Node.js API for the Nintendo Nexora beta. It is designed to run privately beside PostgreSQL and S3-compatible object storage.

## Included implementation

- src/server.js: Fastify API with registration, Argon2id password hashing, opaque random bearer sessions stored as SHA-256 hashes, logout, and authenticated profile reads.
- source/net.c and source/net.h: Nintendo HTTPC client for HTTPS API calls, account registration/login/logout and catalog requests. Configure its server base URL on the SD card.
- Public player profiles and creator dashboard counts.
- Creator drafts, short-lived upload intents, server-side package size and SHA-256 verification, immutable submissions and version numbering. NEX v1 uploads also receive structural header/object validation.
- Moderator queue and recorded decisions, creator appeals, approval-gated publication and a public catalog.
- Time-limited authenticated package download URLs with ownership checks for paid content.
- Creator-controlled game prices, approved marketplace assets and idempotent NX purchases.
- Administrator-only NX gifts and treasury grants; event creation, judging and proportional reward settlement.
- Multiplayer room creation, join codes, presence and a bounded WebSocket relay for game input/chat.
- Per-player cloud saves with 32 KB limits and revision conflict protection.
- Public game version history and creator version publishing.
- Server-authoritative NX wallet reads and atomic ledger-backed gifts.
- Event listing and eligible submission entries.
- Player friend requests and acceptance.
- schema/001_initial.sql through schema/004_nexus_wallets_and_unique_names.sql: PostgreSQL tables, beta services, reserved owner-name constraint, case-insensitive unique usernames and unlimited owner wallet.
- docker-compose.yml and Dockerfile: local API, PostgreSQL and MinIO services for development.

## Local setup

1. Install Docker Compose. Node.js 22+ is needed only if running the API outside Docker.
2. Copy .env.example to .env and keep secrets private.
3. Run docker compose up -d from the backend directory.
4. On a fresh database volume, PostgreSQL applies all four migrations automatically; MinIO initializes the private package bucket; the API starts on port 8080.
5. If the database volume already existed before a new migration was added, apply that migration manually with psql in numeric order.
6. Open the MinIO console at http://localhost:9001 only for local development.
7. For an existing database volume, apply each new numbered SQL migration manually in order; do not delete the volume to force migrations.

For a local Node.js process instead of the API container, stop the compose API service, run npm install, then npm start from the backend directory. GET /health checks API and database connectivity.

## Reserved owner identity

The public registration API reserves the handle `xavrx` and common case/separator/repeated-letter variants. The database constraint is defense in depth. Public clients cannot choose an administrator role.

Create the owner account only from a private operator environment after the database is deployed. Set `DATABASE_URL`, `NEXORA_OWNER_EMAIL` and `NEXORA_OWNER_PASSWORD` as private environment variables, then run:

    npm run create-owner

The script creates the exact `xavrx` account with the administrator role, hashes the password with Argon2id and creates its zero-balance NX wallet. It refuses to overwrite an existing username or email. Never put the owner password or database URL in the app, GitHub source, public Actions logs or a client build.

The Android client shows the hidden owner panel only after the authenticated `/api/v1/me` response identifies `xavrx` with the `administrator` role. Actual privileged operations must still be authorized by the backend on every request; hiding a screen is not an authorization boundary.

## Nexus economy and unique usernames

- Usernames are unique without regard to case. A handle remains unavailable while its account record exists, including locked or closed accounts; deleting the account record releases it unless a separate legal/audit retention rule is required.
- The owner account `xavrx` receives an `is_infinite` wallet flag. Its displayed balance is unlimited; debits are recorded in the immutable ledger but do not reduce its balance. Only the canonical administrator owner account can receive this flag.
- Game and marketplace purchase endpoints honor the infinite-owner wallet while continuing to charge regular player wallets.
- `POST /api/v1/economy/transfers` lets an authenticated player donate 1–1,000,000 NX to another active username. Send `recipient`, `amount` and a unique `Idempotency-Key` header. The transfer is atomic and ledger-audited; self-transfers are rejected.
- The existing creator pricing API accepts prices from 0 to 1,000,000 NX, so creators can price premium games and assets in the thousands or higher.

## Upload protocol

The creator requests an upload intent, uploads bytes directly to the short-lived signed object-storage URL, then submits the intent. The API checks object size, downloads the object from private storage, calculates SHA-256 itself and binds that digest to a new immutable submission version. Public catalog downloads are issued as short-lived signed URLs only after publication.

## Security boundaries

- Never expose PostgreSQL or object-storage credentials to a Nintendo client.
- Use HTTPS and private networking in production; configure trusted CORS origins.
- Keep object storage private and configure lifecycle cleanup for expired upload intents.
- The API does not trust client-provided roles, balances, moderation states, hashes or publication state.
- Moderator and administrator roles must be assigned through a controlled operator process, never through public registration.
- The NX ledger is database-enforced, but production launch still needs abuse limits, purchase/refund workflows, admin audit tooling, backup/restore drills and independent security review.


## Administrator bootstrap and recurring challenges

Public registration always creates a player account. After creating the first operator account, promote it only through a private database session:

    UPDATE users SET role='administrator' WHERE username='YOUR_OPERATOR_USERNAME';

Do not expose the treasury account or promote an account from a Nintendo client. Administrator gifts and grants are audited in the NX ledger. The migration creates a locked, non-login treasury account for grants and contest rewards.

The recurring challenge workflow prepares events for the 1st and 15th of each month, with a 15-day entry window and a 15-day judging period. Configure the repository Actions secret NEXORA_DATABASE_URL to enable it. The default challenge reward pool is 10,000 NX and can be changed with NEXORA_EVENT_REWARD_POOL_NX. The timezone defaults to America/Panama and can be changed with NEXORA_EVENT_TIMEZONE. The workflow safely skips when the database secret is absent.

## Current status

The API implementation and schema are committed as beta foundations. They have not yet been deployed to a live host or connected to the 3DS client. CI checks JavaScript syntax and runs PostgreSQL schema/ledger smoke tests; a passing run is required before claiming the backend foundation is validated. The WebSocket service currently relays room events within one API process; multi-instance production needs shared pub/sub and authoritative game rules.
