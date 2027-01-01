# La Montagne de Noël

Type de monde pour **Minecraft Java 1.21.1** (Fabric) : hautes montagnes enneigées, forêt de sapins et village de Noël
au sommet.

## Installation

1. Installer Fabric Loader pour Minecraft 1.21.1.
2. Ce monde est compris dans `guetteur-2.17.0.jar` : mettre ce fichier et Fabric API (1.21.1) dans le dossier `mods`.
3. Solo > Créer un nouveau monde > onglet **Monde** > **Type : Montagne de Noël**.

Sur un serveur : `level-type=montagne_noel\:montagne_noel` dans `server.properties`, avant la création du monde.

## Le monde

- **Le village** (0, 212, 0) : grand sapin, grande église, atelier du père Noël, taverne, chalets meublés, marché,
  patinoire. Les coffres contiennent des cadeaux.
- **L'église** (0, 212, -31), au nord de la place : deux clochers où l'on monte par des échelles (depuis la nef), une tribune
  d'orgue, une crèche avec ses moutons et un sapin entouré de cadeaux.
- **La fabrique** (-84, 212, 2), à l'ouest du village : chaînes d'emballage, établis, bureau... et une cave, sous une
  trappe au fond à gauche.
- **La maison du père Noël** (-84, 212, -17), juste à côté.
- **Le lac gelé**, en contrebas : on y commence la partie. Un sentier balisé de lanternes rejoint la route qui monte au village.
  Une fois le village trouvé, c'est là qu'on réapparaît.
- **La grotte de glace**, sous le lac : une crevasse sur la rive, à droite du sentier, descend jusqu'à une grande salle et à un nid où
  attend un coffre. Avec le Guetteur 2.12, la Noyée y rôde.
- **Le quartier haut** (34, 219, -97), au nord : quatre chalets, une fontaine gelée et l'école abandonnée.
- **Le cimetière** (-42, 214, -106) et sa chapelle, puis, au fond, l'entrée de **la mine des lutins**. Une galerie monte jusqu'à
  **la tanière du géant**, sous le sommet.
- **La neige** tombe en permanence.
- **La route** part de la porte sud et fait le tour de la montagne jusqu'à la vallée, balisée par des lanternes.
- **La forêt** : sapins de toutes tailles, arbres morts, troncs tombés, rochers. Elle s'éclaircit avec l'altitude.
- **Au loin** : chaînes de montagnes à l'infini, lacs gelés, grottes et minerais.

Le relief est toujours le même, quelle que soit la graine : seuls les minerais et les structures changent.

Avec le mod **Guetteur** 2.0 (facultatif), lutins, mère Noël, rennes et décorations sculptées peuplent le village. Sans lui,
ces bâtiments sont décorés avec des blocs du jeu et restent vides.

Le relief a changé en 1.1 (fabrique) et en 1.2 (lac de départ) : créer un nouveau monde pour les voir.
La grotte de glace (1.3) s'ajoute toute seule à un monde créé en 1.2. Le quartier haut, le cimetière et la mine (1.4), puis la grande église (1.5), demandent un nouveau monde.

## Code

- `Relief` : altitude du terrain, plateau, route
- `GenerateurMontagne` : roche, neige, lacs, grottes
- `Foret` : sapins et sous-bois
- `Village` : plan et bâtiments
- `Eglise` : la grande église
- `Sommet` : quartier haut, cimetière, mine et tanière
