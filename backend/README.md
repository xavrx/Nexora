# Nexora backend

The backend is a Node.js API for the Nintendo Nexora beta. It is designed to run privately beside PostgreSQL and S3-compatible object storage.

## Included implementation

- src/server.js: Fastify API with registration, Argon2id password hashing, opaque random bearer sessions stored as SHA-256 hashes, logout, and authenticated profile reads.
- source/net.c and source/net.h: Nintendo HTTPC client for HTTPS API calls, account registration/login/logout and catalog requests. Configure its server base URL on the SD card.
- Creator drafts, short-lived upload intents, server-side package size and SHA-256 verification, immutable submissions and version numbering.
- Moderator queue and recorded decisions, creator appeals, approval-gated publication and a public catalog.
- Time-limited authenticated package download URLs with ownership checks for paid content.
- Creator-controlled game prices, approved marketplace assets and idempotent NX purchases.
- Administrator-only NX gifts and treasury grants; event creation, judging and proportional reward settlement.
- Multiplayer room creation, join codes, presence and a bounded WebSocket relay for game input/chat.
- Server-authoritative NX wallet reads and atomic ledger-backed gifts.
- Event listing and eligible submission entries.
- Player friend requests and acceptance.
- schema/001_initial.sql and schema/002_beta_services.sql: PostgreSQL tables and constraints.
- docker-compose.yml and Dockerfile: local API, PostgreSQL and MinIO services for development.

## Local setup

1. Install Node.js 22+ and Docker Compose.
2. Copy .env.example to .env and keep secrets private.
3. Start services with docker compose up -d.
4. Install dependencies with npm install.
5. Apply both migrations to the nexora database in numeric order.
6. Create the private object bucket named by S3_BUCKET in MinIO.
7. Start the API with npm start.

The API listens on port 8080 by default. GET /health checks API and database connectivity.

## Upload protocol

The creator requests an upload intent, uploads bytes directly to the short-lived signed object-storage URL, then submits the intent. The API checks object size, downloads the object from private storage, calculates SHA-256 itself and binds that digest to a new immutable submission version. Public catalog downloads are issued as short-lived signed URLs only after publication.

## Security boundaries

- Never expose PostgreSQL or object-storage credentials to a Nintendo client.
- Use HTTPS and private networking in production; configure trusted CORS origins.
- Keep object storage private and configure lifecycle cleanup for expired upload intents.
- The API does not trust client-provided roles, balances, moderation states, hashes or publication state.
- Moderator and administrator roles must be assigned through a controlled operator process, never through public registration.
- The NX ledger is database-enforced, but production launch still needs abuse limits, purchase/refund workflows, admin audit tooling, backup/restore drills and independent security review.

## Current status

The API implementation and schema are committed as beta foundations. They have not yet been deployed to a live host or connected to the 3DS client. CI checks JavaScript syntax and runs PostgreSQL schema/ledger smoke tests; a passing run is required before claiming the backend foundation is validated. The WebSocket service currently relays room events within one API process; multi-instance production needs shared pub/sub and authoritative game rules.
