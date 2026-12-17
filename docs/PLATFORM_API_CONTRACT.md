# Nexora Platform API Contract (Draft v1)

This document defines the first server boundary for Nexora. It is a contract for future services, not a claim that these endpoints are deployed.

## 1. Service boundaries

The 3DS client is an untrusted presentation client. It may browse public catalog data and submit creator actions, but it must never decide account identity, moderation approval, NX balances, purchase settlement, creator payouts or administrator privileges.

Initial logical services:

- **Identity:** registration, login, sessions and account recovery.
- **Creator:** drafts, uploads, immutable submission versions and creator status.
- **Review:** automated technical/content checks, human escalation and appeals.
- **Catalog:** approved public game metadata and published versions.
- **Economy:** NX ledger, purchases, refunds, gifts and creator payouts.
- **Events:** scheduled contests, entries, judging records and rewards.

A first deployment may implement these as modules in one backend. Their authorization and data boundaries must remain separate.

## 2. API conventions

- Base path: `/api/v1`.
- JSON request and response bodies use UTF-8.
- IDs are opaque server-generated identifiers; clients must not invent trusted IDs.
- Timestamps are UTC RFC 3339 strings.
- Errors use a stable shape:

```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "The request could not be accepted.",
    "request_id": "req_opaque"
  }
}
```

- Paginated lists return `items` and an opaque `next_cursor`.
- Mutating requests accept an `Idempotency-Key` so retries cannot double-charge or duplicate publication.

## 3. Identity and sessions

| Method | Route | Purpose |
|---|---|---|
| POST | `/auth/register` | Create an account |
| POST | `/auth/login` | Verify credentials and issue a session |
| POST | `/auth/logout` | Revoke the current session |
| POST | `/auth/password/reset` | Start account recovery |
| GET | `/me` | Read the authenticated profile |

Security requirements:

- Store passwords only as salted, adaptive password hashes (Argon2id preferred); never log or return passwords.
- Store refresh/session tokens hashed server-side, rotate them on refresh and revoke them on logout or compromise.
- Rate-limit login, registration and recovery; use generic recovery responses to prevent account enumeration.
- Use TLS for every non-local connection. Do not embed privileged service credentials in Nintendo client.
- Authorization is checked on every request, not inferred from hidden UI controls.

## 4. Creator drafts and immutable uploads

| Method | Route | Purpose |
|---|---|---|
| POST | `/creator/drafts` | Create a private draft |
| PATCH | `/creator/drafts/{draft_id}` | Update editable metadata |
| POST | `/creator/drafts/{draft_id}/upload-intents` | Request a short-lived upload target |
| POST | `/creator/drafts/{draft_id}/submit` | Finalize an immutable submission |
| GET | `/creator/submissions/{submission_id}` | Read creator-visible status |

A draft contains a title, description, genre, supported target, content disclosures and creator-owned asset references. Genre is descriptive metadata only: car soccer, football, racing or any other familiar genre must not automatically cause rejection.

Submission finalization creates a new immutable version with a server-calculated SHA-256 digest, byte size, uploader identity and timestamp. Replacing a package creates a new version; it never mutates the bytes already under review.

Upload targets must be short-lived and scoped to one submission. Enforce file count, size and type limits on the server. Treat every uploaded archive and executable as hostile. Never run a submitted package on the API server or on a staff workstation.

## 5. Review and appeals

| Method | Route | Purpose |
|---|---|---|
| GET | `/creator/submissions/{id}/review` | Read review state and explanation |
| POST | `/creator/submissions/{id}/appeals` | Appeal an eligible rejection |
| GET | `/moderation/queue` | Staff-only review queue |
| POST | `/moderation/submissions/{id}/decision` | Staff-only recorded decision |

Suggested states: `uploaded`, `automated_checks`, `content_review`, `needs_human_review`, `approved`, `rejected`, `appealed`, `published`, `suspended`.

A machine decision must include rule IDs, evidence references, scanner/model version and a creator-readable explanation. Missing evidence must produce `needs_human_review`, not an invented violation. Appeals must be available for rejections. Genre or broad gameplay similarity alone is not evidence of infringement; escalate specific copied protected names, logos, assets, music or code for rights review.

## 6. Catalog and publication

| Method | Route | Purpose |
|---|---|---|
| GET | `/catalog/games` | Browse published games |
| GET | `/catalog/games/{game_id}` | Read a public game page |
| POST | `/creator/submissions/{id}/publish` | Publish an approved immutable version |
| POST | `/catalog/games/{id}/reports` | Report a published listing |

Only an approved immutable version may be published. Cloud saves are private per-user/per-game JSON objects with a 32 KB limit and optimistic revision checks. Publication records the exact submission version, creator, release version, visibility and price. A later upload is a new version and must pass review again. Reports create an auditable moderation case; they do not automatically prove wrongdoing.

