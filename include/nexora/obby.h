#ifndef NEXORA_OBBY_H
#define NEXORA_OBBY_H

#include "nexora/minigame.h"

#ifdef __cplusplus
extern "C" {
#endif

typedef struct {
    int16_t player_x;
    int16_t player_y;
    int16_t velocity_y;
    int16_t checkpoint_x;
    int16_t checkpoint_y;
    uint16_t collected;
    uint16_t ticks;
    bool grounded;
    bool finished;
} NexoraObbyState;

extern const NexoraMinigame NEXORA_OBBY_MODULE;

#ifdef __cplusplus
}
#endif

#endif
