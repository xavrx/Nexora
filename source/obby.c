#include <string.h>
#include "nexora/obby.h"

#define OBY_WIDTH  30
#define OBY_HEIGHT 14
#define OBY_GRAVITY 1
#define OBY_JUMP_VELOCITY (-4)

typedef struct { int16_t x, y; } ObbyPoint;

static const ObbyPoint platforms[] = {
    {1, 11}, {2, 11}, {3, 11}, {4, 11}, {5, 11},
    {8, 9}, {9, 9}, {10, 9},
    {13, 7}, {14, 7}, {15, 7},
    {18, 9}, {19, 9}, {20, 9},
    {23, 11}, {24, 11}, {25, 11}, {26, 11},
    {28, 11}, {29, 11}
};

static const ObbyPoint coins[] = {
    {4, 9}, {9, 7}, {14, 5}, {19, 7}, {24, 9}
};

static bool is_platform(int x, int y) {
    unsigned int i;
    for (i = 0; i < sizeof(platforms) / sizeof(platforms[0]); ++i)
        if (platforms[i].x == x && platforms[i].y == y) return true;
    return false;
}

static int coin_at(int x, int y) {
    unsigned int i;
    for (i = 0; i < sizeof(coins) / sizeof(coins[0]); ++i)
        if (coins[i].x == x && coins[i].y == y) return (int)i;
    return -1;
}

static bool has_coin(const NexoraObbyState *s, unsigned int index) {
    return (s->collected & (1u << index)) != 0;
}

static bool obby_start(void *memory, uint32_t size) {
    NexoraObbyState *s = (NexoraObbyState *)memory;
    if (!s || size < sizeof(*s)) return false;
    memset(s, 0, sizeof(*s));
    s->player_x = 1;
    s->player_y = 10;
    s->checkpoint_x = 1;
    s->checkpoint_y = 10;
    s->grounded = true;
    return true;
}

static void obby_update(void *memory, const NexoraGameInput *input) {
    NexoraObbyState *s = (NexoraObbyState *)memory;
    int next_y, i;
    if (!s || !input || s->finished) return;
    ++s->ticks;

    if (input->buttons & NEXORA_INPUT_LEFT) --s->player_x;
    if (input->buttons & NEXORA_INPUT_RIGHT) ++s->player_x;
    if (s->player_x < 0) s->player_x = 0;
    if (s->player_x >= OBY_WIDTH) s->player_x = OBY_WIDTH - 1;

    if ((input->buttons & NEXORA_INPUT_JUMP) && s->grounded) {
        s->velocity_y = OBY_JUMP_VELOCITY;
        s->grounded = false;
    }

    if (s->velocity_y < 4) s->velocity_y += OBY_GRAVITY;
    next_y = s->player_y + (s->velocity_y < 0 ? -1 : (s->velocity_y > 0 ? 1 : 0));
    s->grounded = false;

    if (s->velocity_y >= 0 && is_platform(s->player_x, s->player_y + 1)) {
        s->velocity_y = 0;
        s->grounded = true;
    } else if (s->velocity_y >= 0 && is_platform(s->player_x, next_y + 1)) {
        s->player_y = (int16_t)next_y;
        s->velocity_y = 0;
        s->grounded = true;
    } else {
        s->player_y = (int16_t)next_y;
    }

    if (s->player_y >= OBY_HEIGHT - 1) {
        s->player_x = s->checkpoint_x;
        s->player_y = s->checkpoint_y;
        s->velocity_y = 0;
        s->grounded = true;
    }

    i = coin_at(s->player_x, s->player_y);
    if (i >= 0 && !has_coin(s, (unsigned int)i))
        s->collected |= (uint16_t)(1u << i);

    if (s->player_x >= 28 && s->player_y <= 10) s->finished = true;
}

static void obby_draw(const void *memory, const NexoraGameRenderer *r) {
    const NexoraObbyState *s = (const NexoraObbyState *)memory;
    int i;
    if (!s || !r) return;
    if (r->clear) r->clear(r->user);

    for (i = 0; i < (int)(sizeof(platforms) / sizeof(platforms[0])); ++i)
        if (r->cell) r->cell(r->user, platforms[i].x, platforms[i].y, '=');

    for (i = 0; i < (int)(sizeof(coins) / sizeof(coins[0])); ++i)
        if (!has_coin(s, (unsigned int)i) && r->cell)
            r->cell(r->user, coins[i].x, coins[i].y, 'o');

    if (r->cell) {
        r->cell(r->user, 28, 10, 'G');
        r->cell(r->user, s->player_x, s->player_y, '@');
    }
    if (r->text) {
        r->text(r->user, 0, 0, "NEXORA OBBY");
        r->text(r->user, 0, 1, "D-pad move | A jump | B exit");
        r->text(r->user, 0, 13, s->finished ? "COURSE COMPLETE!" : "Collect coins and reach G");
    }
}

static void obby_stop(void *memory) {
    NexoraObbyState *s = (NexoraObbyState *)memory;
    if (s) memset(s, 0, sizeof(*s));
}

const NexoraMinigame NEXORA_OBBY_MODULE = {
    NEXORA_MINIGAME_ABI_VERSION,
    "nexora.obby",
    "Nexora Obby",
    OBY_WIDTH,
    OBY_HEIGHT,
    obby_start,
    obby_update,
    obby_draw,
    obby_stop,
    sizeof(NexoraObbyState)
};
