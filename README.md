# Menu Liquid

Un écran d'accueil façon « liquid glass » pour les vieux Fire TV Stick sous **Fire OS 5**, sans root.

![Accueil](docs/accueil.jpg)

| Mes applis | Réglages |
|---|---|
| ![Mes applis](docs/mes-applis.jpg) | ![Réglages](docs/reglages.jpg) |

## Compatibilité

| Appareil | Fire OS | État |
|---|---|---|
| Fire TV Stick 2e génération (AFTT) | 5.2.9.5 | Essayé |
| Autres appareils sous Fire OS 5 | 5.x | Jamais essayé |
| Fire OS 6 et plus | | Non prévu : voir plutôt [dumbtv](https://github.com/humblemuzzu/dumbtv) |

## Ce que ça fait, et ne fait pas

- Accueil avec dock de 5 applis, page « Mes applis », réglages et verrou enfant. Dock au départ : Jellyfin,
  SmartTube, Tailscale et Appstore (les applis absentes sont remplacées par celles d'Amazon).
- Veille « horloge » à la place des photos d'Amazon (`-SansVeille` pour garder celle d'origine). La mise en
  sommeil du stick ne change pas.
- Logos dessinés pour les applis courantes ([planche](docs/logos.jpg)) ; les autres reçoivent une vignette
  composée avec leur icône et leur nom.
- **Ne remplace pas Fire OS.** C'est une application qui passe par-dessus l'accueil d'Amazon.
- Au démarrage, le menu s'affiche environ 25 secondes après la mise sous tension (mesuré sur un Stick 2e
  génération), dès que l'écran d'accueil du système est prêt.
- Après un appui sur Accueil, Android impose environ 5 secondes d'attente, cachées par un écran de
  transition.
- N'accélère pas le stick (le menu occupe environ 35 Mo de mémoire) et ne retire aucune pub système.
- Le verrou enfant n'a pas encore été essayé, et ce n'est pas une protection solide.

## Applis livrées avec le menu

| Appli | Installation |
|---|---|
| [Jellyfin](https://github.com/jellyfin/jellyfin-androidtv) 0.19.10 | d'office (`-SansJellyfin` pour s'en passer). Il faut un serveur Jellyfin. |
| [SmartTube](https://github.com/yuliskov/SmartTube) 32.80 | avec `-AvecSmartTube`. Lecteur YouTube non officiel. |
| [Tailscale 1.104.7 pour Fire OS 5](https://github.com/drogers0/tailscale-firetv-fireos5) | avec `-AvecTailscale`. **Non officiel**, voir ci-dessous. |

Elles sont téléchargées depuis les pages de leurs auteurs, et leur empreinte est vérifiée.

**Tailscale** : la version officielle exige Android 8, et les anciennes affichent un écran noir sur ces
sticks. L'option installe l'adaptation d'un particulier (drogers0), sans lien avec Tailscale Inc. ni avec ce
projet. C'est un VPN : il voit le trafic de la TV. Elle est compilée en mode débogage, donc un ordinateur
autorisé en ADB peut lire ses données : désactivez le débogage ADB ensuite.

[Prism](https://github.com/Yigder/Prism) (YouTube Music) **ne peut pas** être installé sous Fire OS 5 : il
exige Android 8.

## Installer avec Claude

Dans Claude Code, sur un ordinateur du même réseau que la TV :

> Clone https://github.com/evomerse/menu-liquid-firetv et installe-le sur ma Fire TV en suivant CLAUDE.md.

Clonez-le dans un dossier au chemin court (par exemple `C:\menu-liquid`) : Windows limite la longueur des
chemins.

## Installer à la main (Windows)

Il faut Git et un JDK 17 ou plus récent.

1. Sur la TV : Paramètres → Ma Fire TV → Options pour les développeurs → **Débogage ADB : activé**.
2. Notez l'adresse IP : Paramètres → Ma Fire TV → À propos → Réseau.
3. Dans PowerShell, dans le dossier du dépôt :

```powershell
.\preparer.ps1
```

```powershell
.\construire.ps1
```

```powershell
.\installer.ps1 -Ip 192.168.0.10
```

4. Acceptez la demande d'autorisation sur la TV (relancez la dernière commande si besoin).
5. Une fois tout vérifié, **désactivez le débogage ADB** : il permet de contrôler la TV depuis le réseau.

## À la télécommande

| Touche | Effet |
|---|---|
| OK | ouvrir |
| OK maintenu, ou ☰ Menu | options de l'appli : dock, masquer, mode enfant |
| Haut depuis le dock | onglets |
| Retour | revenir à la première appli |
| Menu maintenu 3 s | quitter le verrou enfant |

Si vous désinstallez depuis la TV plutôt qu'avec le script, l'ancienne veille n'est pas rétablie
automatiquement.

## Désinstaller

```powershell
.\desinstaller.ps1 -Ip 192.168.0.10
```

Ou sur la TV : Paramètres → Applications → Gérer les applications installées → Menu Liquid → Désinstaller.

## Ajouter un logo

1. Ajoutez un `case` et un nom dans `outils/Logos.java`.
2. Associez le nom de paquet à l'image dans la méthode `art` de `src/com/liquidhome/tv/Apps.java`.
3. Régénérez les images, puis reconstruisez et réinstallez :

```powershell
java .\outils\Logos.java .\res\drawable-nodpi .\apercu
```

## Licence, crédits et marques

Projet sous [licence MIT](LICENSE). Elle ne donne aucun droit sur les marques représentées.

La détection du bouton Accueil reprend la méthode de
[firehome](https://github.com/whyashthakker/debloat-fire-stick-claude-code) (licence MIT, voir
[THIRD_PARTY.md](THIRD_PARTY.md)).

Les vignettes sont des dessins inspirés des marques concernées, pas leurs logos officiels. Ce projet n'est
affilié ni à Amazon ni à aucune de ces marques. Utilisation à vos risques.
