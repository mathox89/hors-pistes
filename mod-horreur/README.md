# Le Guetteur

Mod d'horreur pour **Minecraft Java 1.21.1** (Fabric).

## Installation

1. Installer [Fabric Loader](https://fabricmc.net/use/installer/) pour Minecraft 1.21.1.
2. Mettre dans le dossier `mods` : [Fabric API](https://modrinth.com/mod/fabric-api) (version 1.21.1) et `guetteur-1.3.0.jar`.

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

## Les créatures

| Créature | Comportement | Point faible |
|---|---|---|
| **Le Guetteur** | Avance quand tu ne le regardes pas | Ne pas le fixer, garder ses distances |
| **Le Père Noël** | Lent, très résistant, annoncé par ses grelots | Jette un biscuit, un gâteau ou une tarte à la citrouille : il s'arrête pour manger |
| **Krampus** | Rapide, bondit, traîne ses chaînes | La lumière des torches et des lanternes le repousse |

Toutes disparaissent à la lumière du jour et craignent le talisman. Elles se courbent pour passer les portes et les tunnels.

## L'histoire d'Élias

Après une minute de survie, tu reçois le **journal d'Élias**, le veilleur qui a laissé s'éteindre la lanterne de son village.
Ouvre-le (clic droit) : la dernière page dit toujours quoi faire. Chaque joueur avance à son rythme.

1. Trouver le campement d'Élias, en suivant la fumée
2. Survivre au Guetteur et ramasser la page qu'il laisse
3. Fabriquer le talisman du veilleur
4. Offrir un biscuit au Père Noël
5. Reprendre la lanterne à Krampus, grâce à la lumière
6. Rallumer la lanterne et tenir 70 secondes près d'elle, la nuit, à ciel ouvert
7. Choisir le sort du Guetteur : il y a deux fins

Journal perdu : un livre et du charbon de bois. Lanterne perdue : une lanterne des âmes entourée de quatre éclats d'ombre.

## La montée en tension

Les phases avancent avec le temps passé en survie. Elles sont conservées à la mort.

| Phase | Temps de jeu | Ce qui s'ajoute |
|---|---|---|
| 0 | début | Silhouette au loin, bruits de pas, bruits de minage. Le Guetteur observe sans attaquer |
| 1 | 20 min | Il attaque. Père Noël et Krampus. Portes qui s'ouvrent, coups à la porte, faux joueur dans le chat |
| 2 | 1 h | Nuits de brume, torches qui s'éteignent en série, panneaux. Les portes et les vitres ne protègent plus |
| 3 | 2 h 30 | Totems, Guetteur plus rapide, manifestations plus fréquentes |

La peur est désactivée en mode créatif, spectateur et paisible.

## Commandes (opérateur)

- `/guetteur peur <0-100>` : règle ta peur
- `/guetteur invoquer [guetteur|pere_noel|krampus]` : fait apparaître une créature près de toi, la nuit ou dans le noir
- `/guetteur phase <0-3>` : règle la phase
- `/guetteur histoire <0-8>` : va à un chapitre (0 recommence, 7 et 8 sont les deux fins)
- `/gamerule guetteurHistoire false` : désactive l'histoire
- `/guetteur evenement <nom>` : déclenche une manifestation
- `/guetteur brume <true|false>` : force ou coupe la brume jusqu'au redémarrage
- `/gamerule guetteurCreaturesDeNoel false` : ne garde que le Guetteur
- `/gamerule mobGriefing false` : empêche les créatures de toucher aux blocs
- `/gamerule guetteurJumpscares false` : désactive les jumpscares plein écran

## Compiler

Avec Java 21 et Gradle 8.14 : `gradle build`. Le fichier est créé dans `build/libs/`.
Les créatures (maillages et textures) sont sculptées par `python3 outils/creatures.py` (numpy et Pillow).
Les autres textures sont générées par `python3 outils/textures.py`.
Les sons (boîte à musique, chaînes, grelots, rituel) sont synthétisés par `python3 outils/sons.py` (numpy et ffmpeg).
La mélodie est « Douce nuit » (Franz Xaver Gruber, 1818), dans le domaine public.
