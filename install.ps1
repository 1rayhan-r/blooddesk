<#
.SYNOPSIS
    Installs BloodDesk CLI (ultra-light 1.25 MiB Windows binary) in one command.
.EXAMPLE
    irm https://raw.githubusercontent.com/Dafenxz0/blooddesk/main/install.ps1 | iex
.EXAMPLE
    $env:BLOODDESK_EDITION="full"; irm https://raw.githubusercontent.com/Dafenxz0/blooddesk/main/install.ps1 | iex
#>
param(
    [string]$Version = $env:BLOODDESK_VERSION,
    [string]$InstallDir = $env:BLOODDESK_DIR,
    [switch]$Full,
    [switch]$NoPath,
    [switch]$Uninstall
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

if (-not $InstallDir) {
    $InstallDir = Join-Path $env:LOCALAPPDATA "Programs\BloodDesk\bin"
}
$useFull = $Full -or ($env:BLOODDESK_EDITION -eq "full")

if ($Uninstall) {
    foreach ($name in @("blooddesk.exe", "blooddesk-cli.exe")) {
        $p = Join-Path $InstallDir $name
        if (Test-Path $p) { Remove-Item -Force $p }
    }
    $userPath = [Environment]::GetEnvironmentVariable("Path", "User")
    if ($userPath) {
        $filtered = ($userPath -split ';' | Where-Object { $_ -and ($_.TrimEnd('\') -ine $InstallDir.TrimEnd('\')) }) -join ';'
        [Environment]::SetEnvironmentVariable("Path", $filtered, "User")
    }
    Write-Host "[blooddesk] Uninstalled from $InstallDir" -ForegroundColor DarkGray
    return
}

$arch = $env:PROCESSOR_ARCHITECTURE
if ($arch -and $arch -ne "AMD64" -and $arch -ne "x86_64") {
    throw "BloodDesk prebuilt Windows binaries currently target x86_64 (detected: $arch)."
}

$asset = if ($useFull) { "blooddesk-windows-x86_64.exe" } else { "blooddesk-cli-windows-x86_64.exe" }
$repo = "https://github.com/Dafenxz0/blooddesk"
if ($Version) {
    $tag = if ($Version.StartsWith("v")) { $Version } else { "v$Version" }
    $url = "$repo/releases/download/$tag/$asset"
} else {
    $url = "$repo/releases/latest/download/$asset"
}

New-Item -ItemType Directory -Force -Path $InstallDir | Out-Null
$tmpFile = Join-Path $InstallDir ("." + $asset + ".tmp." + [Guid]::NewGuid().ToString("N"))

try {
    Write-Host "  Downloading BloodDesk ($asset)..." -ForegroundColor Red
    $dlOk = $false
    for ($try = 1; $try -le 3; $try++) {
        try {
            Invoke-WebRequest -UseBasicParsing -Uri $url -OutFile $tmpFile
            $dlOk = $true
            break
        } catch {
            if ($try -eq 3) { throw }
            Start-Sleep -Seconds 2
        }
    }
    if (-not $dlOk) { throw "Download failed." }

    $fi = Get-Item $tmpFile
    if ($fi.Length -lt 102400) {
        throw "Downloaded file is unexpectedly small ($($fi.Length) bytes) — aborting."
    }
    $hdr = New-Object byte[] 2
    $fs = [System.IO.File]::OpenRead($tmpFile)
    try { $null = $fs.Read($hdr, 0, 2) } finally { $fs.Dispose() }
    if ($hdr[0] -ne 0x4D -or $hdr[1] -ne 0x5A) {
        throw "Downloaded file is not a valid Windows PE executable."
    }

    $primaryName = if ($useFull) { "blooddesk.exe" } else { "blooddesk-cli.exe" }
    $aliasName   = if ($useFull) { "blooddesk-cli.exe" } else { "blooddesk.exe" }
    $primaryPath = Join-Path $InstallDir $primaryName
    $aliasPath   = Join-Path $InstallDir $aliasName

    Move-Item -Force -Path $tmpFile -Destination $primaryPath
    if (Test-Path $aliasPath) { Remove-Item -Force $aliasPath }
    try {
        New-Item -ItemType HardLink -Path $aliasPath -Target $primaryPath -ErrorAction Stop | Out-Null
    } catch {
        Copy-Item -Force -Path $primaryPath -Destination $aliasPath
    }

    if (-not $NoPath) {
        $userPath = [Environment]::GetEnvironmentVariable("Path", "User")
        $entries = @()
        if ($userPath) { $entries = $userPath -split ';' | Where-Object { $_ } }
        $already = $false
        foreach ($e in $entries) {
            if ($e.TrimEnd('\') -ieq $InstallDir.TrimEnd('\')) { $already = $true; break }
        }
        if (-not $already) {
            $newUserPath = if ($userPath) { "$userPath;$InstallDir" } else { $InstallDir }
            [Environment]::SetEnvironmentVariable("Path", $newUserPath, "User")
        }
        if (($env:PATH -split ';' | Where-Object { $_.TrimEnd('\') -ieq $InstallDir.TrimEnd('\') }).Count -eq 0) {
            $env:PATH = "$InstallDir;$env:PATH"
        }
    }

    $mb = "{0:N2}" -f ($fi.Length / 1048576)
    Write-Host "  Installed -> $primaryPath ($mb MiB) + alias $aliasName" -ForegroundColor Green
    if (-not $useFull) {
        & $primaryPath
    } else {
        & $primaryPath info
    }
} finally {
    if (Test-Path $tmpFile) { Remove-Item -Force $tmpFile -ErrorAction SilentlyContinue }
}
