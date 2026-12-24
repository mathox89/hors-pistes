# Le Guetteur

Mod d'horreur pour **Minecraft Java 1.21.1** (Fabric).

## Installation

1. Installer [Fabric Loader](https://fabricmc.net/use/installer/) pour Minecraft 1.21.1.
2. Mettre dans le dossier `mods` : [Fabric API](https://modrinth.com/mod/fabric-api) (version 1.21.1) et `guetteur-1.0.0.jar`.

En multijoueur, le mod doit être installé sur le serveur et chez chaque joueur.

## Principe

Rester dans le noir fait monter ta **peur** (0 à 100). La lumière la fait redescendre.

| Peur | Effet |
|---|---|
| 15+ | Les bords de l'écran s'assombrissent |
| 20+ | Des bruits derrière toi, que toi seul entends |
| 30+ | Le Guetteur peut apparaître |
| 50+ | Battements de cœur |
| 60+ | Les torches proches tombent (sauf si `mobGriefing` est désactivé) |
| 80+ | L'obscurité t'aveugle par moments |

**Le Guetteur** reste figé quand tu le regardes et avance dès que tu détournes les yeux. Si tu le fixes trop
longtemps, il disparaît... ou te prend en chasse. La lumière du jour le chasse. Il lâche des éclats d'ombre.

**Le Talisman du veilleur** (4 lingots d'or autour d'un éclat d'améthyste) te protège tant qu'il est sur toi, mais il
s'use. Il se répare à l'enclume avec des éclats d'ombre.

La peur est désactivée en mode créatif, spectateur et paisible.

## Commandes (opérateur)

- `/guetteur peur <0-100>` : règle ta peur
- `/guetteur invoquer` : le fait apparaître près de toi
- `/gamerule guetteurJumpscares false` : désactive les jumpscares plein écran

## Compiler

Avec Java 21 et Gradle 8.14 : `gradle build`. Le fichier est créé dans `build/libs/`.
Les textures sont générées par `python3 outils/textures.py`.
