<p align="center">
  <img src="assets/hero-banner.png" alt="BloodDesk — Zero-Install Remote Desktop in Blood" width="100%" />
</p>

<p align="center">
  <img src="assets/logo.png" alt="BloodDesk Logo" width="84" />
</p>

<h1 align="center">BloodDesk</h1>

<p align="center">
  <strong>Ultra-fast, memory-safe portable remote desktop engine, native <code>28.5 KB</code> Android APK, unified Rendezvous/Relay server, and zero-install browser viewer written in <a href="https://blood-lang.org">Blood</a>.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/language-Blood_v0.0.24-e11d48?style=for-the-badge" alt="Blood v0.0.24" />
  <img src="https://img.shields.io/badge/portable_exe-1.2_MB-10b981?style=for-the-badge" alt="1.2 MB Portable Binary" />
  <img src="https://img.shields.io/badge/android_apk-28.5_KB-d9143a?style=for-the-badge" alt="28.5 KB Native Android APK" />
  <img src="https://img.shields.io/badge/idle_RAM-5.4_MiB-0ea5e9?style=for-the-badge" alt="5.4 MiB Startup RSS" />
  <img src="https://img.shields.io/badge/core_unsafe-0_lines-8b5cf6?style=for-the-badge" alt="Zero Unsafe Core" />
  <img src="https://img.shields.io/badge/verify-Model_Checked-f59e0b?style=for-the-badge" alt="Formally Model Checked" />
</p>

---

**BloodDesk** reimagines **AnyDesk** and **RustDesk** from first principles in **Blood** — no Electron, no Flutter runtime, no Garbage Collector, no lifetimes, and **zero `unsafe` in Blood core**.

A single **`1.2 MB`** native executable includes:
- **Live Desktop Host** with persistent zero-OS-alloc Win32 screen capture, `SendInput` mouse/keyboard injection, and clipboard sync.
- **Zero-Install Browser Viewer** embedded straight into the binary: open `http://<host>:21118` on Windows, macOS, Linux, iPad, or phone and control the desktop live over RFC 6455 WebSockets with **zero external JS libraries** (decoded natively via `DecompressionStream('deflate-raw')`).
- **64×64 Dirty-Tile Differential Codec** combining 4-byte solid-tile RLE (`4,096×` compression on flat UI regions), browser-native raw DEFLATE, and native peer-to-peer Zstandard with pre-allocated reusable scratch buffers.
- **Unified Rendezvous + Relay Server** replacing both RustDesk's `hbbs` and `hbbr` in a single binary with 9-digit Device IDs (`530 230 630`).
- **Formally Model-Checked Session Security** verified exhaustively across all reachable states using Blood's built-in `pkg/verify` model checker and property-based shrinker.

---

## Why BloodDesk?

| Dimension | BloodDesk (Blood) | RustDesk (Rust + Flutter) | AnyDesk (C++ Proprietary) |
| :--- | :---: | :---: | :---: |
| **Executable Size** | **~1.2 MB** portable + **28.5 KB** Android APK | ~35–60 MB | ~15–20 MB |
| **Idle Memory (RSS)** | **5.4 MiB** | ~180–350 MiB | ~80–150 MiB |
| **Viewer Install Required** | **No** (embedded HTML5 PWA + native **28.5 KB APK**) | Yes (Desktop/Mobile app) | Yes (Desktop/Mobile app) |
| **Rendezvous + Relay Server** | **1 unified binary** (`blooddesk server`) | 2 binaries (`hbbs` + `hbbr`) | Proprietary cloud |
| **Core Memory Safety** | **0 `unsafe` in Blood core** | Rust + C/C++/Dart FFI | Unmanaged C++ |
| **Formal State Verification** | **Exhaustive `pkg/verify` model check** | Unit tests | Closed source |
| **Self-Hosting & Licensing** | **100% MIT Open Source** | AGPL / Pro paywall | Commercial nag screens |

---

## Zero-Install Browser Viewer

Start `blooddesk host` and open the URL from any browser on your LAN — no client app, no CDN, no account, no commercial-use popups:

<p align="center">
  <img src="assets/web-viewer-preview.png" alt="BloodDesk Zero-Install Web Viewer" width="100%" />
</p>

- **Real-time telemetry HUD:** live FPS, measured RTT `ms`, KB/s bandwidth, dirty tile count, Clipboard push, `Fit / 1:1`, `Control / View only`, mobile `Keys`, and Fullscreen mode.
- **Parallel native browser decompression:** dirty 64×64 tiles decompress concurrently via `Promise.all` + `DecompressionStream('deflate-raw')` onto an HTML5 `<canvas>` with zero third-party scripts and hardened CSP / `X-Frame-Options` headers.
- **Constant-time PIN authentication & brute-force lockout:** `ct_eq_bytes` prevents timing side-channels, and 3 consecutive invalid PINs transition the verified session state machine to `LockedOut`.

---

## Native Android Client (`28.5 KB` Signed APK)

