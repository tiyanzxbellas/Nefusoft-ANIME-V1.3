#include "checksum.h"
/* FNV-1a 32-bit (bahasa C) */
uint32_t nefu_fnv1a(const unsigned char *data, size_t len) {
    uint32_t h = 2166136261u;
    for (size_t i = 0; i < len; i++) { h ^= data[i]; h *= 16777619u; }
    return h;
}
