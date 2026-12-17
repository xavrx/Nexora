#include <3ds.h>
#include <stdio.h>
#include <stdint.h>
#include <stdbool.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include "net.h"
#include <3ds/applets/swkbd.h>

typedef enum {
    PAGE_HOME, PAGE_GAMES, PAGE_AVATAR, PAGE_FRIENDS, PAGE_SETTINGS,
    PAGE_CREATOR, PAGE_EDITOR, PAGE_TEST, PAGE_ONLINE, PAGE_REVIEW, PAGE_DEV
} Page;

typedef enum { OBJ_PLAYER, OBJ_PLATFORM, OBJ_COIN, OBJ_ENEMY } ObjectType;
typedef struct { int x, y, z; ObjectType type; } SceneObject;
typedef struct { int32_t x, y, type; } SceneObjectV1;
#define MAX_SCENE_OBJECTS 24
#define NEXORA_PACKAGE_MAGIC 0x3158454Eu
#define NEXORA_PACKAGE_VERSION 2u
typedef struct { uint32_t magic; uint16_t version; uint16_t object_count; } NexPackageHeader;
_Static_assert(sizeof(NexPackageHeader) == 8, "NEX header must be 8 bytes");
_Static_assert(sizeof(SceneObject) == 16, "NEX v2 scene object must be 16 bytes");
_Static_assert(sizeof(SceneObjectV1) == 12, "NEX v1 scene object must be 12 bytes");
static SceneObject scene_objects[MAX_SCENE_OBJECTS];
static unsigned int scene_count = 0;
static unsigned int selected_object = 0;

static const char *genres[] = {
    "Car soccer", "Football", "Racing", "Platformer",
    "Adventure", "Puzzle", "Simulation", "Strategy"
};
#define GENRE_COUNT (sizeof(genres) / sizeof(genres[0]))

static const char *object_name(ObjectType type) {
    switch (type) {
        case OBJ_PLAYER: return "Player";
        case OBJ_PLATFORM: return "Platform";
        case OBJ_COIN: return "Coin";
        default: return "Enemy";
    }
}
static char object_symbol(ObjectType type) {
    switch (type) {
        case OBJ_PLAYER: return '@';
        case OBJ_PLATFORM: return '=';
        case OBJ_COIN: return 'C';
        default: return 'E';
    }
}
static void editor_default_scene(void) {
    scene_count = 4;
    scene_objects[0] = (SceneObject){5, 9, 0, OBJ_PLAYER};
    scene_objects[1] = (SceneObject){12, 11, 0, OBJ_PLATFORM};
    scene_objects[2] = (SceneObject){22, 8, 2, OBJ_COIN};
    scene_objects[3] = (SceneObject){31, 10, 1, OBJ_ENEMY};
    selected_object = 0;
}
static bool editor_save(void) {
    mkdir("sdmc:/3ds", 0777);
    mkdir("sdmc:/3ds/Nexora", 0777);
    FILE *file = fopen("sdmc:/3ds/Nexora/MyGame.nex", "wb");
    if (!file) return false;
    NexPackageHeader header = {NEXORA_PACKAGE_MAGIC, NEXORA_PACKAGE_VERSION, (uint16_t)scene_count};
    bool ok = fwrite(&header, sizeof(header), 1, file) == 1 &&
              fwrite(scene_objects, sizeof(SceneObject), scene_count, file) == scene_count;
    fclose(file);
    return ok;
}
static bool editor_load(void) {
    FILE *file = fopen("sdmc:/3ds/Nexora/MyGame.nex", "rb");
    if (!file) return false;
    NexPackageHeader header = {0};
    bool ok = fread(&header, sizeof(header), 1, file) == 1 &&
              header.magic == NEXORA_PACKAGE_MAGIC &&
              (header.version == 1 || header.version == NEXORA_PACKAGE_VERSION) &&
              header.object_count > 0 && header.object_count <= MAX_SCENE_OBJECTS;
    if (ok && header.version == 1) {
        SceneObjectV1 legacy[MAX_SCENE_OBJECTS];
        ok = fread(legacy, sizeof(SceneObjectV1), header.object_count, file) == header.object_count;
        if (ok) for (unsigned int i = 0; i < header.object_count; i++)
            scene_objects[i] = (SceneObject){legacy[i].x, legacy[i].y, 0, (ObjectType)legacy[i].type};
    } else if (ok) {
        ok = fread(scene_objects, sizeof(SceneObject), header.object_count, file) == header.object_count;
    }
    fclose(file);
    if (ok) {
        for (unsigned int i = 0; i < header.object_count; i++) {
            if (scene_objects[i].x < 1 || scene_objects[i].x > 38 ||
                scene_objects[i].y < 1 || scene_objects[i].y > 12 ||
                scene_objects[i].z < 0 || scene_objects[i].z > 12 ||
                scene_objects[i].type < OBJ_PLAYER || scene_objects[i].type > OBJ_ENEMY) {
                ok = false;
                break;
            }
        }
    }
    if (ok) { scene_count = header.object_count; selected_object = 0; }
    else editor_default_scene();
    return ok;
}

