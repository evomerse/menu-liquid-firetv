# Installer Menu Liquid sur la Fire TV de la personne

Tu aides quelqu'un à installer ce menu sur **sa** Fire TV. Parle sa langue, simplement.

## Règles

- Commence par lire, sans rien modifier. Demande son accord avant de télécharger, d'installer sur la TV, de
  la redémarrer ou de changer un réglage.
- Ne vise que l'adresse IP qu'on te donne (`adb -s <ip>:5555`). D'autres appareils Android peuvent être
  branchés à l'ordinateur.
- Ne désactive et ne désinstalle aucun paquet Amazon (Fire OS 5 le refuse de toute façon).
- N'ajoute au dépôt ni adresse IP, ni numéro de série, ni `debug.keystore`, ni APK.

## Étapes

1. **Compatibilité.** Demande le modèle et la version : Paramètres → Ma Fire TV → À propos. Seul un Fire TV
   Stick 2e génération (AFTT) sous Fire OS 5.2.9.5 a été essayé. Sous Fire OS 6 ou plus, arrête-toi et
   propose https://github.com/humblemuzzu/dumbtv.
2. **Prérequis.** Windows, Git, JDK 17 ou plus récent. Les scripts sont en PowerShell : sur macOS ou Linux,
   adapte-les (aapt2, javac, d8, zipalign, apksigner).
3. **Outils.** Avec son accord, lance `preparer.ps1` : platform-tools (8 Mo), plateforme Android 22 (67 Mo)
   et build-tools 34 (58 Mo) depuis dl.google.com, empreintes vérifiées. Cela vaut acceptation des
   conditions du SDK Android.
4. **TV.** Débogage ADB activé (si le menu développeur manque : 7 appuis sur le nom de l'appareil dans
   « À propos »). Adresse IP dans À propos → Réseau. Le stick doit être alimenté par son adaptateur secteur,
   pas par un port USB d'ordinateur ou de télé.
5. **Autorisation.** `adb connect <ip>:5555` ; si l'état est `unauthorized`, la personne doit accepter la
   demande sur la TV en cochant « Toujours autoriser ».
6. **Installer.** Annonce d'abord les applis qui seront téléchargées et demande l'accord : Jellyfin 0.19.10
   (22 Mo, d'office, `-SansJellyfin` pour s'en passer) et, si la personne le veut, SmartTube 32.80 (26 Mo,
   `-AvecSmartTube`, lecteur YouTube non officiel). Puis `construire.ps1` et `installer.ps1 -Ip <ip>`. Le
   script refuse tout autre système que Fire OS 5 sans `-Force`. Ne monte pas la version de Jellyfin : la
   0.20 exige Android 6. N'essaie pas Prism (YouTube Music) : il exige Android 8.
   **Tailscale** (`-AvecTailscale`, 29 Mo) : seulement si la personne le demande, après lui avoir dit que
   c'est l'adaptation non officielle d'un particulier (drogers0/tailscale-firetv-fireos5), un VPN, compilé en
   mode débogage. N'installe pas les versions F-Droid 1.62 et antérieures (écran noir sur Mali-450). La
   personne se connecte elle-même avec le QR code : ne saisis ni ne recopie aucun code ni identifiant.
7. **Vérifier.**
   - installer.ps1 choisit la veille « horloge » (`settings put secure screensaver_components`) ; dis-le à la
     personne (`-SansVeille` sinon). Elle démarre après le délai de veille réglé sur la TV.
   - `adb shell "dumpsys window windows"` : `mCurrentFocus` doit nommer `com.liquidhome.tv`.
   - Capture : `adb shell screencap -p /data/local/tmp/ml.png`, `adb pull`, puis supprime le fichier.
   - Ouvre les réglages (`adb shell am start -a android.settings.SETTINGS`) : ils doivent rester affichés.
     Puis `adb shell input keyevent 3` : le menu revient après environ 5 s.
   - `adb logcat -d -v brief AndroidRuntime:E *:S` : aucune erreur de `com.liquidhome.tv`.
8. **Terminer.** Explique comment désinstaller, et fais désactiver le débogage ADB.

## Pièges déjà rencontrés

- `adbd` de Fire OS 5 n'accepte qu'une connexion. S'il reste `offline` alors que le port 5555 répond, fais
  débrancher le stick 10 secondes.
- N'utilise jamais `adb logcat` sans `-d` au premier plan, et vérifie `get-state` avant chaque commande :
  sinon adb attend indéfiniment.
- L'écran des Réglages fait partie de l'accueil d'Amazon : `HomeWatcher` ignore donc les ouvertures lancées
  par Amazon lui-même.
- Android 5.1 retarde de 5 s les ouvertures d'écran après la touche Accueil ; le « rideau » les cache.
- Au démarrage, `BOOT_COMPLETED` arrive entre 35 et 69 s ; `WIFI_STATE_CHANGED` vers 23 s : c'est lui qui lance
  la surveillance.
- Accessibilité via ADB : ignorée par Fire OS 5. D'où la lecture du journal (`READ_LOGS`).
- `d8` (build-tools 34) plante sur du code compilé par Java 21 sans l'option `javac -parameters`.
- Mémoire : le stick n'a qu'1 Go. Les images sont mises en cache ; mesure avec
  `adb shell dumpsys meminfo com.liquidhome.tv` après plusieurs appuis sur Accueil (environ 35 Mo attendus).
- Si le menu plante trois fois de suite à l'ouverture, `HomeWatcher` laisse l'accueil d'Amazon.

## Le code

| Fichier | Rôle |
|---|---|
| `src/.../HomeView.java` | tout l'écran, dessiné en 1920x1080, et la navigation |
| `src/.../HomeActivity.java` | télécommande, options, verrou enfant, dock |
| `src/.../Apps.java` | applis installées et vignettes |
| `src/.../HomeWatcher.java` | retour du menu après Accueil et au démarrage |
| `outils/Fond.java`, `outils/Logos.java` | génèrent le fond et les logos |
