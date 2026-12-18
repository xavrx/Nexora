#ifndef NEXORA_OBBY_H
#define NEXORA_OBBY_H
#include <stdbool.h>
#include <stddef.h>
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
#define OBBY_GRID_MIN 1
#define OBBY_GRID_MAX_X 38
#define OBBY_GRID_MAX_Y 12
#define OBBY_FLOOR_Y 11
#define OBBY_MAX_PLATFORMS 16u
#define OBBY_MAX_MARKERS 16u
#define OBBY_POINTS_PER_COIN 10u
typedef struct { int16_t x_min, x_max, y; } ObbyPlatform;
typedef enum { OBBY_MARKER_COIN=1, OBBY_MARKER_HAZARD=2, OBBY_MARKER_CHECKPOINT=3 } ObbyMarkerType;
typedef struct { int16_t x, y; ObbyMarkerType type; } ObbyMarker;
typedef struct {
 const ObbyPlatform *platforms; size_t platform_count;
 const ObbyMarker *markers; size_t marker_count;
 int16_t start_x, start_y, goal_x, goal_y;
} ObbyLevel;
typedef struct { int8_t horizontal; bool jump_pressed; } ObbyInput;
typedef struct {
 int16_t x, y, velocity_y, checkpoint_x, checkpoint_y;
 uint32_t collected_markers, reached_checkpoints, score;
 bool grounded, completed, failed;
} ObbyState;
typedef enum { OBBY_RESULT_OK=0, OBBY_RESULT_INVALID_ARGUMENT, OBBY_RESULT_INVALID_LEVEL } ObbyResult;
ObbyResult obby_validate_level(const ObbyLevel *level);
ObbyResult obby_init(ObbyState *state, const ObbyLevel *level);
ObbyResult obby_step(ObbyState *state, const ObbyLevel *level, ObbyInput input);
ObbyResult obby_respawn(ObbyState *state);
#ifdef __cplusplus
}
#endif
#endif
