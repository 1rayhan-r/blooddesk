// BloodDesk POSIX/Linux native backend with runtime-loaded X11 + XTest support.
// Uses dlopen("libX11.so.6") & dlopen("libXtst.so.6") so BloodDesk builds cleanly on any Linux
// distro or CI without X11 dev headers, and captures real X11 desktops when DISPLAY is active.

#include <stdint.h>
#include <stddef.h>
#include <string.h>

#if defined(__linux__)
#include <dlfcn.h>

typedef void Display;
typedef unsigned long Window;
typedef unsigned long Drawable;
typedef struct {
    int width, height;
    int xoffset, format;
    char *data;
    int byte_order, bitmap_unit, bitmap_bit_order, bitmap_pad, depth, bytes_per_line, bits_per_pixel;
    unsigned long red_mask, green_mask, blue_mask;
    void *obdata;
    struct {
        void *create_image;
        int (*destroy_image)(void *);
    } f;
} BdXImage;

typedef Display *(*fn_XOpenDisplay)(const char *);
typedef int (*fn_XDefaultScreen)(Display *);
typedef Window (*fn_XRootWindow)(Display *, int);
typedef int (*fn_XDisplayWidth)(Display *, int);
typedef int (*fn_XDisplayHeight)(Display *, int);
typedef BdXImage *(*fn_XGetImage)(Display *, Drawable, int, int, unsigned int, unsigned int, unsigned long, int);
typedef int (*fn_XWarpPointer)(Display *, Window, Window, int, int, unsigned int, unsigned int, int, int);
typedef int (*fn_XFlush)(Display *);
typedef int (*fn_XTestFakeButtonEvent)(Display *, unsigned int, int, unsigned long);
typedef int (*fn_XTestFakeKeyEvent)(Display *, unsigned int, int, unsigned long);
typedef unsigned int (*fn_XKeysymToKeycode)(Display *, unsigned long);

static int g_x11_inited = 0;
static Display *g_dpy = NULL;
static int g_scr = 0;
static Window g_root = 0;
static fn_XDisplayWidth g_dw = NULL;
static fn_XDisplayHeight g_dh = NULL;
static fn_XGetImage g_get_img = NULL;
static fn_XWarpPointer g_warp = NULL;
static fn_XFlush g_flush = NULL;
static fn_XKeysymToKeycode g_ks2kc = NULL;
static fn_XTestFakeButtonEvent g_btn = NULL;
static fn_XTestFakeKeyEvent g_key = NULL;

static int ensure_x11(void) {
    if (g_x11_inited) return g_dpy != NULL;
    g_x11_inited = 1;
    void *libx11 = dlopen("libX11.so.6", RTLD_LAZY);
    if (!libx11) return 0;
    fn_XOpenDisplay open_dpy = (fn_XOpenDisplay)dlsym(libx11, "XOpenDisplay");
    fn_XDefaultScreen def_scr = (fn_XDefaultScreen)dlsym(libx11, "XDefaultScreen");
    fn_XRootWindow root_win = (fn_XRootWindow)dlsym(libx11, "XRootWindow");
    g_dw = (fn_XDisplayWidth)dlsym(libx11, "XDisplayWidth");
    g_dh = (fn_XDisplayHeight)dlsym(libx11, "XDisplayHeight");
    g_get_img = (fn_XGetImage)dlsym(libx11, "XGetImage");
    g_warp = (fn_XWarpPointer)dlsym(libx11, "XWarpPointer");
    g_flush = (fn_XFlush)dlsym(libx11, "XFlush");
    g_ks2kc = (fn_XKeysymToKeycode)dlsym(libx11, "XKeysymToKeycode");
    if (!open_dpy || !def_scr || !root_win || !g_dw || !g_dh || !g_get_img) return 0;
    g_dpy = open_dpy(NULL);
    if (!g_dpy) return 0;
    g_scr = def_scr(g_dpy);
    g_root = root_win(g_dpy, g_scr);

    void *libxtst = dlopen("libXtst.so.6", RTLD_LAZY);
    if (libxtst) {
        g_btn = (fn_XTestFakeButtonEvent)dlsym(libxtst, "XTestFakeButtonEvent");
        g_key = (fn_XTestFakeKeyEvent)dlsym(libxtst, "XTestFakeKeyEvent");
    }
    return 1;
}