## 7. NX ledger and marketplace

| Method | Route | Purpose |
|---|---|---|
| GET | `/economy/wallet` | Read the caller's balance and recent entries |
| GET | `/economy/ledger` | Read paginated ledger history |
| POST | `/economy/purchases` | Buy a listing or approved asset |
| POST | `/economy/gifts` | Gift NX to a username |
| POST | `/economy/refunds` | Request an eligible refund |

The ledger is append-only. Never update a balance from a client-provided number. Every transaction records a unique transaction ID, actor, amount, currency, reason, related object, idempotency key and timestamp. Validate sufficient funds and write debit/credit entries atomically.

Gifts require an authenticated sender, a resolvable recipient, server-side limits and anti-abuse checks. Any unlimited-NX or administrative grant capability must be a server-only operation protected by a separate administrator role and audit log. A secret button combination in a public client is not authentication.

Do not store raw payment-card data. Payment-provider webhooks must be signature-verified and idempotent before NX is credited. A successful client redirect is not proof of payment.

## 8. Community events

| Method | Route | Purpose |
|---|---|---|
| GET | `/events` | List upcoming and active events |
| POST | `/events/{id}/entries` | Submit an eligible entry |
| GET | `/events/{id}/results` | Read published results |

Recurring dates such as the 1st and 15th must be defined in an explicit event timezone. Store canonical UTC start/end instants and the display timezone. Publish contest rules, eligibility, judging rubric, reward pool and tie-break rules before entries open. Record judging inputs and reward ledger transaction IDs. Do not let a client calculate or mint rewards.


## 9. Multiplayer rooms and game sessions

| Method | Route | Purpose |
|---|---|---|
| POST | /api/v1/catalog/games/{id}/rooms | Host a room for an owned game |
| POST | /api/v1/game-rooms/join | Join using a room code |
| GET | /api/v1/game-rooms/{id} | Read room and player presence |
| POST | /api/v1/game-rooms/{id}/start | Host starts a room |
| POST | /api/v1/game-rooms/{id}/close | Host closes a room |
| GET | /api/v1/game-rooms/{id}/ws | Authenticated WebSocket relay |

Rooms enforce published-game access, paid-game ownership, host permissions and player limits. The WebSocket relay accepts bounded input and chat events, stores event history and broadcasts to connected room members. This is a beta relay, not a trusted authoritative game simulation; competitive games must validate important outcomes server-side before ranked play or rewards.

## 10. Marketplace, administrative economy and contests

- Creators can set a published game's NX price and publish approved asset packages to the marketplace.
- Game and asset purchases require an idempotency key and use atomic double-entry NX transactions.
- Paid downloads require an ownership record and are served using short-lived private-storage URLs.
- Only administrators can send NX gifts or issue audited treasury grants. Public registration never creates moderator or administrator roles.
- Administrators create events with explicit timezones, dates, rules and reward pools. Moderators/admins score entries after the event ends. Finalization distributes the reward pool proportionally to scores, using deterministic remainder allocation and ledger-backed payouts.

These controls require the treasury and event migration to be applied. The locked treasury account cannot log in and must never be exposed as a client identity.

## 11. Authorization matrix

| Capability | Anonymous | Player | Creator | Moderator | Administrator |
|---|---:|---:|---:|---:|---:|
| Browse public catalog | Yes | Yes | Yes | Yes | Yes |
| Create own draft | No | Yes | Yes | Yes | Yes |
| Edit own draft | No | Own only | Own only | No | Audited |
| Submit own package | No | Yes | Yes | No | Audited |
| Decide review | No | No | No | Assigned scope | Yes |
| Read own wallet | No | Yes | Yes | Yes | Yes |
| Gift NX | No | Policy-limited | Policy-limited | No | Audited |
| Grant promotional NX | No | No | No | No | Server-only, audited |

The backend must enforce ownership and role checks for every object ID. Guessing another user's draft, submission, wallet or event-entry ID must never grant access.

## 12. Minimum acceptance tests before launch

- Passwords and session tokens never appear in API responses or logs.
- A user cannot read or modify another user's private draft or wallet.
- Retrying a purchase with the same idempotency key creates exactly one debit and one credit.
- Concurrent purchases cannot spend the same NX twice.
- A client cannot set its own balance, approval state, creator payout or administrator role.
- A package digest changes when uploaded bytes change; review binds to the exact digest.
- An unscannable or corrupted package is held for review, not executed.
- Genre changes do not change moderation outcome in the absence of other evidence.
- Rejected creators can appeal and receive a recorded outcome.
- Publication is impossible before approval and always points to an immutable reviewed version.
- Event rewards reconcile to ledger entries and cannot be minted by a client.

## Implementation status

**Specification only.** These routes, database records and server controls are not implemented or deployed by this document. The 3DS prototype remains a local client demo until a backend, clients, integration tests and deployment exist.
