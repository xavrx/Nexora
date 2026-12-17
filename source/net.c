#include "net.h"
#include <stdio.h>
#include <string.h>
#include <ctype.h>

static bool net_ready = false;
static char api_base[192];

static bool load_api_base(void) {
    FILE *file = fopen("sdmc:/3ds/Nexora/server.txt", "r");
    if (!file) return false;
    if (!fgets(api_base, sizeof(api_base), file)) {
        fclose(file);
        return false;
    }
    fclose(file);
    size_t n = strlen(api_base);
    while (n && (api_base[n - 1] == '\n' || api_base[n - 1] == '\r' || isspace((unsigned char)api_base[n - 1]))) api_base[--n] = 0;
    while (n && isspace((unsigned char)api_base[0])) {
        memmove(api_base, api_base + 1, n--);
        api_base[n] = 0;
    }
    if (!n || (strncmp(api_base, "https://", 8) != 0 && strncmp(api_base, "http://", 7) != 0)) return false;
    while (n && api_base[n - 1] == '/') api_base[--n] = 0;
    return true;
}

bool nexora_net_init(void) {
    if (net_ready) return true;
    if (R_FAILED(httpcInit(0))) return false;
    net_ready = true;
    return true;
}

void nexora_net_exit(void) {
    if (net_ready) httpcExit();
    net_ready = false;
}

bool nexora_net_health(char *response, size_t capacity, u32 *http_status) {
    if (!response || capacity < 2 || !nexora_net_init() || !load_api_base()) return false;
    char url[256];
    if (snprintf(url, sizeof(url), "%s/health", api_base) >= (int)sizeof(url)) return false;

    httpcContext context;
    Result result = httpcOpenContext(&context, HTTPC_METHOD_GET, url, 1);
    if (R_FAILED(result)) return false;

    // Add known built-in roots without disabling certificate verification.
    httpcAddDefaultCert(&context, SSLC_DefaultRootCert_DigiCert_EV);
    httpcAddDefaultCert(&context, SSLC_DefaultRootCert_COMODO);
    httpcAddDefaultCert(&context, SSLC_DefaultRootCert_USERTrust);
    httpcAddDefaultCert(&context, SSLC_DefaultRootCert_AddTrust_External_CA);
    httpcAddDefaultCert(&context, SSLC_DefaultRootCert_CyberTrust);

    httpcAddRequestHeaderField(&context, "Accept", "application/json");
    result = httpcBeginRequest(&context);
    if (R_FAILED(result)) {
        httpcCloseContext(&context);
        return false;
    }

    u32 status = 0, total = 0, downloaded = 0;
    result = httpcGetResponseStatusCode(&context, &status);
    if (R_FAILED(result)) {
        httpcCloseContext(&context);
        return false;
    }
    if (http_status) *http_status = status;

    result = httpcGetDownloadSizeState(&context, &downloaded, &total);
    if (R_FAILED(result) || total >= capacity) {
        // The health endpoint is intentionally tiny; do not accept an oversized response.
        httpcCloseContext(&context);
        return false;
    }

    u32 received = 0;
    result = httpcDownloadData(&context, (u8 *)response, total, &received);
    httpcCloseContext(&context);
    if (R_FAILED(result) || received > capacity - 1) return false;
    response[received] = 0;
    return status == 200;
}
