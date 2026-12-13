# Nexora Account System

## Account creation
On the first launch, the player can create an account with:
- Username
- Email address
- Password
- A personal 4-digit numeric PIN

The player must confirm the PIN before the account is created.

## Sign-in
The sign-in screen asks for the username, then offers two methods:
- **Password:** enter the account password.
- **Use PIN:** enter the account's 4-digit PIN.

A successful sign-in creates a persistent session so the player does not need to sign in on every launch.

## Explicitly excluded
- Google sign-in
- Password reset / forgot-password flow
- Email verification-code recovery

## Security requirements
- The console client must never store a plaintext password or PIN.
- Passwords and PINs must be verified by a trusted authentication service; store only salted, slow password hashes server-side.
- PIN attempts must be rate-limited and temporarily locked after repeated failures.
- Do not put server secrets or privileged API keys in the public CIA or repository.
- Keep account creation and sign-in disabled or clearly marked as unavailable until the real authentication backend is connected. Never show a fake successful login.

## Implementation status
Specification only. A backend and secure session integration are still required before real accounts can be created or authenticated.
