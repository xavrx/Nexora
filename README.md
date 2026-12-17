# Nexora

Nexora is an experimental game-platform client for the New Nintendo 3DS family, developed by Xavrx.

## Current prototype

This repository is an early native 3DS prototype, not a complete online platform.

Implemented in the current source:
- Home navigation for Games, Avatar, Friends and Settings sections.
- A small playable movement test using the Circle Pad and A to jump.
- A local-only NX test wallet and developer test panel.
- Local developer controls are for testing only and do not grant online currency.

## Planned platform features

The long-term Nexora product vision includes:
- 2D and 3D Creator Studio with editable scene objects.
- AI-assisted scene editing and object placement.
- User accounts, secure authentication and cloud saves.
- Game publishing, content review and moderation.
- A marketplace for free and paid creator assets and games.
- NX wallet, purchase ledger, gifts and recurring community events.
- Version notifications and safe update workflows.
- Android and Windows clients alongside the 3DS client.

These planned features are not represented as implemented until their services, clients and tests are present. Advanced AI editing, online accounts, payments, voice chat, cloud saves, gifting and online moderation require backend services and are not included in this local prototype.

## Security and economy

Never put passwords, API secrets, signing keys or private authorization tokens in this public repository. The local developer panel is not an authentication mechanism and must never be used to authorize online wallet changes. Online NX balances, purchases and gifts must be validated by a trusted server.

## Build

The GitHub Actions workflow builds and packages the Nintendo 3DS application as a CIA when the toolchain and packaging steps succeed. A release should only be considered available after the workflow succeeds and the CIA artifact is verified.

## Supported target

- New Nintendo 3DS
- New Nintendo 3DS XL
- New Nintendo 2DS XL
