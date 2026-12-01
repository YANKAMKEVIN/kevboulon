# Planches et boulons (kevboulon)

Casse-tête de tri par couleurs dans une gare routière à désengorger. Des minibus encombrent la cour ;
on touche celui qui a la voie libre, il file au quai, les voyageurs de sa destination montent dans
l'ordre de la file, et il part une fois plein. La gare est dégagée quand toute la file est partie.

« Planches et boulons » est un nom de travail : le nom public et l'icône restent à choisir.

**Android** : [télécharger la dernière version](https://github.com/YANKAMKEVIN/kevboulon/releases/latest/download/kevboulon.apk)

## Le parti pris

Le genre est dominé par des jeux bien faits mais plombés par la publicité. Celui-ci est aussi soigné
et plus juste :

- aucune publicité imposée, pas de vies, pas d'attente, pas de compte, pas de connexion ;
- annuler, l'indice et recommencer sont gratuits et sans limite ;
- une impasse est signalée dès qu'elle se crée, et l'indice explique pourquoi il conseille ce minibus ;
- un échec s'annule d'un toucher ;
- la couleur n'est jamais seule : chaque destination a son pictogramme, et la palette est vérifiée pour
  les trois daltonismes.

Contenu : 60 niveaux en 6 gares (les 4 premiers apprennent les règles par l'action, une à la fois),
des niveaux sans fin ensuite, un coffre et un tampon toutes les 10 victoires, des nouveautés annoncées
à l'avance (minibus longs, étals, voyageurs mystère), et un départ du jour qui fait grandir une série.

## Architecture

Kotlin Multiplatform et Compose Multiplatform : une seule base de code pour Android et iOS.

| Module | Rôle |
| --- | --- |
| `kit:core` | Socle réutilisable, Kotlin pur : hasard reproductible, sauvegarde versionnée, pile d'écrans |
| `kit:ui` | Socle réutilisable, Compose : vibrations, sons, stockage, retour, veille |
| `core` | Le jeu en Kotlin pur : règles, solveur, générateur, campagne, sauvegarde, scène animée, déroulé d'une partie |
| `composeApp` | Le jeu à l'écran : ViewModels, navigation, interface Compose partagée |
| `androidApp` | Coquille Android |
| `iosApp` | Coquille iOS (projet Xcode généré par XcodeGen) |

Les règles ne connaissent ni l'écran ni l'horloge. La scène (`core/scene`) est une frise chronologique
en Kotlin pur que l'écran lit à chaque image : le plateau ne redessine que pendant une animation.
Tous les niveaux sont vérifiés gagnables par le solveur dans les tests.

## Commandes

```bash
./gradlew ktlintCheck detekt                       # style et analyse
./gradlew :kit:core:jvmTest :core:jvmTest          # moteur (règles, solveur, campagne, sauvegarde, scène)
./gradlew :core:koverVerify                        # couverture du moteur (90 % au moins)
./gradlew :composeApp:desktopTest                  # présentation, palette, parcours d'interface complet
./gradlew :composeApp:run                          # le jeu dans une fenêtre de bureau
./gradlew :androidApp:assembleDebug                # APK de développement
python3 outils/sons.py                             # régénère la banque de sons (synthèse, déterministe)
python3 outils/icone.py                            # régénère icônes et écrans de démarrage
```

Sans SDK Android, seuls `kit:core` et `core` sont inclus : ils se compilent et se testent partout.

## Qualité

La CI bloque sur : ktlint, detekt, tests du moteur avec couverture, tests de présentation, parcours
d'interface complet sur bureau, APK signé et contrôlé (paquet, version, aucune permission réseau),
parcours instrumenté sur émulateur Android avec captures, puis compilation et démarrage sur simulateur
iPhone. Les contrôles d'ergonomie sont automatisés : un seul écran avant de jouer, premier geste en
moins de dix secondes, bouton principal sous le pouce, cibles d'au moins 44 dp, contraste des textes,
simulation des daltonismes.

La version est dans le fichier `VERSION`. Pour signer l'APK avec la clé de Kevin, ajouter les secrets
`ANDROID_KEYSTORE_BASE64` et `ANDROID_KEYSTORE_PASSWORD` au dépôt ; sans eux, l'APK est signé avec une
clé de debug.

## Crédits

Polices Fredoka et Nunito (SIL Open Font License). Sons, musique, icône et illustrations créés pour
le jeu, par synthèse et dessin en code.
