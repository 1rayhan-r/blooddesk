// BloodDesk Win32 native capture, input injection, and clipboard shim.
// Zero external dependencies: uses only Windows SDK user32 + gdi32.
// Keeps a persistent DIB section so steady-state frame captures do zero OS allocations.

#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <stdint.h>
#include <stddef.h>
#include <string.h>

static HDC     g_mem_dc   = NULL;
static HBITMAP g_dib      = NULL;
static HGDIOBJ g_old_bmp  = NULL;
static void   *g_bits     = NULL;
static int     g_cached_w = 0;
static int     g_cached_h = 0;
static int     g_dpi_init = 0;

static void ensure_dpi_aware(void) {
    if (!g_dpi_init) {
        SetProcessDPIAware();
        g_dpi_init = 1;
    }
}

static int ensure_dib(HDC screen_dc, int w, int h) {
    if (g_mem_dc && g_dib && g_bits && g_cached_w == w && g_cached_h == h) {
        return 1;
    }
    if (g_mem_dc) {
        if (g_old_bmp) {
            SelectObject(g_mem_dc, g_old_bmp);
            g_old_bmp = NULL;
        }
        DeleteDC(g_mem_dc);
        g_mem_dc = NULL;
    }
    if (g_dib) {
        DeleteObject(g_dib);
        g_dib = NULL;
    }
    g_bits = NULL;
    g_cached_w = 0;
    g_cached_h = 0;

    g_mem_dc = CreateCompatibleDC(screen_dc);
    if (!g_mem_dc) {
        return 0;
    }

    BITMAPINFO bmi;
    memset(&bmi, 0, sizeof(bmi));
    bmi.bmiHeader.biSize        = sizeof(BITMAPINFOHEADER);
    bmi.bmiHeader.biWidth       = w;
    bmi.bmiHeader.biHeight      = -h; // Top-down DIB
    bmi.bmiHeader.biPlanes      = 1;
    bmi.bmiHeader.biBitCount    = 32;
    bmi.bmiHeader.biCompression = BI_RGB;

    g_dib = CreateDIBSection(screen_dc, &bmi, DIB_RGB_COLORS, &g_bits, NULL, 0);
    if (!g_dib || !g_bits) {
        DeleteDC(g_mem_dc);
        g_mem_dc = NULL;
        return 0;
    }
    g_old_bmp = SelectObject(g_mem_dc, g_dib);
    g_cached_w = w;
    g_cached_h = h;
    return 1;
}

int32_t bd_win_screen_size(uint32_t *out_w, uint32_t *out_h) {
    ensure_dpi_aware();
    int w = GetSystemMetrics(SM_CXSCREEN);
    int h = GetSystemMetrics(SM_CYSCREEN);
    if (w <= 0 || h <= 0) {
        return -1;
    }
    if (out_w) *out_w = (uint32_t)w;
    if (out_h) *out_h = (uint32_t)h;
    return 0;
}

int32_t bd_win_capture_rgba(uint8_t *dst, size_t dst_cap, uint32_t *out_w, uint32_t *out_h) {
    ensure_dpi_aware();
    int w = GetSystemMetrics(SM_CXSCREEN);
    int h = GetSystemMetrics(SM_CYSCREEN);
    if (w <= 0 || h <= 0) {
        return -1;
    }
    size_t need = (size_t)w * (size_t)h * 4u;
    if (out_w) *out_w = (uint32_t)w;
    if (out_h) *out_h = (uint32_t)h;
    if (!dst || dst_cap < need) {
        return -2;
    }

    HDC screen_dc = GetDC(NULL);
    if (!screen_dc) {
        return -3;
    }
    if (!ensure_dib(screen_dc, w, h)) {
        ReleaseDC(NULL, screen_dc);
        return -4;
    }

    BOOL ok = BitBlt(g_mem_dc, 0, 0, w, h, screen_dc, 0, 0, SRCCOPY);
    ReleaseDC(NULL, screen_dc);
    if (!ok) {
        return -5;
    }

    // 64-bit SWAR BGRA -> RGBA swizzle (2 pixels per iteration, forces alpha = 0xFF).
    // Under Clang -O3 this vectorizes cleanly and cuts loop overhead in half on 3440x1440 frames.
    const uint64_t *restrict src64 = (const uint64_t *)g_bits;
    uint64_t *restrict dst64 = (uint64_t *)dst;
    size_t pixels = (size_t)w * (size_t)h;
    size_t pairs = pixels >> 1;
    for (size_t i = 0; i < pairs; i++) {
        uint64_t v = src64[i];
        uint64_t rb = ((v & 0x00FF000000FF0000ull) >> 16)
                    | ((v & 0x000000FF000000FFull) << 16);
        uint64_t g  = (v & 0x0000FF000000FF00ull);
        dst64[i] = rb | g | 0xFF000000FF000000ull;
    }
    if (pixels & 1u) {
        uint32_t px = ((const uint32_t *)g_bits)[pixels - 1];
        ((uint32_t *)dst)[pixels - 1] =
            ((px & 0x00FF0000u) >> 16) | (px & 0x0000FF00u) | ((px & 0x000000FFu) << 16) | 0xFF000000u;
    }

    return (int32_t)need;
}

