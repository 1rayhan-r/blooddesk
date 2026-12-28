# BloodDesk Agent Skill (`SKILL.md`)

Install, configure, operate, and diagnose **BloodDesk** (`https://github.com/Dafenxz0/blooddesk`) — a single-binary (`~1.2 MiB`), zero-dependency remote desktop host written in Blood + C11 supporting **Windows, Linux (X11 & Wayland + native GUI), macOS (Apple Silicon), and Android (`169 KB` APK)**.

## 1. Quick Install (Pick Host OS)

### Windows (`x86_64`)
```powershell
Invoke-WebRequest -Uri "https://github.com/Dafenxz0/blooddesk/releases/latest/download/blooddesk-windows-x86_64.exe" -OutFile "$env:LOCALAPPDATA\blooddesk.exe"
& "$env:LOCALAPPDATA\blooddesk.exe" status --json
```

### Linux (`x86_64`)
```bash
# Direct single binary (< 1 MiB)
curl -fsSL https://github.com/Dafenxz0/blooddesk/releases/latest/download/blooddesk-linux-x86_64 -o ~/.local/bin/blooddesk
chmod +x ~/.local/bin/blooddesk
blooddesk status --json

# Or install Debian/Ubuntu .deb (includes .desktop launcher + systemd --user service)
curl -fsSLO https://github.com/Dafenxz0/blooddesk/releases/latest/download/blooddesk-linux-amd64.deb
sudo dpkg -i blooddesk-linux-amd64.deb

# Or install Arch Linux package
curl -fsSLO https://github.com/Dafenxz0/blooddesk/releases/latest/download/blooddesk-linux-x86_64.pkg.tar.zst
sudo pacman -U --noconfirm blooddesk-linux-x86_64.pkg.tar.zst
```

### macOS (`arm64` Apple Silicon)
```bash
curl -fsSL https://github.com/Dafenxz0/blooddesk/releases/latest/download/blooddesk-macos-arm64 -o /usr/local/bin/blooddesk
chmod +x /usr/local/bin/blooddesk
# Grant Screen Recording & Accessibility permissions in System Settings -> Privacy & Security
blooddesk status --json
```

## 2. Common Agent Workflows

| Task | Command |
| :--- | :--- |
| Check JSON status (ID, IPs, monitors, VDD, service) | `blooddesk status --json` |
| Launch native desktop GUI (Windows Win32 / Linux X11+XWayland) | `blooddesk ui` |
| Start headless 60/120 FPS host (H.265/H.264 + TWCC + 2D FlexFEC-03) | `blooddesk host --fps 60 --password "<SECRET>"` |
| Start with 10-bit HDR10 (`HEVC Main10 / PQ`) negotiation | `blooddesk host --fps 60 --hdr --password "<SECRET>"` |
| Install Windows `SYSTEM` service (Lock Screen, `Ctrl+Alt+Del`, UAC) | `blooddesk service install` *(elevated terminal)* |
| Wake a sleeping PC via Wake-on-LAN Magic Packet | `blooddesk wake AA:BB:CC:DD:EE:FF` |
| List / resize / create virtual displays (`MttVDD`, Hyprland, Sway, macOS) | `blooddesk display list` · `blooddesk display add --width 1920 --height 1080` |
| Start self-hosted Rendezvous + Relay server | `blooddesk server --port 21116` |
| Run built-in performance microbenchmarks | `blooddesk bench` |

## 3. Security Notes for Agents
- Never log or print user unattended passwords in plain text.
- Prefer Tailscale (`100.64.0.0/10`) or LAN over open port forwarding; BloodDesk binds port `21118` (HTTP + WebSocket + BloodHTTP) and an ephemeral UDP port for `BloodRTC` DTLS/SRTP.
- Blood is pre-alpha with unaudited cryptography; advise users to use trusted networks or strong unattended passwords.
