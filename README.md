<p align="center">
  <img src="assets/blood-header.gif" alt="BloodDesk — Remote desktop, rewritten in Blood" width="100%" />
</p>

<p align="center">
  <strong>Zero-bloat, 120 FPS GPU-accelerated, end-to-end encrypted remote desktop.</strong><br/>
  Core protocol, crypto, codecs &amp; server in <a href="https://blood-lang.org">Blood</a> · OS/GPU/Audio/Win32 UI in C11 · Android client in pure Java.<br/>
  Windows, Linux &amp; Android in <strong>8 languages</strong> — over LAN, Tailscale P2P, self-hosted relay, or automatic 4G/5G.
</p>

<p align="center">
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v1.1.0/blooddesk-windows-x86_64.exe"><img src="https://img.shields.io/badge/Windows-1.62_MiB-d9143a?style=for-the-badge" alt="Download Windows" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v1.1.0/blooddesk-linux-x86_64"><img src="https://img.shields.io/badge/Linux_x86__64-1.45_MiB-111319?style=for-the-badge" alt="Download Linux" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v1.1.0/blooddesk-android.apk"><img src="https://img.shields.io/badge/Android_APK-161_KB-111319?style=for-the-badge" alt="Download Android APK" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/tag/v1.1.0"><img src="https://img.shields.io/badge/Release-v1.1.0-111319?style=for-the-badge" alt="Release v1.1.0" /></a>
</p>

<p align="center">
  <img src="assets/blood-divider.gif" alt="" width="100%" />
</p>

## Quick Start

