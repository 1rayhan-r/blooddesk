// BloodDesk Native Windows Desktop GUI (RustDesk-inspired layout, Blood darkroom craft).
// 100% pure Win32 C11 + ClearType + 32-bit anti-aliased DIB rendering — zero Electron/Flutter/WebView2 bloat.
// Runs in <10 MB RAM, <40 ms launch, manages the live BloodDesk Host & optional 4G TLS tunnel cleanly.

#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <dwmapi.h>
#include <shellapi.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <math.h>

#ifndef DWMWA_USE_IMMERSIVE_DARK_MODE
#define DWMWA_USE_IMMERSIVE_DARK_MODE 20
#endif

// ---- Palette (unslop darkroom obsidian + single disciplined venous crimson accent) ----
#define C_BG          0x090A0Eu
#define C_SIDEBAR     0x111319u
#define C_SURFACE     0x161922u
#define C_SURFACE_HI  0x1E222Eu
#define C_BORDER      0x272B38u
#define C_BORDER_HI   0x393F52u
#define C_TEXT        0xF2F3F6u
#define C_SEC         0x9CA3B2u
#define C_MUTED       0x6C7385u
#define C_CRIMSON     0xD9143Au
#define C_CRIMSON_HI  0xEF234Au
#define C_CRIMSON_BG  0x2B1118u
#define C_EMERALD     0x10B981u
#define C_AMBER       0xF59E0Bu

#define ID_EDIT_REMOTE 1001
#define ID_TIMER_POLL  2001

typedef enum {
    ACT_NONE = 0,
    ACT_COPY_ID,
    ACT_TOGGLE_PIN,
    ACT_REGEN_PIN,
    ACT_COPY_CODE,
    ACT_TOGGLE_WAN,
    ACT_CONNECT,
    ACT_TAB_RECENT,
    ACT_TAB_STATUS,
    ACT_TAB_SETTINGS,
    ACT_OPEN_WEB,
    ACT_COPY_URL,
    ACT_FPS_60,
    ACT_FPS_30,
    ACT_RECENT_BASE = 100,
    ACT_RECENT_DEL_BASE = 200
} ActionId;

typedef struct {
    RECT rc;
    ActionId id;
    int enabled;
} HitBox;

typedef struct {
    char label[64];
    char code[160];
} RecentItem;

typedef struct {
    HWND hwnd;
    HWND edit_remote;
    HBRUSH edit_brush;
    HFONT f_title, f_h2, f_body, f_small, f_mono_big, f_mono_med, f_mono_sm;
    float dpi;

    // Offscreen 32-bit DIB for zero-flicker anti-aliased drawing
    HDC mem_dc;
    HBITMAP dib;
    uint32_t *px;
    int w, h;

    // Interactive hit boxes rebuilt each paint
    HitBox hits[64];
    int hit_count;
    ActionId hover_id;
    ActionId press_id;

    // App state
    int active_tab; // 0 = Recientes, 1 = Estado, 2 = Ajustes
    int show_pin;
    int wan_enabled;
    int wan_starting;
    int target_fps;
    int viewer_connected;
    int host_running;
    int screen_w, screen_h;

    char device_id[32];
    char pin[16];
    char pair_code[128];
    char web_url[256];
    char wan_host[160];
    char status_line[128];
    char toast_msg[96];
    DWORD toast_until;

    // Live QR matrix received from BloodDesk host via --gui-ipc
    int qr_size;
    uint8_t qr_mods[45 * 45];

    // Managed background host & cloudflared processes
    WNDPROC orig_edit_proc;
    HICON app_icon;
    PROCESS_INFORMATION host_pi;
    HANDLE host_stdout_r;
    char host_line_buf[4096];
    int host_line_len;

    PROCESS_INFORMATION cf_pi;
    HANDLE cf_stderr_r;
    char cf_line_buf[2048];
    int cf_line_len;

    // Saved recent connections
    RecentItem recents[8];
    int recent_count;
} GuiApp;

static GuiApp g_app;

static int dp(int v) { return (int)roundf((float)v * g_app.dpi); }

static uint32_t rgb_to_bgra(uint32_t c, uint8_t a) {
    uint32_t r = (c >> 16) & 0xFFu;
    uint32_t g = (c >> 8) & 0xFFu;
    uint32_t b = c & 0xFFu;
    return ((uint32_t)a << 24) | (r << 16) | (g << 8) | b;
}

