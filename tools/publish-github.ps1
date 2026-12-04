# Publish a GlassX APK + update.json to GitHub using the `gh` CLI.
#
#   .\tools\publish-github.ps1 -Notes "修复了 xxx"
#   .\tools\publish-github.ps1 -DryRun            # show what would happen
#
# Steps: read the version from the APK, check it is signed with the project
# key, create (or reuse) the release, upload the APK as GlassX.apk, upload
# update.json, and commit update.json to this repo.
# The app reads  <repo>/releases/latest/download/update.json  on launch.
#
# Requires: gh logged in, and this folder being a git checkout with an origin.

param(
    [string]$Repo = 'ctomall/glass-chat-native',
    [string]$Apk = (Join-Path (Split-Path -Parent $PSScriptRoot) 'dist\GlassX.apk'),
    [string]$Tag = '',
    [string]$Notes = 'GlassX release',
    [string]$Branch = 'main',
    [switch]$DryRun
)

$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot

function Fail($message) { Write-Host "error: $message" -ForegroundColor Red; exit 1 }

if (-not (Test-Path $Apk)) { Fail "APK not found: $Apk (build it first: .\tools\build.ps1)" }

# ---------------------------------------------------------------- tooling
$gh = Get-Command gh -ErrorAction SilentlyContinue
if (-not $gh) {
    $candidate = 'C:\Program Files\GitHub CLI\gh.exe'
    if (Test-Path $candidate) { $gh = Get-Item $candidate } else { Fail 'gh CLI not found' }
}
$ghExe = if ($gh.Source) { $gh.Source } else { $gh.FullName }
& $ghExe auth status 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) { Fail 'gh is not logged in (run: gh auth login)' }

$buildTools = 'E:\dev\android-sdk\build-tools\36.0.0'
$aapt2 = Join-Path $buildTools 'aapt2.exe'
if (-not (Test-Path $aapt2)) { Fail "aapt2 not found at $aapt2" }
$java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { 'java' }

# ---------------------------------------------------------------- version + signer
$badging = & $aapt2 dump badging $Apk 2>&1 | Where-Object { $_ -like 'package:*' } | Select-Object -First 1
if ($badging -notmatch "name='([^']*)' versionCode='(\d+)' versionName='([^']*)'") { Fail "cannot read version from $Apk" }
$name = $Matches[1]
$versionCode = [int]$Matches[2]
$versionName = $Matches[3]
if ($name -ne 'com.ctomall.glassx') { Fail "unexpected package '$name' (expected com.ctomall.glassx)" }

$certFile = Join-Path $root 'keystore\certificate.sha256'
if (Test-Path $certFile) {
    $expected = (Get-Content $certFile -Raw).Trim().ToLower()
    $line = & $java -jar (Join-Path $buildTools 'lib\apksigner.jar') verify --print-certs $Apk 2>$null |
        Where-Object { $_ -like 'Signer #1 certificate SHA-256 digest:*' } | Select-Object -First 1
    $actual = ($line -replace '.*digest:\s*', '').Trim().ToLower()
    if ($actual -ne $expected) { Fail "APK is signed with the wrong key ($actual); refusing to publish" }
}

if (-not $Tag) { $Tag = "v$versionName" }
$size = (Get-Item $Apk).Length
$sha = (Get-FileHash $Apk -Algorithm SHA256).Hash.ToLower()
$apkUrl = "https://github.com/$Repo/releases/download/$Tag/GlassX.apk"

Write-Host "publishing $versionName ($versionCode) -> $Repo $Tag"
Write-Host "  apk   $([math]::Round($size / 1MB, 2)) MB"
Write-Host "  sha   $sha"
if ($DryRun) { Write-Host 'dry run: stopping before any remote change'; exit 0 }

# ---------------------------------------------------------------- release + manifest
& $ghExe release view $Tag --repo $Repo 2>&1 | Out-Null
if ($LASTEXITCODE -ne 0) {
    & $ghExe release create $Tag $Apk --repo $Repo --title $Tag --notes $Notes
    if ($LASTEXITCODE -ne 0) { Fail 'release create failed' }
    Write-Host "created release $Tag"
} else {
    & $ghExe release upload $Tag $Apk --repo $Repo --clobber
    if ($LASTEXITCODE -ne 0) { Fail 'release upload failed' }
    Write-Host "uploaded asset into existing release $Tag"
}

$manifest = [ordered]@{
    versionCode = $versionCode
    versionName = $versionName
    size        = $size
    sha256      = $sha
    apkUrl      = $apkUrl
    notes       = $Notes
    publishedAt = (Get-Date).ToString('o')
} | ConvertTo-Json
$manifestPath = Join-Path $root 'update.json'
[IO.File]::WriteAllText($manifestPath, $manifest, (New-Object System.Text.UTF8Encoding($false)))

# The manifest is committed and also attached to the release: `releases/latest`
# resolves to the asset immediately, while raw branch URLs are cached for minutes.
& $ghExe release upload $Tag $manifestPath --repo $Repo --clobber
if ($LASTEXITCODE -ne 0) { Fail 'manifest asset upload failed' }
Write-Host 'uploaded update.json release asset'

Push-Location $root
try {
    & git add update.json version.properties
    & git -c user.name=ctomall -c user.email=ctomall@users.noreply.github.com commit -q -m "chore: update manifest for $Tag" 2>&1 | Out-Null
    if ($LASTEXITCODE -eq 0) {
        & git push origin $Branch 2>&1 | Out-Null
        if ($LASTEXITCODE -ne 0) { Fail 'git push failed' }
        Write-Host 'manifest committed and pushed'
    } else {
        Write-Host 'manifest unchanged, nothing to commit'
    }
} finally { Pop-Location }

$raw = "https://github.com/$Repo/releases/latest/download/update.json"
Write-Host ''
Write-Host "release : https://github.com/$Repo/releases/tag/$Tag"
Write-Host "manifest: $raw"
Write-Host "apk     : $apkUrl"
Write-Host "apps on GitHub OTA pick this up on next launch, or from 设置 > 检查更新."
