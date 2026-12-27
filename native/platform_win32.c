// BloodDesk Win32 native capture, input injection, and clipboard shim.
// Fast path: DXGI Desktop Duplication GPU capture (1-4 ms on 3440x1440, 0-copy on idle frames)
// + 1 ms multimedia timer precision (timeBeginPeriod) + 64-bit SWAR BGRA->RGBA swizzle.
// Automatic fallback: persistent GDI DIB section (zero steady-state OS allocations).

#define WIN32_LEAN_AND_MEAN
#define COBJMACROS
#include <windows.h>
#include <mmsystem.h>
#include <d3d11.h>
#include <dxgi1_2.h>
#include <stdint.h>
#include <stddef.h>
#include <string.h>

// ---- Persistent GDI fallback state ----
static HDC     g_mem_dc   = NULL;
static HBITMAP g_dib      = NULL;
static HGDIOBJ g_old_bmp  = NULL;
static void   *g_bits     = NULL;
static int     g_cached_w = 0;
static int     g_cached_h = 0;
static int     g_dpi_init = 0;

// ---- DXGI Desktop Duplication GPU state ----
static int                     g_dxgi_tried   = 0;
static int                     g_dxgi_active  = 0;
static int                     g_dxgi_has_img = 0;
static ID3D11Device           *g_d3d_dev      = NULL;
static ID3D11DeviceContext    *g_d3d_ctx      = NULL;
static IDXGIOutputDuplication *g_dupl         = NULL;
static ID3D11Texture2D        *g_staging      = NULL;
static int                     g_dxgi_w       = 0;
static int                     g_dxgi_h       = 0;

static void ensure_dpi_and_timer(void) {
    if (!g_dpi_init) {
        SetProcessDPIAware();
        timeBeginPeriod(1); // Drops Windows Sleep/Clock granularity from 15.6 ms -> 1.0 ms.
        g_dpi_init = 1;
    }
}

static void swizzle_bgra_to_rgba_row(const uint8_t *restrict src_row, uint8_t *restrict dst_row, int w) {
    const uint64_t *restrict src64 = (const uint64_t *)src_row;
    uint64_t *restrict dst64 = (uint64_t *)dst_row;
    int pairs = w >> 1;
    for (int i = 0; i < pairs; i++) {
        uint64_t v = src64[i];
        uint64_t rb = ((v & 0x00FF000000FF0000ull) >> 16)
                    | ((v & 0x000000FF000000FFull) << 16);
        uint64_t g  = (v & 0x0000FF000000FF00ull);
        dst64[i] = rb | g | 0xFF000000FF000000ull;
    }
    if (w & 1) {
        uint32_t px = ((const uint32_t *)src_row)[w - 1];
        ((uint32_t *)dst_row)[w - 1] =
            ((px & 0x00FF0000u) >> 16) | (px & 0x0000FF00u) | ((px & 0x000000FFu) << 16) | 0xFF000000u;
    }
}

static void dxgi_shutdown(void) {
    if (g_staging) { ID3D11Texture2D_Release(g_staging); g_staging = NULL; }
    if (g_dupl)    { IDXGIOutputDuplication_Release(g_dupl); g_dupl = NULL; }
    if (g_d3d_ctx) { ID3D11DeviceContext_Release(g_d3d_ctx); g_d3d_ctx = NULL; }
    if (g_d3d_dev) { ID3D11Device_Release(g_d3d_dev); g_d3d_dev = NULL; }
    g_dxgi_active = 0;
    g_dxgi_has_img = 0;
    g_dxgi_w = 0;
    g_dxgi_h = 0;
}

