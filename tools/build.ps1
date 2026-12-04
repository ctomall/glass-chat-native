# Build a signed release of GlassX and stage it for publishing.
#
#   .\tools\build.ps1                      # next patch version (0.1.0 -> 0.1.1)
#   .\tools\build.ps1 -Minor               # next minor version
#   .\tools\build.ps1 -VersionName 1.2.0   # explicit version
#   .\tools\build.ps1 -Publish "备注"       # build, then upload to GitHub
#
# Version lives in version.properties next to this script; the build number
# (versionCode) always goes up by one so OTA sees the new APK as newer.

param(
    [string]$VersionName = '',
    [switch]$Minor,
    [switch]$Major,
    [string]$Notes = 'GlassX release',
    [switch]$Publish,
    [string]$Repo = 'ctomall/glass-chat-native',
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent $MyInvocation.MyCommand.Path)
$versionFile = Join-Path $root 'version.properties'
$dist = Join-Path $root 'dist'
$versionRegex = 'versionCode = (\d+)\r?\nversionName = ([0-9]+\.[0-9]+\.[0-9]+)'

function Fail($message) { Write-Host "error: $message" -ForegroundColor Red; exit 1 }

# ---------------------------------------------------------------- version
if (-not (Test-Path $versionFile)) {
    [IO.File]::WriteAllText($versionFile, "versionCode = 1`nversionName = 0.1.0`n", (New-Object System.Text.UTF8Encoding($false)))
}
$text = [IO.File]::ReadAllText($versionFile)
if ($text -notmatch $versionRegex) { Fail "cannot read version from $versionFile" }
$code = [int]$Matches[1]
$name = $Matches[2]
$parts = $name.Split('.') | ForEach-Object { [int]$_ }
if ($VersionName) {
    if ($VersionName -notmatch '^\d+\.\d+\.\d+$') { Fail "VersionName must look like 1.2.0" }
} elseif ($Major) { $VersionName = "$($parts[0] + 1).0.0" }
elseif ($Minor) { $VersionName = "$($parts[0]).$($parts[1] + 1).0" }
else { $VersionName = "$($parts[0]).$($parts[1]).$($parts[2] + 1)" }
$code++

Write-Host "building $VersionName ($code)"

# ---------------------------------------------------------------- build
if (-not $SkipBuild) {
    Push-Location $root
    try {
        & .\gradlew.bat :app:assembleRelease "-Pglassx.versionCode=$code" "-Pglassx.versionName=$VersionName" --console=plain
        if ($LASTEXITCODE -ne 0) { Fail 'gradle build failed (version.properties left unchanged)' }
    } finally { Pop-Location }
}

# The version file only advances once the build actually succeeded.
[IO.File]::WriteAllText($versionFile, "versionCode = $code`nversionName = $VersionName`n", (New-Object System.Text.UTF8Encoding($false)))
New-Item -ItemType Directory -Force -Path $dist | Out-Null
$apk = Join-Path $dist 'GlassX.apk'
Copy-Item (Join-Path $root 'app\build\outputs\apk\release\app-release.apk') $apk -Force
$size = (Get-Item $apk).Length
$sha = (Get-FileHash $apk -Algorithm SHA256).Hash.ToLower()
Copy-Item $apk (Join-Path $dist "GlassX-$VersionName.apk") -Force
Write-Host ""
Write-Host "APK    $apk ($([math]::Round($size / 1MB, 2)) MB)"
Write-Host "sha256 $sha"
Write-Host "OTA    will be picked up through releases/latest/download/update.json"

# ---------------------------------------------------------------- publish
if ($Publish) {
    & (Join-Path $root 'tools\publish-github.ps1') -Apk $apk -Tag "v$VersionName" -Notes $Notes -Repo $Repo
}
