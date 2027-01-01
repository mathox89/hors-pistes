# Le Guetteur

Mod d'horreur pour **Minecraft Java 1.21.1** (Fabric).

## Installation

1. Installer [Fabric Loader](https://fabricmc.net/use/installer/) pour Minecraft 1.21.1.
2. Mettre dans le dossier `mods` : [Fabric API](https://modrinth.com/mod/fabric-api) (version 1.21.1) et `guetteur-2.17.0.jar`.

Le monde « Montagne de Noël » (village, fabrique, maison du père Noël) est compris dans le fichier. Si `montagne-noel-….jar` est encore
dans `mods`, le supprimer : sinon c'est lui qui est utilisé.

Pour compiler : d'abord `mod-noel`, puis `mod-horreur`.

En multijoueur, le mod doit être installé sur le serveur et chez chaque joueur.

## Principe

Rester dans le noir fait monter ta **peur** (0 à 100). La lumière la fait redescendre. La **jauge** est le cœur à gauche de la vie.

| Peur | Effet |
|---|---|
| 15+ | Les bords de l'écran s'assombrissent |
| 20+ | Des bruits derrière toi, que toi seul entends |
| 30+ | Le Guetteur peut apparaître |
| 50+ | Battements de cœur |
| 60+ | Les torches proches tombent (sauf si `mobGriefing` est désactivé) |
| 80+ | L'obscurité t'aveugle par moments |
| 100 | Crise de **panique** : 10 secondes où l'image tremble, où l'on marche moins vite et voit de faux monstres. Puis un vrai surgit dans le dos, et la peur retombe à 50 |

Pour se calmer : un **chocolat chaud** (bol, 2 biscuits, boule de neige ; -50 et la crise s'arrête), un feu de camp à moins de 4 blocs, un
habitant à moins de 6, ou la lumière. Lampe torche allumée en main, la peur monte deux fois moins vite. Elle monte aussi moins vite en Facile
et plus vite en Cauchemar. Après une crise, on a environ deux minutes et demie de répit.

**Le Guetteur** reste figé quand tu le regardes et avance dès que tu détournes les yeux. Si tu le fixes trop
longtemps, il disparaît... ou te prend en chasse. La lumière du jour le chasse. Il lâche des éclats d'ombre.

**Les Épées de Noël** se fabriquent avec des cadeaux, une par couleur. Chacune améliore la précédente et garde ses enchantements :

| Épée | Recette | Dégâts | Contre les créatures du mod |
|---|---|---|---|
| Verte | 4 cadeaux verts et un bâton | 7 | 10 |
| Rouge | 4 cadeaux rouges autour de la verte | 8 | 14 |
| Bleue | 4 cadeaux bleus autour de la rouge | 9 | 17 |
| En or | 4 cadeaux dorés autour de la bleue | 11 | 20 |

Pour comparer, une épée en fer fait 6 et une épée en diamant 7. La commande `/epee verte`, `rouge`, `bleue` ou `or` les donne en solo.

**Le Talisman du veilleur** (4 lingots d'or autour d'un éclat d'améthyste ou d'ombre) te protège tant qu'il est sur toi, mais il
s'use. Il se répare à l'enclume avec des éclats d'ombre.

## Les créatures

| Créature | Comportement | Point faible |
|---|---|---|
| **Le Guetteur** | Avance quand tu ne le regardes pas | Ne pas le fixer, garder ses distances |
| **Le Père Noël** | Lent, très résistant, annoncé par son rire, ses grelots et une musique qui enfle à son approche | Jette un biscuit, un gâteau ou une tarte à la citrouille : il s'arrête pour manger |
| **Krampus** | Rapide, bondit, traîne ses chaînes | La lumière des torches et des lanternes le repousse |
| **Lutin possédé** | Rit, puis saute au visage | Le vaincre ou tenir 35 secondes : il redevient lui-même |
| **Mère Noël possédée** | Ses coups étourdissent ; son mari vient parfois l'aider | La vaincre ou tenir 45 secondes |
| **La Noyée du lac** | Aveugle, elle chasse au bruit et court à quatre pattes ; ne quitte pas la grotte de glace | Avancer accroupi, ou ne plus bouger quand elle est loin |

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

Élias gardait la lanterne qui protégeait le village. Une nuit, il s'est endormi : elle s'est éteinte, et une ombre a changé
les villageois en monstres. Tu reçois son **journal** au début de la partie : à toi de retrouver ses pages et de rallumer
la lanterne.

Le **livre du veilleur**, donné au début (clic droit, ou touche **G**), explique quoi faire le jour et la nuit, la peur, rappelle la
quête en cours et montre comment fabriquer chaque objet du mod. Perdu : un livre et une torche.

La **carte**, en haut à gauche, montre le terrain, l'endroit où aller et quoi faire (touche **M** pour la cacher). Un point
vert marque les lutins et la mère Noël, un point brun les rennes. Les monstres, eux, n'y sont pas. Le journal
raconte l'histoire en détail. Chaque joueur avance à son rythme, en survie et hors difficulté Paisible.

0. Avec la Montagne de Noël, la partie commence sur un lac gelé, dans le brouillard : trouver le village en suivant les lanternes
1. Trouver le campement d'Élias, marqué sur la carte, et ouvrir le tonneau
2. Rencontrer le Guetteur, la nuit, et ramasser la page qu'il laisse en partant
3. Fabriquer le talisman du veilleur
4. Jeter un biscuit au Père Noël, que le talisman arrête à quelques pas
5. Affronter Krampus la nuit : il lâche la lanterne au premier coup, à la lumière d'une torche ou après quelques secondes
6. Rallumer la lanterne et tenir 70 secondes près d'elle, la nuit, à ciel ouvert
7. Choisir le sort du Guetteur : pardon ou vengeance

Puis vient la suite, la même pour les deux choix :

8. Rallumer les 4 veilleuses des chemins
9. Retrouver les 5 cadeaux perdus par les enfants (l'un d'eux est piégé)
10. Guérir 3 lutins possédés, la nuit, en leur offrant un sucre d'orge (clic droit)
11. Fabriquer une boule à neige et l'offrir à la mère Noël possédée
12. Entrer dans le repaire de Krampus, lui prendre la clé et délivrer Lila, Tom et Nino
13. Dresser un grand sapin dehors, clic droit dessus, repousser les vagues et vaincre l'Ombre

Pour l'Ombre, prévoir une épée et une armure en fer. Rester près du sapin soigne. En cas de mort, on revient près du sapin avec ses objets,
face à l'Ombre seule, qui garde ses blessures.

L'Ombre se bat en trois temps : elle attaque ; à la moitié de sa vie, elle plonge tout dans le noir, disparaît et ressort dans le dos ; au
dernier quart, elle se cache parmi trois doubles qui s'évanouissent au premier coup. La vraie est celle qui saigne.

Après la fête, l'histoire continue sur la route qui sort du village par la porte sud :

14. Suivre la route et retrouver les 4 lettres de Baptiste, le facteur disparu
15. Rallumer le foyer du relais, à mi-chemin, et tenir une minute face aux monstres
16. Descendre jusqu'à la chapelle de la vallée et sonner la cloche 3 fois, en survivant après chaque coup
17. Sonner encore pour rentrer au village avec Baptiste, et lire la dernière lettre

Enfin, une minute après la dernière lettre, la montagne au nord du village (il faut un monde créé avec la Montagne de Noël 1.4) :

18. Retrouver le cœur d'Anna dans la grotte de glace, sous le lac
19. Le lui rendre sur sa tombe, au cimetière : clic droit
20. Lire les 3 registres de la mine, et survivre aux lutins après le deuxième
21. Vaincre le géant dans sa tanière. Bras levés, il va frapper le sol : reculer ou sauter. Gelé par le Cœur de glace, il prend deux fois
    plus de dégâts. Il garde ses blessures si l'on meurt ou si l'on s'enfuit
22. Sortir par la brèche, au lever du jour

En cas de mort au relais ou à la chapelle, on revient sur place et l'épreuve reprend. Sans le mod Montagne de Noël, ces lieux
apparaissent autour du joueur.

Si une créature est attendue, essayer de dormir la fait venir.

Journal perdu : un livre et du charbon de bois. Lanterne perdue : une lanterne des âmes entourée de quatre éclats d'ombre.

## Le brouillard et la lampe torche

Il y a du brouillard en permanence dehors ; il s'épaissit autour du lac au début, puis certaines nuits à partir de la phase 2.
Chaque joueur reçoit une **lampe torche** : tenue en main, elle éclaire ce qu'il regarde et perce un peu le brouillard (clic droit pour
l'allumer ou l'éteindre). Recette : une vitre, une torche et un lingot de fer, en colonne.

Le brouillard, les lanternes et la lampe torche sont calculés par un shader intégré : la lumière éclaire la brume et les objets la coupent.

## La météo et le ciel

Le temps change tout seul : beau temps, pluie, orage, neige ou tempête de neige. Quand deux beaux jours se suivent, la nuit entre les deux a
son **aurore boréale**. Le soleil, la lune et ses phases, les étoiles, l'aube et le crépuscule sont redessinés.

Le mod mesure le temps que prennent le ciel et la brume, et baisse leur finesse tout seul si la carte graphique peine.

## L'écran de mort

Écran noir, deux yeux s'allument, puis le visage du monstre qui t'a tué apparaît. Quatre autres écrans existent (gel, tombe, liste du
Père Noël, caméra) : ajouter `-Dguetteur.mort=2`, `3`, `4` ou `5` aux arguments Java du lanceur.

## La grotte de glace

Avec la Montagne de Noël, une crevasse bleue s'ouvre au bord du lac de départ, à droite du sentier. Elle descend sous le lac, dans une
grande salle où rôde la **Noyée**. Elle ne voit rien : marcher, courir ou casser des blocs l'attire, avancer accroupi non. Après deux coups
elle disparaît, et revient au bout d'une quarantaine de secondes (dix minutes si on la tue). Tout au fond, son nid cache un coffre avec le
**Cœur de glace** : clic droit pour geler les monstres à moins de 14 blocs pendant 6 secondes, une fois par minute.

## Dans la forêt

De temps en temps, le **père Noël** traverse la forêt avec deux lutins, sa hotte pleine de cadeaux sur le dos : « Ho, ho, ho... Merry
Christmas... ». Ils n'attaquent pas. Si on s'approche, ils s'arrêtent, se retournent et disparaissent.

Là où il neige, la montagne fait entendre des hurlements, des avalanches, une trompe dans la brume ou des enfants qui chantonnent.

## Les jumpscares

Chaque créature a le sien, en images de synthèse réalistes. Un grand, en plein écran, quand un monstre frappe : il fixe, il s'approche dans le
noir, il hurle... et il revient une dernière fois. On est protégé des coups le temps de l'image. Un petit, très bref, quand un monstre apparaît
près du joueur. Pour les couper : `/gamerule guetteurJumpscares false`.

## La musique

Neuf airs jouent pendant la partie, tirés au sort avec un court silence entre deux :

- **le jour**, quatre airs calmes (chants de Noël, piano, harpe, marché) ;
- **la nuit**, quatre airs inquiétants (berceuse fausse, chœur, boîte à musique, bourdon des profondeurs) ;
- **sous terre**, le bourdon et le chœur ;
- **quand un monstre te chasse**, des pas qui courent derrière toi, des chuchotements, un silence, puis des hurlements. Le père Noël et Krampus gardent leur propre musique.

Volume : Options > Musique et sons > Musique.

## Si le jeu rame

Distance d'affichage à 8 ou 10, nuages coupés, graphismes « Rapides », et 4 Go de mémoire pour Minecraft (réglage de l'installation
dans le lanceur).

## La montée en tension

Les phases avancent avec le temps passé en survie. Elles sont conservées à la mort.

| Phase | Temps de jeu | Ce qui s'ajoute |
|---|---|---|
| 0 | début | Silhouette au loin, bruits de pas, bruits de minage. Le Guetteur observe sans attaquer |
| 1 | 8 min | Il attaque. Père Noël et Krampus. Portes qui s'ouvrent, coups à la porte, faux joueur dans le chat |
| 2 | 35 min | Nuits de brume épaisse, torches qui s'éteignent en série, panneaux. Les portes et les vitres ne protègent plus |
| 3 | 1 h 40 | Totems, Guetteur plus rapide, manifestations plus fréquentes |

La peur est désactivée en mode créatif, spectateur et paisible.

## La difficulté

Au début de la partie, un écran propose **Facile**, **Normal** ou **Cauchemar**. Sur un serveur, seul un opérateur choisit, pour tout le monde.
La commande `/niveau` rouvre l'écran à tout moment ; `/niveau facile`, `normal` ou `cauchemar` règle directement.

| | Coups des monstres | Coups reçus par eux | Attente entre deux apparitions | Petits screamers |
|---|---|---|---|---|
| Facile | × 0,6 | × 1,5 | × 1,8 | un sur deux |
| Normal | × 1 | × 1 | × 1 | tous |
| Cauchemar | × 1,5 | × 0,75 | × 0,55 | tous |

## Après le géant

Sa mort est filmée dans le monde lui-même : il s'écroule, la glace éclate et le soleil se lève sur le village. Échap passe la scène.
Des familles s'installent alors dans le quartier haut, l'école rouvre (les enfants y vont le matin), et le soir on tire un feu d'artifice.
Plus aucun monstre du mod ne vient au village, et les lutins ne se transforment plus.

## Commandes (opérateur)

- `/niveau [facile|normal|cauchemar]` : choisit la difficulté (en solo, marche même sans les commandes)
- `/guetteur peur <0-100>` : règle ta peur
- `/guetteur invoquer [guetteur|pere_noel|krampus|lutin|mere_noel]` : fait apparaître une créature près de toi, la nuit ou dans le noir
- `/guetteur phase <0-3>` : règle la phase
- `/ombre` : lance ou relance le combat final, une fois arrivé au bout de l'histoire (en solo, marche même sans les commandes)
- `/guetteur histoire <0-25>` : va à un chapitre (0 recommence, 7 et 8 sont les deux choix, 9 commence la suite, 16 la route)
- `/gamerule guetteurHistoire false` : désactive l'histoire
- `/guetteur cinematique` : rejoue la cinématique du début ; `/guetteur cinematique fin` : celle de la fête ; `/guetteur cinematique geant` : la mort du géant, sur place
- `/guetteur village` : fait revivre le quartier haut sans attendre la fin
- `/guetteur meteo <soleil|pluie|orage|neige|tempete|aurore|auto>` : choisit le temps ; `auto` le laisse changer seul
- `/guetteur evenement <nom>` : déclenche une manifestation
- `/guetteur brume <true|false>` : force ou coupe la brume jusqu'au redémarrage
- `/guetteur jumpscare <0-4> [bref]` : montre un jumpscare ; `/guetteur bruit <0-4>` : joue un bruit de la montagne
- `/gamerule guetteurBrouillard false` : enlève le brouillard permanent
- `/gamerule guetteurCreaturesDeNoel false` : ne garde que le Guetteur ; lutins et mère Noël ne se transforment plus
- `/gamerule mobGriefing false` : empêche les créatures de toucher aux blocs
- `/gamerule guetteurJumpscares false` : désactive tous les jumpscares
- `/gamerule guetteurVitesseJour <1-20>` : la journée passe 3 fois plus vite par défaut (1 = durée normale) ; la nuit ne change pas
- `/gamerule guetteurGarderInventaire false` puis `/gamerule keepInventory false` : perdre de nouveau ses objets en mourant

## Compiler

Avec Java 21 et Gradle 8.14 : `gradle build`. Le fichier est créé dans `build/libs/`.
Les monstres sont sculptés par `python3 outils/corps/sculpter.py` (ou suivi de leurs noms) : la forme est décrite dans
`outils/corps/corps.frag`, avec les mêmes visages que les jumpscares, puis Blender (`pip install bpy`) la réduit et la déplie. La peau
d'un seul tenant se plie avec les os (`Peau.java`). Il faut aussi numpy, Pillow, Node, Playwright et Chromium.
Rennes, lutins, mère Noël, accessoires et décorations : `python3 outils/noel.py`.
Les images de l'accueil et de la cinématique sont des captures du jeu, étalonnées.
Les visages des jumpscares sont sculptés et éclairés par `outils/visages/visage.frag`, un programme de rendu 3D ; `python3 outils/visages/tout.py`
refait les trente images (Node, Playwright, Chromium). Leurs sons : `python3 outils/sursauts.py`, après `sons.py` et `voix.py`. Les traces de
sang : `python3 outils/sursaut.py`.
Les autres textures sont générées par `python3 outils/textures.py`.
Les sons (musiques, boîte à musique, chaînes, grelots, rituel) sont synthétisés par `python3 outils/sons.py` (numpy, ffmpeg et espeak-ng pour la voix du père Noël). Les musiques de fond viennent de `python3 outils/musiques.py`, à lancer après.
Les mélodies sont dans le domaine public : « Douce nuit » (Franz Xaver Gruber, 1818), « Mon beau sapin » (traditionnel) et
« Vive le vent » (James Pierpont, 1857).
