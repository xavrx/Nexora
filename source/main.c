#include <3ds.h>
#include <stdio.h>
#include <stdint.h>
#include <stdbool.h>

#ifndef NEXORA_DEV_BUILD
#define NEXORA_DEV_BUILD 1
#endif

typedef enum {
    PAGE_HOME,
    PAGE_GAMES,
    PAGE_AVATAR,
    PAGE_FRIENDS,
    PAGE_SETTINGS,
    PAGE_DEVELOPER
} Page;

static const char *page_name(Page page) {
    switch (page) {
        case PAGE_GAMES: return "Games";
        case PAGE_AVATAR: return "Avatar";
        case PAGE_FRIENDS: return "Friends";
        case PAGE_SETTINGS: return "Settings";
        case PAGE_DEVELOPER: return "Developer";
        default: return "Nexora";
    }
}

int main(void) {
    gfxInitDefault();
    consoleInit(GFX_TOP, NULL);

    Page page = PAGE_HOME;
    uint32_t nexos = 0;
    bool unlimited_nexos = false;
    bool combo_was_held = false;

    while (aptMainLoop()) {
        hidScanInput();
        u32 kDown = hidKeysDown();
        u32 kHeld = hidKeysHeld();

#if NEXORA_DEV_BUILD
        // Hidden beta-only shortcut: hold D-Pad Down + B + Y + R together.
        const u32 dev_combo = KEY_DOWN | KEY_B | KEY_Y | KEY_R;
        bool combo_held = (kHeld & dev_combo) == dev_combo;
        if (combo_held && !combo_was_held && page != PAGE_DEVELOPER) {
            page = PAGE_DEVELOPER;
        }
        combo_was_held = combo_held;
#endif

        if (page == PAGE_DEVELOPER) {
#if NEXORA_DEV_BUILD
            if (kDown & KEY_A) unlimited_nexos = !unlimited_nexos;
            if (kDown & KEY_X) {
                if (!unlimited_nexos && nexos <= UINT32_MAX - 1000)
                    nexos += 1000;
            }
            if (kDown & KEY_B) page = PAGE_HOME;
#else
            page = PAGE_HOME;
#endif
        } else {
            if (kDown & KEY_A) page = PAGE_GAMES;
            if (kDown & KEY_B) page = PAGE_AVATAR;
            if (kDown & KEY_X) page = PAGE_FRIENDS;
            if (kDown & KEY_Y) page = PAGE_SETTINGS;
            if (kDown & KEY_L) page = PAGE_HOME;
            if (kDown & KEY_START) break;
        }

        consoleClear();
        printf("\x1b[1;1HNEXORA 0.1.0");
        printf("\x1b[3;1H%s", page_name(page));

        if (page == PAGE_DEVELOPER) {
            printf("\x1b[5;1HDEVELOPER MENU - BETA ONLY");
            printf("\x1b[7;1HNexos (NX): ");
            if (unlimited_nexos)
                printf("UNLIMITED");
            else
                printf("%lu", (unsigned long)nexos);
            printf("\x1b[9;1H[A] Toggle unlimited Nexos");
            printf("\x1b[10;1H[X] Add 1,000 Nexos");
            printf("\x1b[11;1H[B] Return to Home");
            printf("\x1b[14;1HLocal testing only; no real purchases.");
        } else {
            printf("\x1b[5;1H[A] Games");
            printf("\x1b[6;1H[B] Avatar");
            printf("\x1b[7;1H[X] Friends");
            printf("\x1b[8;1H[Y] Settings");
            printf("\x1b[9;1H[L] Home");
            printf("\x1b[10;1H[START] Exit");
            printf("\x1b[13;1HFirst milestone: bootable app shell.");
            printf("\x1b[14;1H3D world and online services are planned next.");
        }

        gfxFlushBuffers();
        gfxSwapBuffers();
        gspWaitForVBlank();
    }

    gfxExit();
    return 0;
}
