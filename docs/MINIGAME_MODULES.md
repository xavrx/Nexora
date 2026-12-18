# Nexora minigame modules

## ABI v1

Minigames are separate C modules described by `NexoraMinigame` in
`include/nexora/minigame.h`. The host owns the application loop, input scan,
graphics initialization and exit navigation. A module must not call
`gfxInitDefault`, `gfxExit`, `aptMainLoop`, or take ownership of the console.

Each module provides:

- `start(state, state_size)`: initialize caller-owned state.
- `update(state, input)`: advance one simulation tick.
- `draw(state, renderer)`: draw through host callbacks only.
- `stop(state)`: release module-owned resources and clear state.

The host allocates at least `state_size` bytes and validates
`abi_version == NEXORA_MINIGAME_ABI_VERSION` before starting a module.
Input is a bitmask, not a libctru key value, so the game logic remains
independent from the Nintendo input layer.

## First module: Nexora Obby

`include/nexora/obby.h` declares the state and exported
`NEXORA_OBBY_MODULE` descriptor. `source/obby.c` contains a small
platforming course with movement, jumping, platforms, collectible coins,
fall recovery and a finish marker.

## Current 3DS host integration

The module is now launched from the Discover games screen with **Y**.
The host allocates its state, calls the lifecycle callbacks, maps D-pad and
Circle Pad horizontal movement plus A (jump) and B (exit), and renders through
the top-screen console callbacks. B returns to Discover games and releases
the module state.

The integration is still a small text-grid prototype. It has not been tested
on physical hardware, and the current course does not yet include persistent
mid-course checkpoints, sound, touch controls, or a full graphical renderer.

## Build integration

The current Makefile discovers C files directly under `source/`, so
`source/obby.c` is included automatically. Public module headers live
under `include/nexora/`, already covered by the existing include path.
