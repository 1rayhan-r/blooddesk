// BloodDesk Zero-Dependency Windows WASAPI Loopback Audio Streamer (24 kHz Mono IMA-ADPCM = 12 KB/s).
// On-demand capture: starts ONLY when the viewer enables audio; releases cleanly on stop/disconnect.

#define WIN32_LEAN_AND_MEAN
#define COBJMACROS
#include <windows.h>
#include <objbase.h>
#include <mmdeviceapi.h>
#include <audioclient.h>
#include <stdint.h>
#include <stddef.h>
#include <string.h>

static const GUID BD_CLSID_MMDeviceEnumerator =
    { 0xBCDE0395, 0xE52F, 0x467C, { 0x8E, 0x3D, 0xC4, 0x57, 0x92, 0x91, 0x69, 0x2E } };
static const GUID BD_IID_IMMDeviceEnumerator =
    { 0xA95664D2, 0x9614, 0x4F35, { 0xA7, 0x46, 0xDE, 0x8D, 0xB6, 0x36, 0x17, 0xE6 } };
static const GUID BD_IID_IAudioClient =
    { 0x1CB9AD4C, 0xDBFA, 0x4c32, { 0xB1, 0x78, 0xC2, 0xF5, 0x68, 0xA7, 0x03, 0xB2 } };
static const GUID BD_IID_IAudioCaptureClient =
    { 0xC8ADBD64, 0xE71E, 0x48a0, { 0xA4, 0xDE, 0x18, 0x5C, 0x39, 0x5C, 0xD3, 0x17 } };

static const GUID BD_KSDATAFORMAT_SUBTYPE_IEEE_FLOAT =
    { 0x00000003, 0x0000, 0x0010, { 0x80, 0x00, 0x00, 0xAA, 0x00, 0x38, 0x9B, 0x71 } };

static IMMDeviceEnumerator *g_enum = NULL;
static IMMDevice           *g_dev  = NULL;
static IAudioClient        *g_ac   = NULL;
static IAudioCaptureClient *g_cap  = NULL;
static int                  g_aud_running = 0;
static uint32_t             g_src_rate = 48000;
static uint16_t             g_src_ch   = 2;
static int                  g_src_float = 1;
static int                  g_adpcm_pred = 0;
static int                  g_adpcm_idx  = 0;

static const int IMA_STEP[89] = {
    7,8,9,10,11,12,13,14,16,17,19,21,23,25,28,31,34,37,41,45,50,55,60,66,73,80,88,97,107,118,
    130,143,157,173,190,209,230,253,279,307,337,371,408,449,494,544,598,658,724,796,876,963,
    1060,1166,1282,1411,1552,1707,1878,2066,2272,2499,2749,3024,3327,3660,4026,4428,4871,5358,
    5894,6484,7132,7845,8630,9493,10442,11487,12635,13899,15289,16818,18500,20350,22385,24623,
    27086,29794,32767
};
static const int IMA_IDX_TBL[16] = { -1,-1,-1,-1,2,4,6,8,-1,-1,-1,-1,2,4,6,8 };

static uint8_t ima_encode_sample(int16_t sample) {
    int diff = (int)sample - g_adpcm_pred;
    int sign = 0;
    if (diff < 0) { sign = 8; diff = -diff; }
    int step = IMA_STEP[g_adpcm_idx];
    int code = 0;
    int vpdiff = step >> 3;
    if (diff >= step) { code |= 4; diff -= step; vpdiff += step; }
    step >>= 1;
    if (diff >= step) { code |= 2; diff -= step; vpdiff += step; }
    step >>= 1;
    if (diff >= step) { code |= 1; vpdiff += step; }
    g_adpcm_pred += sign ? -vpdiff : vpdiff;
    if (g_adpcm_pred > 32767) g_adpcm_pred = 32767;
    if (g_adpcm_pred < -32768) g_adpcm_pred = -32768;
    code |= sign;
    g_adpcm_idx += IMA_IDX_TBL[code];
    if (g_adpcm_idx < 0) g_adpcm_idx = 0;
    if (g_adpcm_idx > 88) g_adpcm_idx = 88;
    return (uint8_t)(code & 0x0F);
}

void bd_audio_stop(void) {
    if (g_ac) { IAudioClient_Stop(g_ac); }
    if (g_cap)  { IAudioCaptureClient_Release(g_cap); g_cap = NULL; }
    if (g_ac)   { IAudioClient_Release(g_ac); g_ac = NULL; }
    if (g_dev)  { IMMDevice_Release(g_dev); g_dev = NULL; }
    if (g_enum) { IMMDeviceEnumerator_Release(g_enum); g_enum = NULL; }
    g_aud_running = 0;
    g_adpcm_pred = 0;
    g_adpcm_idx = 0;
}

