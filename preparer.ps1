# Telecharge les outils Android chez Google (environ 133 Mo), verifie leur empreinte et les range dans
# outils-android\. Les telecharger vaut acceptation des conditions du SDK Android :
# https://developer.android.com/studio/terms
$ErrorActionPreference = 'Stop'
$root = Join-Path $PSScriptRoot 'outils-android'
$cache = Join-Path $root 'telechargements'
New-Item -ItemType Directory -Force -Path $cache | Out-Null
Add-Type -AssemblyName System.IO.Compression.FileSystem

foreach ($tool in 'javac', 'jar', 'keytool') {
    if (-not (Get-Command $tool -ErrorAction SilentlyContinue)) { throw "$tool introuvable : installe un JDK 17 ou plus recent (par exemple Eclipse Temurin)" }
}

function Get-Verified([string]$Name, [string]$Sha1) {
    $file = Join-Path $cache $Name
    if (-not (Test-Path -LiteralPath $file) -or (Get-FileHash -LiteralPath $file -Algorithm SHA1).Hash -ne $Sha1) {
        Write-Host "Telechargement de $Name..."
        & curl.exe -fsSL -o $file "https://dl.google.com/android/repository/$Name"
        if ($LASTEXITCODE -ne 0) { throw "Echec du telechargement de $Name" }
    }
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA1).Hash -ne $Sha1) { throw "Empreinte inattendue pour $Name : ne pas utiliser ce fichier" }
    return $file
}

# Extrait une archive en refusant tout chemin qui sortirait du dossier cible.
function Expand-Zip([string]$Zip, [string]$Target, [string]$Match, [switch]$Flat) {
    $full = [IO.Path]::GetFullPath($Target)
    $archive = [IO.Compression.ZipFile]::OpenRead($Zip)
    try {
        foreach ($entry in $archive.Entries) {
            if ($entry.FullName.EndsWith('/')) { continue }
            if ($Match -and $entry.FullName -notmatch $Match) { continue }
            $relative = if ($Flat) { $entry.Name } else { $entry.FullName }
            $out = [IO.Path]::GetFullPath((Join-Path $full $relative))
            if (-not $out.StartsWith($full + '\')) { throw "Chemin suspect dans l'archive : $($entry.FullName)" }
            New-Item -ItemType Directory -Force -Path (Split-Path $out) | Out-Null
            [IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $out, $true)
        }
    } finally {
        $archive.Dispose()
    }
}

$adb = Join-Path $root 'platform-tools\adb.exe'
if (-not (Test-Path -LiteralPath $adb)) {
    Expand-Zip (Get-Verified 'platform-tools_r37.0.3-win.zip' '7fea85bc18d0480bc81d3603952d666f49496e5a') $root
}
Expand-Zip (Get-Verified 'android-22_r02.zip' '5d1bd10fea962b216a0dece1247070164760a9fc') (Join-Path $root 'sdk\platform') '/android\.jar$' -Flat
# seuls les outils utiles : le reste de l'archive depasse la longueur de chemin de Windows dans certains dossiers
Expand-Zip (Get-Verified 'build-tools_r34-windows.zip' '62cfde1b6fcc3ad12a4d2ba1b537e752768bfd47') (Join-Path $root 'sdk\build-tools') '^[^/]+/((aapt2|zipalign)\.exe|(d8|apksigner)\.bat|[^/]+\.dll|lib/(d8|apksigner)\.jar)$'

"Outils prets dans $root"
"Ensuite : .\construire.ps1 puis .\installer.ps1 -Ip <adresse de la Fire TV>"
