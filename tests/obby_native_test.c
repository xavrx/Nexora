#include <assert.h>
#include <stdio.h>
#include <string.h>
#include "nexora/obby.h"

typedef struct {
    unsigned int clears;
    unsigned int cells;
    unsigned int texts;
    int invalid_coordinates;
} DrawProbe;

static void probe_clear(void *user) {
    ((DrawProbe *)user)->clears++;
}
static void probe_cell(void *user, int x, int y, char glyph) {
    DrawProbe *p = (DrawProbe *)user;
    (void)glyph;
    p->cells++;
    if (x < 0 || x >= NEXORA_OBBY_MODULE.screen_width ||
        y < 0 || y >= NEXORA_OBBY_MODULE.screen_height)
        p->invalid_coordinates++;
}
static void probe_text(void *user, int x, int y, const char *value) {
    DrawProbe *p = (DrawProbe *)user;
    if (x < 0 || y < 0 || !value) p->invalid_coordinates++;
    else p->texts++;
}

int main(void) {
    NexoraObbyState state;
    NexoraGameInput input = {0};
    DrawProbe probe = {0};
    NexoraGameRenderer renderer = {probe_clear, probe_cell, probe_text, &probe};

    assert(NEXORA_OBBY_MODULE.abi_version == NEXORA_MINIGAME_ABI_VERSION);
    assert(NEXORA_OBBY_MODULE.start && NEXORA_OBBY_MODULE.update);
    assert(NEXORA_OBBY_MODULE.draw && NEXORA_OBBY_MODULE.stop);
    assert(!NEXORA_OBBY_MODULE.start(NULL, sizeof(state)));
    assert(!NEXORA_OBBY_MODULE.start(&state, sizeof(state) - 1));
    assert(NEXORA_OBBY_MODULE.start(&state, sizeof(state)));
    assert(state.player_x == 1 && state.player_y == 10 && state.grounded);

    NEXORA_OBBY_MODULE.draw(&state, &renderer);
    assert(probe.clears == 1 && probe.cells > 0 && probe.texts == 3);
    assert(probe.invalid_coordinates == 0);

    /* Exercise sustained movement, repeated jumps, landing and fall recovery. */
    for (unsigned int frame = 0; frame < 4000; ++frame) {
        input.buttons = (frame % 90 < 35) ? NEXORA_INPUT_RIGHT : 0;
        if (frame % 24 == 0) input.buttons |= NEXORA_INPUT_JUMP;
        NEXORA_OBBY_MODULE.update(&state, &input);
        assert(state.player_x >= 0 && state.player_x < NEXORA_OBBY_MODULE.screen_width);
        assert(state.player_y >= 0 && state.player_y < NEXORA_OBBY_MODULE.screen_height);
    }

    NEXORA_OBBY_MODULE.stop(&state);
    assert(state.player_x == 0 && state.player_y == 0 && !state.grounded);
    puts("Nexora Obby native tests passed");
    return 0;
}
