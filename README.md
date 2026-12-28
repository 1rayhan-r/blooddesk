<p align="center">
  <img src="assets/blood-header.gif" alt="BloodDesk — Remote desktop, rewritten in Blood" width="100%" />
</p>

<p align="center">
  <strong>Zero-bloat, 120 FPS GPU-accelerated, post-quantum remote desktop written in <a href="https://blood-lang.org">Blood</a>.</strong><br/>
  No Electron. No Flutter. No accounts. Windows, Linux &amp; Android in <strong>8 languages</strong> — over LAN, Tailscale P2P, or automatic 4G/5G.
</p>

<p align="center">
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v1.0.0/blooddesk-windows-x86_64.exe"><img src="https://img.shields.io/badge/Windows-1.58_MiB-d9143a?style=for-the-badge" alt="Download Windows" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v1.0.0/blooddesk-linux-x86_64"><img src="https://img.shields.io/badge/Linux_x86__64-MIT--SHM-111319?style=for-the-badge" alt="Download Linux" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v1.0.0/blooddesk-android.apk"><img src="https://img.shields.io/badge/Android_APK-157_KB-111319?style=for-the-badge" alt="Download Android APK" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v1.0.0/blooddesk-promo.mp4"><img src="https://img.shields.io/badge/Launch_Film-1080p60-111319?style=for-the-badge" alt="Watch Launch Film" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/tag/v1.0.0"><img src="https://img.shields.io/badge/Release-v1.0.0-111319?style=for-the-badge" alt="Release v1.0.0" /></a>
</p>

<p align="center">
  <img src="assets/blood-divider.gif" alt="" width="100%" />
</p>

## Quick Start

