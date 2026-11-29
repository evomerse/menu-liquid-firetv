# Retire le menu : l'accueil d'Amazon revient. -Animations remet aussi leur vitesse d'origine.
param(
    [Parameter(Mandatory = $true)][string]$Ip,
    [string]$Adb,
    [switch]$Animations
)

$ErrorActionPreference = 'Stop'
if (-not $Adb) { $Adb = Join-Path $PSScriptRoot 'outils-android\platform-tools\adb.exe' }
if (-not (Test-Path -LiteralPath $Adb)) { throw "adb absent : lance d'abord .\preparer.ps1" }
$device = "${Ip}:5555"

& $Adb connect $device
if ((& $Adb -s $device get-state | Out-String).Trim() -ne 'device') { throw "TV injoignable ou non autorisee : $device" }

$dream = & $Adb -s $device shell 'settings get secure screensaver_components' | Out-String
if ($dream -match 'com\.liquidhome\.tv') {
    & $Adb -s $device shell 'settings put secure screensaver_components com.amazon.ftv.screensaver/.app.services.ScreensaverService'
}
& $Adb -s $device uninstall com.liquidhome.tv
if ($Animations) {
    foreach ($key in 'window_animation_scale', 'transition_animation_scale', 'animator_duration_scale') {
        & $Adb -s $device shell "settings put global $key 1"
    }
}
& $Adb -s $device shell 'input keyevent 3'
