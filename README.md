# Nexora

Nexora is a creator-first game platform prototype for the New Nintendo 3DS family, developed by Xavrx.

## Current 3DS beta foundation

The current branch contains an early native client prototype with:
- Home navigation for Discover, Avatar, Friends and Settings.
- A small playable movement test using the Circle Pad and A to jump.
- A Creator Studio preview opened with R from Home.
- A genre selector for car soccer, football, racing, platformer, adventure, puzzle, simulation and strategy.
- A local submission-review preview that demonstrates genre-neutral handling.
- A local-only NX test wallet and developer test panel.

The Creator Studio preview is deliberately local: its checks are placeholders and are not a real online moderation bot. It does not upload games, execute user packages, publish content or connect to a server.

## Product rule: creators make the games

Nexora is a user-generated game platform. Players create and submit their own games; Nexora supplies the tools, catalog, publishing pipeline and safety review. The platform team is not expected to build every game in the catalog.

A game is not rejected merely because it belongs to a familiar genre such as car soccer, football or racing. The review system checks security, technical validity, community rules and rights concerns. See [Creator Publishing and Moderation](docs/CREATOR_PUBLISHING_AND_MODERATION.md).

## Planned services — not yet implemented

- Full 2D/3D Creator Studio with editable scene objects.
- Server-backed AI scene editing and asset generation.
- Secure user accounts, authentication and cloud saves.
- Upload service, package scanning, moderation bot and human appeals.
- Public catalog, game versioning, creator dashboards and reporting.
- Server-authoritative NX ledger, purchases, refunds, gifts and recurring events.
- Android and Windows clients alongside the 3DS client.

These features are not represented as implemented until their services, clients and tests exist. Advanced AI editing, online accounts, payments, gifting, cloud saves and online moderation are not connected in this prototype.

## Security and economy

Never put passwords, API secrets, signing keys or private authorization tokens in this public repository. The local developer panel is not an authentication mechanism and must never authorize online wallet changes. Online NX balances, purchases and gifts must be validated by a trusted server.

## Build and releases

GitHub Actions is configured to build and package the 3DS client as a CIA. A CIA should only be considered available after the workflow succeeds and its artifact is verified. No release should be announced from a failed or unverified build.


## Backend contract

A versioned draft API contract now documents identity, creator uploads, immutable review versions, moderation appeals, catalog publication, the server-authoritative NX ledger, recurring events, authorization boundaries and minimum launch tests. It is a specification only; these services are not deployed yet. See [Platform API Contract](docs/PLATFORM_API_CONTRACT.md), [Security Threat Model](docs/SECURITY_THREAT_MODEL.md) and the [Backend Schema Notes](backend/README.md).

## Supported target

- New Nintendo 3DS
- New Nintendo 3DS XL
- New Nintendo 2DS XL
