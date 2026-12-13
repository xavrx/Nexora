# Nexora Beta 1.0 — Product Scope

## Release goal

Nexora Beta 1.0 is intended to launch as a substantial multi-experience platform for New Nintendo 3DS, New Nintendo 3DS XL, and New Nintendo 2DS XL. The beta must contain five distinct playable games and an advanced Creator Studio. This is the approved product scope, not a claim that these features are already implemented.

## Five games required for Beta 1.0

The beta target is five different playable experiences inside the Nexora application (not five separate CIA applications). The following lineup is a proposed variety plan; individual game names and final mechanics can be refined during development:

1. **Nexora Obby** — 3D obstacle course with analog Circle Pad movement, jumping, checkpoints, collisions, and progress tracking.
2. **Nexora Racer** — time-trial racing challenge with tracks, lap/time records, and controllable vehicles.
3. **Nexora Arena** — compact action/ survival arena with waves, scoring, and unlockable rewards.
4. **Nexora Puzzle** — logic and environmental puzzle levels with progression and completion records.
5. **Nexora Explorer** — exploration/adventure experience with collectible discoveries, objectives, and saveable progress.

Each game must be meaningfully playable, have its own gameplay loop, and be tested on target hardware. A menu entry or placeholder does not count as a finished game.

## Advanced Creator Studio — required beta scope

Creator Studio is part of the Beta 1.0 launch scope and must provide real world-building tools, not just cosmetic decoration.

- Create, rename, save, duplicate, open, and delete user projects.
- Place, select, move, rotate, resize, duplicate, and delete objects.
- Build levels from modular blocks and supported environment pieces.
- Configure object properties such as color, material/type, visibility, and collision where supported.
- Edit terrain or assemble environments from terrain pieces, within hardware limits.
- Place spawn points, checkpoints, goals, and other supported gameplay objects.
- Configure basic game rules, objectives, and win/lose conditions using supported visual logic/settings.
- Preview and test a world, return to the editor, and continue editing.
- Save projects locally and validate them before publishing/sharing.
- Provide undo/redo for common editing operations if performance and memory budgets permit.

The editor must clearly communicate unsupported or resource-heavy operations rather than silently losing work. Advanced scripting, arbitrary user code execution, and unrestricted online publishing are not promised for Beta 1.0.

## Other Beta 1.0 platform systems

The intended beta scope also includes:

- Home hub with featured/recent experiences and touch-screen navigation.
- Player profile, display name, avatar selection/customization, and local statistics.
- Nexos (NX) virtual currency balance, earnable in-game rewards, and transaction history.
- Settings for graphics, language, audio, camera sensitivity, controls, and accessibility.
- Local save data and offline access to supported content.
- Update checking against official Nexora GitHub Releases.
- Friends, player search, and invitations only if a secure online backend is implemented and tested.
- Account creation and sign-in (email/password or personal 4-digit PIN) only after secure backend authentication, server-side PIN hashing, rate limiting, and session handling are implemented and tested.
- Reporting/help entry points where the service and moderation process actually exist.

## Explicitly out of scope for Beta 1.0

- Voice chat and global text chat.
- Massively multiplayer worlds.
- Player-to-player trading or a user marketplace.
- Streaming/broadcasting.
- Official tournaments and ranked competitive seasons.
- Full Android companion app.
- Google sign-in and password-reset flow.
- Active real-money Nexos purchases until a payment provider approves the business model and secure checkout, fulfillment, refunds, and seller payout are operational.
- Arbitrary scripting or unrestricted executable code supplied by users.

## Release acceptance checklist

Beta 1.0 is not ready to publish until:

- A CIA is built successfully and its artifact is verified.
- Installation and launch are tested on a New Nintendo 2DS XL or another supported New Nintendo 3DS-family device.
- All five games are playable beyond menu/demo placeholders.
- Circle Pad analog movement works where applicable.
- Creator Studio can create, edit, save, reopen, and test a world without losing project data.
- Save/load, settings, and offline behavior are tested.
- Any online feature exposed as available has a real secure backend and has passed end-to-end tests.
- No unfinished feature is presented as operational.
- Critical crashes, data-loss bugs, and blocking performance issues are resolved.

## Current implementation status

This document records the approved target scope. It does not mean these systems are implemented. The repository currently contains an early home-screen scaffold; the first successful, verified CIA build and subsequent gameplay/editor milestones remain necessary.
