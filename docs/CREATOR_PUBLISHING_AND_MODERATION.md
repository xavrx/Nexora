# Nexora — Creator Publishing and Review Rules

## Product rule

Nexora is a user-generated game platform. Nexora's team does not need to build every game genre. Players and creators make and submit their own games through Creator Studio; Nexora provides the creation, publishing, discovery, safety and economy systems.

Examples of creator-made genres include:
- Arcade car-soccer games, including games inspired by the broad car-football genre.
- Football and other sports games.
- Racing, platform, puzzle, adventure, rhythm, simulation and strategy games.
- 2D, 3D and mixed-format experiences.

A genre or similarity to a well-known game is not, by itself, a reason to reject a submission. Review must focus on safety, rights, technical validity and platform rules.

## Review pipeline

Every submission follows these states:

1. `draft` — editable by its creator; not public.
2. `uploaded` — immutable review snapshot received by the service.
3. `automated_checks` — file integrity, supported format, size limits, malware scanning, executable/package validation and metadata checks.
4. `content_review` — text, images, audio and in-game content checked against the published community rules.
5. `approved` — eligible for publication; creator chooses free or NX price within platform rules.
6. `rejected` — creator receives a clear reason and can submit a corrected version.
7. `appeal` — creator can request a human review of a rejection.
8. `published` — visible in the catalog, with version and report controls.
9. `suspended` — temporarily hidden while a credible safety, rights or security report is investigated.

## What the review bot must check

- Malware, hidden payloads, credential theft, exploit attempts and unauthorized data collection.
- Unsupported, corrupted, deceptive or tampered packages.
- Sexual content involving minors, exploitation, targeted harassment, hateful abuse and other prohibited content.
- Copyright and trademark misuse, including misleading branding or copied assets submitted without rights.
- Misleading store descriptions, fake screenshots, impersonation and undisclosed paid mechanics.
- Privacy: no collection of passwords, precise location, contacts or other sensitive information without a legitimate, disclosed and consent-based need.

## What the bot must not do

- Do not reject a game because it is a car-soccer game, football game, racing game or another familiar genre.
- Do not treat “similar gameplay genre” as proof of infringement. Escalate specific copied protected assets, names, logos, music or code for rights review.
- Do not auto-publish a game solely because its title or screenshots look harmless.
- Do not let an automated model make irreversible account or wallet sanctions without an appeal path and appropriate human review.

## Review outcome

Each decision stores:
- Submission ID and immutable version hash.
- Checks performed and scanner/model versions.
- Outcome, rule identifiers and creator-readable explanation.
- Timestamp and appeal status.
- Human reviewer identity when a human review occurs.

The bot should return a structured decision such as `approve`, `reject` or `needs_human_review`, with rule IDs and evidence references. It must not invent evidence.

## NX and marketplace boundary

Approval only makes a game eligible for publication. It does not mint NX or authorize purchases. Prices, purchases, refunds and creator payouts must be recorded by a trusted server-side ledger. Client-side developer menus and local test wallets never authorize real balances or gifts.
