<p align="center">
  <img src="assets/blood-header.gif" alt="BloodDesk — Native Remote Desktop written in Blood" width="100%" />
</p>

<p align="center">
  <strong>Zero-bloat, GPU-accelerated, post-quantum remote desktop written in <a href="https://blood-lang.org">Blood</a>.</strong><br/>
  No Electron. No Flutter. No accounts. Open, scan the QR, control your PC at 60 FPS over Wi-Fi or 4G/5G.
</p>

<p align="center">
  <a href="https://github.com/Dafenxz0/blooddesk/releases/tag/v0.9.1"><img src="https://img.shields.io/badge/Download-v0.9.1-d9143a?style=for-the-badge" alt="Download v0.9.1" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v0.9.1/blooddesk-windows-x86_64.exe"><img src="https://img.shields.io/badge/Windows_GUI_+_CLI-1.54_MiB-111319?style=for-the-badge" alt="Windows 1.54 MiB" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v0.9.1/blooddesk-android.apk"><img src="https://img.shields.io/badge/Android_APK-145_KB-111319?style=for-the-badge" alt="Android 145 KB" /></a>
  <img src="https://img.shields.io/badge/pkg%2Fverify-29%2F29_Proved-111319?style=for-the-badge" alt="29/29 Proved" />
</p>

<p align="center">
  <img src="assets/blood-divider.gif" alt="" width="100%" />
</p>

## Downloads

