<p align="center">
  <img src="assets/blood-header.gif" alt="BloodDesk — Fast, lightweight remote desktop" width="100%" />
</p>

<p align="center">
  <strong>Control your PC from any browser or phone — fast, private, and ridiculously light.</strong><br/>
  Pure-Blood <strong>BloodRTC</strong> (WebRTC + <strong>2D Matrix FlexFEC-03</strong> + RTX) in a single <code>1.19 MiB</code> binary, plus a <code>169 KB</code> native Android app.<br/>
  Works over Wi-Fi, 4G/5G, Tailscale, or your own relay — in <strong>8 languages</strong>.
</p>

<p align="center">
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v2.0.0/blooddesk-windows-x86_64.exe"><img src="https://img.shields.io/badge/Download_Windows-1.19_MiB-d9143a?style=for-the-badge" alt="Download Windows" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v2.0.0/blooddesk-android.apk"><img src="https://img.shields.io/badge/Download_Android-169_KB-111319?style=for-the-badge" alt="Download Android APK" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/download/v2.0.0/blooddesk-linux-x86_64"><img src="https://img.shields.io/badge/Download_Linux-0.99_MiB-111319?style=for-the-badge" alt="Download Linux" /></a>
  <a href="https://github.com/Dafenxz0/blooddesk/releases/tag/v2.0.0"><img src="https://img.shields.io/badge/Release-v2.0.0-111319?style=for-the-badge" alt="Release v2.0.0" /></a>
</p>

<p align="center">
  <img src="assets/blood-divider.gif" alt="" width="100%" />
</p>

## Ready in 10 Seconds

