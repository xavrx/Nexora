# Nexora

Nexora is a creator-first game platform prototype for the New Nintendo 3DS family, developed by Xavrx.

## Current 3DS beta foundation

The current branch contains an early native Nintendo client prototype and a Node.js/PostgreSQL backend implementation with:
- Home navigation for Discover, Avatar, Friends and Settings.
- A small playable 2D runtime for NEX v1 packages, with Circle Pad movement, jump, platform collision, coins and enemies.
- A Creator Studio entry opened with R from Home, including an editable 2D scene editor with object move/add/delete/type-change, depth-aware NEX v2 placement, SD save/load and Circle Pad playtest.
- Nintendo online screen with API health check, account registration/login/logout and catalog retrieval.
- A genre selector for car soccer, football, racing, platformer, adventure, puzzle, simulation and strategy.
- A local submission-review preview that demonstrates genre-neutral handling.
- The NEX v1/v2 package specification and server-side structural validation ([format documentation](docs/NEX_PACKAGE_FORMAT.md)).
- A local-only NX test wallet and developer test panel.

The editor is an early local 2D/depth-aware isometric prototype, not the finished 2D/3D Creator Studio. The 3DS client is partially connected to the API for account access and catalog requests. The API server now implements drafts, uploads, submissions, moderation, publication, downloads, NX economy, contests, friendships and multiplayer rooms, but it is not deployed to a live host.

## Product rule: creators make the games

Nexora is a user-generated game platform. Players create and submit their own games; Nexora supplies the tools, catalog, publishing pipeline and safety review. The platform team is not expected to build every game in the catalog.

A game is not rejected merely because it belongs to a familiar genre such as car soccer, football or racing. The review system checks security, technical validity, community rules and rights concerns. See [Creator Publishing and Moderation](docs/CREATOR_PUBLISHING_AND_MODERATION.md).

## Planned services — not yet implemented

- Full 2D/3D Creator Studio with editable scene objects.
- Server-backed AI scene editing and asset generation.
- Cloud saves, account recovery and complete account/profile integration (registration and sign-in are implemented).
- 3DS upload/publishing integration, automated package scanning, moderation bot and expanded human-review operations (server upload and appeal routes exist).
- Full 3DS catalog/download integration, creator dashboards and reporting (catalog retrieval is connected; server routes for versioning and reports exist).
- Server-authoritative NX ledger, game/asset purchases, administrator-only gifts and grants, contest creation/judging/rewards, multiplayer room relay and revision-safe cloud saves.

The Nintendo client now has initial account and catalog API integration. Remaining work includes a full production-ready 2D/3D Creator Studio, game-session integration, cloud saves, automated scanning, AI-assisted editable scene creation and production deployment. Advanced AI scene editing, payment-provider integration, automated package scanning and production deployment remain unfinished.

## Security and economy

Never put passwords, API secrets, signing keys or private authorization tokens in this public repository. The local developer panel is not an authentication mechanism and must never authorize online wallet changes. Online NX balances, purchases and gifts must be validated by a trusted server.

## Build and releases

GitHub Actions is configured to build and package the 3DS client as a CIA. A CIA should only be considered available after the workflow succeeds and its artifact is verified. No release should be announced from a failed or unverified build.


## Backend contract

The API contract documents identity, uploads, immutable submissions, moderation, catalog, NX, events, authorization and launch tests. The backend code and schema now implement a beta foundation, but they are not deployed yet. See [Platform API Contract](docs/PLATFORM_API_CONTRACT.md), [Security Threat Model](docs/SECURITY_THREAT_MODEL.md) and the [Backend Schema Notes](backend/README.md).

## Beta scope

Nexora beta is focused exclusively on the Nintendo 3DS family: New Nintendo 3DS, New Nintendo 3DS XL and New Nintendo 2DS XL. Android and Windows are explicitly out of scope until after the Nintendo beta.


## Nintendo online client configuration

The 3DS Online screen reads the API base URL from sdmc:/3ds/Nexora/server.txt. Put only the deployed HTTPS base URL in that file, for example https://api.example.invalid (without a trailing slash). The current client supports API health checks, account registration/sign-in/sign-out and a catalog request. Sessions are kept in memory for the current app run and are revoked when the app exits. Do not use an HTTP URL over the public internet.
