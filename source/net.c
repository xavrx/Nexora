#include "net.h"
#include <3ds/services/httpc.h>
#include <3ds/services/sslc.h>
#include <stdio.h>
#include <string.h>
#include <ctype.h>
#include <stdlib.h>

static bool net_ready = false;
static char api_base[192];

static bool load_api_base(void) {
    FILE *file = fopen("sdmc:/3ds/Nexora/server.txt", "r");
    if (!file) return false;
    if (!fgets(api_base, sizeof(api_base), file)) { fclose(file); return false; }
    fclose(file);
    size_t n = strlen(api_base);
    while (n && (api_base[n - 1] == '\n' || api_base[n - 1] == '\r' || isspace((unsigned char)api_base[n - 1]))) api_base[--n] = 0;
    while (n && isspace((unsigned char)api_base[0])) { memmove(api_base, api_base + 1, n--); api_base[n] = 0; }
    if (!n || (strncmp(api_base, "https://", 8) != 0 && strncmp(api_base, "http://", 7) != 0)) return false;
    while (n && api_base[n - 1] == '/') api_base[--n] = 0;
    return true;
}
bool nexora_net_init(void) {
    if (net_ready) return true;
    if (R_FAILED(httpcInit(0x4000))) return false;
    net_ready = true; return true;
}
void nexora_net_exit(void) { if (net_ready) httpcExit(); net_ready = false; }

static void add_default_roots(httpcContext *context) {
    httpcAddDefaultCert(context, SSLC_DefaultRootCert_DigiCert_EV);
    httpcAddDefaultCert(context, SSLC_DefaultRootCert_COMODO);
    httpcAddDefaultCert(context, SSLC_DefaultRootCert_USERTrust);
    httpcAddDefaultCert(context, SSLC_DefaultRootCert_AddTrust_External_CA);
    httpcAddDefaultCert(context, SSLC_DefaultRootCert_CyberTrust);
}
static bool api_request(HTTPC_RequestMethod method, const char *path, const char *json,
                       const char *token, char *response, size_t capacity, u32 *http_status) {
    if (!response || capacity < 2 || !nexora_net_init() || !load_api_base()) return false;
    char url[320], auth[128];
    if (snprintf(url, sizeof(url), "%s%s", api_base, path) >= (int)sizeof(url)) return false;
    httpcContext context;
    Result result = httpcOpenContext(&context, method, url, 1);
    if (R_FAILED(result)) return false;
    add_default_roots(&context);
    httpcAddRequestHeaderField(&context, "Accept", "application/json");
    if (json) {
        httpcAddRequestHeaderField(&context, "Content-Type", "application/json");
        result = httpcAddPostDataRaw(&context, (const u32 *)json, (u32)strlen(json));
        if (R_FAILED(result)) { httpcCloseContext(&context); return false; }
    }
    if (token && token[0]) {
        snprintf(auth, sizeof(auth), "Bearer %s", token);
        httpcAddRequestHeaderField(&context, "Authorization", auth);
    }
    result = httpcBeginRequest(&context);
    if (R_FAILED(result)) { httpcCloseContext(&context); return false; }
    u32 status = 0, total = 0, downloaded = 0;
    result = httpcGetResponseStatusCode(&context, &status);
    if (R_FAILED(result)) { httpcCloseContext(&context); return false; }
    if (http_status) *http_status = status;
    result = httpcGetDownloadSizeState(&context, &downloaded, &total);
    if (R_FAILED(result) || total > 8192) {
        httpcCancelConnection(&context);
        httpcCloseContext(&context);
        return false;
    }
    u8 *downloadBuffer = (u8 *)response;
    bool temporary = total >= capacity;
    if (temporary) {
        downloadBuffer = (u8 *)malloc(total + 1);
        if (!downloadBuffer) {
            httpcCancelConnection(&context);
            httpcCloseContext(&context);
            return false;
        }
    }
    result = httpcDownloadData(&context, downloadBuffer, total, &downloaded);
    if (temporary && R_SUCCEEDED(result) && downloaded < capacity) memcpy(response, downloadBuffer, downloaded);
    if (temporary) free(downloadBuffer);
    httpcCloseContext(&context);
    if (R_FAILED(result) || downloaded >= capacity) return false;
    response[downloaded] = 0;
    return status >= 200 && status < 300;
}
bool nexora_net_health(char *response, size_t capacity, u32 *http_status) {
    return api_request(HTTPC_METHOD_GET, "/health", NULL, NULL, response, capacity, http_status);
}
bool nexora_api_get(const char *path, const char *token, char *response, size_t capacity, u32 *http_status) {
    return api_request(HTTPC_METHOD_GET, path, NULL, token, response, capacity, http_status);
}
bool nexora_api_post_json(const char *path, const char *json, const char *token,
                          char *response, size_t capacity, u32 *http_status) {
    return api_request(HTTPC_METHOD_POST, path, json, token, response, capacity, http_status);
}