| 1. Open on your PC | 2. Open in Browser or Scan QR | 3. Control anything |
| :--- | :--- | :--- |
| Download and run [`blooddesk-windows-x86_64.exe`](https://github.com/Dafenxz0/blooddesk/releases/download/v2.0.0/blooddesk-windows-x86_64.exe) (no installer). Your permanent 9-digit ID, QR code, and 4G/5G link appear instantly. | Open the link in **any browser** (zero install, automatic **BloodRTC WebRTC** over UDP with seamless WebSocket fallback) or scan with the `169 KB` [`blooddesk-android.apk`](https://github.com/Dafenxz0/blooddesk/releases/download/v2.0.0/blooddesk-android.apk). | Locked **60/120 FPS** video at native `3440×1440`, zero freezes on lossy WAN, system audio, multi-monitor switching, clipboard sync, drag-and-drop files, and a **radial wheel + WASD game pad** on mobile. |

<p align="center">
  <img src="assets/blood-showcase.jpg" alt="BloodDesk on Desktop and Android" width="100%" />
</p>

## BloodDesk v2.0.0 vs TailRemote v2.5.1

Every number below was measured back-to-back on the **exact same Windows x64 PC** (`RTX 5080`, `3440×1440`), capturing the **same live official [`rd-bench`](https://github.com/LewisOrton/remote-desktop-benchmark) 60 Hz 4-stage workload** (`Code + UI + 3D + Texture`), viewed inside **unmodified Microsoft Edge `<video>`**, routed through the **exact same 1 ms-calibrated (`timeBeginPeriod(1)`) `240 ms` RTT UDP proxy** (`freeze > 200 ms`).

<p align="center">
  <img src="assets/blood-benchmark.jpg" alt="BloodDesk v2.0.0 BloodRTC vs TailRemote v2.5.1 — Browser-vs-Browser 240 ms Lossy WAN Shootout" width="100%" />
</p>

| Dimension | BloodDesk `v2.0.0` (`BloodRTC` + `BDU1`) | TailRemote `v2.5.1` (`TailRTC`) | Winner &amp; Margin |
| :--- | :--- | :--- | :--- |
| **Browser Transport** | **Pure-Blood WebRTC (`ICE-Lite` + `DTLS 1.2` + `SRTP-GCM`) + Adaptive 2D Matrix `FlexFEC-03` + `RFC 4588 RTX`** (auto-falls back to WebSocket if UDP blocked) | WebRTC (`TailRTC`) + `RTX` NACK only (`fec_rx = 0`) | **BloodDesk** — 0 ms FEC recovery + WS fallback |
| **`240 ms` · `0%` loss** *(calibration)* | **`59.9` pres / `59.8` dec fps · `0 frz`** (`p99 24.4 ms`, `max 54.4 ms`, `1,255 KB/s`) | `59.5` pres / `59.9` dec fps · `0 frz` (`p99 24.3 ms`, `max 54.5 ms`, `1,315 KB/s`) | **Parity (60 FPS locked)** · `4.6%` less BW on BloodDesk |
| **`240 ms` · `1.5%` loss (`0 ms` jitter)** | **`59.9` pres / `59.8` dec fps · `0 frz · 0 PLI`** (`p99 24.4 ms`, `max 54.5 ms`, `663` pkts dropped) | `33.5` pres / `48.0` dec fps · `13 frz` (`10` PLI, `p99 260.5 ms`, `max 745.4 ms`) | **BloodDesk** — **`1.8×` FPS · `0` freezes · `13.7×` tighter max gap** |
| **`240 ms` · `1.5%` loss + `±10 ms` jitter** | **`58.9` pres / `59.1` dec fps · `0 frz`** (`p99 30.3 ms`, `max 66.6 ms`, `936` pkts dropped) | `11.8` pres / `19.0` dec fps · `30 frz` (`28` PLI, `p99 727.2 ms`, `max 1,890.9 ms`) | **BloodDesk** — **`5.0×` FPS · `0` freezes · `28.4×` tighter max gap** |
| **`240 ms` · `2.0%` loss + `±12 ms` jitter** | **`59.7` pres / `59.8` dec fps · `0 frz · 0 PLI`** (`p99 24.4 ms`, **`max 42.4 ms`**, `1,299` pkts dropped) | `3.3` pres / `6.6` dec fps · `20 frz` (`29` PLI, `p99 2,854.7 ms`, `max 4,782.1 ms`) | **BloodDesk** — **`18.1×` FPS · `0` freezes · `112.8×` tighter max gap** |
| **Native Mobile Client** | **`169 KB` pure-Java Android APK** (`BDU1` UDP + Cauchy GF(256) RS-FEC · `60.0 fps / 0 frz`, QR scanner, CS:GO radial wheel, holdable WASD + PS/2 scancodes) | Browser PWA only (no native Android app or hardware game pad) | **BloodDesk** — native `MediaCodec` + gaming UX |
| **Idle Host RAM** *(headless, waiting)* | **`0.30 MB` RSS** (`3.46 MB` priv) · Win32 GUI `6.77 MB` RSS | `55.2 MB` RSS (`27.2–36.0 MB` priv) | **BloodDesk** — **`184×` less idle RSS (`8–10×` less priv)** |
| **Active Streaming RAM** *(`3440×1440`)* | **`107.4–108.8 MB` RSS** (`185–195 MB` priv)* | `108.8–110.2 MB` RSS (`191.6–192.8 MB` priv)* | **Parity** (reclaims to `0.38 MB` RSS on disconnect) |
| **Windows Desktop Footprint** | **`1.19 MiB`** (`1,245,184 B`, **1 single portable `.exe`**, Web UI + WebRTC embedded) | `1.38 MiB` (`1,203 KB` `.exe` + `242 KB` `Web/` + `18 KB` `.com`) | **BloodDesk** — smaller &amp; zero extra files |
| **Linux Desktop Footprint** | **`0.99 MiB`** (`1,038,200 B`) single static-style binary (`< 1 MiB`) | Linux host supported | **BloodDesk** — sub-1 MiB binary |
| **Network Freedom** | **LAN · Tailscale P2P · Built-in Self-Hosted Relay (`blooddesk server`) · Instant 4G/5G Tunnel** | Tailscale required for remote WAN (+ LAN Direct) | **BloodDesk** — works with *or* without Tailscale |
| **Auth &amp; Wire Security** | **DTLS 1.2 + `SRTP_AEAD_AES_256_GCM`** (browser) · **X25519 + AES-256-GCM + RFC 6479** (native) · Zero-plaintext SHA-256 CR + unattended password + lockout | DTLS/SRTP + Tailscale WireGuard | **Both strong** (BloodDesk adds unattended auth + lockout) |
| **Languages &amp; Accessibility** | **8 languages** (`EN / ES / FR / DE / PT / IT / JA / ZH`) across Windows GUI, Web &amp; Android | English UI | **BloodDesk** |
| **Honest Trade-offs &amp; Gaps** | **2D `FlexFEC-03` uses `2.0–2.7 MB/s` under active loss** (vs `1.25 MB/s` clean) to keep 0 freezes. **macOS host, H.265/HEVC, virtual display &amp; Wayland Portal are on the roadmap.** | Ships **macOS host**, **HEVC/H.265**, and **virtual display driver** today. | **TailRemote** wins macOS / HEVC / VDD today |

*\*Active streaming RAM on Windows is dominated by NVIDIA's D3D11/NVENC driver DLLs (`~95 MB` in both apps).*

<p align="center">
  <img src="assets/blood-divider.gif" alt="" width="100%" />
</p>

## Technical Deep Dive

<details>
<summary><strong>How BloodRTC Eliminates Lossy-WAN Freezes (Zero External C WebRTC Libraries)</strong></summary>

<br/>

Standard WebRTC remote desktops rely on **RFC 4588 `RTX` (NACK retransmissions)** alone. On a `240 ms` intercontinental link with `1.5–2.0%` loss + jitter, every dropped packet stalls Chromium's decoder for at least `1 RTT` (`240+ ms`), and NACK storms cascade into `1.8–4.8 s` freezes (`3–12 fps`).

**BloodRTC** ([`src/webrtc.blood`](src/webrtc.blood)) implements the entire WebRTC server stack in pure Blood with **zero** libwebrtc / pion / OpenSSL / libsrtp dependencies:

1. **Zero-dependency DTLS 1.2 + SRTP-GCM:** Ephemeral self-signed X.509 v3 P-256 certificate (Windows CNG / runtime `dlopen` `libcrypto`), `ICE-Lite` + RFC 5389 STUN (`XOR-MAPPED-ADDRESS` + `HMAC-SHA1` + `FINGERPRINT`), DTLS 1.2 (`X25519` ECDHE + `ECDSA-P256` + RFC 7627 Extended Master Secret + `AES-128-GCM` / `ChaCha20-Poly1305`), and RFC 7714 `SRTP_AEAD_AES_256_GCM` using Blood's hardware AES-NI `std.crypto.AesGcmKey`.
2. **Adaptive 2D Matrix `FlexFEC-03` (separate `FEC-FR` SSRC):** Unlike `RED/ULPFEC` (which shares the media SSRC and stalls Chromium's `RtpSeqNumOnlyRefFinder` whenever an FEC packet drops), `FlexFEC-03` runs on its own SSRC so media sequence numbers stay 100% contiguous:
   - **Clean links (`0%` loss):** lightweight 1D 4-packet parity (`~25%` overhead, `1,255 KB/s` at `3440×1440` 60 FPS).
   - **Under active packet loss:** automatically shifts to a **2D `2×2` row + column parity matrix** — Chromium's iterative peeling XOR solver (`ForwardErrorCorrection::AttemptRecovery`) repairs **100% of 1-, 2-, and 3-packet erasures in `0 ms` extra RTT**, even mid-keyframe!
3. **Replay-proof `RFC 4588 RTX` (`FID` SSRC):** Backstops rare 4-packet simultaneous erasures on a separate monotonic SSRC with a 2,048-slot ring buffer, eliminating `libsrtp` `replay_old` (`err=9`) rejections on high-BDP WAN links.
4. **4-Thread SSE2 `BGRA → NV12` + 1-Pass GPU H.264:** Direct DXGI staging readback converted with explicit 128-bit SSE2 intrinsics across 4 parallel Win32 strips straight into Windows Media Foundation GPU H.264 (NVENC / QSV / AMF / SW fallback) — sustaining locked `60.0 FPS` at native `3440×1440` even in `-Oz` size-optimized builds.

</details>

<details>
<summary><strong>Architecture &amp; Stack</strong> — Written in Blood, C11, and pure Java</summary>

<br/>

- **Core engine ([`src/`](src/))** — Written in [**Blood**](https://blood-lang.org): `BloodRTC` WebRTC + 2D Matrix `FlexFEC-03` + `RTX` ([`src/webrtc.blood`](src/webrtc.blood)), `BDU1` UDP + Cauchy GF(256) Reed-Solomon FEC ([`src/fec.blood`](src/fec.blood)), zero-alloc `BDK1` 16-byte wire protocol, X25519 + HKDF-SHA256 + AES-256-GCM E2EE, 64×64 dirty-tile &amp; JPEG fallback codecs, RFC 6455 WebSocket + embedded browser viewer, and bidirectional Rendezvous + Relay server (`blooddesk server`).
- **Native OS / GPU / Audio / UI ([`native/`](native/))** — Zero-dependency C11:
  - **Windows:** Multi-monitor DXGI Desktop Duplication + persistent GDI fallback, 4-thread SSE2 BGRA→NV12 into MF GPU H.264, non-blocking UDP (`ws2_32`), CNG P-256 ECDSA (`bcrypt.lib`), WASAPI loopback audio (`24 kHz` IMA-ADPCM), PS/2 hardware scancodes, automatic clipboard sync (excluding password-manager clipboard formats), sandboxed file receiver (`Downloads/BloodDesk/`), and pure Win32 darkroom GUI (`6.77 MB` RSS).
  - **Linux:** Runtime `dlopen` X11 MIT-SHM + XTest input + POSIX UDP + runtime `dlopen` `libcrypto` P-256 + `xclip`/`wl-copy` clipboard (compiles cleanly with zero dev headers).
- **Android Client ([`android/`](android/))** — Pure Java (`169 KB` APK, zero Gradle/AndroidX), hardware `MediaCodec` H.264 decoding onto `TextureView`, Cauchy GF(256) RS-FEC UDP receiver ([`BdkFec.java`](android/src/com/blooddesk/app/BdkFec.java)), RFC 6479 64-bit sliding anti-replay AES-256-GCM, `Camera2` + stripped ZXing QR scanner, `AudioTrack`, radial wheel, and multi-touch holdable WASD pad.

</details>

<details>
<summary><strong>CLI Usage, Benchmarks &amp; Build from Source</strong></summary>

<br/>

```bash
# Start a 60 or 120 FPS host (BloodRTC WebRTC + BDU1 UDP+RS-FEC + WebSocket fallback)
./blooddesk host --fps 60 --password "YourPermanentPassword"

# Start the unified Rendezvous + bidirectional TCP Relay server
./blooddesk server --port 21116

# Verify types, 0 lint findings, all 39 Blood tests, and build size-optimized native binary
blood check --all-errors && blood lint && blood test && blood build --release --opt z --lto thin -o blooddesk

# Reproduce in-RAM codec, AEAD, ML-KEM-768, and live capture microbenchmarks
./blooddesk bench
```

```powershell
# Build & sign the 169 KB Android APK (also built automatically in GitHub Actions)
powershell -ExecutionPolicy Bypass -File android/build.ps1
```

</details>

<br/>

<p align="center">
  <sub>All release binaries are built directly by GitHub Actions CI (`39/39` Blood tests incl. NIST FIPS 197 AES, RFC 7714 SRTP-GCM, STUN, SDP FlexFEC/RTX, X.509 P-256 &amp; `pkg/verify` + Android `BdkSelfTest`). Blood is early pre-alpha with unaudited crypto — use over trusted networks or with strong unattended passwords. MIT © <a href="https://github.com/Dafenxz0">Dafenxz0</a> · QR decode via Apache-2.0 <a href="https://github.com/zxing/zxing">ZXing Core</a>.</sub>
</p>