int32_t bd_win_screen_size(uint32_t *out_w, uint32_t *out_h) {
    if (!ensure_x11()) {
        if (out_w) *out_w = 0;
        if (out_h) *out_h = 0;
        return -1;
    }
    int w = g_dw(g_dpy, g_scr);
    int h = g_dh(g_dpy, g_scr);
    if (w <= 0 || h <= 0) return -1;
    if (out_w) *out_w = (uint32_t)w;
    if (out_h) *out_h = (uint32_t)h;
    return 0;
}

int32_t bd_win_capture_rgba(uint8_t *dst, size_t dst_cap, uint32_t *out_w, uint32_t *out_h) {
    if (!ensure_x11()) return -1;
    int w = g_dw(g_dpy, g_scr);
    int h = g_dh(g_dpy, g_scr);
    size_t need = (size_t)w * (size_t)h * 4u;
    if (out_w) *out_w = (uint32_t)w;
    if (out_h) *out_h = (uint32_t)h;
    if (!dst || dst_cap < need || w <= 0 || h <= 0) return -2;

    BdXImage *img = g_get_img(g_dpy, g_root, 0, 0, (unsigned int)w, (unsigned int)h, ~0UL, 2 /* ZPixmap */);
    if (!img || !img->data) return -3;

    for (int y = 0; y < h; y++) {
        const uint8_t *srow = (const uint8_t *)img->data + (size_t)y * (size_t)img->bytes_per_line;
        uint8_t *drow = dst + (size_t)y * (size_t)w * 4u;
        for (int x = 0; x < w; x++) {
            // X11 ZPixmap 32-bit little-endian is BGRX -> swizzle to RGBA.
            drow[x * 4]     = srow[x * 4 + 2];
            drow[x * 4 + 1] = srow[x * 4 + 1];
            drow[x * 4 + 2] = srow[x * 4];
            drow[x * 4 + 3] = 255;
        }
    }
    if (img->f.destroy_image) img->f.destroy_image(img);
    return (int32_t)need;
}

int32_t bd_win_mouse_move(uint16_t x, uint16_t y, uint16_t w, uint16_t h) {
    (void)w; (void)h;
    if (!ensure_x11() || !g_warp || !g_flush) return -1;
    g_warp(g_dpy, 0, g_root, 0, 0, 0, 0, (int)x, (int)y);
    g_flush(g_dpy);
    return 0;
}

int32_t bd_win_mouse_button(uint8_t button, uint8_t down) {
    if (!ensure_x11() || !g_btn || !g_flush) return -1;
    unsigned int xbtn = (button == 0) ? 1u : (button == 1 ? 3u : 2u);
    g_btn(g_dpy, xbtn, down ? 1 : 0, 0);
    g_flush(g_dpy);
    return 0;
}

int32_t bd_win_mouse_wheel(int16_t delta_y) {
    if (!ensure_x11() || !g_btn || !g_flush) return -1;
    unsigned int xbtn = delta_y > 0 ? 4u : 5u;
    g_btn(g_dpy, xbtn, 1, 0);
    g_btn(g_dpy, xbtn, 0, 0);
    g_flush(g_dpy);
    return 0;
}

int32_t bd_win_key_event(uint16_t vk, uint8_t down) {
    if (!ensure_x11() || !g_key || !g_ks2kc || !g_flush) return -1;
    unsigned long ks = 0;
    if (vk == 0x0D) ks = 0xFF0D; // Return
    else if (vk == 0x08) ks = 0xFF08; // BackSpace
    else if (vk == 0x09) ks = 0xFF09; // Tab
    else if (vk == 0x1B) ks = 0xFF1B; // Escape
    else if (vk == 0x20) ks = 0x0020; // Space
    else if (vk >= 'A' && vk <= 'Z') ks = (unsigned long)(vk + 32);
    else if (vk >= '0' && vk <= '9') ks = (unsigned long)vk;
    if (ks == 0) return -1;
    unsigned int kc = g_ks2kc(g_dpy, ks);
    if (kc == 0) return -1;
    g_key(g_dpy, kc, down ? 1 : 0, 0);
    g_flush(g_dpy);
    return 0;
}

