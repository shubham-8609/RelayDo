<#
.SYNOPSIS
    1-Click Offline Release Keystore & Firebase SHA Generator for RelayDo (Windows PC).
.DESCRIPTION
    Generates your private Android upload keystore locally on your Windows PC
    (outside the git repository so it can never be committed), extracts SHA-1
    and SHA-256 fingerprints for Firebase Console, saves a ready-to-paste
    summary, and copies KEYSTORE_BASE64 straight to your Windows clipboard.
.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\setup-release-signing.ps1
#>

$ErrorActionPreference = "Stop"

Write-Host ""
Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host "  RelayDo - 1-Click Windows Release Keystore & SHA Setup Helper  " -ForegroundColor Cyan
Write-Host "=================================================================" -ForegroundColor Cyan
Write-Host ""

# 1. Locate keytool.exe automatically (PATH, JAVA_HOME, Android Studio JBR, common JDK paths)
function Find-Keytool {
    $cmd = Get-Command keytool.exe -ErrorAction SilentlyContinue
    if ($cmd) { return $cmd.Source }

    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += Join-Path $env:JAVA_HOME "bin\keytool.exe" }
    $candidates += "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"
    $candidates += "C:\Program Files\Android\Android Studio\jre\bin\keytool.exe"
    $candidates += (Get-ChildItem "C:\Program Files\Eclipse Adoptium\jdk*\bin\keytool.exe" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName)
    $candidates += (Get-ChildItem "C:\Program Files\Java\jdk*\bin\keytool.exe" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName)
    $candidates += (Get-ChildItem "C:\Program Files\Microsoft\jdk*\bin\keytool.exe" -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName)

    foreach ($path in $candidates) {
        if ($path -and (Test-Path $path)) { return $path }
    }
    return $null
}

$keytool = Find-Keytool
if (-not $keytool) {
    Write-Host "ERROR: Java keytool.exe was not found on this PC." -ForegroundColor Red
    Write-Host ""
    Write-Host "You have two easy options:" -ForegroundColor Yellow
    Write-Host "  Option A (No installs needed): Use the 1-click GitHub Actions helper" -ForegroundColor White
    Write-Host "            while your repo is temporarily Private (see RELEASE_SETUP_GUIDE.md)." -ForegroundColor White
    Write-Host "  Option B (Install JDK 17): Download Eclipse Temurin JDK 17 from:" -ForegroundColor White
    Write-Host "            https://adoptium.net/temurin/releases/?version=17" -ForegroundColor Cyan
    Write-Host "            Then re-run this script." -ForegroundColor White
    exit 1
}

Write-Host "Found keytool: $keytool" -ForegroundColor Green

# 2. Store keystore OUTSIDE the git repo in user's private profile folder
$outDir = Join-Path $env:USERPROFILE "RelayDo-Signing-Keys"
if (-not (Test-Path $outDir)) {
    New-Item -ItemType Directory -Path $outDir | Out-Null
}

$keystorePath = Join-Path $outDir "my-upload-key.jks"
if (Test-Path $keystorePath) {
    Write-Host ""
    Write-Host "A keystore already exists at: $keystorePath" -ForegroundColor Yellow
    $overwrite = Read-Host "Type YES to replace it (WARNING: replaces existing key), or press Enter to cancel"
    if ($overwrite -ne "YES") {
        Write-Host "Cancelled. Existing keystore was not modified." -ForegroundColor Yellow
        exit 0
    }
    Remove-Item -Force $keystorePath
}

# 3. Generate strong random 24-character alphanumeric passwords
function New-RandomPassword([int]$length = 24) {
    $chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789".ToCharArray()
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $bytes = New-Object byte[] $length
    $rng.GetBytes($bytes)
    $result = for ($i = 0; $i -lt $length; $i++) { $chars[$bytes[$i] % $chars.Length] }
    return -join $result
}

$ownerName = Read-Host "Enter your name or team name for the certificate [default: RelayDo]"
if ([string]::IsNullOrWhiteSpace($ownerName)) { $ownerName = "RelayDo" }
$ownerName = ($ownerName -replace '[^A-Za-z0-9 ._-]', '').Trim()
if ([string]::IsNullOrWhiteSpace($ownerName)) { $ownerName = "RelayDo" }

$storePass = New-RandomPassword 24
$keyPass = New-RandomPassword 24

Write-Host ""
Write-Host "Generating 2048-bit RSA upload keystore (alias: upload)..." -ForegroundColor Cyan

