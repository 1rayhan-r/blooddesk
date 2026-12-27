# Starts BloodDesk Host with a zero-config TLS 1.3 WAN tunnel (works from 4G/5G without port forwarding).
param(
    [int]$Port = 21118,
    [int]$Fps = 60,
    [string]$Pin = ""
)
$ErrorActionPreference = "Stop"

$cf = "$env:LOCALAPPDATA\BloodDesk\cloudflared.exe"
if (!(Test-Path $cf)) {
    New-Item -ItemType Directory -Force -Path (Split-Path $cf) | Out-Null
    Write-Host "Downloading official cloudflared..."
    Invoke-WebRequest -Uri "https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe" -OutFile $cf -UseBasicParsing
}

$log = Join-Path $env:TEMP "blooddesk-tunnel.log"
Remove-Item $log -ErrorAction SilentlyContinue
$proc = Start-Process -FilePath $cf -ArgumentList "tunnel", "--no-autoupdate", "--url", "http://127.0.0.1:$Port" -RedirectStandardError $log -WindowStyle Hidden -PassThru
try {
    $pub = $null
    for ($i = 0; $i -lt 40; $i++) {
        Start-Sleep -Milliseconds 500
        if (Test-Path $log) {
            $m = Select-String -Path $log -Pattern 'https://[a-z0-9-]+\.trycloudflare\.com' -AllMatches | Select-Object -First 1
            if ($m) { $pub = $m.Matches[0].Value; break }
        }
    }
    if (!$pub) { throw "Timed out waiting for Cloudflare quick tunnel URL." }

    $args = @("host", "--port", "$Port", "--fps", "$Fps", "--public", $pub)
    if ($Pin) { $args += @("--pin", $Pin) }
    & (Join-Path $PSScriptRoot "blooddesk.exe") @args
} finally {
    if ($proc -and !$proc.HasExited) { Stop-Process -Id $proc.Id -Force -ErrorAction SilentlyContinue }
}