static bool json_escape(const char *input, char *out, size_t capacity) {
    size_t pos = 0;
    for (size_t i = 0; input[i]; i++) {
        unsigned char ch = (unsigned char)input[i];
        const char *escaped = NULL;
        if (ch == '"' || ch == '\\') {
            if (pos + 2 >= capacity) return false;
            out[pos++] = '\\'; out[pos++] = (char)ch; continue;
        }
        if (ch < 0x20) {
            if (pos + 6 >= capacity) return false;
            int n = snprintf(out + pos, capacity - pos, "\\u%04x", ch);
            if (n != 6) return false;
            pos += 6; continue;
        }
        escaped = NULL; (void)escaped;
        if (pos + 1 >= capacity) return false;
        out[pos++] = (char)ch;
    }
    if (pos >= capacity) return false;
    out[pos] = 0; return true;
}
static bool extract_json_string(const char *json, const char *field, char *out, size_t capacity) {
    char key[48];
    if (snprintf(key, sizeof(key), "\"%s\":\"", field) >= (int)sizeof(key)) return false;
    const char *p = strstr(json, key);
    if (!p) return false;
    p += strlen(key);
    size_t n = 0;
    while (*p && *p != '"' && n + 1 < capacity) {
        if (*p == '\\' && p[1]) p++;
        out[n++] = *p++;
    }
    out[n] = 0;
    return *p == '"';
}
bool nexora_api_login(const char *login, const char *password, char *token, size_t token_capacity,
                      char *username, size_t username_capacity) {
    char l[180], p[260], body[480], response[1024]; u32 status = 0;
    if (!json_escape(login,l,sizeof(l)) || !json_escape(password,p,sizeof(p))) return false;
    if (snprintf(body,sizeof(body),"{\"login\":\"%s\",\"password\":\"%s\"}",l,p)>=(int)sizeof(body)) return false;
    if (!nexora_api_post_json("/api/v1/auth/login",body,NULL,response,sizeof(response),&status)) return false;
    if (!extract_json_string(response,"access_token",token,token_capacity)) return false;
    if (username && username_capacity) extract_json_string(response,"username",username,username_capacity);
    return true;
}
bool nexora_api_register(const char *username, const char *email, const char *password,
                         char *token, size_t token_capacity) {
    char u[100],e[300],p[260],body[700],response[1024];u32 status=0;
    if (!json_escape(username,u,sizeof(u)) || !json_escape(email,e,sizeof(e)) || !json_escape(password,p,sizeof(p))) return false;
    if (snprintf(body,sizeof(body),"{\"username\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}",u,e,p)>=(int)sizeof(body)) return false;
    if (!nexora_api_post_json("/api/v1/auth/register",body,NULL,response,sizeof(response),&status)) return false;
    return extract_json_string(response,"access_token",token,token_capacity);
}
bool nexora_api_logout(const char *token) {
    char response[256];u32 status=0;
    return nexora_api_post_json("/api/v1/auth/logout","{}",token,response,sizeof(response),&status);
}
