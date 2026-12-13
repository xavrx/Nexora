# Nexora

A Roblox-inspired experience platform for the New Nintendo 3DS family:
- New Nintendo 3DS
- New Nintendo 3DS XL
- New Nintendo 2DS XL

## Output
The intended installable release format is **CIA only**. GitHub Actions is intended to package `Nexora.cia` for installation with FBI. The ELF is an internal build intermediate; no 3DSX artifact is published.

## Current milestone
Early bootable home-screen scaffold with Games, Avatar, Friends and Settings entries. A playable 3D experience and online services are future milestones. The planned account flow (email/password or a personal 4-digit PIN, no Google sign-in and no password-reset flow) is documented in [docs/ACCOUNT_SYSTEM.md](docs/ACCOUNT_SYSTEM.md); real authentication is not enabled until a secure backend is connected.

## Beta 1.0 target
The approved Beta 1.0 scope is **five distinct playable games** plus an **advanced Creator Studio** for building, editing, saving, and testing worlds. The target also includes profiles/avatars, Nexos (NX), settings, local saves, and update checking. Online features are conditional on a secure backend and end-to-end testing. See [docs/BETA_1.0_SCOPE.md](docs/BETA_1.0_SCOPE.md) for the complete scope and release checklist.

**Important:** This is the planned release scope, not a statement that these features are already implemented. The repository is currently an early home-screen scaffold; the CIA build and each feature must be completed and verified before release.

## Version detection and updates
Nexora's official update source is the GitHub Releases page for this repository. The app is intended to check for a newer version on startup and from Settings, then show the version, release notes, and link to the release containing the CIA. See [docs/UPDATE_SYSTEM.md](docs/UPDATE_SYSTEM.md).

**Current status:** The update-system specification is committed, but the in-app checker is not yet implemented or verified. A 3DS app cannot silently replace its own CIA; installation must be confirmed by the user through a compatible installer such as FBI.

## Nexora Nexos Event
A temporary community event planned for **15 days**:
- Eligible participants receive a reward; this is not a random giveaway.
- The reward levels are **100 NX** and **200 NX**.
- Rewards use a **finite event allocation**. Nexos are not unlimited.
- The exact total event budget, eligibility rules, and assignment criteria for the 100 NX and 200 NX levels must be defined before the event launches.

The event is a planned feature. It is not active, and no Nexos have been distributed.

## Controls
- A: Games
- B: Avatar
- X: Friends
- Y: Settings
- L: Home
- START: Exit

## Beta developer menu
In development builds, hold **D-Pad Down + B + Y + R** together to open the hidden developer menu.
- A: Toggle unlimited test Nexos (NX)
- X: Add 1,000 test Nexos
- B: Return to Home

This is a local beta-testing feature only. It does not create real-money value or grant currency on any online service. Disable `NEXORA_DEV_BUILD` for production builds.