& $keytool -genkeypair `
    -keystore $keystorePath `
    -storetype JKS `
    -alias upload `
    -keyalg RSA `
    -keysize 2048 `
    -validity 10000 `
    -storepass $storePass `
    -keypass $keyPass `
    -dname "CN=$ownerName, OU=Mobile, O=RelayDo, C=US" | Out-Null

if (-not (Test-Path $keystorePath)) {
    throw "Keystore generation failed."
}

# 4. Base64-encode single-line string for GitHub Secret KEYSTORE_BASE64
$bytes = [System.IO.File]::ReadAllBytes($keystorePath)
$base64 = [System.Convert]::ToBase64String($bytes)
$base64Path = Join-Path $outDir "KEYSTORE_BASE64.txt"
[System.IO.File]::WriteAllText($base64Path, $base64)

# 5. Extract SHA-1 & SHA-256 fingerprints
$certOutput = & $keytool -list -v -keystore $keystorePath -alias upload -storepass $storePass
$sha1Line = ($certOutput | Select-String -Pattern 'SHA1:\s*([0-9A-Fa-f:]+)').Matches | Select-Object -First 1
$sha256Line = ($certOutput | Select-String -Pattern 'SHA256:\s*([0-9A-Fa-f:]+)').Matches | Select-Object -First 1
$sha1 = if ($sha1Line) { $sha1Line.Groups[1].Value } else { "(Run keytool -list -v to view)" }
$sha256 = if ($sha256Line) { $sha256Line.Groups[1].Value } else { "(Run keytool -list -v to view)" }

# 6. Write clear summary file
$summaryPath = Join-Path $outDir "SECRETS_AND_FIREBASE_STEPS.txt"
$summary = @"
======================================================================
RELAYDO — RELEASE SIGNING SECRETS & FIREBASE FINGERPRINTS
Saved privately at: $outDir
NEVER commit or share these files!
======================================================================

STEP 1 — ADD 3 SECRETS IN GITHUB
Open your GitHub Repo -> Settings -> Secrets and variables -> Actions -> New repository secret

  1) Name:  KEYSTORE_BASE64
     Value: (Already copied to your Windows clipboard! Also saved in KEYSTORE_BASE64.txt)

  2) Name:  STORE_PASSWORD
     Value: $storePass

  3) Name:  KEY_PASSWORD
     Value: $keyPass

STEP 2 — ADD SHA-1 & SHA-256 IN FIREBASE CONSOLE (FOR GOOGLE SIGN-IN)
Open:
  https://console.firebase.google.com/project/gen-lang-client-0217980965/settings/general

Scroll to Your apps -> Android app (com.aistudio.relaydo.k7m2xp) -> Add fingerprint:

  SHA-1:   $sha1
  SHA-256: $sha256

STEP 3 — PUBLISH YOUR RELEASE ON GITHUB
Open your GitHub Repo -> Actions -> Build & Publish RelayDo Release -> Run workflow
Leave tag_name = v1.0.0-beta.1 and click Run workflow!
"@
[System.IO.File]::WriteAllText($summaryPath, $summary)

# 7. Copy KEYSTORE_BASE64 straight to Windows clipboard
try {
    Set-Clipboard -Value $base64
    $copiedMsg = "YES — KEYSTORE_BASE64 is already copied to your Windows clipboard! Just press Ctrl+V."
} catch {
    $copiedMsg = "Open $base64Path, press Ctrl+A then Ctrl+C."
}

Write-Host ""
Write-Host "SUCCESS! Your private signing files were saved to:" -ForegroundColor Green
Write-Host "  $outDir" -ForegroundColor White
Write-Host ""
Write-Host "1) GitHub Secret KEYSTORE_BASE64: $copiedMsg" -ForegroundColor Cyan
Write-Host "2) GitHub Secret STORE_PASSWORD : $storePass" -ForegroundColor Cyan
Write-Host "3) GitHub Secret KEY_PASSWORD   : $keyPass" -ForegroundColor Cyan
Write-Host ""
Write-Host "Firebase Console Fingerprints (package: com.aistudio.relaydo.k7m2xp):" -ForegroundColor Yellow
Write-Host "  SHA-1  : $sha1" -ForegroundColor White
Write-Host "  SHA-256: $sha256" -ForegroundColor White
Write-Host ""
Write-Host "Direct Firebase Console link:" -ForegroundColor Yellow
Write-Host "  https://console.firebase.google.com/project/gen-lang-client-0217980965/settings/general" -ForegroundColor Cyan
Write-Host ""
Write-Host "Full copy-paste instructions saved to: $summaryPath" -ForegroundColor Green