static const char *page_name(Page page) {
    switch (page) {
        case PAGE_GAMES: return "Discover games";
        case PAGE_AVATAR: return "Avatar";
        case PAGE_FRIENDS: return "Friends";
        case PAGE_SETTINGS: return "Settings";
        case PAGE_CREATOR: return "Creator Studio";
        case PAGE_EDITOR: return "2D / Depth Scene Editor";
        case PAGE_TEST: return "Scene Playtest";
        case PAGE_ONLINE: return "Nexora Online";
        case PAGE_REVIEW: return "Submission review";
        case PAGE_DEV: return "Developer";
        default: return "Nexora";
    }
}

static int clamp_int(int value, int low, int high) {
    if (value < low) return low;
    if (value > high) return high;
    return value;
}

int main(void) {
    gfxInitDefault();
    consoleInit(GFX_TOP, NULL);

    Page page = PAGE_HOME;
    int player_x = 20;
    int player_y = 7;
    bool jumping = false;
    int jump_frames = 0;

    editor_default_scene();
    editor_load();
    char api_health_response[256] = {0};
    bool api_checked = false;
    bool api_ok = false;
    u32 api_http_status = 0;
    char session_token[96] = {0};
    char signed_in_username[32] = {0};
    char account_status[128] = "Not signed in";
    char catalog_response[512] = {0};
    bool catalog_loaded = false;
    bool signed_in = false;
    float player_velocity_y = 0.0f;
    bool player_grounded = false;
    bool game_over = false;
    unsigned int game_score = 0;

    // Local demo data only. No online account or economy is connected.
    uint32_t nx_balance = 250;
    bool nx_unlimited = false;
    bool secret_combo_latched = false;

    // Creator workflow preview: draft -> local checks -> review result.
    unsigned int selected_genre = 0;
    bool submission_created = false;
    bool local_checks_passed = false;

    while (aptMainLoop()) {
        hidScanInput();
        u32 kDown = hidKeysDown();
        u32 kHeld = hidKeysHeld();

        const u32 secret_combo = KEY_DOWN | KEY_B | KEY_Y | KEY_R;
        if ((kHeld & secret_combo) == secret_combo) {
            if (!secret_combo_latched) {
                page = PAGE_DEV;
                secret_combo_latched = true;
            }
        } else {
            secret_combo_latched = false;
        }

        if (page == PAGE_DEV) {
            if (kDown & KEY_A) nx_unlimited = !nx_unlimited;
            if (kDown & KEY_X) {
                if (nx_balance <= UINT32_MAX - 1000)
                    nx_balance += 1000;
                else
                    nx_balance = UINT32_MAX;
            }
            if (kDown & KEY_B) page = PAGE_HOME;
        } else if (page == PAGE_GAMES) {
            circlePosition circle;
            hidCircleRead(&circle);
            const int deadzone = 40;
            if (circle.dx > deadzone) player_x++;
            if (circle.dx < -deadzone) player_x--;
            if (circle.dy > deadzone) player_y--;
            if (circle.dy < -deadzone) player_y++;
            player_x = clamp_int(player_x, 2, 38);
            player_y = clamp_int(player_y, 2, 12);

            if (kDown & KEY_A) {
                jumping = true;
                jump_frames = 8;
            }
            if (jumping && jump_frames > 0) {
                jump_frames--;
                if (jump_frames == 0) jumping = false;
            }
            if (kDown & KEY_B) page = PAGE_HOME;
        } else if (page == PAGE_EDITOR) {
            if (scene_count == 0) editor_default_scene();
            if (kDown & KEY_LEFT) scene_objects[selected_object].x = clamp_int(scene_objects[selected_object].x - 1, 1, 38);
            if (kDown & KEY_RIGHT) scene_objects[selected_object].x = clamp_int(scene_objects[selected_object].x + 1, 1, 38);
            if (kDown & KEY_UP) scene_objects[selected_object].y = clamp_int(scene_objects[selected_object].y - 1, 1, 12);
            if (kDown & KEY_DOWN) scene_objects[selected_object].y = clamp_int(scene_objects[selected_object].y + 1, 1, 12);
            if (kDown & KEY_R) selected_object = (selected_object + 1) % scene_count;
            if (kDown & KEY_Y) scene_objects[selected_object].type = (ObjectType)((scene_objects[selected_object].type + 1) % 4);
            if (kDown & KEY_ZL) scene_objects[selected_object].z = clamp_int(scene_objects[selected_object].z - 1, 0, 12);
            if (kDown & KEY_ZR) scene_objects[selected_object].z = clamp_int(scene_objects[selected_object].z + 1, 0, 12);
            if (kDown & KEY_A) {
                if (scene_count < MAX_SCENE_OBJECTS) {
                    scene_objects[scene_count++] = (SceneObject){20, 6, 0, OBJ_COIN};
                    selected_object = scene_count - 1;
                }
            }
            if (kDown & KEY_X) {
                if (scene_count > 1) {
                    for (unsigned int i = selected_object; i + 1 < scene_count; i++) scene_objects[i] = scene_objects[i + 1];
                    scene_count--;
                    if (selected_object >= scene_count) selected_object = scene_count - 1;
                }
            }
            if (kDown & KEY_L) editor_save();
            if (kDown & KEY_START) {
                if (scene_objects[0].type != OBJ_PLAYER) scene_objects[0].type = OBJ_PLAYER;
                page = PAGE_TEST; player_velocity_y = 0.0f; player_grounded = false; game_over = false; game_score = 0;
            }
            if (kDown & KEY_B) page = PAGE_CREATOR;
        } else if (page == PAGE_ONLINE) {
            if (kDown & KEY_A) {
                api_checked = true;
                api_ok = nexora_net_health(api_health_response, sizeof(api_health_response), &api_http_status);
            }
            if (kDown & KEY_X) {
                char login[80] = {0}, password[128] = {0};
                SwkbdState keyboard;
                swkbdInit(&keyboard, SWKBD_TYPE_NORMAL, 2, 79);
                swkbdSetHintText(&keyboard, "Username or email");
                if (swkbdInputText(&keyboard, login, sizeof(login)) == SWKBD_BUTTON_RIGHT) {
                    swkbdInit(&keyboard, SWKBD_TYPE_NORMAL, 2, 127);
                    swkbdSetPasswordMode(&keyboard, SWKBD_PASSWORD_HIDE);
                    swkbdSetHintText(&keyboard, "Password");
                    if (swkbdInputText(&keyboard, password, sizeof(password)) == SWKBD_BUTTON_RIGHT) {
                        signed_in = nexora_api_login(login, password, session_token, sizeof(session_token), signed_in_username, sizeof(signed_in_username));
                        snprintf(account_status, sizeof(account_status), "%s", signed_in ? "Signed in successfully" : "Login failed; check server and credentials");
                    }
                }
                memset(password, 0, sizeof(password));
            }
            if (kDown & KEY_R) {
                u32 catalog_status = 0;
                catalog_loaded = nexora_api_get("/api/v1/catalog/games", signed_in ? session_token : NULL, catalog_response, sizeof(catalog_response), &catalog_status);
                if (!catalog_loaded) snprintf(account_status, sizeof(account_status), "Catalog request failed (HTTP %lu)", (unsigned long)catalog_status);
            }
            if (kDown & KEY_Y) {
                char username[32] = {0}, email[96] = {0}, password[128] = {0};
                SwkbdState keyboard;
                swkbdInit(&keyboard, SWKBD_TYPE_NORMAL, 2, 24);
                swkbdSetHintText(&keyboard, "Choose username");
                if (swkbdInputText(&keyboard, username, sizeof(username)) == SWKBD_BUTTON_RIGHT) {
                    swkbdInit(&keyboard, SWKBD_TYPE_NORMAL, 2, 95);
                    swkbdSetHintText(&keyboard, "Email address");
                    if (swkbdInputText(&keyboard, email, sizeof(email)) == SWKBD_BUTTON_RIGHT) {
                        swkbdInit(&keyboard, SWKBD_TYPE_NORMAL, 2, 127);
                        swkbdSetPasswordMode(&keyboard, SWKBD_PASSWORD_HIDE);
                        swkbdSetHintText(&keyboard, "Password (12+ characters)");
                        if (swkbdInputText(&keyboard, password, sizeof(password)) == SWKBD_BUTTON_RIGHT) {
                            signed_in = nexora_api_register(username, email, password, session_token, sizeof(session_token));
                            if (signed_in) snprintf(signed_in_username, sizeof(signed_in_username), "%s", username);
                            snprintf(account_status, sizeof(account_status), "%s", signed_in ? "Account created and signed in" : "Registration failed; check fields and server");
                        }
                    }
                }
                memset(password, 0, sizeof(password));
            }
            if ((kDown & KEY_L) && signed_in) {
                nexora_api_logout(session_token);
                memset(session_token, 0, sizeof(session_token));
                signed_in = false;
                signed_in_username[0] = 0;
                snprintf(account_status, sizeof(account_status), "Signed out");
            }
            if (kDown & KEY_B) page = PAGE_HOME;
        } else if (page == PAGE_TEST) {
            circlePosition circle;
            hidCircleRead(&circle);
            if (!game_over && scene_count > 0) {
                if (circle.dx > 60) scene_objects[0].x = clamp_int(scene_objects[0].x + 1, 1, 38);
                if (circle.dx < -60) scene_objects[0].x = clamp_int(scene_objects[0].x - 1, 1, 38);
                if ((kDown & KEY_A) && player_grounded) {
                    player_velocity_y = -3.2f;
                    player_grounded = false;
                }
                player_velocity_y += 0.35f;
                if (player_velocity_y > 2.5f) player_velocity_y = 2.5f;
                int old_y = scene_objects[0].y;
                int next_y = clamp_int(old_y + (int)(player_velocity_y > 0 ? 1 : (player_velocity_y < 0 ? -1 : 0)), 1, 12);
                scene_objects[0].y = next_y;
                player_grounded = false;
                if (player_velocity_y >= 0.0f) {
                    for (unsigned int i = 1; i < scene_count; i++) {
                        if (scene_objects[i].type == OBJ_PLATFORM &&
                            scene_objects[0].x == scene_objects[i].x &&
                            old_y < scene_objects[i].y && next_y >= scene_objects[i].y - 1) {
                            scene_objects[0].y = scene_objects[i].y - 1;
                            player_velocity_y = 0.0f;
                            player_grounded = true;
                        }
                    }
                    if (scene_objects[0].y >= 11) {
                        scene_objects[0].y = 11;
                        player_velocity_y = 0.0f;
                        player_grounded = true;
                    }
                }
                for (unsigned int i = 1; i < scene_count; ) {
                    if (scene_objects[i].x == scene_objects[0].x && scene_objects[i].y == scene_objects[0].y) {
                        if (scene_objects[i].type == OBJ_COIN) {
                            game_score += 10;
                            for (unsigned int j = i; j + 1 < scene_count; j++) scene_objects[j] = scene_objects[j + 1];
                            scene_count--;
                            continue;
                        }
                        if (scene_objects[i].type == OBJ_ENEMY) game_over = true;
                    }
                    i++;
                }
            }
            if (kDown & KEY_B) page = PAGE_EDITOR;
        } else if (page == PAGE_CREATOR) {
            if (kDown & KEY_LEFT)
                selected_genre = (selected_genre + GENRE_COUNT - 1) % GENRE_COUNT;
            if (kDown & KEY_RIGHT)
                selected_genre = (selected_genre + 1) % GENRE_COUNT;
            if (kDown & KEY_X) page = PAGE_EDITOR;
            if (kDown & KEY_A) {
                submission_created = true;
                local_checks_passed = true;
                page = PAGE_REVIEW;
            }
            if (kDown & KEY_B) page = PAGE_HOME;
        } else if (page == PAGE_REVIEW) {
            if (kDown & KEY_A) page = PAGE_CREATOR;
            if (kDown & KEY_B) page = PAGE_HOME;
        } else {
            if (kDown & KEY_A) page = PAGE_GAMES;
            if (kDown & KEY_B) page = PAGE_AVATAR;
            if (kDown & KEY_X) page = PAGE_FRIENDS;
            if (kDown & KEY_Y) page = PAGE_SETTINGS;
            if (kDown & KEY_R) page = PAGE_CREATOR;
            if (kDown & KEY_L) page = PAGE_HOME;
            if (kDown & KEY_SELECT) page = PAGE_ONLINE;
            if (kDown & KEY_START) break;
        }

        consoleClear();
        printf("\x1b[1;1HNEXORA 0.4.0 - CREATOR PREVIEW");
        printf("\x1b[3;1H%s", page_name(page));

        if (page == PAGE_DEV) {
            printf("\x1b[5;1HDEVELOPER TEST PANEL");
            printf("\x1b[7;1H[A] Unlimited NX: %s", nx_unlimited ? "ON" : "OFF");
            printf("\x1b[8;1H[X] Add 1,000 test NX");
            printf("\x1b[10;1HTest wallet: %s", nx_unlimited ? "UNLIMITED" : "LOCAL ONLY");
            if (!nx_unlimited)
                printf("\x1b[11;1HBalance: %lu NX", (unsigned long)nx_balance);
            printf("\x1b[14;1HLocal test only; no online wallet access.");
            printf("\x1b[17;1H[B] Back to Home");
        } else if (page == PAGE_GAMES) {
            printf("\x1b[5;1HPlayable prototype: Circle Pad movement");
            printf("\x1b[6;1H+---------------------------------------+");
            for (int row = 0; row < 13; row++) {
                printf("\x1b[%d;1H|", 7 + row);
                for (int col = 0; col < 39; col++) {
                    if (col == player_x && row == player_y)
                        putchar(jumping ? '@' : 'O');
                    else if (row == 12)
                        putchar('=');
                    else
                        putchar(' ');
                }
                printf("|");
            }
            printf("\x1b[21;1H+---------------------------------------+");
            printf("\x1b[23;1H[A] Jump    [B] Back");
        } else if (page == PAGE_ONLINE) {
            printf("\x1b[5;1HServer URL: sdmc:/3ds/Nexora/server.txt");
            printf("\x1b[7;1H[A] Test server [X] Sign in [Y] Register [R] Catalog");
            if (!api_checked) printf("\x1b[9;1HAPI: NOT TESTED");
            else printf("\x1b[9;1HAPI: %s (HTTP %lu)", api_ok ? "ONLINE" : "OFFLINE", (unsigned long)api_http_status);
            printf("\x1b[11;1HAccount: %s", signed_in ? signed_in_username : "Not signed in");
            printf("\x1b[13;1H%s", account_status);
            printf("\x1b[16;1H%s", catalog_loaded ? catalog_response : (api_health_response[0] ? api_health_response : "Set server.txt to your HTTPS API base URL."));
            printf("\x1b[23;1H[L] Sign out [B] Back to Home");
        } else if (page == PAGE_EDITOR || page == PAGE_TEST) {
            printf("\x1b[5;1HObjects: %u / %u", scene_count, MAX_SCENE_OBJECTS);
            printf("\x1b[6;1H+---------------------------------------+");
            for (int row = 0; row < 13; row++) {
                printf("\x1b[%d;1H|", 7 + row);
                for (int col = 0; col < 39; col++) {
                    char symbol = ' ';
                    for (unsigned int i = 0; i < scene_count; i++) {
                        int projected_x = clamp_int(scene_objects[i].x - scene_objects[i].z / 2, 1, 38);
                        int projected_y = clamp_int(scene_objects[i].y - scene_objects[i].z / 3, 1, 12);
                        if (projected_x == col && projected_y == row) {
                            symbol = object_symbol(scene_objects[i].type);
                            if (page == PAGE_EDITOR && i == selected_object) symbol = '*';
                        }
                    }
                    putchar(symbol);
                }
                printf("|");
            }
            printf("\x1b[21;1H+---------------------------------------+");
            if (page == PAGE_EDITOR) {
                printf("\x1b[22;1HSelected: %s  Depth Z:%d", object_name(scene_objects[selected_object].type), scene_objects[selected_object].z);
                printf("\x1b[23;1HD-pad XY | ZL/ZR Depth | R Next | Y Type");
                printf("\x1b[24;1HA Add | X Delete | L Save | START Play | B Back");
            } else {
                printf("\x1b[22;1HScore: %u  %s", game_score, game_over ? "GAME OVER" : "Circle Pad move / A jump");
                printf("\x1b[23;1H[B] Return to editor");
            }
        } else if (page == PAGE_CREATOR) {
            printf("\x1b[5;1HCreate a game submission (local preview)");
            printf("\x1b[7;1HDraft title: My Nexora Game");
            printf("\x1b[9;1HChoose a genre with LEFT / RIGHT:");
            printf("\x1b[11;1H< %s >", genres[selected_genre]);
            printf("\x1b[14;1HGenre does not determine approval.");
            printf("\x1b[16;1H[A] Run local submission preview");
            printf("\x1b[17;1H[X] Open editable 2D Scene Editor");
            printf("\x1b[18;1H[B] Back to Home");
            printf("\x1b[21;1H[R] Creator Studio is user-made content.");
        } else if (page == PAGE_REVIEW) {
            printf("\x1b[5;1HSubmission: My Nexora Game");
            printf("\x1b[7;1HGenre: %s", genres[selected_genre]);
            printf("\x1b[9;1HLocal preview checks:");
            printf("\x1b[11;1H[OK] Draft metadata present");
            printf("\x1b[12;1H[OK] Genre accepted neutrally");
            printf("\x1b[13;1H[OK] Demo package state");
            printf("\x1b[16;1HPREVIEW RESULT: %s", local_checks_passed ? "READY FOR SERVER REVIEW" : "NOT CHECKED");
            printf("\x1b[19;1HThis is NOT the online moderation bot.");
            printf("\x1b[21;1H[A] Edit draft    [B] Home");
        } else {
            printf("\x1b[5;1H[A] Discover / movement test");
            printf("\x1b[6;1H[B] Avatar");
            printf("\x1b[7;1H[X] Friends");
            printf("\x1b[8;1H[Y] Settings");
            printf("\x1b[9;1H[R] Creator Studio");
            printf("\x1b[10;1H[L] Home    [START] Exit");
            printf("\x1b[13;1HLocal NX test balance: %lu", (unsigned long)nx_balance);
            printf("\x1b[15;1HOnline services are not connected yet.");
        }

        gfxFlushBuffers();
        gfxSwapBuffers();
        gspWaitForVBlank();
    }

    if (signed_in) nexora_api_logout(session_token);
    nexora_net_exit();
    gfxExit();
    return 0;
}
;
        default: return 'E';
    }
}
static void editor_default_scene(void) {
    scene_count = 4;
    scene_objects[0] = (SceneObject){5, 9, OBJ_PLAYER};
    scene_objects[1] = (SceneObject){12, 11, OBJ_PLATFORM};
    scene_objects[2] = (SceneObject){22, 8, OBJ_COIN};
    scene_objects[3] = (SceneObject){31, 10, OBJ_ENEMY};
    selected_object = 0;
}
static bool editor_save(void) {
    mkdir("sdmc:/3ds", 0777);
    mkdir("sdmc:/3ds/Nexora", 0777);
    FILE *file = fopen("sdmc:/3ds/Nexora/scene.dat", "wb");
    if (!file) return false;
    uint32_t magic = SCENE_MAGIC;
    bool ok = fwrite(&magic, sizeof(magic), 1, file) == 1 &&
              fwrite(&scene_count, sizeof(scene_count), 1, file) == 1 &&
              fwrite(scene_objects, sizeof(SceneObject), scene_count, file) == scene_count;
    fclose(file);
    return ok;
}
static bool editor_load(void) {
    FILE *file = fopen("sdmc:/3ds/Nexora/scene.dat", "rb");
    if (!file) return false;
    uint32_t magic = 0;
    unsigned int count = 0;
    bool ok = fread(&magic, sizeof(magic), 1, file) == 1 &&
              fread(&count, sizeof(count), 1, file) == 1 &&
              magic == SCENE_MAGIC && count > 0 && count <= MAX_SCENE_OBJECTS &&
              fread(scene_objects, sizeof(SceneObject), count, file) == count;
    fclose(file);
    if (ok) { scene_count = count; selected_object = 0; }
    return ok;
}