static COLORREF rgb_to_cref(uint32_t c) {
    return RGB((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF);
}

static inline void blend_px(uint32_t *dst, uint32_t col, float alpha) {
    if (alpha <= 0.004f) return;
    if (alpha >= 0.996f) { *dst = rgb_to_bgra(col, 255); return; }
    uint32_t d = *dst;
    uint32_t dr = (d >> 16) & 0xFFu, dg = (d >> 8) & 0xFFu, db = d & 0xFFu;
    uint32_t sr = (col >> 16) & 0xFFu, sg = (col >> 8) & 0xFFu, sb = col & 0xFFu;
    uint32_t a = (uint32_t)(alpha * 255.0f + 0.5f);
    uint32_t ia = 255u - a;
    uint32_t r = (sr * a + dr * ia) / 255u;
    uint32_t g = (sg * a + dg * ia) / 255u;
    uint32_t b = (sb * a + db * ia) / 255u;
    *dst = 0xFF000000u | (r << 16) | (g << 8) | b;
}

static void fill_rect(int x, int y, int rw, int rh, uint32_t col) {
    int x0 = x < 0 ? 0 : x;
    int y0 = y < 0 ? 0 : y;
    int x1 = x + rw > g_app.w ? g_app.w : x + rw;
    int y1 = y + rh > g_app.h ? g_app.h : y + rh;
    uint32_t v = rgb_to_bgra(col, 255);
    for (int py = y0; py < y1; py++) {
        uint32_t *row = g_app.px + (size_t)py * (size_t)g_app.w;
        for (int px = x0; px < x1; px++) row[px] = v;
    }
}

// Smooth SDF anti-aliased rounded rectangle with crisp 1px optional hairline border.
static void fill_round_rect(int x, int y, int rw, int rh, float rad, uint32_t fill, uint32_t border) {
    if (rw <= 0 || rh <= 0) return;
    int x0 = x - 1 < 0 ? 0 : x - 1;
    int y0 = y - 1 < 0 ? 0 : y - 1;
    int x1 = x + rw + 1 > g_app.w ? g_app.w : x + rw + 1;
    int y1 = y + rh + 1 > g_app.h ? g_app.h : y + rh + 1;
    float cx = (float)x + (float)rw * 0.5f;
    float cy = (float)y + (float)rh * 0.5f;
    float hx = (float)rw * 0.5f - rad;
    float hy = (float)rh * 0.5f - rad;
    int has_border = (border != 0xFFFFFFFFu && border != fill);

    for (int py = y0; py < y1; py++) {
        float dy = fabsf(((float)py + 0.5f) - cy) - hy;
        float qy = dy > 0.0f ? dy : 0.0f;
        uint32_t *row = g_app.px + (size_t)py * (size_t)g_app.w;
        for (int px = x0; px < x1; px++) {
            float dx = fabsf(((float)px + 0.5f) - cx) - hx;
            float qx = dx > 0.0f ? dx : 0.0f;
            float inside = dx > dy ? dx : dy;
            float dist = sqrtf(qx * qx + qy * qy) + (inside < 0.0f ? inside : 0.0f) - rad;
            if (dist < 0.7f) {
                float cov = 0.5f - dist;
                if (cov > 1.0f) cov = 1.0f;
                if (cov < 0.0f) cov = 0.0f;
                if (has_border && dist > -1.4f) {
                    float bmix = dist + 1.4f;
                    if (bmix > 1.0f) bmix = 1.0f;
                    if (bmix < 0.0f) bmix = 0.0f;
                    blend_px(&row[px], fill, cov * (1.0f - bmix));
                    blend_px(&row[px], border, cov * bmix);
                } else {
                    blend_px(&row[px], fill, cov);
                }
            }
        }
    }
}

static void fill_circle(float cx, float cy, float rad, uint32_t col) {
    int x0 = (int)floorf(cx - rad - 1.0f);
    int y0 = (int)floorf(cy - rad - 1.0f);
    int x1 = (int)ceilf(cx + rad + 1.0f);
    int y1 = (int)ceilf(cy + rad + 1.0f);
    if (x0 < 0) x0 = 0;
    if (y0 < 0) y0 = 0;
    if (x1 > g_app.w) x1 = g_app.w;
    if (y1 > g_app.h) y1 = g_app.h;
    for (int py = y0; py < y1; py++) {
        float dy = ((float)py + 0.5f) - cy;
        uint32_t *row = g_app.px + (size_t)py * (size_t)g_app.w;
        for (int px = x0; px < x1; px++) {
            float dx = ((float)px + 0.5f) - cx;
            float dist = sqrtf(dx * dx + dy * dy) - rad;
            if (dist < 0.7f) {
                float cov = 0.5f - dist;
                if (cov > 1.0f) cov = 1.0f;
                if (cov > 0.0f) blend_px(&row[px], col, cov);
            }
        }
    }
}

// Flat geometric BloodDesk emblem (4-quadrant split drop inside rounded obsidian tile).
static void draw_brand_mark(int x, int y, int sz) {
    fill_round_rect(x, y, sz, sz, (float)sz * 0.24f, 0x0C0D12u, C_BORDER_HI);
    float cx = (float)x + (float)sz * 0.5f;
    float cy = (float)y + (float)sz * 0.58f;
    float r = (float)sz * 0.26f;
    float tip_y = (float)y + (float)sz * 0.16f;
    int gap = sz >= 28 ? 1 : 0;
    for (int py = y + 2; py < y + sz - 2; py++) {
        float fy = (float)py + 0.5f;
        uint32_t *row = g_app.px + (size_t)py * (size_t)g_app.w;
        for (int px = x + 2; px < x + sz - 2; px++) {
            float fx = (float)px + 0.5f;
            int in_drop = 0;
            if (fy >= cy) {
                float dx = fx - cx, dy = fy - cy;
                if (dx * dx + dy * dy <= r * r) in_drop = 1;
            } else if (fy >= tip_y) {
                float t = (fy - tip_y) / (cy - tip_y);
                if (fabsf(fx - cx) <= r * t) in_drop = 1;
            }
            if (!in_drop) continue;
            if (gap && (fabsf(fx - cx) < 1.1f || fabsf(fy - cy) < 1.1f)) continue;
            uint32_t c = (fx >= cx && fy < cy) ? 0xFF3358u : ((fx < cx && fy >= cy) ? 0x9E0D2Au : C_CRIMSON);
            row[px] = rgb_to_bgra(c, 255);
        }
    }
}

static HICON create_brand_icon(int sz) {
    BITMAPV5HEADER bi;
    memset(&bi, 0, sizeof(bi));
    bi.bV5Size = sizeof(bi);
    bi.bV5Width = sz;
    bi.bV5Height = -sz;
    bi.bV5Planes = 1;
    bi.bV5BitCount = 32;
    bi.bV5Compression = BI_BITFIELDS;
    bi.bV5RedMask = 0x00FF0000u;
    bi.bV5GreenMask = 0x0000FF00u;
    bi.bV5BlueMask = 0x000000FFu;
    bi.bV5AlphaMask = 0xFF000000u;
    uint32_t *bits = NULL;
    HDC sdc = GetDC(NULL);
    HBITMAP color_bmp = CreateDIBSection(sdc, (BITMAPINFO *)&bi, DIB_RGB_COLORS, (void **)&bits, NULL, 0);
    if (sdc) ReleaseDC(NULL, sdc);
    if (!color_bmp || !bits) return NULL;
    memset(bits, 0, (size_t)sz * (size_t)sz * 4u);

    float cx = (float)sz * 0.5f, cy = (float)sz * 0.57f;
    float r = (float)sz * 0.28f, tip_y = (float)sz * 0.14f;
    float rad = (float)sz * 0.24f, hx = (float)sz * 0.5f - rad, hy = (float)sz * 0.5f - rad;
    for (int py = 0; py < sz; py++) {
        float fy = (float)py + 0.5f;
        float dy0 = fabsf(fy - (float)sz * 0.5f) - hy;
        float qy0 = dy0 > 0.0f ? dy0 : 0.0f;
        for (int px = 0; px < sz; px++) {
            float fx = (float)px + 0.5f;
            float dx0 = fabsf(fx - (float)sz * 0.5f) - hx;
            float qx0 = dx0 > 0.0f ? dx0 : 0.0f;
            float inside0 = dx0 > dy0 ? dx0 : dy0;
            float dist0 = sqrtf(qx0 * qx0 + qy0 * qy0) + (inside0 < 0.0f ? inside0 : 0.0f) - rad;
            if (dist0 > 0.5f) continue;
            uint32_t col = (dist0 > -1.3f) ? C_BORDER_HI : 0x0C0D12u;
            int in_drop = 0;
            if (fy >= cy) {
                float dx = fx - cx, dy = fy - cy;
                if (dx * dx + dy * dy <= r * r) in_drop = 1;
            } else if (fy >= tip_y) {
                float t = (fy - tip_y) / (cy - tip_y);
                if (fabsf(fx - cx) <= r * t) in_drop = 1;
            }
            if (in_drop && fabsf(fx - cx) >= 1.0f && fabsf(fy - cy) >= 1.0f) {
                col = (fx >= cx && fy < cy) ? 0xFF3358u : ((fx < cx && fy >= cy) ? 0x9E0D2Au : C_CRIMSON);
            }
            bits[py * sz + px] = rgb_to_bgra(col, 255);
        }
    }
    HBITMAP mask_bmp = CreateBitmap(sz, sz, 1, 1, NULL);
    ICONINFO ii;
    memset(&ii, 0, sizeof(ii));
    ii.fIcon = TRUE;
    ii.hbmMask = mask_bmp;
    ii.hbmColor = color_bmp;
    HICON icon = CreateIconIndirect(&ii);
    DeleteObject(color_bmp);
    DeleteObject(mask_bmp);
    return icon;
}

static LRESULT CALLBACK edit_subproc(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp) {
    LRESULT r = CallWindowProcW(g_app.orig_edit_proc, hwnd, msg, wp, lp);
    if (msg == WM_PAINT && GetWindowTextLengthW(hwnd) == 0) {
        HDC hdc = GetDC(hwnd);
        if (hdc) {
            RECT rc;
            GetClientRect(hwnd, &rc);
            HFONT old = (HFONT)SelectObject(hdc, g_app.f_body);
            SetBkMode(hdc, TRANSPARENT);
            SetTextColor(hdc, rgb_to_cref(C_MUTED));
            const wchar_t *cue = L"Código de acceso o IP del PC remoto...";
            DrawTextW(hdc, cue, -1, &rc, DT_LEFT | DT_VCENTER | DT_SINGLELINE | DT_NOPREFIX);
            SelectObject(hdc, old);
            ReleaseDC(hwnd, hdc);
        }
    }
    return r;
}

static void add_hit(int x, int y, int rw, int rh, ActionId id) {
    if (g_app.hit_count >= 64) return;
    HitBox *hb = &g_app.hits[g_app.hit_count++];
    hb->rc.left = x; hb->rc.top = y; hb->rc.right = x + rw; hb->rc.bottom = y + rh;
    hb->id = id;
    hb->enabled = 1;
}

static void draw_text_utf8(const char *utf8, int x, int y, int rw, int rh, HFONT f, uint32_t col, UINT flags) {
    if (!utf8 || !utf8[0]) return;
    wchar_t wbuf[256];
    int n = MultiByteToWideChar(CP_UTF8, 0, utf8, -1, wbuf, 256);
    if (n <= 1) return;
    HFONT old = (HFONT)SelectObject(g_app.mem_dc, f);
    SetBkMode(g_app.mem_dc, TRANSPARENT);
    SetTextColor(g_app.mem_dc, rgb_to_cref(col));
    RECT rc = { x, y, x + rw, y + rh };
    DrawTextW(g_app.mem_dc, wbuf, n - 1, &rc, flags | DT_NOPREFIX);
    SelectObject(g_app.mem_dc, old);
}

static void draw_button(int x, int y, int rw, int rh, const char *label, ActionId id, int primary, HFONT f) {
    int hov = (g_app.hover_id == id);
    int prs = (g_app.press_id == id);
    uint32_t bg, bd, fg;
    if (primary) {
        bg = prs ? 0xB80E2Fu : (hov ? C_CRIMSON_HI : C_CRIMSON);
        bd = bg;
        fg = 0xFFFFFFu;
    } else {
        bg = prs ? 0x242836u : (hov ? C_SURFACE_HI : C_SURFACE);
        bd = hov ? C_BORDER_HI : C_BORDER;
        fg = C_TEXT;
    }
    fill_round_rect(x, y, rw, rh, (float)dp(8), bg, bd);
    draw_text_utf8(label, x + dp(6), y, rw - dp(12), rh, f ? f : g_app.f_small, fg, DT_CENTER | DT_VCENTER | DT_SINGLELINE);
    add_hit(x, y, rw, rh, id);
}

static void show_toast(const char *msg) {
    snprintf(g_app.toast_msg, sizeof(g_app.toast_msg), "%s", msg);
    g_app.toast_until = GetTickCount() + 2200u;
    InvalidateRect(g_app.hwnd, NULL, FALSE);
}

static void copy_to_clipboard(const char *text) {
    if (!text || !text[0]) return;
    int wlen = MultiByteToWideChar(CP_UTF8, 0, text, -1, NULL, 0);
    if (wlen <= 0) return;
    HGLOBAL hm = GlobalAlloc(GMEM_MOVEABLE, (size_t)wlen * sizeof(wchar_t));
    if (!hm) return;
    wchar_t *wp = (wchar_t *)GlobalLock(hm);
    MultiByteToWideChar(CP_UTF8, 0, text, -1, wp, wlen);
    GlobalUnlock(hm);
    if (OpenClipboard(g_app.hwnd)) {
        EmptyClipboard();
        SetClipboardData(CF_UNICODETEXT, hm);
        CloseClipboard();
    } else {
        GlobalFree(hm);
    }
}

static void gen_random_pin(char out[16]) {
    static uint32_t s = 0;
    if (s == 0) s = GetTickCount() ^ (uint32_t)GetCurrentProcessId() ^ 0x5A17C931u;
    s = s * 1664525u + 1013904223u;
    uint32_t p = (s % 900000u) + 100000u;
    snprintf(out, 16, "%06u", p);
}

static void get_data_path(const char *filename, char out[MAX_PATH]) {
    const char *lad = getenv("LOCALAPPDATA");
    if (!lad || !lad[0]) lad = ".";
    char dir[MAX_PATH];
    snprintf(dir, sizeof(dir), "%s\\BloodDesk", lad);
    CreateDirectoryA(dir, NULL);
    snprintf(out, MAX_PATH, "%s\\%s", dir, filename);
}

static void load_recents(void) {
    g_app.recent_count = 0;
    char path[MAX_PATH];
    get_data_path("recent.txt", path);
    FILE *f = fopen(path, "r");
    if (!f) return;
    char line[256];
    while (g_app.recent_count < 8 && fgets(line, sizeof(line), f)) {
        char *nl = strpbrk(line, "\r\n");
        if (nl) *nl = '\0';
        char *bar = strchr(line, '|');
        if (!bar) continue;
        *bar = '\0';
        snprintf(g_app.recents[g_app.recent_count].label, 64, "%s", line);
        snprintf(g_app.recents[g_app.recent_count].code, 160, "%s", bar + 1);
        g_app.recent_count++;
    }
    fclose(f);
}

static void save_recents(void) {
    char path[MAX_PATH];
    get_data_path("recent.txt", path);
    FILE *f = fopen(path, "w");
    if (!f) return;
    for (int i = 0; i < g_app.recent_count; i++) {
        fprintf(f, "%s|%s\n", g_app.recents[i].label, g_app.recents[i].code);
    }
    fclose(f);
}

static void add_recent(const char *code) {
    if (!code || !code[0]) return;
    // Deduplicate
    for (int i = 0; i < g_app.recent_count; i++) {
        if (strcmp(g_app.recents[i].code, code) == 0) {
            RecentItem tmp = g_app.recents[i];
            memmove(&g_app.recents[1], &g_app.recents[0], (size_t)i * sizeof(RecentItem));
            g_app.recents[0] = tmp;
            save_recents();
            return;
        }
    }
    if (g_app.recent_count == 8) g_app.recent_count = 7;
    memmove(&g_app.recents[1], &g_app.recents[0], (size_t)g_app.recent_count * sizeof(RecentItem));
    snprintf(g_app.recents[0].label, 64, "PC Remoto");
    snprintf(g_app.recents[0].code, 160, "%s", code);
    g_app.recent_count++;
    save_recents();
}

static void stop_child(PROCESS_INFORMATION *pi, HANDLE *pipe_r) {
    if (pi->hProcess) {
        TerminateProcess(pi->hProcess, 0);
        WaitForSingleObject(pi->hProcess, 800);
        CloseHandle(pi->hProcess);
        CloseHandle(pi->hThread);
        memset(pi, 0, sizeof(*pi));
    }
    if (*pipe_r) {
        CloseHandle(*pipe_r);
        *pipe_r = NULL;
    }
}

static void start_host_process(void) {
    stop_child(&g_app.host_pi, &g_app.host_stdout_r);
    g_app.host_running = 0;
    g_app.viewer_connected = 0;
    g_app.host_line_len = 0;

    char exe_path[MAX_PATH];
    GetModuleFileNameA(NULL, exe_path, MAX_PATH);

    char cmd[768];
    if (g_app.wan_host[0]) {
        snprintf(cmd, sizeof(cmd), "\"%s\" host --port 21118 --fps %d --pin %s --public https://%s --gui-ipc",
            exe_path, g_app.target_fps, g_app.pin, g_app.wan_host);
    } else {
        snprintf(cmd, sizeof(cmd), "\"%s\" host --port 21118 --fps %d --pin %s --gui-ipc",
            exe_path, g_app.target_fps, g_app.pin);
    }

    SECURITY_ATTRIBUTES sa = { sizeof(sa), NULL, TRUE };
    HANDLE r = NULL, w = NULL;
    if (!CreatePipe(&r, &w, &sa, 0)) return;
    SetHandleInformation(r, HANDLE_FLAG_INHERIT, 0);

    STARTUPINFOA si;
    memset(&si, 0, sizeof(si));
    si.cb = sizeof(si);
    si.dwFlags = STARTF_USESTDHANDLES | STARTF_USESHOWWINDOW;
    si.hStdOutput = w;
    si.hStdError = w;
    si.wShowWindow = SW_HIDE;

    if (CreateProcessA(NULL, cmd, NULL, NULL, TRUE, CREATE_NO_WINDOW, NULL, NULL, &si, &g_app.host_pi)) {
        g_app.host_stdout_r = r;
        g_app.host_running = 1;
        snprintf(g_app.status_line, sizeof(g_app.status_line),
            g_app.wan_host[0] ? "Listo · 4G TLS 1.3 + GPU H.264" : "Listo · Wi-Fi local + GPU H.264");
    } else {
        CloseHandle(r);
        snprintf(g_app.status_line, sizeof(g_app.status_line), "Error al iniciar servicio");
    }
    CloseHandle(w);
}

static void start_wan_tunnel(void) {
    stop_child(&g_app.cf_pi, &g_app.cf_stderr_r);
    g_app.wan_host[0] = '\0';
    g_app.cf_line_len = 0;

    char cf_path[MAX_PATH];
    get_data_path("cloudflared.exe", cf_path);
    if (GetFileAttributesA(cf_path) == INVALID_FILE_ATTRIBUTES) {
        g_app.wan_enabled = 0;
        g_app.wan_starting = 0;
        show_toast("Instala cloudflared via blooddesk-wan.ps1");
        return;
    }

    char cmd[512];
    snprintf(cmd, sizeof(cmd), "\"%s\" tunnel --url http://127.0.0.1:21118 --no-autoupdate", cf_path);

    SECURITY_ATTRIBUTES sa = { sizeof(sa), NULL, TRUE };
    HANDLE r = NULL, w = NULL;
    if (!CreatePipe(&r, &w, &sa, 0)) return;
    SetHandleInformation(r, HANDLE_FLAG_INHERIT, 0);

    STARTUPINFOA si;
    memset(&si, 0, sizeof(si));
    si.cb = sizeof(si);
    si.dwFlags = STARTF_USESTDHANDLES | STARTF_USESHOWWINDOW;
    si.hStdOutput = w;
    si.hStdError = w;
    si.wShowWindow = SW_HIDE;

    if (CreateProcessA(NULL, cmd, NULL, NULL, TRUE, CREATE_NO_WINDOW, NULL, NULL, &si, &g_app.cf_pi)) {
        g_app.cf_stderr_r = r;
        g_app.wan_starting = 1;
        snprintf(g_app.status_line, sizeof(g_app.status_line), "Abriendo túnel seguro 4G/5G...");
    } else {
        CloseHandle(r);
        g_app.wan_enabled = 0;
        g_app.wan_starting = 0;
    }
    CloseHandle(w);
}

static void handle_host_line(const char *line) {
    if (strncmp(line, "BDK_GUI|", 8) == 0) {
        // Format: BDK_GUI|id=<id>|pin=<pin>|code=<code>|url=<url>|qr=<sz>:<0101...>
        const char *p = line + 8;
        while (*p) {
            const char *bar = strchr(p, '|');
            size_t len = bar ? (size_t)(bar - p) : strlen(p);
            if (len > 3 && strncmp(p, "id=", 3) == 0) {
                size_t n = len - 3; if (n > 31) n = 31;
                memcpy(g_app.device_id, p + 3, n); g_app.device_id[n] = '\0';
            } else if (len > 4 && strncmp(p, "pin=", 4) == 0) {
                size_t n = len - 4; if (n > 15) n = 15;
                memcpy(g_app.pin, p + 4, n); g_app.pin[n] = '\0';
            } else if (len > 5 && strncmp(p, "code=", 5) == 0) {
                size_t n = len - 5; if (n > 127) n = 127;
                memcpy(g_app.pair_code, p + 5, n); g_app.pair_code[n] = '\0';
            } else if (len > 4 && strncmp(p, "url=", 4) == 0) {
                size_t n = len - 4; if (n > 255) n = 255;
                memcpy(g_app.web_url, p + 4, n); g_app.web_url[n] = '\0';
            } else if (len > 3 && strncmp(p, "qr=", 3) == 0) {
                const char *colon = memchr(p + 3, ':', len - 3);
                if (colon) {
                    int sz = atoi(p + 3);
                    if (sz >= 21 && sz <= 45) {
                        const char *bits = colon + 1;
                        size_t blen = (size_t)((p + len) - bits);
                        if (blen >= (size_t)(sz * sz)) {
                            g_app.qr_size = sz;
                            for (int i = 0; i < sz * sz; i++) g_app.qr_mods[i] = (bits[i] == '1') ? 1 : 0;
                        }
                    }
                }
            }
            if (!bar) break;
            p = bar + 1;
        }
        InvalidateRect(g_app.hwnd, NULL, FALSE);
    } else if (strstr(line, "Viewer authenticated")) {
        g_app.viewer_connected = 1;
        snprintf(g_app.status_line, sizeof(g_app.status_line), "Sesión remota activa · GPU H.264");
        InvalidateRect(g_app.hwnd, NULL, FALSE);
    } else if (strstr(line, "Viewer disconnected")) {
        g_app.viewer_connected = 0;
        snprintf(g_app.status_line, sizeof(g_app.status_line),
            g_app.wan_host[0] ? "Listo · 4G TLS 1.3 + GPU H.264" : "Listo · Wi-Fi local + GPU H.264");
        InvalidateRect(g_app.hwnd, NULL, FALSE);
    } else if (strstr(line, "blooddesk io error") || strstr(line, "blooddesk os error")) {
        g_app.host_running = 0;
        snprintf(g_app.status_line, sizeof(g_app.status_line), "Puerto 21118 en uso");
        InvalidateRect(g_app.hwnd, NULL, FALSE);
    }
}

static void poll_pipes(void) {
    char chunk[1024];
    DWORD avail = 0;

    if (g_app.host_stdout_r && PeekNamedPipe(g_app.host_stdout_r, NULL, 0, NULL, &avail, NULL) && avail > 0) {
        DWORD got = 0;
        if (ReadFile(g_app.host_stdout_r, chunk, sizeof(chunk) - 1, &got, NULL) && got > 0) {
            for (DWORD i = 0; i < got; i++) {
                char c = chunk[i];
                if (c == '\n' || c == '\r') {
                    if (g_app.host_line_len > 0) {
                        g_app.host_line_buf[g_app.host_line_len] = '\0';
                        handle_host_line(g_app.host_line_buf);
                        g_app.host_line_len = 0;
                    }
                } else if (g_app.host_line_len < (int)sizeof(g_app.host_line_buf) - 1) {
                    g_app.host_line_buf[g_app.host_line_len++] = c;
                }
            }
        }
    }

    if (g_app.cf_stderr_r && PeekNamedPipe(g_app.cf_stderr_r, NULL, 0, NULL, &avail, NULL) && avail > 0) {
        DWORD got = 0;
        if (ReadFile(g_app.cf_stderr_r, chunk, sizeof(chunk) - 1, &got, NULL) && got > 0) {
            for (DWORD i = 0; i < got; i++) {
                char c = chunk[i];
                if (c == '\n' || c == '\r') {
                    if (g_app.cf_line_len > 0) {
                        g_app.cf_line_buf[g_app.cf_line_len] = '\0';
                        const char *u = strstr(g_app.cf_line_buf, "https://");
                        const char *cf = u ? strstr(u, ".trycloudflare.com") : NULL;
                        if (u && cf && !g_app.wan_host[0]) {
                            size_t hlen = (size_t)((cf + 18) - (u + 8));
                            if (hlen > 10 && hlen < sizeof(g_app.wan_host)) {
                                memcpy(g_app.wan_host, u + 8, hlen);
                                g_app.wan_host[hlen] = '\0';
                                g_app.wan_starting = 0;
                                start_host_process();
                                show_toast("Acceso 4G/5G listo");
                            }
                        }
                        g_app.cf_line_len = 0;
                    }
                } else if (g_app.cf_line_len < (int)sizeof(g_app.cf_line_buf) - 1) {
                    g_app.cf_line_buf[g_app.cf_line_len++] = c;
                }
            }
        }
    }

    if (g_app.toast_msg[0] && GetTickCount() > g_app.toast_until) {
        g_app.toast_msg[0] = '\0';
        InvalidateRect(g_app.hwnd, NULL, FALSE);
    }
}

static int b32_val(char c) {
    if (c >= 'a' && c <= 'z') c -= 32;
    if (c == 'O') return 0;
    if (c == 'I' || c == 'L') return 1;
    const char *a = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";
    const char *p = strchr(a, c);
    return p ? (int)(p - a) : -1;
}

static void open_remote_target(const char *raw_in) {
    char s[256];
    snprintf(s, sizeof(s), "%s", raw_in);
    char *p = s;
    while (*p == ' ' || *p == '\t') p++;
    size_t len = strlen(p);
    while (len > 0 && (p[len - 1] == ' ' || p[len - 1] == '\r' || p[len - 1] == '\n')) p[--len] = '\0';
    if (len == 0) { show_toast("Introduce un código o dirección"); return; }

    char url[320] = {0};
    // Direct URL
    if (_strnicmp(p, "http://", 7) == 0 || _strnicmp(p, "https://", 8) == 0) {
        snprintf(url, sizeof(url), "%s", p);
    } else if (_strnicmp(p, "bdk@", 4) == 0) {
        char *hash = strchr(p + 4, '#');
        if (hash) {
            *hash = '\0';
            const char *host = p + 4;
            const char *pin = hash + 1;
            if (strchr(host, '.')) snprintf(url, sizeof(url), "https://%s/?pin=%s", host, pin);
            else snprintf(url, sizeof(url), "https://%s.trycloudflare.com/?pin=%s", host, pin);
        }
    } else {
        // Strip spaces/dashes to check new clean 12-char LAN or W... WAN alphanumeric code!
        char clean[128];
        int cn = 0;
        for (size_t i = 0; i < len && cn < 120; i++) {
            if (p[i] != ' ' && p[i] != '-') clean[cn++] = (p[i] >= 'a' && p[i] <= 'z') ? (char)(p[i] - 32) : p[i];
        }
        clean[cn] = '\0';
        if (cn == 12) {
            uint64_t v60 = 0;
            int ok = 1;
            for (int i = 0; i < 12; i++) {
                int v = b32_val(clean[i]);
                if (v < 0) { ok = 0; break; }
                v60 = (v60 << 5) | (uint64_t)v;
            }
            if (ok) {
                uint32_t ip0 = (uint32_t)((v60 >> 52) & 0xFFu);
                uint32_t ip1 = (uint32_t)((v60 >> 44) & 0xFFu);
                uint32_t ip2 = (uint32_t)((v60 >> 36) & 0xFFu);
                uint32_t ip3 = (uint32_t)((v60 >> 28) & 0xFFu);
                uint32_t pin = (uint32_t)((v60 >> 8) & 0xFFFFFu);
                snprintf(url, sizeof(url), "http://%u.%u.%u.%u:21118/?pin=%06u", ip0, ip1, ip2, ip3, pin);
            }
        } else if (cn > 8 && clean[0] == 'W') {
            // Decode W + Crockford Base32 WAN code
            uint8_t bits[640];
            int nb = 0;
            int ok = 1;
            for (int i = 1; i < cn && nb + 5 <= 640; i++) {
                int v = b32_val(clean[i]);
                if (v < 0) { ok = 0; break; }
                for (int b = 4; b >= 0; b--) bits[nb++] = (uint8_t)((v >> b) & 1);
            }
            if (ok && nb >= 37) {
                int mode = bits[0];
                int tlen = 0;
                for (int i = 0; i < 6; i++) tlen = (tlen << 1) | bits[1 + i];
                uint32_t pin = 0;
                for (int i = 0; i < 20; i++) pin = (pin << 1) | bits[7 + i];
                int pos = 27;
                char host[96] = {0};
                if (mode == 0 && pos + tlen * 5 <= nb && tlen < 80) {
                    for (int i = 0; i < tlen; i++) {
                        int v = 0;
                        for (int b = 0; b < 5; b++) v = (v << 1) | bits[pos++];
                        host[i] = (v == 26) ? '-' : (char)('a' + v);
                    }
                    snprintf(url, sizeof(url), "https://%s.trycloudflare.com/?pin=%06u", host, pin);
                } else if (mode == 1 && pos + tlen * 8 <= nb && tlen < 80) {
                    for (int i = 0; i < tlen; i++) {
                        int v = 0;
                        for (int b = 0; b < 8; b++) v = (v << 1) | bits[pos++];
                        host[i] = (char)v;
                    }
                    snprintf(url, sizeof(url), "https://%s/?pin=%06u", host, pin);
                }
            }
        }
        if (!url[0]) {
            if (strchr(p, ':')) snprintf(url, sizeof(url), "http://%s", p);
            else snprintf(url, sizeof(url), "http://%s:21118", p);
        }
    }

    add_recent(raw_in);
    ShellExecuteA(NULL, "open", url, NULL, NULL, SW_SHOWNORMAL);
    show_toast("Abriendo sesión remota...");
    InvalidateRect(g_app.hwnd, NULL, FALSE);
}

static void ensure_backbuffer(int w, int h) {
    if (w <= 0 || h <= 0) return;
    if (g_app.mem_dc && g_app.w == w && g_app.h == h) return;
    if (g_app.dib) { DeleteObject(g_app.dib); g_app.dib = NULL; }
    if (!g_app.mem_dc) g_app.mem_dc = CreateCompatibleDC(NULL);
    BITMAPINFO bmi;
    memset(&bmi, 0, sizeof(bmi));
    bmi.bmiHeader.biSize = sizeof(BITMAPINFOHEADER);
    bmi.bmiHeader.biWidth = w;
    bmi.bmiHeader.biHeight = -h;
    bmi.bmiHeader.biPlanes = 1;
    bmi.bmiHeader.biBitCount = 32;
    bmi.bmiHeader.biCompression = BI_RGB;
    g_app.dib = CreateDIBSection(g_app.mem_dc, &bmi, DIB_RGB_COLORS, (void **)&g_app.px, NULL, 0);
    SelectObject(g_app.mem_dc, g_app.dib);
    g_app.w = w;
    g_app.h = h;
}

static void layout_edit_control(void) {
    if (!g_app.edit_remote) return;
    RECT cr;
    GetClientRect(g_app.hwnd, &cr);
    int W = cr.right;
    if (W < dp(400)) return;
    int sb_w = dp(324);
    int mx = sb_w + dp(28);
    int mr = W - dp(28);
    int btn_w = dp(116);
    int inp_w = (mr - mx) - btn_w - dp(12);
    if (inp_w < dp(120)) inp_w = dp(120);
    MoveWindow(g_app.edit_remote, mx + dp(12), dp(74), inp_w - dp(24), dp(24), TRUE);
}

static void paint_app(HDC hdc) {
    RECT cr;
    GetClientRect(g_app.hwnd, &cr);
    int W = cr.right, H = cr.bottom;
    if (W < 64 || H < 64) return;
    ensure_backbuffer(W, H);
    g_app.hit_count = 0;

    // 1. Base obsidian background + RustDesk-style left identity sidebar + subtle crimson top hairline
    int sb_w = dp(324);
    fill_rect(0, 0, W, H, C_BG);
    fill_rect(0, 0, sb_w, H, C_SIDEBAR);
    fill_rect(0, 0, sb_w, dp(2), C_CRIMSON);
    fill_rect(sb_w, 0, 1, H, C_BORDER);

    // ---- LEFT SIDEBAR ("Tu escritorio") ----
    int sx = dp(24);
    int sw = sb_w - dp(48);

    // Brand row
    draw_brand_mark(sx, dp(22), dp(30));
    draw_text_utf8("BloodDesk", sx + dp(40), dp(22), dp(160), dp(30), g_app.f_title, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);

    // Subtle live status line right below brand
    uint32_t dot_c = g_app.viewer_connected ? C_CRIMSON_HI : (g_app.wan_starting ? C_AMBER : (g_app.host_running ? C_EMERALD : C_MUTED));
    fill_circle((float)(sx + dp(5)), (float)dp(68), (float)dp(4), dot_c);
    draw_text_utf8(g_app.status_line[0] ? g_app.status_line : "Iniciando...", sx + dp(16), dp(58), sw - dp(16), dp(20), g_app.f_small, C_SEC, DT_LEFT | DT_VCENTER | DT_SINGLELINE);

    fill_rect(sx, dp(90), sw, 1, C_BORDER);

    // "Tu escritorio" section
    draw_text_utf8("Tu escritorio", sx, dp(104), sw, dp(22), g_app.f_h2, C_SEC, DT_LEFT | DT_VCENTER | DT_SINGLELINE);

    // ID block
    draw_text_utf8("ID", sx, dp(132), dp(60), dp(18), g_app.f_small, C_MUTED, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    draw_text_utf8(g_app.device_id[0] ? g_app.device_id : "--- --- ---", sx, dp(150), sw - dp(68), dp(34), g_app.f_mono_big, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    draw_button(sx + sw - dp(64), dp(152), dp(64), dp(28), "Copiar", ACT_COPY_ID, 0, g_app.f_small);

    // PIN block
    draw_text_utf8("PIN de acceso", sx, dp(192), dp(120), dp(18), g_app.f_small, C_MUTED, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    char pin_disp[24];
    if (g_app.show_pin && g_app.pin[0]) snprintf(pin_disp, sizeof(pin_disp), "%s", g_app.pin);
    else snprintf(pin_disp, sizeof(pin_disp), "••••••");
    draw_text_utf8(pin_disp, sx, dp(210), sw - dp(126), dp(30), g_app.f_mono_med, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    draw_button(sx + sw - dp(120), dp(212), dp(60), dp(26), g_app.show_pin ? "Ocultar" : "Ver", ACT_TOGGLE_PIN, 0, g_app.f_small);
    draw_button(sx + sw - dp(54), dp(212), dp(54), dp(26), "Nuevo", ACT_REGEN_PIN, 0, g_app.f_small);

    // Crisp live Vector QR Code frame
    int qr_box = dp(156);
    int qr_x = sx + (sw - qr_box) / 2;
    int qr_y = dp(248);
    fill_round_rect(qr_x, qr_y, qr_box, qr_box, (float)dp(12), 0xF4F4F6u, C_BORDER_HI);
    if (g_app.qr_size > 0) {
        int pad = dp(10);
        int inner = qr_box - pad * 2;
        int mod_px = inner / g_app.qr_size;
        if (mod_px < 1) mod_px = 1;
        int real_sz = mod_px * g_app.qr_size;
        int ox = qr_x + (qr_box - real_sz) / 2;
        int oy = qr_y + (qr_box - real_sz) / 2;
        for (int r = 0; r < g_app.qr_size; r++) {
            for (int c = 0; c < g_app.qr_size; c++) {
                if (g_app.qr_mods[r * g_app.qr_size + c]) {
                    fill_rect(ox + c * mod_px, oy + r * mod_px, mod_px, mod_px, 0x090A0Eu);
                }
            }
        }
    } else {
        draw_text_utf8("Generando QR...", qr_x, qr_y, qr_box, qr_box, g_app.f_small, C_MUTED, DT_CENTER | DT_VCENTER | DT_SINGLELINE);
    }

    // Clean Alphanumeric Access Code box + Copy
    int code_y = qr_y + qr_box + dp(14);
    fill_round_rect(sx, code_y, sw, dp(34), (float)dp(8), C_BG, C_BORDER);
    draw_text_utf8(g_app.pair_code[0] ? g_app.pair_code : "...", sx + dp(10), code_y, sw - dp(20), dp(34), g_app.f_mono_sm, C_TEXT, DT_CENTER | DT_VCENTER | DT_SINGLELINE | DT_END_ELLIPSIS);
    draw_button(sx, code_y + dp(42), sw, dp(34), "Copiar código de acceso", ACT_COPY_CODE, 0, g_app.f_small);

    // 4G / Internet Tunnel toggle row
    int wan_y = code_y + dp(86);
    int wan_hov = (g_app.hover_id == ACT_TOGGLE_WAN);
    fill_round_rect(sx, wan_y, sw, dp(42), (float)dp(10),
        g_app.wan_enabled ? C_CRIMSON_BG : (wan_hov ? C_SURFACE_HI : C_SURFACE),
        g_app.wan_enabled ? C_CRIMSON : C_BORDER);
    draw_text_utf8("Acceso 4G / Internet", sx + dp(12), wan_y, sw - dp(72), dp(42), g_app.f_body, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
    // Pill switch
    int sw_w = dp(38), sw_h = dp(20);
    int sw_x = sx + sw - sw_w - dp(12);
    int sw_y = wan_y + (dp(42) - sw_h) / 2;
    fill_round_rect(sw_x, sw_y, sw_w, sw_h, (float)dp(10), g_app.wan_enabled ? C_CRIMSON : C_BORDER_HI, g_app.wan_enabled ? C_CRIMSON : C_BORDER_HI);
    fill_circle((float)(g_app.wan_enabled ? (sw_x + sw_w - dp(10)) : (sw_x + dp(10))), (float)(sw_y + sw_h / 2), (float)dp(7), 0xFFFFFFu);
    add_hit(sx, wan_y, sw, dp(42), ACT_TOGGLE_WAN);

    // Footer version stamp
    draw_text_utf8("BloodDesk v0.9.0 · Blood + NVENC", sx, H - dp(28), sw, dp(18), g_app.f_small, C_MUTED, DT_LEFT | DT_VCENTER | DT_SINGLELINE);

    // ---- RIGHT MAIN WORKSPACE ----
    int mx = sb_w + dp(28);
    int mw = W - mx - dp(28);

    draw_text_utf8("Controlar escritorio remoto", mx, dp(26), mw, dp(24), g_app.f_h2, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);

    // Remote input frame + Crimson Connect button
    int btn_w = dp(116);
    int inp_w = mw - btn_w - dp(12);
    fill_round_rect(mx, dp(62), inp_w, dp(46), (float)dp(10), C_SURFACE, C_BORDER_HI);
    draw_button(mx + inp_w + dp(12), dp(62), btn_w, dp(46), "Conectar", ACT_CONNECT, 1, g_app.f_body);

    // Clean Tabs
    int tab_y = dp(128);
    const char *tab_names[3] = { "Recientes", "Estado", "Ajustes" };
    ActionId tab_ids[3] = { ACT_TAB_RECENT, ACT_TAB_STATUS, ACT_TAB_SETTINGS };
    int tx = mx;
    for (int i = 0; i < 3; i++) {
        int tw = dp(92);
        int active = (g_app.active_tab == i);
        draw_text_utf8(tab_names[i], tx, tab_y, tw, dp(32), g_app.f_body, active ? C_TEXT : C_MUTED, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
        if (active) fill_rect(tx, tab_y + dp(32), dp(64), dp(2), C_CRIMSON);
        add_hit(tx, tab_y, tw, dp(34), tab_ids[i]);
        tx += tw + dp(8);
    }
    fill_rect(mx, tab_y + dp(34), mw, 1, C_BORDER);

    int cy = tab_y + dp(52);
    if (g_app.active_tab == 0) {
        if (g_app.recent_count == 0) {
            fill_round_rect(mx, cy, mw, dp(136), (float)dp(14), C_SIDEBAR, C_BORDER);
            draw_text_utf8("Sin conexiones recientes", mx + dp(22), cy + dp(24), mw - dp(44), dp(24), g_app.f_h2, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
            draw_text_utf8("Escanea el QR de la izquierda con BloodDesk Android, o pega arriba el código de otro PC para controlarlo en vivo.", mx + dp(22), cy + dp(56), mw - dp(44), dp(56), g_app.f_body, C_SEC, DT_LEFT | DT_WORDBREAK);

            // Quiet quick-action footer strip below empty card
            int qy = cy + dp(156);
            int qw = (mw - dp(14)) / 2;
            fill_round_rect(mx, qy, qw, dp(74), (float)dp(12), C_SIDEBAR, C_BORDER);
            draw_text_utf8("Visor en navegador", mx + dp(18), qy + dp(14), qw - dp(36), dp(20), g_app.f_body, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
            draw_text_utf8(g_app.web_url[0] ? g_app.web_url : "http://localhost:21118", mx + dp(18), qy + dp(38), qw - dp(36), dp(20), g_app.f_mono_sm, C_MUTED, DT_LEFT | DT_VCENTER | DT_SINGLELINE | DT_END_ELLIPSIS);
            add_hit(mx, qy, qw, dp(74), ACT_OPEN_WEB);

            int qx2 = mx + qw + dp(14);
            fill_round_rect(qx2, qy, qw, dp(74), (float)dp(12), C_SIDEBAR, C_BORDER);
            draw_text_utf8("Motor de vídeo y cifrado", qx2 + dp(18), qy + dp(14), qw - dp(36), dp(20), g_app.f_body, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
            draw_text_utf8("GPU H.264 60 FPS · ML-KEM-768", qx2 + dp(18), qy + dp(38), qw - dp(36), dp(20), g_app.f_mono_sm, C_MUTED, DT_LEFT | DT_VCENTER | DT_SINGLELINE | DT_END_ELLIPSIS);
            add_hit(qx2, qy, qw, dp(74), ACT_TAB_STATUS);
        } else {
            for (int i = 0; i < g_app.recent_count && cy + dp(60) < H - dp(40); i++) {
                fill_round_rect(mx, cy, mw, dp(58), (float)dp(10), C_SIDEBAR, C_BORDER);
                draw_text_utf8(g_app.recents[i].label, mx + dp(16), cy + dp(8), mw - dp(190), dp(22), g_app.f_body, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
                draw_text_utf8(g_app.recents[i].code, mx + dp(16), cy + dp(30), mw - dp(190), dp(20), g_app.f_mono_sm, C_MUTED, DT_LEFT | DT_VCENTER | DT_SINGLELINE | DT_END_ELLIPSIS);
                draw_button(mx + mw - dp(144), cy + dp(13), dp(86), dp(32), "Conectar", (ActionId)(ACT_RECENT_BASE + i), 1, g_app.f_small);
                draw_button(mx + mw - dp(50), cy + dp(13), dp(36), dp(32), "×", (ActionId)(ACT_RECENT_DEL_BASE + i), 0, g_app.f_body);
                cy += dp(66);
            }
        }
    } else if (g_app.active_tab == 1) {
        // Quiet hardware instrument status readouts
        int cw = (mw - dp(14)) / 2;
        int ch = dp(76);
        char mon_str[64];
        snprintf(mon_str, sizeof(mon_str), "%dx%d @ %d FPS", g_app.screen_w, g_app.screen_h, g_app.target_fps);
        const char *k[4] = { "Pantalla", "Vídeo", "Red activa", "Seguridad" };
        const char *v[4] = {
            mon_str,
            "GPU H.264 NVENC (1-pass DXGI)",
            g_app.wan_host[0] ? "4G / Internet TLS 1.3" : "Red local Wi-Fi (puerto 21118)",
            "ML-KEM-768 + ChaCha20-Poly1305"
        };
        for (int i = 0; i < 4; i++) {
            int gx = mx + (i % 2) * (cw + dp(14));
            int gy = cy + (i / 2) * (ch + dp(14));
            fill_round_rect(gx, gy, cw, ch, (float)dp(12), C_SIDEBAR, C_BORDER);
            draw_text_utf8(k[i], gx + dp(16), gy + dp(14), cw - dp(32), dp(18), g_app.f_small, C_MUTED, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
            draw_text_utf8(v[i], gx + dp(16), gy + dp(38), cw - dp(32), dp(24), g_app.f_body, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE | DT_END_ELLIPSIS);
        }
        int by = cy + ch * 2 + dp(32);
        draw_button(mx, by, dp(168), dp(38), "Abrir visor web", ACT_OPEN_WEB, 0, g_app.f_body);
        draw_button(mx + dp(180), by, dp(168), dp(38), "Copiar enlace web", ACT_COPY_URL, 0, g_app.f_body);
    } else {
        // Clean minimal settings
        fill_round_rect(mx, cy, mw, dp(68), (float)dp(12), C_SIDEBAR, C_BORDER);
        draw_text_utf8("Fotogramas por segundo (FPS)", mx + dp(18), cy, dp(260), dp(68), g_app.f_body, C_TEXT, DT_LEFT | DT_VCENTER | DT_SINGLELINE);
        draw_button(mx + mw - dp(164), cy + dp(17), dp(72), dp(34), "60 FPS", ACT_FPS_60, g_app.target_fps == 60, g_app.f_small);
        draw_button(mx + mw - dp(84), cy + dp(17), dp(72), dp(34), "30 FPS", ACT_FPS_30, g_app.target_fps == 30, g_app.f_small);
    }

    // Subtle bottom-right toast
    if (g_app.toast_msg[0]) {
        int tw = dp(240), th = dp(36);
        int tx0 = W - tw - dp(24), ty0 = H - th - dp(20);
        fill_round_rect(tx0, ty0, tw, th, (float)dp(8), C_SURFACE_HI, C_BORDER_HI);
        draw_text_utf8(g_app.toast_msg, tx0 + dp(10), ty0, tw - dp(20), th, g_app.f_small, C_TEXT, DT_CENTER | DT_VCENTER | DT_SINGLELINE);
    }

    BitBlt(hdc, 0, 0, W, H, g_app.mem_dc, 0, 0, SRCCOPY);
}

static ActionId hit_test(int x, int y) {
    for (int i = g_app.hit_count - 1; i >= 0; i--) {
        RECT *r = &g_app.hits[i].rc;
        if (x >= r->left && x <= r->right && y >= r->top && y <= r->bottom) return g_app.hits[i].id;
    }
    return ACT_NONE;
}

static void on_action(ActionId id) {
    if (id == ACT_COPY_ID && g_app.device_id[0]) {
        copy_to_clipboard(g_app.device_id);
        show_toast("ID copiado");
    } else if (id == ACT_TOGGLE_PIN) {
        g_app.show_pin = !g_app.show_pin;
    } else if (id == ACT_REGEN_PIN) {
        gen_random_pin(g_app.pin);
        start_host_process();
        show_toast("Nuevo PIN generado");
    } else if (id == ACT_COPY_CODE && g_app.pair_code[0]) {
        copy_to_clipboard(g_app.pair_code);
        show_toast("Código de acceso copiado");
    } else if (id == ACT_TOGGLE_WAN) {
        g_app.wan_enabled = !g_app.wan_enabled;
        if (g_app.wan_enabled) {
            start_wan_tunnel();
        } else {
            stop_child(&g_app.cf_pi, &g_app.cf_stderr_r);
            g_app.wan_host[0] = '\0';
            g_app.wan_starting = 0;
            start_host_process();
            show_toast("Túnel 4G desactivado");
        }
    } else if (id == ACT_CONNECT) {
        char buf[256] = {0};
        GetWindowTextA(g_app.edit_remote, buf, sizeof(buf));
        open_remote_target(buf);
    } else if (id == ACT_TAB_RECENT) {
        g_app.active_tab = 0;
    } else if (id == ACT_TAB_STATUS) {
        g_app.active_tab = 1;
    } else if (id == ACT_TAB_SETTINGS) {
        g_app.active_tab = 2;
    } else if (id == ACT_OPEN_WEB && g_app.web_url[0]) {
        ShellExecuteA(NULL, "open", g_app.web_url, NULL, NULL, SW_SHOWNORMAL);
    } else if (id == ACT_COPY_URL && g_app.web_url[0]) {
        copy_to_clipboard(g_app.web_url);
        show_toast("Enlace web copiado");
    } else if (id == ACT_FPS_60 && g_app.target_fps != 60) {
        g_app.target_fps = 60;
        start_host_process();
        show_toast("Objetivo: 60 FPS");
    } else if (id == ACT_FPS_30 && g_app.target_fps != 30) {
        g_app.target_fps = 30;
        start_host_process();
        show_toast("Objetivo: 30 FPS");
    } else if (id >= ACT_RECENT_BASE && id < ACT_RECENT_BASE + 8) {
        int idx = (int)(id - ACT_RECENT_BASE);
        if (idx < g_app.recent_count) open_remote_target(g_app.recents[idx].code);
    } else if (id >= ACT_RECENT_DEL_BASE && id < ACT_RECENT_DEL_BASE + 8) {
        int idx = (int)(id - ACT_RECENT_DEL_BASE);
        if (idx < g_app.recent_count) {
            memmove(&g_app.recents[idx], &g_app.recents[idx + 1], (size_t)(g_app.recent_count - idx - 1) * sizeof(RecentItem));
            g_app.recent_count--;
            save_recents();
        }
    }
    InvalidateRect(g_app.hwnd, NULL, FALSE);
}

static LRESULT CALLBACK gui_wndproc(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp) {
    switch (msg) {
        case WM_ERASEBKGND:
            return 1;
        case WM_PAINT: {
            PAINTSTRUCT ps;
            HDC hdc = BeginPaint(hwnd, &ps);
            paint_app(hdc);
            EndPaint(hwnd, &ps);
            return 0;
        }
        case WM_SIZE:
            layout_edit_control();
            InvalidateRect(hwnd, NULL, FALSE);
            return 0;
        case WM_GETMINMAXINFO: {
            MINMAXINFO *mm = (MINMAXINFO *)lp;
            mm->ptMinTrackSize.x = dp(820);
            mm->ptMinTrackSize.y = dp(620);
            return 0;
        }
        case WM_CTLCOLOREDIT: {
            HDC edc = (HDC)wp;
            SetTextColor(edc, rgb_to_cref(C_TEXT));
            SetBkColor(edc, rgb_to_cref(C_SURFACE));
            return (LRESULT)g_app.edit_brush;
        }
        case WM_MOUSEMOVE: {
            ActionId h = hit_test((short)LOWORD(lp), (short)HIWORD(lp));
            if (h != g_app.hover_id) {
                g_app.hover_id = h;
                InvalidateRect(hwnd, NULL, FALSE);
            }
            return 0;
        }
        case WM_SETCURSOR:
            if (LOWORD(lp) == HTCLIENT && g_app.hover_id != ACT_NONE) {
                SetCursor(LoadCursorA(NULL, IDC_HAND));
                return TRUE;
            }
            break;
        case WM_LBUTTONDOWN: {
            ActionId h = hit_test((short)LOWORD(lp), (short)HIWORD(lp));
            g_app.press_id = h;
            if (h != ACT_NONE) InvalidateRect(hwnd, NULL, FALSE);
            return 0;
        }
        case WM_LBUTTONUP: {
            ActionId h = hit_test((short)LOWORD(lp), (short)HIWORD(lp));
            ActionId p = g_app.press_id;
            g_app.press_id = ACT_NONE;
            if (h != ACT_NONE && h == p) on_action(h);
            else InvalidateRect(hwnd, NULL, FALSE);
            return 0;
        }
        case WM_TIMER:
            if (wp == ID_TIMER_POLL) poll_pipes();
            return 0;
        case WM_DESTROY:
            KillTimer(hwnd, ID_TIMER_POLL);
            stop_child(&g_app.host_pi, &g_app.host_stdout_r);
            stop_child(&g_app.cf_pi, &g_app.cf_stderr_r);
            PostQuitMessage(0);
            return 0;
    }
    return DefWindowProcW(hwnd, msg, wp, lp);
}

static HFONT make_font(const wchar_t *face, int px, int weight) {
    return CreateFontW(-dp(px), 0, 0, 0, weight, FALSE, FALSE, FALSE,
        DEFAULT_CHARSET, OUT_DEFAULT_PRECIS, CLIP_DEFAULT_PRECIS, CLEARTYPE_QUALITY, DEFAULT_PITCH, face);
}

// Entry point called by Blood `main.blood` when launching `blooddesk.exe` (no args or `ui`).
int32_t bd_gui_run(int32_t auto_wan) {
    DWORD pids[2];
    if (GetConsoleProcessList(pids, 2) == 1) FreeConsole();
    SetProcessDPIAware();
    memset(&g_app, 0, sizeof(g_app));

    HDC sdc = GetDC(NULL);
    g_app.dpi = sdc ? ((float)GetDeviceCaps(sdc, LOGPIXELSX) / 96.0f) : 1.0f;
    if (sdc) ReleaseDC(NULL, sdc);
    if (g_app.dpi < 1.0f) g_app.dpi = 1.0f;

    g_app.screen_w = GetSystemMetrics(SM_CXSCREEN);
    g_app.screen_h = GetSystemMetrics(SM_CYSCREEN);
    g_app.show_pin = 1;
    g_app.target_fps = 60;
    g_app.wan_enabled = auto_wan ? 1 : 0;
    gen_random_pin(g_app.pin);
    load_recents();

    g_app.f_title    = make_font(L"Segoe UI", 18, FW_SEMIBOLD);
    g_app.f_h2       = make_font(L"Segoe UI", 15, FW_SEMIBOLD);
    g_app.f_body     = make_font(L"Segoe UI", 13, FW_NORMAL);
    g_app.f_small    = make_font(L"Segoe UI", 12, FW_NORMAL);
    g_app.f_mono_big = make_font(L"Consolas", 23, FW_BOLD);
    g_app.f_mono_med = make_font(L"Consolas", 17, FW_BOLD);
    g_app.f_mono_sm  = make_font(L"Consolas", 12, FW_NORMAL);
    g_app.edit_brush = CreateSolidBrush(rgb_to_cref(C_SURFACE));

    WNDCLASSEXW wc;
    memset(&wc, 0, sizeof(wc));
    wc.cbSize = sizeof(wc);
    wc.lpfnWndProc = gui_wndproc;
    wc.hInstance = GetModuleHandleW(NULL);
    wc.hCursor = LoadCursorA(NULL, IDC_ARROW);
    wc.lpszClassName = L"BloodDeskMainWnd";
    RegisterClassExW(&wc);

    int ww = dp(960), wh = dp(660);
    int wx = (g_app.screen_w - ww) / 2;
    int wy = (g_app.screen_h - wh) / 2;
    g_app.hwnd = CreateWindowExW(
        0, wc.lpszClassName, L"BloodDesk",
        WS_OVERLAPPEDWINDOW | WS_CLIPCHILDREN,
        wx > 0 ? wx : 60, wy > 0 ? wy : 60, ww, wh,
        NULL, NULL, wc.hInstance, NULL);
    if (!g_app.hwnd) return -1;

    BOOL dark = TRUE;
    DwmSetWindowAttribute(g_app.hwnd, DWMWA_USE_IMMERSIVE_DARK_MODE, &dark, sizeof(dark));

    g_app.app_icon = create_brand_icon(32);
    if (g_app.app_icon) {
        SendMessageW(g_app.hwnd, WM_SETICON, ICON_SMALL, (LPARAM)g_app.app_icon);
        SendMessageW(g_app.hwnd, WM_SETICON, ICON_BIG, (LPARAM)g_app.app_icon);
    }

    g_app.edit_remote = CreateWindowExW(
        0, L"EDIT", L"",
        WS_CHILD | WS_VISIBLE | ES_AUTOHSCROLL,
        0, 0, 200, 24,
        g_app.hwnd, (HMENU)(INT_PTR)ID_EDIT_REMOTE, wc.hInstance, NULL);
    SendMessageW(g_app.edit_remote, WM_SETFONT, (WPARAM)g_app.f_body, TRUE);
    g_app.orig_edit_proc = (WNDPROC)SetWindowLongPtrW(g_app.edit_remote, GWLP_WNDPROC, (LONG_PTR)edit_subproc);

    layout_edit_control();
    ShowWindow(g_app.hwnd, SW_SHOW);
    UpdateWindow(g_app.hwnd);

    // Start live BloodDesk host immediately (and optional 4G tunnel if requested)
    start_host_process();
    if (g_app.wan_enabled) start_wan_tunnel();
    SetTimer(g_app.hwnd, ID_TIMER_POLL, 80, NULL);

    MSG m;
    while (GetMessageW(&m, NULL, 0, 0) > 0) {
        if (m.message == WM_KEYDOWN && m.wParam == VK_RETURN && GetFocus() == g_app.edit_remote) {
            on_action(ACT_CONNECT);
            continue;
        }
        TranslateMessage(&m);
        DispatchMessageW(&m);
    }

    if (g_app.app_icon) DestroyIcon(g_app.app_icon);
    if (g_app.dib) DeleteObject(g_app.dib);
    if (g_app.mem_dc) DeleteDC(g_app.mem_dc);
    DeleteObject(g_app.edit_brush);
    DeleteObject(g_app.f_title); DeleteObject(g_app.f_h2); DeleteObject(g_app.f_body);
    DeleteObject(g_app.f_small); DeleteObject(g_app.f_mono_big); DeleteObject(g_app.f_mono_med);
    DeleteObject(g_app.f_mono_sm);
    return 0;
}
