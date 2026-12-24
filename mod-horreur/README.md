# Le Guetteur

Mod d'horreur pour **Minecraft Java 1.21.1** (Fabric).

## Installation

1. Installer [Fabric Loader](https://fabricmc.net/use/installer/) pour Minecraft 1.21.1.
2. Mettre dans le dossier `mods` : [Fabric API](https://modrinth.com/mod/fabric-api) (version 1.21.1) et `guetteur-2.0.1.jar`.

Pour avoir aussi le village, la fabrique et la maison du père Noël, ajouter `montagne-noel-1.1.0.jar` (dossier `mod-noel`).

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
| **Lutin possédé** | Rit, puis saute au visage | Le vaincre ou tenir 35 secondes : il redevient lui-même |
| **Mère Noël possédée** | Ses coups étourdissent ; son mari vient parfois l'aider | La vaincre ou tenir 45 secondes |

Toutes disparaissent à la lumière du jour et craignent le talisman. Elles se courbent pour passer les portes et les tunnels.

## Les habitants

Les **lutins** de la fabrique et la **mère Noël** sont paisibles le jour : clic droit pour leur parler, avec un cadeau par
jour. La nuit, si tu t'approches à moins de 9 blocs, l'un d'eux peut se figer et te fixer. Éloigne-toi dans les
3 secondes, sinon il se transforme. Le jour, tout rentre dans l'ordre.

Les **rennes** vivent en hardes là où il neige. Ils aiment les carottes, le blé et les pommes, et fuient les créatures :
un troupeau qui détale est un avertissement. Les animaux et les monstres du jeu portent bonnets, bois et écharpes.

## Les décorations

Onglet « Noël du Guetteur » en créatif. En survie, les recettes sont :

| Décoration | Recette |
|---|---|
| Petit sapin | pépite d'or, pousse de sapin, pot de fleurs (en colonne) |
| Grand sapin | lingot d'or en haut ; feuilles de sapin et petit sapin au milieu ; 2 torches et 1 feuille en bas |
| Cadeaux (x2) | 3 papiers, 1 ficelle, 2 colorants (papier et ruban), sur deux rangs |
| Pile de cadeaux | un cadeau de chaque couleur |
| Guirlande lumineuse (x6) | 3 ficelles au-dessus de poudre lumineuse, torche, poudre lumineuse |
| Guirlande de sapin (x4) | 3 feuilles de sapin au-dessus de colorant rouge, torche, colorant rouge |
| Couronne | 8 feuilles de sapin autour d'un colorant rouge |
| Chaussette (x2) | laine blanche et 3 laines rouges, en forme de chaussette |
| Sucre d'orge (x2) | 4 sucres et 1 colorant rouge |
| Bonhomme de neige | carotte sur 2 blocs de neige |
| Boule à neige | 5 vitres, 1 pousse de sapin, 3 planches |

Les guirlandes, la couronne et les chaussettes s'accrochent aux murs. Le grand sapin demande 3 blocs de haut.

## L'histoire d'Élias

Une cinématique raconte le début de l'histoire à la première entrée dans un monde (Échap pour la passer). On peut la
revoir depuis l'écran d'accueil.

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
- `/guetteur invoquer [guetteur|pere_noel|krampus|lutin|mere_noel]` : fait apparaître une créature près de toi, la nuit ou dans le noir
- `/guetteur phase <0-3>` : règle la phase
- `/guetteur histoire <0-8>` : va à un chapitre (0 recommence, 7 et 8 sont les deux fins)
- `/gamerule guetteurHistoire false` : désactive l'histoire
- `/guetteur cinematique` : rejoue la cinématique
- `/guetteur evenement <nom>` : déclenche une manifestation
- `/guetteur brume <true|false>` : force ou coupe la brume jusqu'au redémarrage
- `/gamerule guetteurCreaturesDeNoel false` : ne garde que le Guetteur ; lutins et mère Noël ne se transforment plus
- `/gamerule mobGriefing false` : empêche les créatures de toucher aux blocs
- `/gamerule guetteurJumpscares false` : désactive les jumpscares plein écran

## Compiler

Avec Java 21 et Gradle 8.14 : `gradle build`. Le fichier est créé dans `build/libs/`.
Les créatures (maillages et textures) sont sculptées par `python3 outils/creatures.py` (numpy et Pillow).
Rennes, lutins, mère Noël, accessoires et décorations : `python3 outils/noel.py`.
Les images de l'accueil et de la cinématique sont des captures du jeu, étalonnées.
Les autres textures sont générées par `python3 outils/textures.py`.
Les sons (boîte à musique, chaînes, grelots, rituel) sont synthétisés par `python3 outils/sons.py` (numpy et ffmpeg).
La mélodie est « Douce nuit » (Franz Xaver Gruber, 1818), dans le domaine public.
