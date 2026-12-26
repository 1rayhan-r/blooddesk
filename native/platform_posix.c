// BloodDesk POSIX stub shim so CI/check/test builds cleanly on Linux & macOS.
#include <stdint.h>
#include <stddef.h>

int32_t bd_win_screen_size(uint32_t *out_w, uint32_t *out_h) {
    if (out_w) *out_w = 0;
    if (out_h) *out_h = 0;
    return -1;
}

int32_t bd_win_capture_rgba(uint8_t *dst, size_t dst_cap, uint32_t *out_w, uint32_t *out_h) {
    (void)dst; (void)dst_cap;
    if (out_w) *out_w = 0;
    if (out_h) *out_h = 0;
    return -1;
}

int32_t bd_win_mouse_move(uint16_t x, uint16_t y, uint16_t w, uint16_t h) {
    (void)x; (void)y; (void)w; (void)h;
    return -1;
}

int32_t bd_win_mouse_button(uint8_t button, uint8_t down) {
    (void)button; (void)down;
    return -1;
}

int32_t bd_win_mouse_wheel(int16_t delta_y) {
    (void)delta_y;
    return -1;
}

int32_t bd_win_key_event(uint16_t vk, uint8_t down) {
    (void)vk; (void)down;
    return -1;
}

int32_t bd_win_clipboard_get(uint8_t *dst, size_t dst_cap) {
    (void)dst; (void)dst_cap;
    return -1;
}

int32_t bd_win_clipboard_set(const uint8_t *src, size_t len) {
    (void)src; (void)len;
    return -1;
}
