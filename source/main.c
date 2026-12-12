#include <3ds.h>
#include <stdio.h>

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

int main(void) {
    gfxInitDefault();
    consoleInit(GFX_TOP, NULL);
    Page page = PAGE_HOME;

    while (aptMainLoop()) {
        hidScanInput();
        u32 kDown = hidKeysDown();

        if (kDown & KEY_A) page = PAGE_GAMES;
        if (kDown & KEY_B) page = PAGE_AVATAR;
        if (kDown & KEY_X) page = PAGE_FRIENDS;
        if (kDown & KEY_Y) page = PAGE_SETTINGS;
        if (kDown & KEY_L) page = PAGE_HOME;
        if (kDown & KEY_START) break;

        consoleClear();
        printf("\x1b[1;1HNEXORA 0.1.0 - DEVELOPMENT BUILD");
        printf("\x1b[3;1H%s", page_name(page));
        printf("\x1b[5;1H[A] Games");
        printf("\x1b[6;1H[B] Avatar");
        printf("\x1b[7;1H[X] Friends");
        printf("\x1b[8;1H[Y] Settings");
        printf("\x1b[9;1H[L] Home");
        printf("\x1b[10;1H[START] Exit");
        printf("\x1b[13;1HFirst milestone: bootable app shell.");
        printf("\x1b[14;1H3D world and online services are planned next.");

        gfxFlushBuffers();
        gfxSwapBuffers();
        gspWaitForVBlank();
    }

    gfxExit();
    return 0;
}