int32_t bd_win_mouse_move(uint16_t x, uint16_t y, uint16_t w, uint16_t h) {
    ensure_dpi_aware();
    if (w == 0 || h == 0) return -1;
    INPUT inp;
    memset(&inp, 0, sizeof(inp));
    inp.type = INPUT_MOUSE;
    inp.mi.dx = (LONG)(((uint64_t)x * 65535u) / (uint64_t)(w > 1 ? (w - 1) : 1));
    inp.mi.dy = (LONG)(((uint64_t)y * 65535u) / (uint64_t)(h > 1 ? (h - 1) : 1));
    inp.mi.dwFlags = MOUSEEVENTF_MOVE | MOUSEEVENTF_ABSOLUTE;
    return SendInput(1, &inp, sizeof(INPUT)) == 1 ? 0 : -1;
}

int32_t bd_win_mouse_button(uint8_t button, uint8_t down) {
    INPUT inp;
    memset(&inp, 0, sizeof(inp));
    inp.type = INPUT_MOUSE;
    if (button == 0) {
        inp.mi.dwFlags = down ? MOUSEEVENTF_LEFTDOWN : MOUSEEVENTF_LEFTUP;
    } else if (button == 1) {
        inp.mi.dwFlags = down ? MOUSEEVENTF_RIGHTDOWN : MOUSEEVENTF_RIGHTUP;
    } else if (button == 2) {
        inp.mi.dwFlags = down ? MOUSEEVENTF_MIDDLEDOWN : MOUSEEVENTF_MIDDLEUP;
    } else {
        return -1;
    }
    return SendInput(1, &inp, sizeof(INPUT)) == 1 ? 0 : -1;
}

int32_t bd_win_mouse_wheel(int16_t delta_y) {
    INPUT inp;
    memset(&inp, 0, sizeof(inp));
    inp.type = INPUT_MOUSE;
    inp.mi.dwFlags = MOUSEEVENTF_WHEEL;
    inp.mi.mouseData = (DWORD)(int32_t)delta_y;
    return SendInput(1, &inp, sizeof(INPUT)) == 1 ? 0 : -1;
}

int32_t bd_win_key_event(uint16_t vk, uint8_t down) {
    if (vk == 0 || vk > 255) return -1;
    INPUT inp;
    memset(&inp, 0, sizeof(inp));
    inp.type = INPUT_KEYBOARD;
    inp.ki.wVk = (WORD)vk;
    inp.ki.dwFlags = down ? 0 : KEYEVENTF_KEYUP;
    return SendInput(1, &inp, sizeof(INPUT)) == 1 ? 0 : -1;
}

int32_t bd_win_clipboard_get(uint8_t *dst, size_t dst_cap) {
    if (!dst || dst_cap == 0) return -1;
    if (!OpenClipboard(NULL)) return -2;
    HANDLE hdata = GetClipboardData(CF_UNICODETEXT);
    if (!hdata) {
        CloseClipboard();
        return 0;
    }
    const wchar_t *wstr = (const wchar_t *)GlobalLock(hdata);
    if (!wstr) {
        CloseClipboard();
        return -3;
    }
    int n = WideCharToMultiByte(CP_UTF8, 0, wstr, -1, (char *)dst, (int)dst_cap, NULL, NULL);
    GlobalUnlock(hdata);
    CloseClipboard();
    if (n <= 0) return -4;
    return (int32_t)(n - 1); // exclude trailing NUL
}

int32_t bd_win_clipboard_set(const uint8_t *src, size_t len) {
    if (!src && len > 0) return -1;
    int wlen = MultiByteToWideChar(CP_UTF8, 0, (const char *)src, (int)len, NULL, 0);
    if (wlen < 0) return -2;
    HGLOBAL hmem = GlobalAlloc(GMEM_MOVEABLE, ((size_t)wlen + 1u) * sizeof(wchar_t));
    if (!hmem) return -3;
    wchar_t *wbuf = (wchar_t *)GlobalLock(hmem);
    if (!wbuf) {
        GlobalFree(hmem);
        return -4;
    }
    if (wlen > 0) {
        MultiByteToWideChar(CP_UTF8, 0, (const char *)src, (int)len, wbuf, wlen);
    }
    wbuf[wlen] = L'\0';
    GlobalUnlock(hmem);

    if (!OpenClipboard(NULL)) {
        GlobalFree(hmem);
        return -5;
    }
    EmptyClipboard();
    if (!SetClipboardData(CF_UNICODETEXT, hmem)) {
        CloseClipboard();
        GlobalFree(hmem);
        return -6;
    }
    CloseClipboard();
    return 0;
}
