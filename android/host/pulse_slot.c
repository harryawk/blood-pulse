#include <stdint.h>
#include <stdlib.h>

typedef struct {
    uint64_t gen;
    void *ptr;
} PulseSlot;

static PulseSlot g_pulse_slot = {0u, NULL};

uint64_t pulse_slot_alloc(uint64_t bytes) {
    if (g_pulse_slot.ptr != NULL || bytes == 0u) return 0u;
    void *p = calloc(1u, (size_t)bytes);
    if (p == NULL) return 0u;
    g_pulse_slot.gen = (g_pulse_slot.gen == 0u) ? 1u : (g_pulse_slot.gen + 1u);
    g_pulse_slot.ptr = p;
    return (uint64_t)(uintptr_t)p;
}

uint64_t pulse_slot_handle(void) {
    return (g_pulse_slot.ptr != NULL) ? g_pulse_slot.gen : 0u;
}

uint64_t pulse_slot_ptr(uint64_t handle) {
    if (handle == 0u || handle != g_pulse_slot.gen || g_pulse_slot.ptr == NULL) return 0u;
    return (uint64_t)(uintptr_t)g_pulse_slot.ptr;
}

void pulse_slot_free(uint64_t handle) {
    if (handle == 0u || handle != g_pulse_slot.gen || g_pulse_slot.ptr == NULL) return;
    free(g_pulse_slot.ptr);
    g_pulse_slot.ptr = NULL;
}
