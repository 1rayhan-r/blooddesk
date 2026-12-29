// Ultra-lightweight CLI-only stubs for `blooddesk-cli` (excludes Win32/X11 GUI & desktop viewer).
#include <stddef.h>
#include <stdint.h>

int32_t bd_gui_run(int32_t auto_wan) {
    (void)auto_wan;
    return -1;
}

int32_t bd_viewer_run(const uint8_t *target, size_t target_len, const uint8_t *pin, size_t pin_len) {
    (void)target;
    (void)target_len;
    (void)pin;
    (void)pin_len;
    return -99;
}