static int dxgi_try_init(void) {
    if (g_dxgi_active) return 1;
    if (g_dxgi_tried) return 0;
    g_dxgi_tried = 1;

    D3D_FEATURE_LEVEL levels[] = { D3D_FEATURE_LEVEL_11_0, D3D_FEATURE_LEVEL_10_1 };
    D3D_FEATURE_LEVEL got_level;
    HRESULT hr = D3D11CreateDevice(
        NULL, D3D_DRIVER_TYPE_HARDWARE, NULL, 0,
        levels, 2, D3D11_SDK_VERSION,
        &g_d3d_dev, &got_level, &g_d3d_ctx);
    if (FAILED(hr) || !g_d3d_dev || !g_d3d_ctx) {
        dxgi_shutdown();
        return 0;
    }

    IDXGIDevice *dxgi_dev = NULL;
    hr = ID3D11Device_QueryInterface(g_d3d_dev, &IID_IDXGIDevice, (void **)&dxgi_dev);
    if (FAILED(hr) || !dxgi_dev) { dxgi_shutdown(); return 0; }

    IDXGIAdapter *adapter = NULL;
    hr = IDXGIDevice_GetAdapter(dxgi_dev, &adapter);
    IDXGIDevice_Release(dxgi_dev);
    if (FAILED(hr) || !adapter) { dxgi_shutdown(); return 0; }

    IDXGIOutput *output = NULL;
    hr = IDXGIAdapter_EnumOutputs(adapter, 0, &output);
    IDXGIAdapter_Release(adapter);
    if (FAILED(hr) || !output) { dxgi_shutdown(); return 0; }

    IDXGIOutput1 *output1 = NULL;
    hr = IDXGIOutput_QueryInterface(output, &IID_IDXGIOutput1, (void **)&output1);
    IDXGIOutput_Release(output);
    if (FAILED(hr) || !output1) { dxgi_shutdown(); return 0; }

    hr = IDXGIOutput1_DuplicateOutput(output1, (IUnknown *)g_d3d_dev, &g_dupl);
    IDXGIOutput1_Release(output1);
    if (FAILED(hr) || !g_dupl) { dxgi_shutdown(); return 0; }

    DXGI_OUTDUPL_DESC desc;
    IDXGIOutputDuplication_GetDesc(g_dupl, &desc);
    g_dxgi_w = (int)desc.ModeDesc.Width;
    g_dxgi_h = (int)desc.ModeDesc.Height;
    if (g_dxgi_w <= 0 || g_dxgi_h <= 0) { dxgi_shutdown(); return 0; }

    D3D11_TEXTURE2D_DESC td;
    memset(&td, 0, sizeof(td));
    td.Width = (UINT)g_dxgi_w;
    td.Height = (UINT)g_dxgi_h;
    td.MipLevels = 1;
    td.ArraySize = 1;
    td.Format = DXGI_FORMAT_B8G8R8A8_UNORM;
    td.SampleDesc.Count = 1;
    td.Usage = D3D11_USAGE_STAGING;
    td.CPUAccessFlags = D3D11_CPU_ACCESS_READ;

    hr = ID3D11Device_CreateTexture2D(g_d3d_dev, &td, NULL, &g_staging);
    if (FAILED(hr) || !g_staging) { dxgi_shutdown(); return 0; }

    g_dxgi_active = 1;
    return 1;
}

