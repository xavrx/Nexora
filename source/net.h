#pragma once
#include <3ds.h>
#include <stddef.h>

bool nexora_net_init(void);
void nexora_net_exit(void);
bool nexora_net_health(char *response, size_t capacity, u32 *http_status);
bool nexora_api_get(const char *path, const char *token, char *response, size_t capacity, u32 *http_status);
bool nexora_api_post_json(const char *path, const char *json, const char *token,
                          char *response, size_t capacity, u32 *http_status);
bool nexora_api_login(const char *login, const char *password,
                      char *token, size_t token_capacity,
                      char *username, size_t username_capacity);
bool nexora_api_register(const char *username, const char *email, const char *password,
                         char *token, size_t token_capacity);
bool nexora_api_logout(const char *token);