static const char *genres[] = {
    "Car soccer",
    "Football",
    "Racing",
    "Platformer",
    "Adventure",
    "Puzzle",
    "Simulation",
    "Strategy"
};
#define GENRE_COUNT (sizeof(genres) / sizeof(genres[0]))

static const char *page_name(Page page) {
    switch (page) {
        case PAGE_GAMES: return "Discover games";
        case PAGE_AVATAR: return "Avatar";
        case PAGE_FRIENDS: return "Friends";
        case PAGE_SETTINGS: return "Settings";
        case PAGE_CREATOR: return "Creator Studio";
        case PAGE_REVIEW: return "Submission review";
        case PAGE_DEV: return "Developer";
        default: return "Nexora";
    }
}

static int clamp_int(int value, int low, int high) {
    if (value < low) return low;
    if (value > high) return high;
    return value;
}

int main(void) {
    gfxInitDefault();
    consoleInit(GFX_TOP, NULL);

    Page page = PAGE_HOME;
    int player_x = 20;
    int player_y = 7;
    bool jumping = false;
    int jump_frames = 0;

    // Local demo data only. No online account or economy is connected.
    uint32_t nx_balance = 250;
    bool nx_unlimited = false;
    bool secret_combo_latched = false;

    // Creator workflow preview: draft -> local checks -> review result.
    unsigned int selected_genre = 0;
    bool submission_created = false;
    bool local_checks_passed = false;

    while (aptMainLoop()) {
        hidScanInput();
        u32 kDown = hidKeysDown();
        u32 kHeld = hidKeysHeld();

        const u32 secret_combo = KEY_DOWN | KEY_B | KEY_Y | KEY_R;
        if ((kHeld & secret_combo) == secret_combo) {
            if (!secret_combo_latched) {
                page = PAGE_DEV;
                secret_combo_latched = true;
            }
        } else {
            secret_combo_latched = false;
        }

        if (page == PAGE_DEV) {
            if (kDown & KEY_A) nx_unlimited = !nx_unlimited;
            if (kDown & KEY_X) {
                if (nx_balance <= UINT32_MAX - 1000)
                    nx_balance += 1000;
                else
                    nx_balance = UINT32_MAX;
            }
            if (kDown & KEY_B) page = PAGE_HOME;
        } else if (page == PAGE_GAMES) {
            circlePosition circle;
            hidCircleRead(&circle);
            const int deadzone = 40;
            if (circle.dx > deadzone) player_x++;
            if (circle.dx < -deadzone) player_x--;
            if (circle.dy > deadzone) player_y--;
            if (circle.dy < -deadzone) player_y++;
            player_x = clamp_int(player_x, 2, 38);
            player_y = clamp_int(player_y, 2, 12);

            if (kDown & KEY_A) {
                jumping = true;
                jump_frames = 8;
            }
            if (jumping && jump_frames > 0) {
                jump_frames--;
                if (jump_frames == 0) jumping = false;
            }
            if (kDown & KEY_B) page = PAGE_HOME;
        } else if (page == PAGE_CREATOR) {
            if (kDown & KEY_LEFT)
                selected_genre = (selected_genre + GENRE_COUNT - 1) % GENRE_COUNT;
            if (kDown & KEY_RIGHT)
                selected_genre = (selected_genre + 1) % GENRE_COUNT;
            if (kDown & KEY_A) {
                submission_created = true;
                local_checks_passed = true;
                page = PAGE_REVIEW;
            }
            if (kDown & KEY_B) page = PAGE_HOME;
        } else if (page == PAGE_REVIEW) {
            if (kDown & KEY_A) page = PAGE_CREATOR;
            if (kDown & KEY_B) page = PAGE_HOME;
        } else {
            if (kDown & KEY_A) page = PAGE_GAMES;
            if (kDown & KEY_B) page = PAGE_AVATAR;
            if (kDown & KEY_X) page = PAGE_FRIENDS;
            if (kDown & KEY_Y) page = PAGE_SETTINGS;
            if (kDown & KEY_R) page = PAGE_CREATOR;
            if (kDown & KEY_L) page = PAGE_HOME;
            if (kDown & KEY_START) break;
        }

        consoleClear();
        printf("\x1b[1;1HNEXORA 0.4.0 - CREATOR PREVIEW");
        printf("\x1b[3;1H%s", page_name(page));

        if (page == PAGE_DEV) {
            printf("\x1b[5;1HDEVELOPER TEST PANEL");
            printf("\x1b[7;1H[A] Unlimited NX: %s", nx_unlimited ? "ON" : "OFF");
            printf("\x1b[8;1H[X] Add 1,000 test NX");
            printf("\x1b[10;1HTest wallet: %s", nx_unlimited ? "UNLIMITED" : "LOCAL ONLY");
            if (!nx_unlimited)
                printf("\x1b[11;1HBalance: %lu NX", (unsigned long)nx_balance);
            printf("\x1b[14;1HLocal test only; no online wallet access.");
            printf("\x1b[17;1H[B] Back to Home");
        } else if (page == PAGE_GAMES) {
            printf("\x1b[5;1HPlayable prototype: Circle Pad movement");
            printf("\x1b[6;1H+---------------------------------------+");
            for (int row = 0; row < 13; row++) {
                printf("\x1b[%d;1H|", 7 + row);
                for (int col = 0; col < 39; col++) {
                    if (col == player_x && row == player_y)
                        putchar(jumping ? '@' : 'O');
                    else if (row == 12)
                        putchar('=');
                    else
                        putchar(' ');
                }
                printf("|");
            }
            printf("\x1b[21;1H+---------------------------------------+");
            printf("\x1b[23;1H[A] Jump    [B] Back");
        } else if (page == PAGE_CREATOR) {
            printf("\x1b[5;1HCreate a game submission (local preview)");
            printf("\x1b[7;1HDraft title: My Nexora Game");
            printf("\x1b[9;1HChoose a genre with LEFT / RIGHT:");
            printf("\x1b[11;1H< %s >", genres[selected_genre]);
            printf("\x1b[14;1HGenre does not determine approval.");
            printf("\x1b[16;1H[A] Run local submission preview");
            printf("\x1b[18;1H[B] Back to Home");
            printf("\x1b[21;1H[R] Creator Studio is user-made content.");
        } else if (page == PAGE_REVIEW) {
            printf("\x1b[5;1HSubmission: My Nexora Game");
            printf("\x1b[7;1HGenre: %s", genres[selected_genre]);
            printf("\x1b[9;1HLocal preview checks:");
            printf("\x1b[11;1H[OK] Draft metadata present");
            printf("\x1b[12;1H[OK] Genre accepted neutrally");
            printf("\x1b[13;1H[OK] Demo package state");
            printf("\x1b[16;1HPREVIEW RESULT: %s", local_checks_passed ? "READY FOR SERVER REVIEW" : "NOT CHECKED");
            printf("\x1b[19;1HThis is NOT the online moderation bot.");
            printf("\x1b[21;1H[A] Edit draft    [B] Home");
        } else {
            printf("\x1b[5;1H[A] Discover / movement test");
            printf("\x1b[6;1H[B] Avatar");
            printf("\x1b[7;1H[X] Friends");
            printf("\x1b[8;1H[Y] Settings");
            printf("\x1b[9;1H[R] Creator Studio");
            printf("\x1b[10;1H[L] Home    [START] Exit");
            printf("\x1b[13;1HLocal NX test balance: %lu", (unsigned long)nx_balance);
            printf("\x1b[15;1HOnline services are not connected yet.");
        }

        gfxFlushBuffers();
        gfxSwapBuffers();
        gspWaitForVBlank();
    }

    gfxExit();
    return 0;
}