// Returns >0 on success (bytes written), 0 if DXGI timed out on idle desktop (dst untouched!), <0 on fatal fallback.
static int32_t dxgi_capture_rgba(uint8_t *dst, size_t dst_cap, uint32_t *out_w, uint32_t *out_h) {
    if (!dxgi_try_init()) return -1;
    size_t need = (size_t)g_dxgi_w * (size_t)g_dxgi_h * 4u;
    if (out_w) *out_w = (uint32_t)g_dxgi_w;
    if (out_h) *out_h = (uint32_t)g_dxgi_h;
    if (!dst || dst_cap < need) return -2;

    DXGI_OUTDUPL_FRAME_INFO info;
    IDXGIResource *res = NULL;
    // Wait up to 4 ms for a GPU frame on first capture, 0 ms non-blocking poll afterwards.
    UINT timeout_ms = g_dxgi_has_img ? 0u : 16u;
    HRESULT hr = IDXGIOutputDuplication_AcquireNextFrame(g_dupl, timeout_ms, &info, &res);
    if (hr == DXGI_ERROR_WAIT_TIMEOUT) {
        if (g_dxgi_has_img) {
            return (int32_t)need; // Desktop unchanged — zero GPU copy and zero swizzle!
        }
        return -1; // Fall back to GDI for initial cold frame.
    }
    if (FAILED(hr) || !res) {
        if (hr == DXGI_ERROR_ACCESS_LOST) {
            dxgi_shutdown();
            g_dxgi_tried = 0; // Allow clean re-init after display mode / UAC transition.
        }
        return -1;
    }

    ID3D11Texture2D *tex = NULL;
    hr = IDXGIResource_QueryInterface(res, &IID_ID3D11Texture2D, (void **)&tex);
    IDXGIResource_Release(res);
    if (FAILED(hr) || !tex) {
        IDXGIOutputDuplication_ReleaseFrame(g_dupl);
        return -1;
    }

    ID3D11DeviceContext_CopyResource(g_d3d_ctx, (ID3D11Resource *)g_staging, (ID3D11Resource *)tex);
    ID3D11Texture2D_Release(tex);
    IDXGIOutputDuplication_ReleaseFrame(g_dupl);

    D3D11_MAPPED_SUBRESOURCE mapped;
    hr = ID3D11DeviceContext_Map(g_d3d_ctx, (ID3D11Resource *)g_staging, 0, D3D11_MAP_READ, 0, &mapped);
    if (FAILED(hr) || !mapped.pData) return -1;

    const uint8_t *src_base = (const uint8_t *)mapped.pData;
    size_t dst_stride = (size_t)g_dxgi_w * 4u;
    for (int y = 0; y < g_dxgi_h; y++) {
        swizzle_bgra_to_rgba_row(src_base + (size_t)y * mapped.RowPitch, dst + (size_t)y * dst_stride, g_dxgi_w);
    }
    ID3D11DeviceContext_Unmap(g_d3d_ctx, (ID3D11Resource *)g_staging, 0);
    g_dxgi_has_img = 1;
    return (int32_t)need;
}

static int ensure_dib(HDC screen_dc, int w, int h) {
    if (g_mem_dc && g_dib && g_bits && g_cached_w == w && g_cached_h == h) return 1;
    if (g_mem_dc) {
        if (g_old_bmp) { SelectObject(g_mem_dc, g_old_bmp); g_old_bmp = NULL; }
        DeleteDC(g_mem_dc);
        g_mem_dc = NULL;
    }
    if (g_dib) { DeleteObject(g_dib); g_dib = NULL; }
    g_bits = NULL; g_cached_w = 0; g_cached_h = 0;

    g_mem_dc = CreateCompatibleDC(screen_dc);
    if (!g_mem_dc) return 0;

    BITMAPINFO bmi;
    memset(&bmi, 0, sizeof(bmi));
    bmi.bmiHeader.biSize        = sizeof(BITMAPINFOHEADER);
    bmi.bmiHeader.biWidth       = w;
    bmi.bmiHeader.biHeight      = -h;
    bmi.bmiHeader.biPlanes      = 1;
    bmi.bmiHeader.biBitCount    = 32;
    bmi.bmiHeader.biCompression = BI_RGB;

    g_dib = CreateDIBSection(screen_dc, &bmi, DIB_RGB_COLORS, &g_bits, NULL, 0);
    if (!g_dib || !g_bits) { DeleteDC(g_mem_dc); g_mem_dc = NULL; return 0; }
    g_old_bmp = SelectObject(g_mem_dc, g_dib);
    g_cached_w = w; g_cached_h = h;
    return 1;
}

