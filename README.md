<div align="center">

# Nexora

### Create. Play. Share. Build your own games on Nintendo 3DS.

**A creator-first, user-generated game platform for New Nintendo 3DS, New Nintendo 3DS XL and New Nintendo 2DS XL.**

[Project repository](https://github.com/xavrx/Nexora) · [Beta development](https://github.com/xavrx/Nexora/tree/beta-foundation) · [Report an issue](https://github.com/xavrx/Nexora/issues)

</div>

---

## What is Nexora?

**Nexora is an independent game creation and discovery platform being developed for the Nintendo 3DS family.** Its goal is to let players become creators: build their own games, test them on their console, submit them to the platform and share them with other players.

Instead of being a single game, Nexora is designed as a home for many community-created experiences: platformers, racing games, football, car soccer, adventures, puzzles, simulations and more.

Nexora provides the creation tools, game format, online services, publishing workflow and community features. **The games in the catalog are meant to come from their creators.**

> Nexora is an independent homebrew project. It is not an official Nintendo product and is not affiliated with or endorsed by Nintendo.

## Highlights

### 🎮 Play and discover
- A home interface designed for the Nintendo 3DS family.
- A game discovery and catalog experience.
- A native 2D runtime prototype with movement, jumping, platforms, coins and enemies.
- A custom .nex game package format, with version 2 adding depth-aware scene placement.

### 🛠️ Create games
- A local Creator Studio prototype for editing game scenes.
- Add, move, remove and change the type of scene objects.
- Adjust object depth for an experimental isometric-style view.
- Save projects to the console's SD card and reload them from the editor.
- See an on-screen result when saving or loading succeeds or fails.
- Launch a local playtest using Nintendo controls.

### 🌐 Online platform foundations
- Account registration, sign-in and sign-out support in the Nintendo client.
- Initial connection to the online catalog and API health check.
- Backend foundations for player profiles, creator dashboards, drafts, uploads and publishing.
- Server-side game package validation and SHA-256 file integrity checks.
- Moderation reports, review decisions and appeals.
- Game version history and revision-controlled cloud-save endpoints.

### 🪙 Creator economy and community foundations
- NX virtual-currency ledger and purchase foundations.
- Creator-defined game and asset pricing.
- Server-side purchase and transaction safeguards.
- Administrator-controlled gifts and grants.
- Friend and multiplayer-room service foundations.
- Community creation contests with scheduled entry and judging periods.

## Built for Nintendo 3DS

The first target is the Nintendo 3DS family:

- New Nintendo 3DS
- New Nintendo 3DS XL
- New Nintendo 2DS XL

The primary Nexora platform remains focused on the Nintendo 3DS family. A separate experimental Android build is maintained on the `android-apk-build` branch; it is not yet feature-equivalent to the Nintendo client. Windows is not part of the current beta scope.

## Current development status

Nexora is under active development. The repository contains a working foundation, prototypes and backend code, but **it is not yet a finished public game platform**.

| Component | Current status |
|---|---|
| Native Nintendo application | Early client prototype |
| Android obby prototype | Experimental Android client on `android-apk-build` |
| Android account gate | Registration/login UI; server session token encrypted with Android Keystore; optional biometric unlock; backend URL and live service still required |
| Android graphics settings | Low, Medium and High profiles; selection saved locally |
| Android obby prototype (`android-apk-build`) | Separate experimental build; APK verification pending |
| Android graphics settings | Low, Medium and High profiles; selection is saved locally |
| 2D game runtime | Playable local prototype |
| Creator Studio | Early local scene editor |
| NEX game format | Versions 1 and 2 documented and validated server-side |
| Accounts | Initial Nintendo client/API integration |
| Catalog | Initial catalog retrieval integration |
| Backend services | Implemented foundations; not deployed |
| Cloud saves, economy and multiplayer | Backend foundations; Nintendo client integration pending |
| Full 2D/3D editor and AI creation | Planned development |
| Public CIA release | Not announced until a build is verified |

### What is still being built?

The main beta work is to connect the Nintendo client to the complete platform and finish the creator experience:

- A full 2D/3D Creator Studio with richer scene editing and game assets.
- Complete creator upload, submission, publishing and game-download flows on the console.
- Full account, profile, cloud-save, NX wallet and marketplace integration.
- Connected friends, contests and multiplayer features.
- Automated package scanning, expanded moderation tools and production security.
- Deployment and operational testing of the online services.
- Verified CIA builds and testing on real Nintendo hardware.

Features described as backend foundations are not necessarily available from the Nintendo client yet. The API and database code are not currently deployed as a public service.

## The NEX game format

Nexora uses its own .nex package format for native game scenes. The documented formats are:

- **NEX v1:** 2D scene objects.
- **NEX v2:** adds a depth coordinate for depth-aware scene placement.

The current runtime is an early 2D and isometric-style prototype, not a complete polygonal 3D engine.

Read the [NEX package format documentation](docs/NEX_PACKAGE_FORMAT.md).

## How game publishing is intended to work

1. A creator builds and tests a game in Creator Studio.
2. The creator prepares a game submission.
3. Nexora's services validate the package and check it against platform requirements.
4. The submission goes through moderation and, when approved, can be published.
5. Players discover and download approved games through the catalog.

Nexora aims to review games based on technical validity, security, community rules and rights concerns—not reject a project simply because it belongs to a familiar genre. Read the [Creator Publishing and Moderation guide](docs/CREATOR_PUBLISHING_AND_MODERATION.md).

## Developer documentation

- [Platform API Contract](docs/PLATFORM_API_CONTRACT.md)
- [Security Threat Model](docs/SECURITY_THREAT_MODEL.md)
- [Backend Setup and Schema Notes](backend/README.md)
- [NEX Package Format](docs/NEX_PACKAGE_FORMAT.md)

## Building and releases

GitHub Actions contains workflows for the Nintendo CIA build, Android APK build and backend validation. Android development is isolated on the `android-apk-build` branch; it does not change `main`. A downloadable APK will only be announced after its workflow succeeds and the artifact is checked. A downloadable CIA will only be announced when its build workflow succeeds and the resulting artifact has been checked.

**Public CIA downloads are temporarily paused** after a reported runtime crash in v0.1.0-beta. Do not install or redistribute that build. New releases will resume only after the runtime issue is corrected and a CIA is tested on real Nintendo 3DS-family hardware.

Check the [Actions page](https://github.com/xavrx/Nexora/actions) for build and validation results. The existing v0.1.0-beta release is being withdrawn; until that removal is confirmed, treat its download as unsafe.

## Nintendo online configuration

The current Nintendo client reads its API base URL from:

**sdmc:/3ds/Nexora/server.txt**

Put the deployed HTTPS API base URL in that file, without a trailing slash. The current client supports an API health check, account registration/sign-in/sign-out and an initial catalog request. Sessions currently remain in memory during the app run and are revoked when the app exits.

Do not send account credentials or private tokens to an untrusted server. Do not use a public HTTP endpoint; use HTTPS.

## Contributing and feedback

Nexora is being developed in the open. Bug reports, technical feedback and ideas for creator tools are welcome through [GitHub Issues](https://github.com/xavrx/Nexora/issues).

When reporting a problem, include the console model, the steps to reproduce it and any relevant error message. Do not post passwords, private keys or account tokens.

---

<div align="center">

**Nexora — Your console. Your creativity. Your games.**

Made by **Xavrx**.

</div>
