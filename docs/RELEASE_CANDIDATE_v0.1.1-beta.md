# Nexora v0.1.1-beta — Hardware Test Candidate

This build is published for a user-run boot and navigation test on real Nintendo 3DS-family hardware.

## Changes in this candidate

- Replaced floating-point playtest velocity with integer fixed-point movement.
- Added CI checks for the 32-bit ARM ELF machine type and hard-float EABI flag.
- Added CIA container checks for the NCCH header, title ID, ExeFS bounds, and non-empty `.code` executable section.

## Verification

- GitHub Actions must complete the executable build and CIA integrity checks successfully before the CIA is attached.
- A successful build does not prove runtime compatibility on physical hardware.
- This is a prerelease test candidate, not a claim that the reported console crash is definitively fixed.

## Target

New Nintendo 2DS XL / New Nintendo 3DS family.