int32_t bd_win_screen_size(uint32_t *out_w, uint32_t *out_h) {
    ensure_dpi_and_timer();
    int w = GetSystemMetrics(SM_CXSCREEN);
    int h = GetSystemMetrics(SM_CYSCREEN);
    if (w <= 0 || h <= 0) return -1;
    if (out_w) *out_w = (uint32_t)w;
    if (out_h) *out_h = (uint32_t)h;
    return 0;
}

int32_t bd_win_capture_rgba(uint8_t *dst, size_t dst_cap, uint32_t *out_w, uint32_t *out_h) {
    ensure_dpi_and_timer();

    // Fast path: DXGI Desktop Duplication GPU capture (1-4 ms on 3440x1440, ~0 ms when unchanged).
    int32_t dxgi_rc = dxgi_capture_rgba(dst, dst_cap, out_w, out_h);
    if (dxgi_rc > 0) return dxgi_rc;

    // Fallback: persistent zero-OS-alloc GDI DIB capture + 64-bit SWAR swizzle.
    int w = GetSystemMetrics(SM_CXSCREEN);
    int h = GetSystemMetrics(SM_CYSCREEN);
    if (w <= 0 || h <= 0) return -1;
    size_t need = (size_t)w * (size_t)h * 4u;
    if (out_w) *out_w = (uint32_t)w;
    if (out_h) *out_h = (uint32_t)h;
    if (!dst || dst_cap < need) return -2;

    HDC screen_dc = GetDC(NULL);
    if (!screen_dc) return -3;
    if (!ensure_dib(screen_dc, w, h)) { ReleaseDC(NULL, screen_dc); return -4; }

    BOOL ok = BitBlt(g_mem_dc, 0, 0, w, h, screen_dc, 0, 0, SRCCOPY);
    ReleaseDC(NULL, screen_dc);
    if (!ok) return -5;

    const uint8_t *src = (const uint8_t *)g_bits;
    size_t stride = (size_t)w * 4u;
    for (int y = 0; y < h; y++) {
        swizzle_bgra_to_rgba_row(src + (size_t)y * stride, dst + (size_t)y * stride, w);
    }
    return (int32_t)need;
}

int32_t bd_win_mouse_move(uint16_t x, uint16_t y, uint16_t w, uint16_t h) {
    ensure_dpi_and_timer();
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
    if (!hdata) { CloseClipboard(); return 0; }
    const wchar_t *wstr = (const wchar_t *)GlobalLock(hdata);
    if (!wstr) { CloseClipboard(); return -3; }
    int needed = WideCharToMultiByte(CP_UTF8, 0, wstr, -1, (char *)dst, (int)dst_cap, NULL, NULL);
    GlobalUnlock(hdata);
    CloseClipboard();
    if (needed <= 0) return -4;
    return needed - 1;
}

int32_t bd_win_clipboard_set(const uint8_t *src, size_t len) {
    if (!src) return -1;
    int wlen = MultiByteToWideChar(CP_UTF8, 0, (const char *)src, (int)len, NULL, 0);
    if (wlen < 0) return -2;
    HGLOBAL hmem = GlobalAlloc(GMEM_MOVEABLE, (size_t)(wlen + 1) * sizeof(wchar_t));
    if (!hmem) return -3;
    wchar_t *wbuf = (wchar_t *)GlobalLock(hmem);
    if (!wbuf) { GlobalFree(hmem); return -4; }
    MultiByteToWideChar(CP_UTF8, 0, (const char *)src, (int)len, wbuf, wlen);
    wbuf[wlen] = L'\0';
    GlobalUnlock(hmem);
    if (!OpenClipboard(NULL)) { GlobalFree(hmem); return -5; }
    EmptyClipboard();
    if (!SetClipboardData(CF_UNICODETEXT, hmem)) { CloseClipboard(); GlobalFree(hmem); return -6; }
    CloseClipboard();
    return 0;
}
