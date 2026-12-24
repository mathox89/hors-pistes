# La Montagne de Noël

Type de monde pour **Minecraft Java 1.21.1** (Fabric) : hautes montagnes enneigées, forêt de sapins et village de Noël
au sommet.

## Installation

1. Installer Fabric Loader pour Minecraft 1.21.1.
2. Mettre `montagne-noel-1.0.0.jar` et Fabric API (1.21.1) dans le dossier `mods`.
3. Solo > Créer un nouveau monde > onglet **Monde** > **Type : Montagne de Noël**.

Sur un serveur : `level-type=montagne_noel\:montagne_noel` dans `server.properties`, avant la création du monde.

## Le monde

- **Le village** (0, 212, 0) : grand sapin, église et clocher, atelier du père Noël, taverne, chalets meublés, marché,
  patinoire. Les coffres contiennent des cadeaux.
- **La route** part de la porte sud et fait le tour de la montagne jusqu'à la vallée, balisée par des lanternes.
- **La forêt** : sapins de toutes tailles, arbres morts, troncs tombés, rochers. Elle s'éclaircit avec l'altitude.
- **Au loin** : chaînes de montagnes à l'infini, lacs gelés, grottes et minerais.

Le relief est toujours le même, quelle que soit la graine : seuls les minerais et les structures changent.

## Code

- `Relief` : altitude du terrain, plateau, route
- `GenerateurMontagne` : roche, neige, lacs, grottes
- `Foret` : sapins et sous-bois
- `Village` : plan et bâtiments