| 1. Open on Windows or Linux | 2. Scan on Android | 3. Play &amp; Work Anywhere |
| :--- | :--- | :--- |
| Run [`blooddesk-windows-x86_64.exe`](https://github.com/Dafenxz0/blooddesk/releases/download/v1.0.0/blooddesk-windows-x86_64.exe) or [`blooddesk-linux-x86_64`](https://github.com/Dafenxz0/blooddesk/releases/download/v1.0.0/blooddesk-linux-x86_64). Permanent 9-digit ID, Tailscale P2P detection &amp; automatic 4G/5G QR ready in `<1s`. | Install [`blooddesk-android.apk`](https://github.com/Dafenxz0/blooddesk/releases/download/v1.0.0/blooddesk-android.apk) and scan the QR (built-in `Camera2` scanner) or log in with your **unattended persistent password**. | 100% edge-to-edge fullscreen in landscape, **CS:GO-style radial wheel**, holdable **WoW / FPS WASD pad** with real hardware scancodes, up to **120 FPS** GPU H.264. |

<p align="center">
  <img src="assets/blood-showcase.jpg" alt="BloodDesk — Desktop & Android" width="100%" />
</p>

- **Windows (`1.58 MiB` · `17.7 MB` RAM) &amp; Linux (`MIT-SHM`):** Pure Win32 darkroom GUI with optical QR reticle, **AnyDesk-style persistent unattended password** (salted SHA-256) + 1-click Auto-Start with Windows, **60 / 120 FPS** switch, auto **Tailscale P2P** + 4G/5G tunnel, and zero-dependency `dlopen` Linux X11 MIT-SHM + XTest host.
- **Native Android (`157 KB`) — Built for Real Touch &amp; Gaming:** Zero bottom-bar crop in landscape, **CS:GO 6-wedge radial command wheel** (tap or press-hold-flick from the draggable Blood Orb), multi-touch holdable **WASD + Space + L/R camera pad** for WoW/games, real hardware scancodes (`KEYEVENTF_SCANCODE`), and 2-finger / long-press right-click.
- **8 Languages Everywhere:** Auto-detected &amp; switchable in Windows, Android, and Web Viewer — **ES, EN, FR, DE, PT, IT, JA, ZH**.

<p align="center">
  <img src="assets/blood-divider.gif" alt="" width="100%" />
</p>

## BloodDesk vs TailRemote vs RustDesk

| Metric | BloodDesk `v1.0.0` | TailRemote `v2.5.1` | RustDesk `v1.5.5` |
| :--- | :---: | :---: | :---: |
| **Windows Executable** | **`1.58 MiB`** *(GUI + CLI + Web + Server)* | `~0.53 MiB` *(Host only)* | `25.17 MB` |
| **Linux Native Binary** | **Yes** *(X11 MIT-SHM + XTest)* | Yes *(Wayland)* | Yes |
| **Android Signed APK** | **`157 KB`** *(QR + CS:GO Wheel + WASD)* | None *(browser only)* | `27.98 MB` |
| **Idle Memory (RSS)** | **`5.1 MiB`** CLI · **`17.7 MB`** GUI | Ultra-low | `~180–350 MiB` |
| **Networking** | **LAN + Tailscale P2P + Auto 4G/5G** | LAN / Tailscale only *(VPN req.)* | Relay (`hbbs`+`hbbr`) |
| **Max Frame Rate** | **`120 FPS`** *(1-pass DXGI→NV12 GPU)* | `120 FPS` *(HEVC/H.264)* | `60 FPS` |
| **Unattended Access** | **Persistent ID + Salted SHA-256 Pass** | Manual / Tailscale ACL | Persistent ID + Pass |
| **Gaming Input (WoW/FPS)** | **HW Scancodes + Holdable WASD Pad** | Desktop mouse/key | Standard VK |
| **Languages** | **8 languages** *(ES/EN/FR/DE/PT/IT/JA/ZH)* | English | Multi-language |
| **Core Safety &amp; Crypto** | **Blood `0 unsafe` · ML-KEM-768 PQC · 30/30** | C/C++ · DTLS-SRTP | Rust/Flutter · Curve25519 |

---

<details>
<summary><strong>Benchmarks</strong> — Live 4G/5G WAN &amp; reproducible <code>blooddesk bench</code></summary>

<br/>

| Workload | Measured Result | Notes |
| :--- | :---: | :--- |
| **Live 4G/5G WAN GPU H.264 (`wss://`)** | **`46–52 FPS` · `57 ms` RTT** | `212–381 KB/s` · `1720×720 → 3440×1440` native |
| **1-Pass DXGI → NV12 NVENC (Zero extra copy)** | **`1.51 ms` (720p) · `4.46 ms` (1440p)** | Branchless BT.601 NV12 directly into MFT buffer · `0.01 ms` idle skip |
| **1080p Dirty-Tile Delta (`Raw` / `DeflateRaw` / `Zstd`)** | **`5,464` / `4,651` / `4,524 FPS`** | `575–657 B/frame` (`14,425×` vs raw) |
| **Post-Quantum ML-KEM-768 (`0 unsafe`)** | **`39 µs` keygen · `38 µs` enc · `35 µs` dec** | `702 µs` full Hybrid X25519 + ML-KEM-768 KEX |
| **AES-256-GCM AEAD (64 KiB, AES-NI)** | **`4,657–5,403 MB/s`** | `ChaCha20-Poly1305`: `3,470 MB/s` |
| **BDK1 16B Wire Header Decode (2M frames)** | **`816 M frames/s`** | `@budget(max_heap_allocs: 0)` |

</details>

<details>
<summary><strong>CLI &amp; Unattended Usage</strong> — Windows &amp; Linux Terminal</summary>

<br/>

```bash
# Start live 120 FPS host with persistent ID + permanent unattended password
./blooddesk host --fps 120 --password "YourPermanentPassword"

# Start unified Rendezvous + Relay server (replaces hbbs + hbbr)
./blooddesk server --port 21116

# Show permanent 9-digit Device ID, Ed25519 fingerprint & capture backend
./blooddesk info

# Run reproducible benchmarks
./blooddesk bench
```

</details>

<details>
<summary><strong>Build from Source</strong> — Blood <code>v0.0.24+</code>, Clang 16+ &amp; Android SDK 34</summary>

<br/>

```bash
git clone https://github.com/Dafenxz0/blooddesk.git
cd blooddesk

# Verify types, 0 lint findings, and all 30 tests + formal proofs
blood check && blood lint && blood test

# Build native executable (Windows GUI+CLI or Linux MIT-SHM CLI)
blood build -o blooddesk
```

```powershell
# Build & sign the 157 KB Android APK
powershell -ExecutionPolicy Bypass -File android/build.ps1
```

</details>

<details>
<summary><strong>Architecture &amp; Formal Verification</strong> — Pipeline &amp; <code>pkg/verify</code> proofs</summary>

<br/>

- **Windows Capture &amp; Encode:** Zero-extra-copy 1-pass DXGI Desktop Duplication BGRA → branchless NV12 directly into `IMFMediaBuffer` → Media Foundation GPU H.264 MFT (`CODECAPI_AVEncCommonQualityVsSpeed=0`, `1` ref frame, `120 FPS`), with GDI DIB &amp; 64×64 AVX2 tile fallbacks; PS/2 hardware scancode injection (`MapVirtualKeyW` + `KEYEVENTF_SCANCODE`).
- **Linux Capture &amp; Input:** Zero-header runtime `dlopen` X11 **MIT-SHM (`libXext.so.6`)** with 64-bit SWAR swizzle + automatic `XGetImage` fallback + full XTest keyboard/mouse injection.
- **Formally Verified Session State Machine (`src/session_tests.blood`):** Exhaustive `pkg/verify` model checking proves unauthenticated or `ViewOnly` peers can never inject input, 3 invalid auth attempts enforce `LockedOut`, and anti-replay counters never regress (`30/30` passed, `0` lint findings).

</details>

<br/>

<p align="center">
  <sub>Blood <code>v0.0.24</code> is pre-alpha with unaudited crypto — use over trusted networks or TLS. MIT © <a href="https://github.com/Dafenxz0">Dafenxz0</a> · QR decode via Apache-2.0 <a href="https://github.com/zxing/zxing">ZXing Core</a>.</sub>
</p>
