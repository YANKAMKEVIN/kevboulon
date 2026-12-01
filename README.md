# Planches et boulons (kevboulon)

Casse-tête d'atelier : des planches peintes sont empilées sur un panneau perforé, tenues par des boulons.
On dévisse un boulon et on le revisse dans un trou libre du panneau. Une planche sans boulon tombe ;
tenue par un seul, elle pivote et pend, le plus long côté en bas ; percée en son milieu, elle reste en
équilibre. Le but : tout faire tomber. Les trous libres sont rares, un boulon caché sous une planche ne
se dévisse pas, et l'ordre des coups compte. Toki, un pic-vert menuisier, tient l'atelier.

« Planches et boulons » est un nom de travail : le nom public et l'icône restent à choisir.

**Android** : [télécharger la dernière version](https://github.com/YANKAMKEVIN/kevboulon/releases/latest/download/kevboulon.apk)

## Le parti pris

Le genre est dominé par des jeux bien faits mais plombés par la publicité. Celui-ci est aussi soigné
et plus juste :

- aucune publicité imposée, pas de vies, pas d'attente, pas de compte, pas de connexion ;
- annuler, l'indice et recommencer sont gratuits et sans limite ;
- une impasse est signalée dès qu'elle se crée, et l'indice explique son coup (« dernier boulon de la
  planche rayée : elle tombe ») ;
- tenir un boulon montre d'avance ce qui va pivoter ou tomber ;
- un échec s'annule d'un toucher ;
- la couleur n'est jamais seule : chaque planche a son motif peint (rayures, pois, chevrons, damier,
  vagues, losanges, anneaux, croix), et la palette est vérifiée pour les trois daltonismes.

Physique discrète et déterministe : pas de simulation continue, chaque coup a une seule issue, que le
solveur connaît. Contenu : 60 niveaux en 6 ateliers (Cotonou, Lomé, Douala, Abidjan, Dakar, Kinshasa ;
les 4 premiers apprennent les règles par l'action, une à la fois), générés puis figés dans le code et
tous vérifiés gagnables, des niveaux sans fin ensuite, un coffre et un tampon toutes les 10 victoires, des
nouveautés annoncées à l'avance (planches en équilibre, planches longues, trous cachés), et un atelier du
jour qui fait grandir une série. Les niveaux générés (sans fin, atelier du jour) sont calculés hors du fil
principal.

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
Le solveur cherche en largeur (les boulons vont et viennent : une recherche en profondeur tournerait en
rond), sur des positions tassées en deux entiers. Le générateur empile des planches au hasard en gardant
l'atelier physiquement cohérent, puis mesure chaque candidat sur toutes ses positions atteignables
(plus courte victoire, part des positions sans issue, pièges du premier coup) pour suivre la courbe.
Tous les niveaux sont vérifiés gagnables par le solveur dans les tests ; `FigerNiveaux` (tests JVM,
`KEV_FIGER=1`) régénère les codes des niveaux 4 à 60.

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

Polices Fredoka et Nunito (SIL Open Font License). Sons (cliquet, bois, sanza), musique, icône et
illustrations créés pour le jeu, par synthèse et dessin en code.
