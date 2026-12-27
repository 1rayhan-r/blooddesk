<p align="center">
  <img src="assets/hero-banner.png" alt="BloodDesk — Native Remote Desktop written in Blood" width="100%" />
</p>

<p align="center">
  <img src="assets/logo.png" alt="BloodDesk Logo" width="76" />
</p>

<h1 align="center">BloodDesk</h1>

<p align="center">
  <strong>Ultra-lightweight, GPU-accelerated, post-quantum secured remote desktop written in <a href="https://blood-lang.org">Blood</a>.</strong><br/>
  Native Windows Desktop GUI + CLI (<code>1.54 MiB</code>) · Signed Android APK with built-in QR scanner (<code>145 KB</code>) · Zero-install Web Viewer · Unified Rendezvous &amp; Relay Server.
</p>

<p align="center">
  <a href="https://github.com/Dafenxz0/blooddesk/releases/tag/v0.9.1"><img src="https://img.shields.io/badge/release-v0.9.1-d9143a?style=for-the-badge" alt="Release v0.9.1" /></a>
  <img src="https://img.shields.io/badge/Windows_GUI_+_CLI-1.54_MiB-111319?style=for-the-badge" alt="1.54 MiB Windows App" />
  <img src="https://img.shields.io/badge/Android_APK-145_KB-10b981?style=for-the-badge" alt="145 KB Android APK" />
  <img src="https://img.shields.io/badge/video-1--Pass_DXGI_GPU_H.264-ef234a?style=for-the-badge" alt="1-Pass DXGI GPU H.264" />
  <img src="https://img.shields.io/badge/crypto-ML--KEM--768_PQC-181b24?style=for-the-badge" alt="NIST FIPS 203 ML-KEM-768" />
  <img src="https://img.shields.io/badge/verify-29%2F29_Proved-f59e0b?style=for-the-badge" alt="29/29 Proved" />
</p>

<p align="center">
  <a href="#downloads--quick-start">Downloads</a> ·
  <a href="#native-windows-desktop-app">Windows App</a> ·
  <a href="#native-android-client-145-kb">Android APK</a> ·
  <a href="#zero-install-web-viewer">Web Viewer</a> ·
  <a href="#blooddesk-v090-vs-rustdesk-v155">Comparison</a> ·
  <a href="#benchmarks">Benchmarks</a> ·
  <a href="#architecture--security">Architecture</a> ·
  <a href="#build-from-source">Build</a>
</p>

---

## Downloads & Quick Start

