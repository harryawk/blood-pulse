#include <stdlib.h>
int blood_last_trap_code(void) { return 0; }
const char *blood_last_trap_msg(void) { return ""; }
/* never reached: the shipped arm64 library drops these as dead code */
void blood_ui_gpu_fence(void) { abort(); }
void blood_ui_set_ime_cursor(void) { abort(); }
void blood_ui_set_overlay_hits(void) { abort(); }