int32_t bd_audio_start(void) {
    if (g_aud_running) return 0;
    CoInitializeEx(NULL, COINIT_MULTITHREADED);

    HRESULT hr = CoCreateInstance(&BD_CLSID_MMDeviceEnumerator, NULL, CLSCTX_ALL,
        &BD_IID_IMMDeviceEnumerator, (void **)&g_enum);
    if (FAILED(hr) || !g_enum) { bd_audio_stop(); return -1; }

    hr = IMMDeviceEnumerator_GetDefaultAudioEndpoint(g_enum, eRender, eConsole, &g_dev);
    if (FAILED(hr) || !g_dev) { bd_audio_stop(); return -2; }

    hr = IMMDevice_Activate(g_dev, &BD_IID_IAudioClient, CLSCTX_ALL, NULL, (void **)&g_ac);
    if (FAILED(hr) || !g_ac) { bd_audio_stop(); return -3; }

    WAVEFORMATEX *wfx = NULL;
    hr = IAudioClient_GetMixFormat(g_ac, &wfx);
    if (FAILED(hr) || !wfx) { bd_audio_stop(); return -4; }

    g_src_rate = wfx->nSamplesPerSec > 0 ? wfx->nSamplesPerSec : 48000u;
    g_src_ch   = wfx->nChannels > 0 ? wfx->nChannels : 2u;
    g_src_float = (wfx->wFormatTag == WAVE_FORMAT_IEEE_FLOAT);
    if (wfx->wFormatTag == WAVE_FORMAT_EXTENSIBLE && wfx->cbSize >= 22) {
        const WAVEFORMATEXTENSIBLE *ex = (const WAVEFORMATEXTENSIBLE *)wfx;
        g_src_float = (memcmp(&ex->SubFormat, &BD_KSDATAFORMAT_SUBTYPE_IEEE_FLOAT, sizeof(GUID)) == 0);
    }

    // 40 ms ring buffer in loopback mode (zero microphone permissions needed — system audio only!).
    hr = IAudioClient_Initialize(g_ac, AUDCLNT_SHAREMODE_SHARED, AUDCLNT_STREAMFLAGS_LOOPBACK,
        400000LL, 0, wfx, NULL);
    CoTaskMemFree(wfx);
    if (FAILED(hr)) { bd_audio_stop(); return -5; }

    hr = IAudioClient_GetService(g_ac, &BD_IID_IAudioCaptureClient, (void **)&g_cap);
    if (FAILED(hr) || !g_cap) { bd_audio_stop(); return -6; }

    hr = IAudioClient_Start(g_ac);
    if (FAILED(hr)) { bd_audio_stop(); return -7; }

    g_adpcm_pred = 0;
    g_adpcm_idx = 0;
    g_aud_running = 1;
    return 0;
}

// Polls queued WASAPI loopback audio, resamples to 24 kHz mono, and encodes IMA-ADPCM into `out`.
// Output packet header (4 bytes): [rate_khz=24, pred_lo, pred_hi, step_idx] + packed 4-bit nibbles.
// Returns: >4 bytes produced, 0 if no audio/silence, <0 if audio not active.
int32_t bd_audio_read_adpcm(uint8_t *out, size_t out_cap) {
    if (!g_aud_running || !g_cap || !out || out_cap < 32u) return -1;

    int16_t pcm24[2048];
    size_t pcm_n = 0;
    int non_silent = 0;

    UINT32 pkt_len = 0;
    while (SUCCEEDED(IAudioCaptureClient_GetNextPacketSize(g_cap, &pkt_len)) && pkt_len > 0) {
        BYTE *data = NULL;
        UINT32 frames = 0;
        DWORD flags = 0;
        HRESULT hr = IAudioCaptureClient_GetBuffer(g_cap, &data, &frames, &flags, NULL, NULL);
        if (FAILED(hr)) break;

        if (!(flags & AUDCLNT_BUFFERFLAGS_SILENT) && data && frames > 0) {
            // Resample from g_src_rate (typically 48 kHz -> 2:1) down to 24 kHz mono.
            uint32_t out_frames = (uint32_t)(((uint64_t)frames * 24000ull) / (uint64_t)g_src_rate);
            for (uint32_t i = 0; i < out_frames && pcm_n < 2048u; i++) {
                uint32_t si = (uint32_t)(((uint64_t)i * (uint64_t)g_src_rate) / 24000ull);
                if (si >= frames) si = frames - 1u;
                float mono = 0.0f;
                if (g_src_float) {
                    const float *fp = (const float *)data + (size_t)si * g_src_ch;
                    for (uint16_t c = 0; c < g_src_ch; c++) mono += fp[c];
                    mono /= (float)g_src_ch;
                } else {
                    const int16_t *sp = (const int16_t *)data + (size_t)si * g_src_ch;
                    for (uint16_t c = 0; c < g_src_ch; c++) mono += (float)sp[c] / 32768.0f;
                    mono /= (float)g_src_ch;
                }
                if (mono > 0.999f) mono = 0.999f;
                if (mono < -0.999f) mono = -0.999f;
                int16_t s16 = (int16_t)(mono * 32767.0f);
                if (s16 > 40 || s16 < -40) non_silent = 1;
                pcm24[pcm_n++] = s16;
            }
        }
        IAudioCaptureClient_ReleaseBuffer(g_cap, frames);
        if (pcm_n >= 960u) break; // ~40 ms max per packet
    }

    if (pcm_n < 4u || !non_silent) return 0;

    size_t nib_bytes = (pcm_n + 1u) / 2u;
    if (4u + nib_bytes > out_cap) {
        pcm_n = (out_cap - 4u) * 2u;
        nib_bytes = (pcm_n + 1u) / 2u;
    }

    // Header carries decoder state so every audio packet is independently decodable even after drops!
    out[0] = 24u; // 24 kHz mono
    out[1] = (uint8_t)(g_adpcm_pred & 0xFF);
    out[2] = (uint8_t)((g_adpcm_pred >> 8) & 0xFF);
    out[3] = (uint8_t)(g_adpcm_idx & 0xFF);
    for (size_t i = 0; i < nib_bytes; i++) {
        uint8_t lo = ima_encode_sample(pcm24[i * 2u]);
        uint8_t hi = (i * 2u + 1u < pcm_n) ? ima_encode_sample(pcm24[i * 2u + 1u]) : 0u;
        out[4u + i] = (uint8_t)(lo | (hi << 4));
    }
    return (int32_t)(4u + nib_bytes);
}
