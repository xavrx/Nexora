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

The module is deliberately not wired into the home menu yet. The next
integration change must add a host adapter in the main application that:

1. maps Circle Pad / D-pad and A/B into `NexoraGameInput`;
2. allocates module state and calls start/update/draw/stop;
3. maps renderer callbacks to the current top-screen console renderer;
4. returns to the Nexora menu when BACK is pressed.

## Build integration

The current Makefile discovers C files directly under `source/`, so
`source/obby.c` is included automatically. Public module headers live
under `include/nexora/`, already covered by the existing include path.
