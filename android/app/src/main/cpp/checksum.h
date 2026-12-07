#pragma once
#include <stdint.h>
#include <stddef.h>
#ifdef __cplusplus
extern "C" {
#endif
uint32_t nefu_fnv1a(const unsigned char *data, size_t len);
#ifdef __cplusplus
}
#endif
