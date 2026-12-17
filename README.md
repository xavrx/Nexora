# Nexora

Nexora is a creator-first game platform prototype for the New Nintendo 3DS family, developed by Xavrx.

## Current 3DS beta foundation

The current branch contains an early native Nintendo client prototype and a Node.js/PostgreSQL backend implementation with:
- Home navigation for Discover, Avatar, Friends and Settings.
- A small playable movement test using the Circle Pad and A to jump.
- A Creator Studio preview opened with R from Home.
- A genre selector for car soccer, football, racing, platformer, adventure, puzzle, simulation and strategy.
- A local submission-review preview that demonstrates genre-neutral handling.
- A local-only NX test wallet and developer test panel.

The current Creator Studio is still a local preview. The backend now has account, draft, upload-intent, submission, moderation, publication, catalog, download, NX gift, event and friend API routes, but these services are not deployed or connected to the 3DS client yet.

## Product rule: creators make the games

Nexora is a user-generated game platform. Players create and submit their own games; Nexora supplies the tools, catalog, publishing pipeline and safety review. The platform team is not expected to build every game in the catalog.

A game is not rejected merely because it belongs to a familiar genre such as car soccer, football or racing. The review system checks security, technical validity, community rules and rights concerns. See [Creator Publishing and Moderation](docs/CREATOR_PUBLISHING_AND_MODERATION.md).

## Planned services — not yet implemented

- Full 2D/3D Creator Studio with editable scene objects.
- Server-backed AI scene editing and asset generation.
- Secure user accounts, authentication and cloud saves.
- Upload service, package scanning, moderation bot and human appeals.
- Public catalog, game versioning, creator dashboards and reporting.
- Server-authoritative NX ledger, game/asset purchases, administrator-only gifts and grants, contest creation/judging/rewards, and multiplayer room relay.

These services are under active beta implementation. The 3DS client still needs account screens, online service integration, a full production-ready 2D/3D Creator Studio and game-session integration. Advanced AI scene editing, payment-provider integration, automated package scanning and production deployment remain unfinished.

## Security and economy

Never put passwords, API secrets, signing keys or private authorization tokens in this public repository. The local developer panel is not an authentication mechanism and must never authorize online wallet changes. Online NX balances, purchases and gifts must be validated by a trusted server.

## Build and releases

GitHub Actions is configured to build and package the 3DS client as a CIA. A CIA should only be considered available after the workflow succeeds and its artifact is verified. No release should be announced from a failed or unverified build.


## Backend contract

A versioned draft API contract now documents identity, creator uploads, immutable review versions, moderation appeals, catalog publication, the server-authoritative NX ledger, recurring events, authorization boundaries and minimum launch tests. It is a specification only; these services are not deployed yet. See [Platform API Contract](docs/PLATFORM_API_CONTRACT.md), [Security Threat Model](docs/SECURITY_THREAT_MODEL.md) and the [Backend Schema Notes](backend/README.md).

## Beta scope

Nexora beta is focused exclusively on the Nintendo 3DS family: New Nintendo 3DS, New Nintendo 3DS XL and New Nintendo 2DS XL. Android and Windows are explicitly out of scope until after the Nintendo beta.


## Nintendo online client configuration

The 3DS Online screen reads the API base URL from sdmc:/3ds/Nexora/server.txt. Put only the deployed HTTPS base URL in that file, for example https://api.example.invalid (without a trailing slash). The current client supports API health checks, account registration/sign-in/sign-out and a catalog request. Sessions are kept in memory for the current app run and are revoked when the app exits. Do not use an HTTP URL over the public internet.
