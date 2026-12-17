#pragma once
#include <3ds.h>
#include <stddef.h>

bool nexora_net_init(void);
void nexora_net_exit(void);
bool nexora_net_health(char *response, size_t capacity, u32 *http_status);
