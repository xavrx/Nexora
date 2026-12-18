#ifndef NEXORA_MINIGAME_H
#define NEXORA_MINIGAME_H

#include <stdbool.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

#define NEXORA_MINIGAME_ABI_VERSION 1u

typedef enum {
    NEXORA_INPUT_LEFT  = 1u << 0,
    NEXORA_INPUT_RIGHT = 1u << 1,
    NEXORA_INPUT_JUMP  = 1u << 2,
    NEXORA_INPUT_BACK  = 1u << 3
} NexoraInput;

typedef struct {
    uint32_t buttons;
    int16_t analog_x;
    int16_t analog_y;
} NexoraGameInput;

/* Rendering is provided by the host so modules do not own 3DS graphics state. */
typedef struct {
    void (*clear)(void *user);
    void (*cell)(void *user, int x, int y, char glyph);
    void (*text)(void *user, int x, int y, const char *value);
    void *user;
} NexoraGameRenderer;

typedef struct {
    uint32_t abi_version;
    const char *id;
    const char *display_name;
    uint16_t screen_width;
    uint16_t screen_height;
    bool (*start)(void *state, uint32_t state_size);
    void (*update)(void *state, const NexoraGameInput *input);
    void (*draw)(const void *state, const NexoraGameRenderer *renderer);
    void (*stop)(void *state);
    uint32_t state_size;
} NexoraMinigame;

#ifdef __cplusplus
}
#endif

#endif
