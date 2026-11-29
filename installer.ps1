# Installe le menu sur la Fire TV. -Ip : adresse de la TV (Parametres > Ma Fire TV > A propos > Reseau).
# Jellyfin est installe avec le menu (-SansJellyfin pour s'en passer). Options : -AvecSmartTube,
# -AvecTailscale (adaptation non officielle).
# La veille d'Amazon est remplacee par une horloge (-SansVeille pour la garder).
# -Force : installer meme sur une version de Fire OS jamais testee.
param(
    [Parameter(Mandatory = $true)][string]$Ip,
    [string]$Adb,
    [switch]$SansJellyfin,
    [switch]$AvecSmartTube,
    [switch]$AvecTailscale,
    [switch]$SansVeille,
    [switch]$Force
)

$ErrorActionPreference = 'Stop'
if (-not $Adb) { $Adb = Join-Path $PSScriptRoot 'outils-android\platform-tools\adb.exe' }
if (-not (Test-Path -LiteralPath $Adb)) { throw "adb absent : lance d'abord .\preparer.ps1" }
$device = "${Ip}:5555"
$package = 'com.liquidhome.tv'
$apk = Join-Path $PSScriptRoot 'menu-liquid.apk'
if (-not (Test-Path -LiteralPath $apk)) { throw 'APK absent : lance construire.ps1 d''abord' }

& $Adb connect $device
if ((& $Adb -s $device get-state | Out-String).Trim() -ne 'device') {
    throw "TV injoignable ou non autorisee : $device (accepte la demande sur la TV puis relance)"
}

$maker = (& $Adb -s $device shell getprop ro.product.manufacturer | Out-String).Trim()
$sdk = (& $Adb -s $device shell getprop ro.build.version.sdk | Out-String).Trim()
$model = (& $Adb -s $device shell getprop ro.product.model | Out-String).Trim()
"Appareil : $maker $model (Android sdk $sdk)"
if (($maker -ne 'Amazon' -or $sdk -ne '22') -and -not $Force) {
    throw 'Ce menu est fait pour Fire OS 5 (sdk 22) et n''a ete essaye nulle part ailleurs. -Force pour passer outre.'
}

$result = & $Adb -s $device install -r $apk | Out-String
$result
if ($result -notmatch 'Success') { throw 'Installation refusee' }

# Les applis passent avant le premier affichage du menu, pour figurer d'office dans le dock.
& (Join-Path $PSScriptRoot 'installer-applis.ps1') -Ip $Ip -Adb $Adb -SansJellyfin:$SansJellyfin -AvecSmartTube:$AvecSmartTube -AvecTailscale:$AvecTailscale

# READ_LOGS permet de voir les appuis sur Accueil ; il faut relancer l'appli apres l'avoir accorde.
& $Adb -s $device shell "pm grant $package android.permission.READ_LOGS"
& $Adb -s $device shell "am force-stop $package"
& $Adb -s $device shell "am start -n $package/.HomeActivity"

if (-not $SansVeille) {
    # l'heure sur le fond du menu, a la place des photos d'Amazon ; desinstaller.ps1 remet l'origine
    & $Adb -s $device shell "settings put secure screensaver_components $package/.ClockDream"
}
