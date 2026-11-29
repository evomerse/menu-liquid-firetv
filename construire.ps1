# Fabrique menu-liquid.apk sans Gradle. -Sdk : dossier contenant les build-tools et la plateforme Android 22
# (par defaut, celui que remplit preparer.ps1).
param([string]$Sdk)

$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
if (-not $Sdk) { $Sdk = Join-Path $root 'outils-android\sdk' }
if (-not (Test-Path -LiteralPath $Sdk)) { throw "SDK absent : lance d'abord .\preparer.ps1" }
$build = Join-Path $env:TEMP 'menu-liquid-build'   # chemin court : les outils Android supportent mal les longs

function Invoke-Step([string]$Tool, [string[]]$Arguments) {
    & $Tool @Arguments
    if ($LASTEXITCODE -ne 0) { throw "Echec de $Tool (code $LASTEXITCODE)" }
}

$aapt2 = Get-ChildItem -LiteralPath $Sdk -Recurse -Filter aapt2.exe | Select-Object -First 1
$jar = Get-ChildItem -LiteralPath $Sdk -Recurse -Filter android.jar | Select-Object -First 1
if (-not $aapt2 -or -not $jar) { throw "build-tools ou android.jar introuvables dans $Sdk" }
$tools = $aapt2.DirectoryName

if (Test-Path -LiteralPath $build) { Remove-Item -LiteralPath $build -Recurse -Force }
New-Item -ItemType Directory -Path "$build\gen", "$build\classes", "$build\dex" | Out-Null

Invoke-Step $aapt2.FullName @('compile', '--dir', "$root\res", '-o', "$build\res.zip")
Invoke-Step $aapt2.FullName @('link', '-o', "$build\unsigned.apk", '-I', $jar.FullName,
    '--manifest', "$root\AndroidManifest.xml", '--java', "$build\gen",
    '--min-sdk-version', '22', '--target-sdk-version', '22',
    '--version-code', '1', '--version-name', '1.0', "$build\res.zip")

$sources = @(Get-ChildItem -LiteralPath "$root\src", "$build\gen" -Recurse -Filter *.java | ForEach-Object FullName)
# -parameters : sans les noms de parametres, d8 (build-tools 34) plante sur les classes compilees par Java 21.
Invoke-Step 'javac' (@('--release', '8', '-parameters', '-encoding', 'UTF-8', '-Xlint:-options',
    '-classpath', $jar.FullName, '-d', "$build\classes") + $sources)
Invoke-Step 'jar' @('cf', "$build\classes.jar", '-C', "$build\classes", '.')
Invoke-Step "$tools\d8.bat" @('--min-api', '22', '--lib', $jar.FullName, '--output', "$build\dex", "$build\classes.jar")
Invoke-Step 'jar' @('uf', "$build\unsigned.apk", '-C', "$build\dex", 'classes.dex')
Invoke-Step "$tools\zipalign.exe" @('-f', '4', "$build\unsigned.apk", "$build\aligned.apk")

# Cle de signature locale : la conserver pour pouvoir mettre l'appli a jour sans la desinstaller.
$keystore = Join-Path $root 'debug.keystore'
if (-not (Test-Path -LiteralPath $keystore)) {
    Invoke-Step 'keytool' @('-genkeypair', '-keystore', $keystore, '-storepass', 'android', '-keypass', 'android',
        '-alias', 'menu', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000', '-dname', 'CN=Menu Liquid')
}
Invoke-Step "$tools\apksigner.bat" @('sign', '--ks', $keystore, '--ks-pass', 'pass:android',
    '--key-pass', 'pass:android', '--out', "$root\menu-liquid.apk", "$build\aligned.apk")

"APK pret : $root\menu-liquid.apk ($((Get-Item -LiteralPath "$root\menu-liquid.apk").Length) octets)"
