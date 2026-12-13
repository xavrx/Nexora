# Nexora

A Roblox-inspired experience platform for the New Nintendo 3DS family:
- New Nintendo 3DS
- New Nintendo 3DS XL
- New Nintendo 2DS XL

## Output
The intended installable release format is **CIA only**. GitHub Actions packages `Nexora.cia` for installation with FBI. The ELF is an internal build intermediate; no 3DSX artifact is published.

## Current milestone
Early bootable home-screen scaffold with Games, Avatar, Friends and Settings entries. A playable 3D experience and online services are future milestones. The planned account flow (email/password or a personal 4-digit PIN, no Google sign-in and no password-reset flow) is documented in [docs/ACCOUNT_SYSTEM.md](docs/ACCOUNT_SYSTEM.md); real authentication is not enabled until a secure backend is connected.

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