BloodDesk ships a zero-dependency native Android client in [`android/`](android/) — **no AndroidX, no Flutter, no Compose, no OkHttp** — compiling directly with Android SDK `aapt2` + `d8` + `apksigner` into a **`28.5 KB`** APK (`>1,200×` smaller than RustDesk's ~35 MB APK):

- **Direct `TCP_NODELAY` WebSocket + BDK1 binary transport** with live RTT `ms` ping/pong telemetry.
- **Native C `zlib` (`Inflater(true)`) + tile-granular dirty-rect GPU blitting** onto `SurfaceView` (`139 µs` live `3440×1440` delta decode).
- **Direct touch gestures:** 1-finger drag = cursor move, tap = left-click, long-press (haptic) or `R-Click` button = right-click, 2-finger vertical drag = scroll, `Keys` = soft keyboard.

```powershell
# Build & sign blooddesk-android.apk locally (Android SDK 34 + JDK 17)
powershell -ExecutionPolicy Bypass -File android/build.ps1
```

---

## Measured Performance Benchmarks

Every metric below was measured directly on Windows 11 x86-64 using Blood `v0.0.24` (`blood build -o blooddesk.exe`) and is **100% reproducible** by running `blooddesk bench` on your own machine:

| Workload | Encode | Decode | Throughput / FPS | Wire Size / Metric |
| :--- | :---: | :---: | :---: | :--- |
| **1080p Desktop Editing (Zstd · Native P2P)** | `1.70 ms` | `15 µs` | **~587 FPS** | `575 B/frame` (`14,425×` vs raw 8.1 MiB) |
| **1080p Desktop Editing (DeflateRaw · Browser)** | `1.72 ms` | `13 µs` | **~582 FPS** | `657 B/frame` (`12,624×` vs raw) |
| **1080p Heavy Scroll (~25% complex dirty tiles · DeflateRaw)** | `3.79 ms` | `1.41 ms` | **~263 FPS** | `144/510` dirty tiles (`10×` reduction) |
| **1080p Heavy Scroll (~25% complex dirty tiles · Zstd)** | `5.82 ms` | `1.21 ms` | **~171 FPS** | `144/510` dirty tiles (`10×` reduction) |
| **1440p Desktop Editing (Zstd · Native P2P)** | `2.92 ms` | `15 µs` | **~341 FPS** | `564 B/frame` (`26,144×` vs raw 14.4 MiB) |
| **ChaCha20-Poly1305 E2EE (Seal + Open 64 KiB)** | — | — | **~3,787 MB/s** | `34 µs` round-trip per 64 KiB frame |
| **BDK1 16-Byte Wire Header Decode (2M frames)** | — | — | **~747 M frames/s** | **`heap_allocs_delta = 0`** |
| **Live OS Monitor Capture (`3440×1440` Ultrawide)** | `18 ms` | — | **~55 FPS** | Real 5-megapixel Win32 persistent DIB |
| **Idle Startup Memory / Binary Footprint** | — | — | **5.4 MiB RSS** | **`1.20 MiB` (`1,226 KB`) single `.exe`** |

```text
Run it yourself:
$ ./blooddesk.exe bench
```

---

## Architecture

<p align="center">
  <img src="assets/architecture.png" alt="BloodDesk Architecture" width="100%" />
</p>

### Pipeline Breakdown

1. **Typed-Effect Platform Abstraction (`src/platform.blood` + `native/platform_win32.c`):**
   - `service DeskPlatform` decouples screen capture, mouse/keyboard injection, and clipboard access from OS APIs.
   - `DeskPlatform.Live` calls a compact, dependency-free C11 Win32 shim (`user32` + `gdi32`) with a persistent top-down DIB section (zero per-frame OS handle allocations).
   - Synthetic desktop rendering enables deterministic cross-platform tests and benchmarks on Linux, macOS, and CI.
2. **64×64 Dirty-Tile Differential Codec (`src/codec.blood`):**
   - Word-wise 64-bit FNV-1a tile fingerprinting skips unchanged regions completely (`0` dirty tiles = `8` bytes on the wire).
   - Uniform UI backgrounds hit the **4-byte `TileEncoding.Solid` fast path** (`16,384 B → 4 B`).
   - Complex dirty tiles compress into pre-allocated scratch buffers via **Zstd** (native peers) or **raw DEFLATE** (zero-install browsers), automatically falling back to `Raw` when incompressible.
   - Adaptive `QosController` smooths frame/RTT latency with EWMA and scales FPS cleanly between `15–120 FPS`.
3. **BDK1 Binary Protocol & E2EE Framing (`src/proto.blood`, `src/crypto.blood`):**
   - 16-byte aligned header (`BDK1` magic + packet kind + flags + sequence + payload length) verified with `@budget(max_heap_allocs: 0)`.
   - HKDF-SHA256 directional key derivation (`c2h` / `h2c`), Ed25519 peer identity signatures, and ChaCha20-Poly1305 AEAD with strict monotonic anti-replay sequences.
4. **Unified Rendezvous + Relay Server (`src/session.blood`, `src/net.blood`):**
   - Single-process replacement for `hbbs` + `hbbr`: 9-digit Device ID registration, heartbeat TTL eviction, peer lookup, and one-time relay ticket allocation — tested deterministically in memory using Blood's `std.sim.NetEnv`.

---

## Quickstart

### Prerequisites
- **[Blood `v0.0.24`](https://github.com/anomalyco/blood)** (`install.ps1` on Windows or `install.sh` on macOS/Linux)
- **Clang 16+** (`winget install LLVM.LLVM` on Windows, Xcode CLT on macOS, or `clang` on Linux)

### Build, Verify & Run

```bash
git clone https://github.com/Dafenxz0/blooddesk.git
cd blooddesk

# 1. Type-check, lint (0 warnings), and run all 20 tests + formal model checker
blood check
blood lint
blood test

# 2. Build the single ~1.2 MB native binary
blood build -o blooddesk

# 3. Run the reproducible benchmark suite on your machine
./blooddesk bench

# 4. Start the live desktop host + embedded zero-install browser viewer
./blooddesk host --port 21118 --pin 482917 --fps 60
# -> Open http://127.0.0.1:21118 in any browser!
```

### Other Commands

```bash
# Show generated 9-digit Device ID, Ed25519 public key, and detected monitor
./blooddesk info

# Run the unified Rendezvous + Relay server (hbbs + hbbr in one binary)
./blooddesk server --port 21116

# Resolve a 9-digit Device ID against a BloodDesk Rendezvous server
./blooddesk connect --id "530 230 630" --server 127.0.0.1:21116
```

---

## Formal Verification & Testing

BloodDesk leverages Blood's first-class verification ecosystem (`pkg/verify` + `std.sim.NetEnv` + `@budget`):

- **Exhaustive Finite Model Checking (`src/session_tests.blood`):** `verify.spec.explore` + `verify.spec.conform` prove across every reachable state that:
  1. Unconnected sessions can **never** hold `ViewOnly` or `FullControl` privileges.
  2. Unauthenticated or `ViewOnly` sessions can **never** inject mouse/keyboard/clipboard events.
  3. 3 failed authentication attempts strictly enforce `LockedOut`.
  4. Sequence numbers can **never** regress (anti-replay).
- **Property-Based Testing with Shrinking (`src/proto_tests.blood`, `src/codec_tests.blood`):** verifies bit-exact pixel round-trips and wire serialization across randomized inputs.
- **Zero-Allocation Hot-Path Gate (`src/proto_tests.blood`):** enforces `@budget(max_heap_allocs: 0)` on `decode_header`.
- **In-Memory Deterministic Networking (`src/net_tests.blood`):** tests full BDK1 packet framing over `std.sim.NetEnv` virtual sockets without touching OS ports.

> **Security & Pre-Alpha Notice:** Blood is currently in early pre-alpha (`v0.0.24`), and its standard library cryptography primitives (`std.crypto`) are explicitly unaudited. Use BloodDesk on trusted LANs, over WireGuard/Tailscale, or behind an audited TLS reverse proxy (Caddy/Nginx) until Blood reaches 1.0 cryptographic audits.

---

## Project Structure

```text
blooddesk/
├── package.blood              # Blood manifest, FFI link targets, verify test dep
├── native/
│   ├── platform_win32.c       # Zero-dep Win32 persistent DIB capture + SendInput + Clipboard
│   └── platform_posix.c       # Cross-platform POSIX build shim
├── src/
│   ├── main.blood             # CLI entry point (host, server, connect, bench, info)
│   ├── proto.blood            # BDK1 16-byte wire protocol & 9-digit Device ID codec
│   ├── crypto.blood           # Ed25519 identity, HKDF-SHA256, ChaCha20-Poly1305 AEAD
│   ├── codec.blood            # 64x64 dirty-tile differential codec + adaptive QoS
│   ├── session.blood          # Verified session security state machine & hbbs+hbbr directory
│   ├── web.blood              # RFC 6455 WebSocket engine + zero-install HTML5 Canvas viewer
│   ├── net.blood              # TCP rendezvous/relay server & live streaming host loop
│   ├── platform.blood         # DeskPlatform typed-effect service + Win32 & Synthetic layers
│   ├── bench.blood            # Reproducible 1080p/1440p, AEAD, wire & live capture benchmarks
│   └── *_tests.blood          # 20 unit, property, simulated-net, and formal model-check tests
└── assets/                    # Hero banner, architecture diagram & viewer showcase
```

---

## Roadmap

- [x] `v0.1.0` — BDK1 wire protocol, 64×64 dirty-tile codec (`Solid` + `Zstd` + `DeflateRaw`), ChaCha20-Poly1305 AEAD, formal `pkg/verify` model checking, Win32 capture/input/clipboard, unified `hbbs+hbbr` server, zero-install browser viewer, reproducible benchmarks.
- [ ] `v0.2.0` — DXGI Desktop Duplication GPU capture on Windows + PipeWire/ScreenCaptureKit backends on Linux & macOS.
- [ ] `v0.3.0` — Direct UDP NAT hole-punching & QUIC transport multiplexing (`pkg/quic`) with live audio streaming.
- [ ] `v0.4.0` — Native GPU desktop viewer built with Blood's `pkg/ui` + full drag-and-drop chunked file transfers.

---

## License

MIT © [Dafenxz0](https://github.com/Dafenxz0)
