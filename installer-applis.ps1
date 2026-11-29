# Installe Jellyfin (et SmartTube avec -AvecSmartTube) depuis les pages officielles de leurs auteurs.
# Les versions sont figees et leur empreinte verifiee. Les applis deja presentes ne sont pas touchees.
param(
    [Parameter(Mandatory = $true)][string]$Ip,
    [string]$Adb,
    [switch]$SansJellyfin,
    [switch]$AvecSmartTube
)

$ErrorActionPreference = 'Stop'
if (-not $Adb) { $Adb = Join-Path $PSScriptRoot 'outils-android\platform-tools\adb.exe' }
if (-not (Test-Path -LiteralPath $Adb)) { throw "adb absent : lance d'abord .\preparer.ps1" }
$device = "${Ip}:5555"
$cache = Join-Path $PSScriptRoot 'outils-android\applis'

$apps = @()
if (-not $SansJellyfin) {
    # 0.19.10 : derniere version qui accepte Android 5.1 (la 0.20 exige Android 6)
    $apps += @{ Name = 'Jellyfin 0.19.10 (22 Mo)'; Package = 'org.jellyfin.androidtv'
        File = 'jellyfin-androidtv-v0.19.10-release.apk'
        Url = 'https://github.com/jellyfin/jellyfin-androidtv/releases/download/v0.19.10/jellyfin-androidtv-v0.19.10-release.apk'
        Sha256 = '8510a517c99927076082917f41bf306dd7a2546c59d492dd11bde18d6e2e4628' }
}
if ($AvecSmartTube) {
    $apps += @{ Name = 'SmartTube 32.80 (26 Mo)'; Package = 'org.smarttube.stable'
        File = 'SmartTube_stable_32.80_armeabi-v7a.apk'
        Url = 'https://github.com/yuliskov/SmartTube/releases/download/32.80s/SmartTube_stable_32.80_armeabi-v7a.apk'
        Sha256 = 'f90eea37b474f848ba37e8bfc37df5ab31517aa41e12d0d38e185e62378488b8' }
}
if (-not $apps) { return }

& $Adb connect $device | Out-Null
if ((& $Adb -s $device get-state | Out-String).Trim() -ne 'device') { throw "TV injoignable ou non autorisee : $device" }
$present = & $Adb -s $device shell 'pm list packages' | ForEach-Object { $_.Trim() }
New-Item -ItemType Directory -Force -Path $cache | Out-Null

foreach ($app in $apps) {
    if ($present -contains "package:$($app.Package)") {
        "$($app.Name) : deja installee, rien a faire"
        continue
    }
    $file = Join-Path $cache $app.File
    if (-not (Test-Path -LiteralPath $file) -or (Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $app.Sha256) {
        "Telechargement de $($app.Name)..."
        & curl.exe -fsSL -o $file $app.Url
        if ($LASTEXITCODE -ne 0) { throw "Echec du telechargement : $($app.Name)" }
    }
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ne $app.Sha256) {
        throw "Empreinte inattendue pour $($app.File) : ne pas installer ce fichier"
    }
    $result = & $Adb -s $device install $file | Out-String
    if ($result -notmatch 'Success') { throw "Installation refusee pour $($app.Name) : $result" }
    "$($app.Name) : installee"
}