| 1. Open on Windows or Linux | 2. Scan on Android | 3. Play &amp; Work Anywhere |
| :--- | :--- | :--- |
| Run [`blooddesk-windows-x86_64.exe`](https://github.com/Dafenxz0/blooddesk/releases/download/v1.1.0/blooddesk-windows-x86_64.exe) or [`blooddesk-linux-x86_64`](https://github.com/Dafenxz0/blooddesk/releases/download/v1.1.0/blooddesk-linux-x86_64). Permanent 9-digit Ed25519 ID, Tailscale P2P detection &amp; 4G/5G QR ready in `<1s`. | Install [`blooddesk-android.apk`](https://github.com/Dafenxz0/blooddesk/releases/download/v1.1.0/blooddesk-android.apk) and scan the QR (built-in `Camera2` scanner) or sign in with your **unattended persistent password**. | 100% fullscreen in landscape, **CS:GO 6-wedge radial wheel**, holdable **WASD + L/R camera pad** with real PS/2 hardware scancodes, multi-monitor switch, live audio &amp; **X25519 + AES-256-GCM E2EE**. |

<p align="center">
  <img src="assets/blood-showcase.jpg" alt="BloodDesk — Desktop & Android" width="100%" />
</p>

- **Real End-to-End Wire Security (`v1.1.0`):** Every session starts with a 256-bit random `AuthChallenge` (zero plaintext PIN/password on the wire). Android negotiates **ephemeral RFC 7748 X25519 + HKDF-SHA256 + hardware AES-256-GCM** with strict monotonic anti-replay on every frame (double-encrypted even over Cloudflare tunnels); the embedded web viewer uses SHA-256 challenge-response + `Origin` CSWSH check + `#pin=` URL fragments. Cross-connection brute-force lockout (`3` failures → `30s+` cooldown), `BCryptGenRandom` CSPRNG, `BDK_PIN` env passing, and **auto-release of held keys/buttons on disconnect**. *(A pure-Blood NIST FIPS 203 ML-KEM-768 module is also implemented and tested in `src/pqc.blood`, ready for PQC wire negotiation.)*
- **Windows Host (`1.62 MiB` · `17.7 MB` GUI RSS):** Pure Win32 C11 darkroom UI, **multi-monitor DXGI + GDI switching**, zero-extra-copy 1-pass BGRA→NV12 into Media Foundation GPU H.264 (`60/120 FPS`), on-demand **WASAPI loopback audio** (`24 kHz` IMA-ADPCM, `~12 KB/s`), **automatic PC→client clipboard sync** (excluding password-manager clipboard formats), **sandboxed file uploads** (`Downloads/BloodDesk/`), persistent unattended password + Auto-Start with Windows, and 8 languages (`ES/EN/FR/DE/PT/IT/JA/ZH`). *(Note: automatic 4G Quick Tunnel uses optional `cloudflared.exe`; LAN, Tailscale P2P, and self-hosted `blooddesk server` require zero extra binaries.)*
- **Linux Host (`1.45 MiB`) &amp; Android Client (`161 KB`):** Linux binary uses runtime `dlopen` X11 **MIT-SHM (`libXext.so.6`)** + XTest + `xclip`/`wl-copy` clipboard (Wayland PipeWire &amp; macOS ScreenCaptureKit are on the roadmap). Android APK is pure Java (no Gradle/AndroidX) built &amp; verified directly in GitHub Actions CI.

<p align="center">
  <img src="assets/blood-divider.gif" alt="" width="100%" />
</p>

## Honest Feature &amp; Platform Matrix

| Area | Windows Host | Linux Host | Android APK (`161 KB`) | Web Viewer (Embedded) |
| :--- | :---: | :---: | :---: | :---: |
| **Screen Capture** | Multi-monitor DXGI + GDI fallback | X11 MIT-SHM + `XGetImage` *(Wayland planned)* | Hardware `MediaCodec` H.264 (`TextureView`) | WebCodecs H.264 / JPEG / DeflateRaw |
| **Video &amp; Speed** | 1-pass GPU H.264 (`60/120 FPS`) + JPEG + Tiles | Merged dirty-rect JPEG + 64×64 Tiles | Stale-frame drop · `1×–8×` GPU zoom | Adaptive 4G / HD / Lossless |
| **Wire Security** | X25519 + AES-256-GCM E2EE + SHA-256 CR + Lockout | Same Blood core | Full X25519 + AES-256-GCM E2EE | SHA-256 Challenge-Response + TLS |
| **Input &amp; Gaming** | PS/2 hardware scancodes (`KEYEVENTF_SCANCODE`) + auto-release | Full XTest keysym map + auto-release | CS:GO 6-wedge radial wheel + holdable WASD/L/R pad | Mouse, touch, keyboard + shortcuts |
| **Audio / Clipboard / Files** | WASAPI loopback audio · Auto-clipboard · Sandboxed uploads | `xclip`/`wl-copy` clipboard · Sandboxed uploads | Live `AudioTrack` · Bidirectional clipboard | Web Audio playback · Clipboard · Drag-drop file upload |
| **Languages** | 8 languages (`ES/EN/FR/DE/PT/IT/JA/ZH`) | CLI | 8 languages (`ES/EN/FR/DE/PT/IT/JA/ZH`) | 8 languages (`ES/EN/FR/DE/PT/IT/JA/ZH`) |

*Not yet implemented:* macOS host (`ScreenCaptureKit`/`VideoToolbox`), native Wayland Portal/PipeWire capture, iOS client, multi-viewer concurrent fan-out, and UDP/WebRTC transport.

---

<details>
<summary><strong>Benchmarks &amp; Verification</strong> — Reproducible <code>blooddesk bench</code> &amp; CI-verified suites</summary>

<br/>

| Measurement | Result | Environment / Scope |
| :--- | :---: | :--- |
| **Live OS Monitor Capture (`3440×1440` RGBA)** | **`9 ms/frame` (`~100 FPS`)** | Local Windows host (DXGI Desktop Duplication) |
| **1-Pass DXGI → NV12 NVENC (Zero extra copy)** | **`1.51 ms` (720p) · `4.46 ms` (1440p)** | Local Windows RTX 5080 (self-reported) |
| **Live 4G/5G WAN H.264 (`wss://`)** | **`46–52 FPS` · `57 ms` RTT** | Local Windows host + Android client over 4G |
| **1080p Synthetic Dirty-Tile Diff (in-RAM)** | **`4,444–5,988 FPS`** local · **`1,124–2,717 FPS`** GitHub CI | 1% changed synthetic frame (`575–657 B/frame`, no capture/net) |
| **1080p Synthetic Heavy Scroll (25% dirty)** | **`233–429 FPS`** local · **`101–237 FPS`** GitHub CI | In-RAM codec microbenchmark |
| **AES-256-GCM HW AEAD / ChaCha20-Poly1305** | **`5,728 MB/s`** / **`3,711 MB/s`** | 64 KiB seal+open (`AES-NI=true`) |
| **Pure-Blood ML-KEM-768 (`src/pqc.blood`)** | **`25 µs` keygen · `27 µs` enc · `34 µs` dec** | NIST FIPS 203 module (`0 unsafe`, tested in CI) |
| **Automated Test Suites** | **32/32 Blood tests** + **Android `BdkSelfTest`** | Runs on Linux, Windows &amp; Android CI; includes `pkg/verify` model check on `SessionState` (`src/session_tests.blood`) and RFC 7748 X25519 vectors |

</details>

<details>
<summary><strong>CLI, Relay &amp; Build from Source</strong></summary>

<br/>

```bash
# Start live 120 FPS host with persistent ID + unattended password
./blooddesk host --fps 120 --password "YourPermanentPassword"

# Start unified Rendezvous + bidirectional TCP Relay server
./blooddesk server --port 21116

# Verify types, 0 lint findings, all 32 Blood tests + build native executable
blood check --all-errors && blood lint && blood test && blood build -o blooddesk
```

```powershell
# Build & sign the 161 KB Android APK (also built automatically in GitHub Actions)
powershell -ExecutionPolicy Bypass -File android/build.ps1
```

</details>

<br/>

<p align="center">
  <sub>Blood is early pre-alpha with unaudited crypto — use over trusted networks or strong unattended passwords. All release artifacts are built in GitHub Actions CI. MIT © <a href="https://github.com/Dafenxz0">Dafenxz0</a> · QR decode via Apache-2.0 <a href="https://github.com/zxing/zxing">ZXing Core</a>.</sub>
</p>