| Platform | Binary | Size | What's inside |
| :--- | :--- | :---: | :--- |
| **Windows 10/11** | [`blooddesk-windows-x86_64.exe`](https://github.com/Dafenxz0/blooddesk/releases/download/v0.9.1/blooddesk-windows-x86_64.exe) | **`1.54 MiB`** | Native Win32 GUI (`17.4 MB` RAM) + 4G/Internet ON by default + full CLI |
| **Android 7.0+** | [`blooddesk-android.apk`](https://github.com/Dafenxz0/blooddesk/releases/download/v0.9.1/blooddesk-android.apk) | **`145.3 KB`** | Built-in `Camera2` QR scanner + zero-copy GPU `MediaCodec` H.264 |
| **Launch Film** | [`blooddesk-promo.mp4`](https://github.com/Dafenxz0/blooddesk/releases/download/v0.9.1/blooddesk-promo.mp4) | **`11.1 MB`** | 24s 1080p60 showcase film |

1. **PC:** Double-click `blooddesk-windows-x86_64.exe` — your QR appears in `<1s` and goes online over 4G/5G automatically.
2. **Phone:** Install `blooddesk-android.apk` and tap **Escanear QR** (or paste the alphanumeric access code).
3. **Browser:** Click **Abrir visor web** from any device — zero install.

---

## Interface

<p align="center">
  <img src="assets/blood-showcase.jpg" alt="BloodDesk — Desktop & Android in Darkroom Cinema" width="100%" />
</p>

<table>
  <tr>
    <td width="50%" align="center">
      <img src="assets/windows-gui-preview.png" alt="BloodDesk Native Windows GUI" width="100%" /><br/>
      <sub><strong>Native Windows GUI</strong> · Pure Win32 C11 · <code>17.4 MB</code> RAM · Always-on 4G QR</sub>
    </td>
    <td width="50%" align="center">
      <img src="assets/web-viewer-preview.png" alt="BloodDesk Zero-Install Web Viewer" width="100%" /><br/>
      <sub><strong>Zero-Install Web Viewer</strong> · Collapsible pill · WebCodecs H.264 &amp; DeflateRaw</sub>
    </td>
  </tr>
</table>

| Native Desktop (`1.54 MiB`) | Native Android (`145 KB`) | Engine & Security |
| :--- | :--- | :--- |
| Pure Win32 C11 darkroom UI, custom icon, instant free-port QR, and full CLI (`host`, `server`, `bench`). Linux supported via runtime `dlopen` X11 + XTest. | Built-in `Camera2` QR scanner + torch, zero-copy `MediaCodec` with stale-frame drop, single-row `46dp` keyboard strip flush above Gboard, pinch-zoom `1×–8×`. | 1-pass **DXGI BGRA→NV12 GPU H.264** (`1.51 ms`), AVX2 dirty tiles (`5,464 FPS`), **NIST FIPS 203 ML-KEM-768** + X25519, `0 unsafe` in Blood core. |

<p align="center">
  <img src="assets/blood-divider.gif" alt="" width="100%" />
</p>

## BloodDesk vs RustDesk

| Metric | BloodDesk `v0.9.1` | RustDesk `v1.5.5` | Difference |
| :--- | :---: | :---: | :---: |
| **Windows Executable** | **`1.54 MiB`** (`1.61 MB`) | `25.17 MB` | **`16.3×` smaller** |
| **Android Signed APK** | **`145.3 KB`** *(incl. QR scanner)* | `27.98 MB` | **`197×` smaller** |
| **Idle Memory (RSS)** | **`5.1 MiB`** CLI · **`17.4 MB`** GUI | `~180–350 MiB` | **`~15×` lighter** |
| **Zero-Install Web Client** | **Embedded in binary** | Separate deployment | **1 binary** |
| **Rendezvous + Relay** | **1 binary** (`blooddesk server`) | 2 binaries (`hbbs` + `hbbr`) | **Unified** |
| **Post-Quantum KEX** | **Hybrid X25519 + ML-KEM-768** | Classical Curve25519 | **FIPS 203** |
| **Formal Verification** | **`pkg/verify` model check (29/29)** | Unit tests | **Proved** |

---

<details>
<summary><strong>Measured Benchmarks</strong> — Live 4G/5G WAN &amp; reproducible <code>blooddesk bench</code></summary>

<br/>

| Workload | Measured Result | Notes |
| :--- | :---: | :--- |
| **Live 4G/5G WAN GPU H.264 (`wss://`)** | **`46–52 FPS` · `57 ms` RTT** | `212–381 KB/s` · live `1720×720 → 3440×1440` switch |
| **1-Pass DXGI → NV12 NVENC** | **`1.51 ms` (720p) · `4.46 ms` (1440p)** | Zero 20 MB RGBA copy · `0.01 ms` idle skip |
| **1080p Dirty-Tile Delta (`Raw` / `DeflateRaw` / `Zstd`)** | **`5,464` / `4,651` / `4,524 FPS`** | `575–657 B/frame` (`14,425×` vs raw) |
| **Post-Quantum ML-KEM-768 (0 unsafe)** | **`39 µs` keygen · `38 µs` enc · `35 µs` dec** | `702 µs` full Hybrid X25519 + ML-KEM-768 KEX |
| **AES-256-GCM AEAD (64 KiB, AES-NI)** | **`4,657–5,403 MB/s`** | `ChaCha20-Poly1305`: `3,470 MB/s` |
| **BDK1 16B Wire Header Decode (2M frames)** | **`816 M frames/s`** | `@budget(max_heap_allocs: 0)` enforced |

</details>

<details>
<summary><strong>Architecture &amp; Formal Verification</strong> — Pipeline diagram &amp; <code>pkg/verify</code> proofs</summary>

<br/>

<p align="center">
  <img src="assets/architecture.png" alt="BloodDesk Architecture" width="94%" />
</p>

- **Capture &amp; Video:** Direct 1-pass DXGI Desktop Duplication BGRA → NV12 + native Windows cursor → Media Foundation GPU H.264 MFT (NVENC / QSV / AMF), with automatic GDI DIB &amp; 64×64 AVX2 tile fallbacks.
- **Formally Verified Security (`src/session_tests.blood`):** Exhaustive `pkg/verify` model checking proves unauthenticated or `ViewOnly` peers can never inject input, 3 invalid PINs enforce `LockedOut`, and anti-replay counters never regress (`29/29` passed, `0` lint findings).

</details>

<details>
<summary><strong>Build from Source</strong> — Blood <code>v0.0.24</code>, Clang 16+ &amp; Android SDK 34</summary>

<br/>

```bash
git clone https://github.com/Dafenxz0/blooddesk.git
cd blooddesk

# Verify types, 0 lint findings, and all 29 tests + formal proofs
blood check && blood lint && blood test

# Build native executable (Windows GUI+CLI or Linux CLI)
blood build -o blooddesk

# CLI usage
./blooddesk bench
./blooddesk host --port 21118 --fps 60
./blooddesk server --port 21116
```

```powershell
# Build & sign the 145 KB Android APK (strips Apache-2.0 ZXing Core to QR-only classes)
powershell -ExecutionPolicy Bypass -File android/build.ps1
```

</details>

<details>
<summary><strong>Release History</strong> — <code>v0.1.0</code> → <code>v0.9.1</code></summary>

<br/>

- **`v0.9.1`** — Simplified zero-slop Native Windows GUI (`860×560`, `17.4 MB` RAM), 4G/Internet ON by default, automatic free-port selection, compact QR URIs, and UDP `1.1.1.1` DNS verification.
- **`v0.9.0`** — Built-in Android `Camera2` QR scanner (`145.3 KB` APK), clean alphanumeric access codes, 1-pass DXGI→NV12 GPU H.264, stale-frame drop, single-row `46dp` mobile keyboard bar, and collapsible Web Viewer.
- **`v0.8.0`** — Hardware GPU H.264 NVENC/AMF/QSV + Android zero-copy `MediaCodec`, 9:16 bottom sheets, and 1080p60 HyperFrames launch film.
- **`v0.1.0 – v0.4.0`** — BDK1 protocol, AVX2 dirty-tile codec, ML-KEM-768 PQC, formal `pkg/verify` proofs, unified `hbbs+hbbr` server, and 4G/5G TLS 1.3 WAN streaming.

</details>

---

> **Pre-Alpha Notice:** Blood `v0.0.24` and its `std.crypto` primitives are unaudited. Use over trusted LANs, Tailscale/WireGuard, or TLS (`wss://`). The built-in `trycloudflare.com` quick tunnel exposes a temporary HTTPS endpoint protected by your 6-digit PIN (3-attempt lockout) while the app is open.

<p align="center">
  <sub>MIT © <a href="https://github.com/Dafenxz0">Dafenxz0</a> · Android QR decoding uses Apache-2.0 <a href="https://github.com/zxing/zxing">ZXing Core</a> (QR-only subset)</sub>
</p>