int32_t bd_win_key_unicode(uint16_t utf16, uint8_t down) {
    if (!ensure_x11() || !g_key || !g_ks2kc || !g_flush) return -1;
    unsigned long ks = (utf16 >= 0x20 && utf16 <= 0x7E) ? (unsigned long)utf16 : (0x01000000UL | (unsigned long)utf16);
    unsigned int kc = g_ks2kc(g_dpy, ks);
    if (kc == 0) return -1;
    g_key(g_dpy, kc, down ? 1 : 0, 0);
    g_flush(g_dpy);
    return 0;
}

int32_t bd_win_clipboard_get(uint8_t *dst, size_t dst_cap) {
    (void)dst; (void)dst_cap;
    return -1;
}

int32_t bd_win_clipboard_set(const uint8_t *src, size_t len) {
    (void)src; (void)len;
    return -1;
}

int32_t bd_h264_init(uint32_t w, uint32_t h, uint32_t fps, uint32_t bitrate_bps) {
    (void)w; (void)h; (void)fps; (void)bitrate_bps;
    return -1;
}

int32_t bd_h264_encode_rgba(
    const uint8_t *rgba, uint32_t src_w, uint32_t src_h,
    int32_t force_key, uint32_t bitrate_bps,
    uint8_t *out_buf, size_t out_cap, uint32_t *out_flags
) {
    (void)rgba; (void)src_w; (void)src_h; (void)force_key; (void)bitrate_bps;
    (void)out_buf; (void)out_cap;
    if (out_flags) *out_flags = 0;
    return -1;
}

int32_t bd_h264_capture_and_encode(
    int32_t force_key, uint32_t bitrate_bps, uint8_t *out_buf, size_t out_cap, uint32_t *out_flags
) {
    (void)force_key; (void)bitrate_bps; (void)out_buf; (void)out_cap;
    if (out_flags) *out_flags = 0;
    return -99;
}

void bd_h264_close(void) {}

int32_t bd_gui_run(int32_t auto_wan) {
    (void)auto_wan;
    return -1;
}

#else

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
int32_t bd_win_mouse_move(uint16_t x, uint16_t y, uint16_t w, uint16_t h) { (void)x;(void)y;(void)w;(void)h; return -1; }
int32_t bd_win_mouse_button(uint8_t button, uint8_t down) { (void)button;(void)down; return -1; }
int32_t bd_win_mouse_wheel(int16_t delta_y) { (void)delta_y; return -1; }
int32_t bd_win_key_event(uint16_t vk, uint8_t down) { (void)vk;(void)down; return -1; }
int32_t bd_win_key_unicode(uint16_t utf16, uint8_t down) { (void)utf16;(void)down; return -1; }
int32_t bd_win_clipboard_get(uint8_t *dst, size_t dst_cap) { (void)dst;(void)dst_cap; return -1; }
int32_t bd_win_clipboard_set(const uint8_t *src, size_t len) { (void)src;(void)len; return -1; }
int32_t bd_h264_init(uint32_t w, uint32_t h, uint32_t fps, uint32_t bitrate_bps) { (void)w;(void)h;(void)fps;(void)bitrate_bps; return -1; }
int32_t bd_h264_encode_rgba(
    const uint8_t *rgba, uint32_t src_w, uint32_t src_h,
    int32_t force_key, uint32_t bitrate_bps,
    uint8_t *out_buf, size_t out_cap, uint32_t *out_flags
) {
    (void)rgba; (void)src_w; (void)src_h; (void)force_key; (void)bitrate_bps;
    (void)out_buf; (void)out_cap;
    if (out_flags) *out_flags = 0;
    return -1;
}
int32_t bd_h264_capture_and_encode(
    int32_t force_key, uint32_t bitrate_bps, uint8_t *out_buf, size_t out_cap, uint32_t *out_flags
) {
    (void)force_key; (void)bitrate_bps; (void)out_buf; (void)out_cap;
    if (out_flags) *out_flags = 0;
    return -99;
}

void bd_h264_close(void) {}

int32_t bd_gui_run(int32_t auto_wan) {
    (void)auto_wan;
    return -1;
}

#endif
