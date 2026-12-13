# Nexora Update System

## Official update source

Nexora checks the GitHub Releases API for this repository:

`https://api.github.com/repos/xavrx/Nexora/releases/latest`

Only published, non-draft, non-prerelease releases are considered stable updates. Beta builds may use prereleases only when the installed build is explicitly marked as a beta channel.

## Required in-app behavior

1. Store the installed app version in the build (semantic version, for example `1.0.0`).
2. On Home startup, and when the user selects **Settings → Check for Updates**, request the latest release metadata.
3. Compare the installed version with the release tag after removing an optional leading `v`.
4. If newer, show the new version, release notes, and a **View Update** action that opens the GitHub release page.
5. If equal, show **You're up to date**. If offline or GitHub is unavailable, keep the current app usable and show **Couldn't check for updates**.
6. Never overwrite or delete local saves during an update check.

## Nintendo 3DS installation constraint

The app can detect and announce a newer CIA, but a normal 3DS application cannot silently replace itself. The user must download the CIA and install it with a compatible installer such as FBI. The release must attach an asset named `Nexora.cia`; do not show a download action if that asset is missing.

## Release requirements

- Publish a GitHub Release with a semantic version tag such as `v1.0.0`.
- Attach the tested `Nexora.cia` asset.
- Include concise release notes.
- Test the update check with: no internet, no newer release, newer release with CIA asset, and newer release without CIA asset.

## Implementation status

This document defines the updater contract. The in-app network request, version comparison, UI notification, and release download flow are **not yet implemented or verified**. Do not advertise automatic updating until those code paths pass testing on hardware.