Grab pre-built portable binaries from [**Release `v0.9.1`**](https://github.com/Dafenxz0/blooddesk/releases/tag/v0.9.1) — zero installer, zero Electron/Flutter runtime, zero accounts:

| Artifact | Platform | Size | Notes |
| :--- | :--- | :---: | :--- |
| [`blooddesk-windows-x86_64.exe`](https://github.com/Dafenxz0/blooddesk/releases/download/v0.9.1/blooddesk-windows-x86_64.exe) | Windows 10/11 x64 | **`1.54 MiB`** | Double-click for Native GUI (4G/Internet ON by default), or run CLI |
| [`blooddesk-android.apk`](https://github.com/Dafenxz0/blooddesk/releases/download/v0.9.1/blooddesk-android.apk) | Android 7.0+ (API 24+) | **`145.3 KB`** | Signed v2/v3 APK with built-in Camera2 QR scanner & GPU H.264 |
| [`blooddesk-promo.mp4`](https://github.com/Dafenxz0/blooddesk/releases/download/v0.9.1/blooddesk-promo.mp4) | 1080p60 Launch Film | **`11.1 MB`** | 24-second promotional film rendered with HyperFrames |
| Linux CLI (`blood build -o blooddesk`) | Linux x64/arm64 | **`~1.4 MiB`** | Runtime `dlopen` X11 + XTest backend (no X11 dev headers required) |

### 30-Second Start

1. **On Windows:** Double-click `blooddesk-windows-x86_64.exe`. Your crisp **QR code** appears in `<1s` and automatically connects over **Internet 4G/5G (TLS 1.3)** by default with zero port forwarding or switches.
2. **On Android:** Install `blooddesk-android.apk`, tap **Escanear QR** (built-in native camera scanner — no external app needed) or paste the alphanumeric code. Connected hosts are saved for 1-tap reconnection.
3. **In Any Browser:** Click **Abrir visor web** (or share **Copiar enlace**) and enter the 6-digit PIN — zero installation.

---

## Native Windows Desktop App

Double-clicking `blooddesk.exe` launches a pure Win32 C11 HiDPI darkroom application (`17.4 MB` working set RAM, `<40 ms` startup, custom titlebar icon, ClearType typography, Windows 11 dark frame) with zero clutter:

<p align="center">
  <img src="assets/windows-gui-preview.png" alt="BloodDesk Native Windows Desktop GUI" width="90%" />
</p>

- **Left Panel:** BloodDesk mark + live `En línea` dot, large crisp scannable QR centerpiece (auto-upgraded to Internet 4G/5G after UDP `1.1.1.1` DNS verification), 1-click **Copiar código de acceso**, and compact `ID` + `PIN` (`Nuevo`).
- **Right Panel:** Single-bar **Conectar a otro PC** input + crimson **Conectar** button, clean **Recientes** list, and quiet bottom-right **Abrir visor web** / **Copiar enlace** actions.
- **Full CLI Preserved:** Running `blooddesk host`, `blooddesk server`, `blooddesk connect`, `blooddesk bench`, or `blooddesk info` from a terminal stays 100% headless and scriptable.

---

## Native Android Client (`145 KB`)

Built directly against Android SDK 34 + JDK 17 with **zero Gradle, zero AndroidX, zero Flutter, and zero Compose**, the signed APK weighs **`145.3 KB`** (`197×` smaller than RustDesk's `27.98 MB` APK) while delivering native GPU performance:

- **Built-in Native `Camera2` QR Scanner:** Fullscreen live viewfinder with crimson reticle, continuous autofocus, flashlight torch toggle, and stripped QR-only Apache-2.0 ZXing decoding directly from the `YUV_420_888` luma plane.
- **Clean Alphanumeric Access Codes:** Zero ugly symbols — 12-char Crockford Base32 (`XXXX XXXX XXXX`) on LAN and pure uppercase `W...` blocks on 4G/5G WAN with built-in CRC typo detection.
- **Zero-Copy Hardware H.264 + Zero-Lag Drain:** `MediaCodec("video/avc")` renders directly onto a GPU `TextureView` `Surface` with API 30+ `KEY_LOW_LATENCY`, vendor low-latency hints, and stale-frame dropping so cellular connections never accumulate playback lag.
- **Adapted Mobile Keyboard Mode:** Opening the keyboard hides the bottom bar and FAB, docking a single `46dp` translucent key strip flush above Gboard (`↓` close button on left + `Ctrl`/`Alt`/`Shift`/`Win`/`Esc`/`Tab`/arrows/`Del`/`Copy`/`Paste`/`Fn` inline swap), auto-centering the viewport on the cursor and auto-restoring on native IME dismiss.
- **Unslopped 9:16 Controls:** Calm flat Home screen, 5-item thumb-zone dock (`Vista`, `Teclado`, `Ratón/Táctil`, `Girar`, `Más`), simplified single-line bottom sheets (`Rápido / Nítido / Exacto`), pinch-to-zoom (`1×–8×`), 3-finger smooth scroll, edge scroll rail, and bidirectional clipboard sync.

---

## Zero-Install Web Viewer

Embedded straight inside `blooddesk.exe` with strict CSP / `X-Frame-Options` headers and zero third-party CDNs:

<p align="center">
  <img src="assets/web-viewer-preview.png" alt="BloodDesk Zero-Install Web Viewer" width="92%" />
</p>

- **RustDesk-Style Collapsible Floating Pill:** Full-viewport remote canvas with a minimal top-center toolbar showing live FPS, RTT `ms`, KB/s, and native Popover panels for Quality (`Rápido` / `Nítido` / `Exacto`), Shortcuts (`Ctrl+Alt+Supr`, `Win`, `Alt+Tab`, `Alt+F4`, `Ctrl+C/V`), inline Clipboard sync, and native `<dialog>` QR mobile handoff.
- **Hardware WebCodecs H.264 + Parallel `DeflateRaw` Fallback:** Uses browser `VideoDecoder` (`optimizeForLatency: true`) when available and falls back seamlessly to parallel `Promise.all` + `DecompressionStream('deflate-raw')` 64×64 dirty tiles.

---

## BloodDesk `v0.9.0` vs RustDesk `v1.5.5`

| Dimension | BloodDesk `v0.9.0` (Blood + C11) | RustDesk `v1.5.5` (Rust + Flutter) |
| :--- | :---: | :---: |
| **Windows Executable Size** | **`1.54 MiB`** (`1,620,480 B`, GUI + CLI + Server) | `25.17 MB` (`26,389,016 B` · `16.3×` larger) |
| **Android Signed APK Size** | **`145.3 KB`** (`148,811 B`, w/ built-in QR scanner) | `27.98 MB` (`29,335,738 B` · `197×` larger) |
| **Idle Memory (RSS)** | **`5.1 MiB`** CLI · **`17.7 MB`** Native GUI | `~180–350 MiB` (Flutter runtime) |
| **Video Pipeline** | **1-pass DXGI BGRA→NV12 GPU H.264** + AVX2 Tiles | Software/HW VP8/VP9/AV1/H.264 |
| **Post-Quantum Key Exchange** | **Hybrid X25519 + NIST FIPS 203 ML-KEM-768** | Classical Curve25519 |
| **Zero-Install Browser Viewer** | **Embedded in binary** (WebCodecs H.264 + Tiles) | Requires separate web client |
| **Rendezvous + Relay Server** | **1 binary** (`blooddesk server`) | 2 binaries (`hbbs` + `hbbr`) |
| **Formal State Verification** | **Exhaustive `pkg/verify` model check (29/29)** | Unit tests |
| **License** | **100% MIT Open Source** | AGPL-3.0 / Pro features |

---

## Benchmarks

All local metrics are reproducible via `./blooddesk bench`; WAN streaming metrics were measured live over Cloudflare TLS 1.3 (`wss://`) from a `3440×1440` Windows 11 host (RTX 5080 NVENC) using `BdkSelfTest --pair`:

| Workload | Result | Details |
| :--- | :---: | :--- |
| **Live 4G/5G WAN GPU H.264 (`wss://`)** | **`46–52 FPS` · `57 ms` RTT** | `212 KB/s` avg · instant `1720×720 → 3440×1440` switch |
| **1-Pass DXGI → NV12 NVENC Encode** | **`1.51 ms` (720p) · `4.46 ms` (1440p)** | Skips 20 MB RGBA copy; `0.01 ms` idle skip |
| **1080p Dirty-Tile Delta (`DeflateRaw` / `Zstd` / `Raw`)** | **`4,651` / `4,524` / `5,464 FPS`** | `575–657 B/frame` (`14,425×` compression vs raw) |
| **1440p Dirty-Tile Delta (`Zstd`)** | **`3,236 FPS`** (`309 µs` enc / `18 µs` dec) | `564 B/frame` (`26,144×` vs 14.4 MiB raw) |
| **Post-Quantum ML-KEM-768 (0 unsafe)** | **`39 µs` keygen · `38 µs` enc · `35 µs` dec** | `702 µs` full Hybrid X25519 + ML-KEM-768 KEX |
| **AES-256-GCM AEAD (64 KiB, AES-NI)** | **`4,657–5,403 MB/s`** | `24–28 µs` round-trip (`ChaCha20-Poly1305`: `3,470 MB/s`) |
| **BDK1 16-Byte Header Decode (2M frames)** | **`816 M frames/s`** | `@budget(max_heap_allocs: 0)` enforced |

---

## Architecture & Security

<p align="center">
  <img src="assets/architecture.png" alt="BloodDesk Architecture Diagram" width="95%" />
</p>

1. **1-Pass Capture & Encode (`native/platform_win32.c`, `native/h264_win32.c`, `native/platform_posix.c`):**
   - Windows maps DXGI Desktop Duplication `B8G8R8A8` straight into BT.601 NV12 + native Windows cursor compositing and feeds Media Foundation Hardware H.264 MFT (NVENC > QSV > AMF > SW) in a single pass, falling back gracefully to GDI DIB or 64×64 AVX2 tiles.
   - Linux loads `libX11.so.6` + `libXtst.so.6` dynamically via `dlopen` with zero compile-time X11 dev headers.
2. **Protocol & Post-Quantum Crypto (`src/proto.blood`, `src/pqc.blood`, `src/crypto.blood`, `src/qr.blood`):**
   - Zero-allocation 16-byte `BDK1` header, pure 0-unsafe NIST FIPS 203 **ML-KEM-768** + X25519 hybrid handshake, Ed25519 peer identity, HKDF-SHA256, AES-256-GCM / ChaCha20-Poly1305 AEAD, constant-time PIN comparison (`ct_eq_bytes`), and pure Blood ISO/IEC 18004 QR generation.
3. **Formally Verified Session Security (`src/session.blood`, `src/session_tests.blood`):**
   - Exhaustive `pkg/verify` finite model checking + conformance (`29/29` passed, `0` lint findings) proves unauthenticated or `ViewOnly` peers can never inject input, 3 bad PINs enforce `LockedOut`, and anti-replay counters never regress.

> **Pre-Alpha Security Notice:** Blood is in pre-alpha (`v0.0.24`) and its `std.crypto` primitives are unaudited. Use BloodDesk on trusted LANs, behind Tailscale/WireGuard, or over TLS (`wss://` via Cloudflare Tunnel / Caddy / Nginx). Note that `trycloudflare.com` quick tunnels expose a temporary public HTTPS endpoint gated by your 6-digit PIN and 3-attempt lockout.

---

## Build from Source

### Prerequisites
- **[Blood `v0.0.24`](https://github.com/anomalyco/blood)** + **Clang 16+** (Windows/Linux/macOS)
- **JDK 17 + Android SDK 34** *(only for building `blooddesk-android.apk`)*

```bash
git clone https://github.com/Dafenxz0/blooddesk.git
cd blooddesk

# Verify types, 0 lint findings, and all 29 tests + formal model checks
blood check && blood lint && blood test

# Build native executable (Windows GUI+CLI or Linux CLI)
blood build -o blooddesk

# Run reproducible benchmarks or launch the host / server
./blooddesk bench
./blooddesk host --port 21118 --fps 60
./blooddesk server --port 21116
```

```powershell
# Build & sign the 145 KB Android APK (strips ZXing Core down to QR-only classes)
powershell -ExecutionPolicy Bypass -File android/build.ps1

# Start a zero-config 4G/5G WAN TLS 1.3 host
powershell -ExecutionPolicy Bypass -File blooddesk-wan.ps1 -Port 21118 -Fps 60
```

### Project Layout

```text
blooddesk/
├── package.blood                  # Blood manifest & Win32/POSIX FFI link configuration
├── blooddesk-wan.ps1              # Zero-config 4G/5G Cloudflare TLS 1.3 tunnel launcher
├── native/
│   ├── gui_win32.c                # Native Win32 C11 darkroom Desktop GUI (17.7 MB RAM)
│   ├── h264_win32.c               # 1-pass DXGI BGRA->NV12 + Media Foundation GPU H.264 MFT
│   ├── platform_win32.c           # DXGI Desktop Duplication + GDI DIB fallback + SendInput
│   ├── bd_jpeg.c                  # Zero-dependency baseline JPEG dirty-rect fallback encoder
│   └── platform_posix.c           # Linux runtime dlopen(libX11 + libXtst) backend
├── src/
│   ├── main.blood                 # Entry point: native GUI (default/`ui`) & full CLI
│   ├── net.blood                  # Pipelined 60 FPS WebSocket host + unified hbbs/hbbr server
│   ├── web.blood                  # Embedded RustDesk-style Web Viewer (WebCodecs H.264 + Tiles)
│   ├── qr.blood                   # Pure Blood ISO/IEC 18004 QR + alphanumeric LAN/WAN codes
│   ├── codec.blood                # 64x64 AVX2 memcmp dirty-tile codec + adaptive QoS
│   ├── pqc.blood / crypto.blood   # NIST FIPS 203 ML-KEM-768, X25519, Ed25519, AES-GCM, ChaCha20
│   ├── proto.blood / session.blood# Zero-alloc BDK1 wire framing + verified state machine
│   └── *_tests.blood / bench.blood# 29 tests, pkg/verify proofs, std.sim.NetEnv & benchmarks
├── android/                       # 145 KB signed native APK (Camera2 QR, GPU H.264, 9:16 UI)
├── promo-hyperframes/             # 1080p60 launch film project (HyperFrames + GSAP + original OST)
└── assets/                        # Official branding, Windows GUI & Web screenshots, promo film
```

---

## Release History

- **`v0.9.1`** — Simplified, zero-slop Native Windows Desktop GUI (`860×560`, `1.54 MiB`, `17.4 MB` RAM), Internet 4G/5G always ON by default (no toggle, auto-downloads `cloudflared` if missing, raw UDP `1.1.1.1` DNS verification so scanned QR connects on the first try), automatic free-port selection, and compact space-free QR URIs.
- **`v0.9.0`** — Native Windows Desktop GUI, built-in Android `Camera2` QR scanner (`145.3 KB` APK), clean pure-alphanumeric LAN & WAN pairing codes, 1-pass DXGI BGRA→NV12 GPU H.264 + Android stale-frame drop, adapted single-row mobile keyboard bar, unslopped Android Home/sheets, and RustDesk-style collapsible Web Viewer.
- **`v0.8.0`** — Hardware Media Foundation GPU H.264 NVENC/AMF/QSV encoder (`1.51 ms`) + Android zero-copy `MediaCodec` `TextureView` (`52 FPS` over 4G TLS 1.3), full-width 9:16 bottom sheets, giant cursor removed, and 1080p60 HyperFrames launch film.
- **`v0.4.0`** — Zero-config 4G/5G WAN over TLS 1.3 (`wss://`), DXGI dirty-rect capture, live `4G / HD / RAW` quality switcher, and trackpad/touch mobile controls.
- **`v0.3.0`** — Pure 0-unsafe NIST FIPS 203 **ML-KEM-768 + X25519** PQC, AVX2 `5,464 FPS` dirty-tile codec, Linux `dlopen` X11 backend, and ISO/IEC 18004 QR pairing.
- **`v0.1.0 – v0.2.0`** — Initial BDK1 protocol, formal `pkg/verify` proofs, unified `hbbs+hbbr` server, zero-install browser viewer, and first native Android APK.

---

## License

MIT © [Dafenxz0](https://github.com/Dafenxz0) · QR decoding on Android uses Apache-2.0 [ZXing Core](https://github.com/zxing/zxing) (stripped to QR-only classes).
