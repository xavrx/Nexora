# Nexora Obby module (portable core)

## Scope
Engine-independent C simulation core for a 2D grid obstacle course. Targets the beta's 38-by-12 logical playfield and uses only the C standard library. It does not call libctru, poll hardware input, render, allocate dynamically, serialize NEX files, or change the main runtime.

## Files
- `obby.h`: public types, limits and API.
- `obby.c`: validation, movement, jump/gravity, platform landing, coins, hazards, checkpoints, respawn and goal.
- `../../tests/obby/test_obby.c`: host unit tests.

## Integration boundary
The current beta keeps player movement, gravity and scene objects local to `source/main.c`; no reusable movement/collision interface is exposed. The current Makefile compiles only top-level files in `source/`. This module is therefore not wired into the executable. Integration requires a separately reviewed adapter and build-system change by the primary technical owner.

The coordinate conventions and jump/gravity constants are aligned with the prototype, but bit-for-bit equivalence is not claimed. Platforms are represented as horizontal spans, unlike the prototype's individual platform objects.

## Host test
```sh
cc -std=c11 -Wall -Wextra -Werror -pedantic -Imodules/obby modules/obby/obby.c tests/obby/test_obby.c -o /tmp/nexora-obby-tests
/tmp/nexora-obby-tests
```

## Limits
- Single-screen grid physics; no slopes, moving platforms or variable jump height.
- One-cell horizontal movement per update.
- Maximum 16 platforms and 16 markers.
- Coins/checkpoints remain collected after respawn.
- No NEX serialization, UI, audio, networking or 3DS hardware integration.
