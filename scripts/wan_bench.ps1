# Reproducible BloodDesk 240 ms Intercontinental WAN + RAM Benchmark
# Runs live `blooddesk.exe host --fps 60` + real `BdkClient` (X25519 + AES-256-GCM E2EE)
# through a genuine 240 ms RTT (120 ms each way) TCP delay proxy with a live 60+ Hz desktop motion generator,
# and records real Windows Working Set (RSS) at Idle, Active Streaming, Post-Disconnect, and Native GUI Idle.

param(
    [int]$RttMs = 240,
    [int]$DurationSec = 10,
    [int]$TargetFps = 60,
    [int]$Port = 21197
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$exe = Join-Path $root "blooddesk.exe"
if (!(Test-Path $exe)) { throw "Missing $exe - build with 'blood build -o blooddesk.exe' first." }

$javac = "C:\Users\Usuario\AppData\Local\Android\jdk-17\bin\javac.exe"
$java  = "C:\Users\Usuario\AppData\Local\Android\jdk-17\bin\java.exe"
if (!(Test-Path $javac)) { $javac = "C:\Program Files\Java\jdk-17\bin\javac.exe"; $java = "C:\Program Files\Java\jdk-17\bin\java.exe" }
if (!(Test-Path $javac)) { $javac = "C:\Users\Usuario\AppData\Local\Android\jdk-17\bin\javac.exe" }
if (!(Test-Path $javac)) { $javac = (Get-Command javac).Source; $java = (Get-Command java).Source }

$clsDir = Join-Path $root "android\build\selftest-wan"
New-Item -ItemType Directory -Force -Path $clsDir | Out-Null
$srcRoot = Join-Path $root "android\src\com\blooddesk\app"
& $javac -encoding UTF-8 -d $clsDir "$srcRoot\BdkCrypto.java" "$srcRoot\BdkClient.java" "$srcRoot\PairingCodec.java" "$srcRoot\I18n.java" "$srcRoot\BdkSelfTest.java"
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

# Clean any old processes
Get-Process blooddesk -ErrorAction SilentlyContinue | Stop-Process -Force
Start-Sleep -Milliseconds 300

# 1. Start live CLI host (idle) and measure true idle RSS before any viewer connects
$pin = "749281"
$env:BDK_PIN = $pin
$hostProc = Start-Process -FilePath $exe -ArgumentList "host --port $Port --fps $TargetFps" -PassThru -WindowStyle Hidden
try {
    Start-Sleep -Milliseconds 1200
    $pIdle = Get-Process -Id $hostProc.Id
    $idleRssMb = [Math]::Round($pIdle.WorkingSet64 / 1MB, 2)
    $idlePrivMb = [Math]::Round($pIdle.PrivateMemorySize64 / 1MB, 2)

    # 2. Run 240 ms RTT E2EE WAN stream while sampling active streaming RSS at t=5s
    $benchOut = Join-Path $clsDir "wan_out.txt"
    $benchErr = Join-Path $clsDir "wan_err.txt"
    $javaProc = Start-Process -FilePath $java -ArgumentList "-cp `"$clsDir`" com.blooddesk.app.BdkSelfTest --wan-bench 127.0.0.1 $Port $pin $RttMs $DurationSec" -PassThru -WindowStyle Hidden -RedirectStandardOutput $benchOut -RedirectStandardError $benchErr
    $null = $javaProc.Handle

    Start-Sleep -Seconds 6
    $pActive = Get-Process -Id $hostProc.Id
    $activeRssMb = [Math]::Round($pActive.WorkingSet64 / 1MB, 2)
    $activePrivMb = [Math]::Round($pActive.PrivateMemorySize64 / 1MB, 2)

    $javaProc.WaitForExit()
    $outText = Get-Content $benchOut -Raw -ErrorAction SilentlyContinue
    $errText = Get-Content $benchErr -Raw -ErrorAction SilentlyContinue
    if ($javaProc.ExitCode -ne 0) {
        Write-Host $outText
        Write-Error "WAN bench failed (exit=$($javaProc.ExitCode)): $errText"
    }

    # 3. Wait 2s after viewer disconnect and verify trim_memory() reclaims RSS!
    Start-Sleep -Milliseconds 2000
    $pAfter = Get-Process -Id $hostProc.Id
    $postRssMb = [Math]::Round($pAfter.WorkingSet64 / 1MB, 2)
    $postPrivMb = [Math]::Round($pAfter.PrivateMemorySize64 / 1MB, 2)

    $inv = [System.Globalization.CultureInfo]::InvariantCulture
    Write-Host "=== BLOODDESK v1.2.0 REAL ${RttMs}ms WAN & RAM BENCHMARK ==="
    Write-Host ($outText.Trim())
    Write-Host ([string]::Format($inv, "RAM_CLI|idle_rss_mb={0:F2}|idle_priv_mb={1:F2}|active_rss_mb={2:F2}|active_priv_mb={3:F2}|post_disconnect_rss_mb={4:F2}|post_disconnect_priv_mb={5:F2}", $idleRssMb, $idlePrivMb, $activeRssMb, $activePrivMb, $postRssMb, $postPrivMb))
} finally {
    if ($hostProc -and !$hostProc.HasExited) { Stop-Process -Id $hostProc.Id -Force -ErrorAction SilentlyContinue }
}

# 4. Also measure Native Windows GUI idle RSS + Private
$guiProc = Start-Process -FilePath $exe -ArgumentList "ui" -PassThru
try {
    Start-Sleep -Seconds 3
    $guiAll = Get-Process blooddesk -ErrorAction SilentlyContinue
    $inv = [System.Globalization.CultureInfo]::InvariantCulture
    foreach ($gp in $guiAll) {
        $role = if ($gp.Id -eq $guiProc.Id) { "gui" } else { "host_child" }
        Write-Host ([string]::Format($inv, "RAM_UI|role={0}|rss_mb={1:F2}|priv_mb={2:F2}", $role, ($gp.WorkingSet64 / 1MB), ($gp.PrivateMemorySize64 / 1MB)))
    }
} finally {
    Get-Process blooddesk -ErrorAction SilentlyContinue | Stop-Process -Force
    Get-Process cloudflared -ErrorAction SilentlyContinue | Stop-Process -Force
}
