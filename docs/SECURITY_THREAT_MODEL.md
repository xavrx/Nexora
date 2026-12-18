# Nexora Security Threat Model

## Scope

This threat model covers the planned online Nexora platform and the current public 3DS client prototype. It is a design artifact, not a security audit or proof of deployed controls.

## Assets to protect

- Account credentials, recovery channels and active sessions.
- Private creator drafts and uploaded game packages.
- Immutable submission digests, review evidence and moderation decisions.
- Published game metadata and creator reputation.
- NX wallet balances, ledger history, purchases, refunds and gifts.
- Moderator/admin privileges, signing keys and service credentials.
- Player privacy and reports/appeals.

## Trust boundaries

1. **Untrusted clients:** 3DS, Android and Windows applications can be modified. Every client request is untrusted, even when sent by an official build.
2. **Public API:** authenticates sessions, validates input and enforces object ownership and role permissions.
3. **Private storage:** uploaded packages are private until approved and published. Object keys are not public URLs.
4. **Review workers:** process hostile metadata and packages in isolated, resource-limited environments with no production credentials.
5. **Economy service/database:** the server is authoritative for all NX postings and purchase settlement.
6. **Staff operations:** moderator and administrator actions require separate permissions, audit records and review controls.

## Primary threats and required mitigations

| Threat | Required mitigation |
|---|---|
| Modified client grants itself NX or admin rights | Server-side authorization; never trust client flags, hidden menus or local balances |
| Credential stuffing and account takeover | Adaptive password hashing, rate limits, session rotation/revocation, recovery protections |
| IDOR against drafts, wallets or reports | Check ownership and scope on every object access |
| Malicious game package compromises scanner | Isolated workers, no execution on API hosts, resource/time limits, restricted network and filesystem |
| Package swapped after approval | Immutable object version and SHA-256 digest bound to the moderation decision |
| Double-spend or replayed purchase | Atomic ledger transaction, unique idempotency key, balanced postings and server-side balance check |
| Forged payment confirmation | Verify provider webhook signatures and event IDs; never trust browser redirects |
| Moderator abuse | Least privilege, scoped queues, immutable audit trail and appeal path |
| Bot false positive or fabricated evidence | Structured rule IDs/evidence, explicit uncertainty and human review for ambiguous cases |
| Data leakage through logs | Redact credentials, tokens, private package URLs and sensitive user data |
| Event reward manipulation | Server-owned schedule, published rubric, recorded judging and ledger-backed rewards |

## Minimum operational controls

- TLS everywhere; secrets only in a managed server-side secret store.
- Separate development, staging and production credentials and data.
- Least-privilege database and object-storage identities.
- Dependency and container scanning in CI; pinned/reviewed build dependencies where practical.
- Backups with tested restoration and documented retention.
- Audit logs for authentication changes, moderation decisions, role changes and all economy operations.
- Rate limits and abuse monitoring for login, uploads, reports, gifts and event entries.
- Incident response process for credential compromise, malicious uploads, payment disputes and data exposure.
- A documented deletion/export process for account data consistent with applicable law.

## Launch gates

Do not launch real accounts, uploads, NX purchases or gifts until:
- The API authorization tests in [the platform API contract](PLATFORM_API_CONTRACT.md) pass.
- Package scanning runs in an isolated worker and rejects unsupported/corrupt inputs safely.
- Ledger concurrency, idempotency, rollback and double-spend tests pass against PostgreSQL.
- Payment webhook verification and refund reconciliation are tested in provider sandbox.
- Moderation evidence, human escalation and creator appeals are operational.
- Backups, monitoring, secret rotation and incident response have been exercised.

## Current status

The 3DS app is a local prototype. The API contract and SQL schema are design foundations only. No live backend, payment processing, upload scanner, moderation bot or production security controls are deployed by this repository.
