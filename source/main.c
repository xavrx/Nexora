#include <3ds.h>
#include <stdio.h>
#include <stdint.h>
#include <stdbool.h>

typedef enum {
    PAGE_HOME,
    PAGE_GAMES,
    PAGE_AVATAR,
    PAGE_FRIENDS,
    PAGE_SETTINGS
} Page;

static const char *page_name(Page page) {
    switch (page) {
        case PAGE_GAMES: return "Games";
        case PAGE_AVATAR: return "Avatar";
        case PAGE_FRIENDS: return "Friends";
        case PAGE_SETTINGS: return "Settings";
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

    // First playable movement test: Circle Pad controls the avatar.
    int player_x = 20;
    int player_y = 7;
    bool jumping = false;
    int jump_frames = 0;

    while (aptMainLoop()) {
        hidScanInput();
        u32 kDown = hidKeysDown();

        if (page == PAGE_GAMES) {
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
        } else {
            if (kDown & KEY_A) page = PAGE_GAMES;
            if (kDown & KEY_B) page = PAGE_AVATAR;
            if (kDown & KEY_X) page = PAGE_FRIENDS;
            if (kDown & KEY_Y) page = PAGE_SETTINGS;
            if (kDown & KEY_L) page = PAGE_HOME;
            if (kDown & KEY_START) break;
        }

        consoleClear();
        printf("\x1b[1;1HNEXORA 0.2.0 - CIRCLE PAD TEST");
        printf("\x1b[3;1H%s", page_name(page));

        if (page == PAGE_GAMES) {
            printf("\x1b[5;1HMove with the CIRCLE PAD - not the D-Pad");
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
            printf("\x1b[23;1H[A] Jump    [B] Back to Home");
            printf("\x1b[24;1HStick X:%d Y:%d", player_x, player_y);
        } else {
            printf("\x1b[5;1H[A] Games - Circle Pad movement test");
            printf("\x1b[6;1H[B] Avatar");
            printf("\x1b[7;1H[X] Friends");
            printf("\x1b[8;1H[Y] Settings");
            printf("\x1b[9;1H[L] Home");
            printf("\x1b[10;1H[START] Exit");
            printf("\x1b[13;1HFirst playable milestone: analog movement.");
            printf("\x1b[14;1HThe D-Pad is not used for character movement.");
        }

        gfxFlushBuffers();
        gfxSwapBuffers();
        gspWaitForVBlank();
    }

    gfxExit();
    return 0;
}
