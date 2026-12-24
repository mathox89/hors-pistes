package fr.montagnenoel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;

/**
 * La montagne derrière le village : le quartier haut et son école, le cimetière et sa chapelle, puis, sous la crête, la mine
 * des lutins et la tanière du géant. Relief et galeries sont de pures fonctions de la position ; le décor passe par le plan
 * de {@link Village}.
 */
final class Sommet {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState LUEUR = Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, 13);
    private static final BlockState AMES = Blocks.SOUL_LANTERN.defaultBlockState();
    private static final BlockState AMES_SUSPENDUE = AMES.setValue(LanternBlock.HANGING, true);

    // Replats : centre, rayon, altitude, largeur du raccord avec la pente.
    private static final double[] QUARTIER = {34, -97, 25, 219.35, 11};
    private static final double[] CIMETIERE = {-42, -106, 18, 214.35, 10};
    /** Le balcon où débouche la tanière. */
    private static final double[] BALCON = {16, -121, 3.5, 234.35, 5};
    private static final double[][] REPLATS = {QUARTIER, CIMETIERE, BALCON};
    /** Chemins : x, z, altitude. */
    private static final double[][] VERS_QUARTIER = {{30, -51, 212.35}, {31, -62, 215.2}, {33, -73, 219.35}, {34, -80, 219.35}};
    private static final double[][] VERS_CIMETIERE = {{-30, -51, 212.35}, {-32, -68, 212.8}, {-38, -82, 213.7}, {-42, -90, 214.35}};
    /** Du balcon au quartier haut, en contournant l'école par derrière. */
    private static final double[][] DESCENTE = {{17, -121, 234.35}, {25, -129, 230.2}, {36, -133, 226}, {48, -129, 221.8}, {52, -117, 219.35}, {48, -110, 219.35}};
    private static final double[][][] CHEMINS = {VERS_QUARTIER, VERS_CIMETIERE, DESCENTE};
    private static final double[] RACCORDS = {9, 9, 6};

    // Sous terre : x, z, premier bloc libre.
    private static final double[][] TUNNEL = {{-30, -113, 214}, {-26, -115, 214}, {-18, -119, 212}, {-6, -122, 208}, {-2, -124, 206}};
    private static final double[][] GALERIE = {{0, -142, 206}, {-12, -150, 212}, {-22, -142, 217}, {-22, -130, 222}, {-16, -118, 227}, {-9, -113, 231.5}, {-7, -118, 234}};
    private static final double[][] BRECHE = {{4, -128, 234}, {15, -122, 234}};
    private static final double[][][] COULOIRS = {TUNNEL, GALERIE, BRECHE};
    private static final double[] LARGEURS = {2.6, 2.5, 2.3};
    private static final double[] SALLE = {0, -128, 17, 206};
    private static final double[] ANTRE = {-6, -129, 13, 234};

    /** Lieux de l'histoire, connus aussi du mod Le Guetteur : la tombe d'Anna et les trois registres. */
    private static final int[] TOMBE = {-33, -104};
    private static final int[][] REGISTRES = {{-21, -120}, {9, -135}, {-22, -131}};

    /** Textes à écrire une fois les blocs posés : panneaux et livres des pupitres. */
    private static final Map<Long, Map<BlockPos, String>> TEXTES = new HashMap<>();

    private final Village v;

    Sommet(Village village) {
        this.v = village;
    }

    // ------------------------------------------------------------ Relief

    static double amenager(double x, double z, double h) {
        if (x < -80 || x > 80 || z > -48 || z < -150) {
            return h;
        }
        // Assez de roche par-dessus la galerie et la tanière pour qu'elles ne percent pas la falaise.
        double[] g = axe(GALERIE, x, z);
        h = Math.max(h, g[1] + 9 - 2.2 * Math.max(0, g[0] - 5));
        h = Math.max(h, ANTRE[3] + 17 - 2.6 * Math.max(0, Math.hypot(x - ANTRE[0], z - ANTRE[1]) - 10));
        for (double[] r : REPLATS) {
            double d = Math.hypot(x - r[0], z - r[1]);
            if (d < r[2] + r[4]) {
                h += (r[3] - h) * (1 - Bruit.rampe(r[2], r[2] + r[4], d));
            }
        }
        for (int i = 0; i < CHEMINS.length; i++) {
            double[] c = axe(CHEMINS[i], x, z);
            if (c[0] < RACCORDS[i]) {
                h += (c[1] - h) * (1 - Bruit.rampe(2.2, RACCORDS[i], c[0]));
            }
        }
        return h;
    }

    static double distanceChemin(double x, double z) {
        double d = 1000;
        if (x > -80 && x < 80 && z < -40 && z > -150) {
            for (double[][] chemin : CHEMINS) {
                d = Math.min(d, axe(chemin, x, z)[0]);
            }
        }
        return d;
    }

    /** Ni arbre ni rocher sur les replats, ni devant l'entrée de la mine. */
    static boolean bati(double x, double z) {
        for (double[] r : REPLATS) {
            if (Math.hypot(x - r[0], z - r[1]) < r[2] + 4) {
                return true;
            }
        }
        return Math.hypot(x + 24, z + 115) < 8;
    }

    /** Distance à la ligne et altitude de la ligne à cet endroit. */
    private static double[] axe(double[][] points, double x, double z) {
        return GrotteGlace.couloir(points, x, z, 0);
    }

    // ------------------------------------------------------------ Galeries

    private static double fractionSalle(double[] s, double x, double z) {
        return Math.hypot(x - s[0], z - s[1]) / (s[2] + Bruit.fractal(607, x / 8, z / 8, 2) * 2.5);
    }

    private static double solSalle(double[] s, double fraction) {
        return s[3] + 2.5 * Math.pow(Math.min(1.1, fraction), 10);
    }

    /** Premier bloc libre au-dessus du sol sous terre, à l'étage le plus proche de {@code y}. */
    private static int sol(double x, double z, double y) {
        double meilleur = 1000;
        for (int i = 0; i < COULOIRS.length; i++) {
            double[] c = axe(COULOIRS[i], x, z);
            if (c[0] < LARGEURS[i] && Math.abs(c[1] - y) < Math.abs(meilleur - y)) {
                meilleur = c[1];
            }
        }
        for (double[] s : new double[][] {SALLE, ANTRE}) {
            double f = fractionSalle(s, x, z);
            if (f < 1 && Math.abs(s[3] - y) < 5 && Math.abs(s[3] - y) <= Math.abs(meilleur - y) + 1) {
                meilleur = Math.min(meilleur, solSalle(s, f));
            }
        }
        return (int) Math.ceil(meilleur - 0.5);
    }

    private static boolean vide(double x, double y, double z, double[][] couloirs, double salle, double antre, double marge) {
        for (int i = 0; i < couloirs.length; i++) {
            double q = couloirs[i][0] / (LARGEURS[i] + marge);
            if (q < 1 && y >= couloirs[i][1] - marge && y < couloirs[i][1] + (4.3 + marge) * Math.sqrt(1 - q * q)) {
                return true;
            }
        }
        double s = salle - marge / SALLE[2];
        double a = antre - marge / ANTRE[2];
        return s < 1 && y >= solSalle(SALLE, salle) - marge && y < SALLE[3] + 4 + 11 * Math.sqrt(1 - Math.max(0, s) * Math.max(0, s)) + marge
                || a < 1 && y >= solSalle(ANTRE, antre) - marge && y < ANTRE[3] + 4 + 9 * Math.sqrt(1 - Math.max(0, a) * Math.max(0, a)) + marge;
    }

    static void sculpter(int x, int z, BlockState[] colonne, int minY) {
        if (x < -36 || x > 22 || z < -156 || z > -105) {
            return;
        }
        double px = x + 0.5;
        double pz = z + 0.5;
        double[][] couloirs = new double[COULOIRS.length][];
        for (int i = 0; i < couloirs.length; i++) {
            couloirs[i] = axe(COULOIRS[i], px, pz);
        }
        double salle = fractionSalle(SALLE, px, pz);
        double antre = fractionSalle(ANTRE, px, pz);
        for (int y = 198; y < 252 && y - minY < colonne.length; y++) {
            int i = y - minY;
            double py = y + 0.5;
            if (vide(px, py, pz, couloirs, salle, antre, 0)) {
                boolean glace = couloirs[2][0] < LARGEURS[2] && x >= 9 && x <= 11 && py > 234;
                boolean lueur = antre < 1 && y >= 234 && Math.floorMod(x, 5) == 2 && Math.floorMod(z, 5) == 2 && Math.floorMod(y, 4) == 1;
                // Le remblai qui porte les rails du tunnel jusqu'au sol de la grande salle.
                boolean remblai = couloirs[0][0] < 1.9 && y < Math.ceil(couloirs[0][1] - 0.5);
                colonne[i] = remblai ? (Bruit.alea(x, y, z) < 0.5 ? Blocks.GRAVEL : Blocks.COBBLESTONE).defaultBlockState()
                        : glace ? Blocks.BLUE_ICE.defaultBlockState() : lueur ? LUEUR : AIR;
            } else if (vide(px, py, pz, couloirs, salle, antre, 2.5) && !(colonne[i].isAir() && !colonne[i].is(Blocks.CAVE_AIR)) && !colonne[i].is(Blocks.SNOW)) {
                boolean haut = y > 228 && antre < 1.3;
                double g = Bruit.alea(x, y, z);
                double veine = Bruit.b3(613, x / 3.5, y / 3.0, z / 3.5);
                colonne[i] = haut ? g < 0.2 && vide(px, py, pz, couloirs, salle, antre, 1) ? Blocks.PACKED_ICE.defaultBlockState()
                        : g > 0.97 ? Blocks.BONE_BLOCK.defaultBlockState() : GenerateurMontagne.roche(x, y, z)
                        : veine > 0.42 ? Blocks.COAL_ORE.defaultBlockState()
                        : vide(px, py + 1, pz, couloirs, salle, antre, 0) ? (g < 0.4 ? Blocks.GRAVEL : g < 0.6 ? Blocks.COARSE_DIRT : Blocks.COBBLESTONE).defaultBlockState()
                        : GenerateurMontagne.roche(x, y, z);
            }
            if (colonne[i].is(Blocks.SNOW) && !GrotteGlace.porteNeige(colonne[i - 1])) {
                colonne[i] = AIR;
            }
        }
    }

    // ------------------------------------------------------------ Décor

    void dessiner() {
        quartier();
        cimetiere();
        mine();
        taniere();
    }

    private void texte(int x, int y, int z, BlockState support, String cle) {
        v.set(x, y, z, support);
        BlockPos pos = new BlockPos(x, y, z);
        TEXTES.computeIfAbsent(ChunkPos.asLong(pos), k -> new HashMap<>()).put(pos, cle);
    }

    /** Position dans le monde d'un point du repère local de {@link Village}. */
    private void texteLocal(int u, int y, int w, BlockState support, String cle) {
        v.l(u, y, w, support);
        BlockPos pos = v.position(u, y, w);
        TEXTES.computeIfAbsent(ChunkPos.asLong(pos), k -> new HashMap<>()).put(pos, cle);
    }

    /** Écrit panneaux et livres. */
    static void ecrire(WorldGenLevel monde, ChunkPos cp) {
        TEXTES.getOrDefault(cp.toLong(), Map.of()).forEach((pos, cle) -> {
            if (monde.getBlockEntity(pos) instanceof SignBlockEntity panneau) {
                SignText texte = new SignText().setColor(DyeColor.WHITE);
                for (int i = 0; i < 4; i++) {
                    texte = texte.setMessage(i, Component.translatable("panneau.montagne_noel." + cle + "." + i));
                }
                CompoundTag donnees = new CompoundTag();
                donnees.put("front_text", SignText.DIRECT_CODEC.encodeStart(NbtOps.INSTANCE, texte).getOrThrow());
                panneau.loadWithComponents(donnees, monde.registryAccess());
            } else if (monde.getBlockEntity(pos) instanceof ChestBlockEntity coffre) {
                coffre.setLootTable(pos.getY() > 230 ? BuiltInLootTables.ANCIENT_CITY : pos.getY() < 212 ? BuiltInLootTables.ABANDONED_MINESHAFT
                        : BuiltInLootTables.VILLAGE_SNOWY_HOUSE, pos.asLong());
            } else if (monde.getBlockEntity(pos) instanceof LecternBlockEntity pupitre) {
                CompoundTag donnees = new CompoundTag();
                donnees.put("Book", livre(cle).save(monde.registryAccess()));
                pupitre.loadWithComponents(donnees, monde.registryAccess());
            }
        });
    }

    private static ItemStack livre(String cle) {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            pages.add(Filterable.passThrough(Component.translatable("livre.montagne_noel." + cle + "." + i)));
        }
        ItemStack livre = new ItemStack(Items.WRITTEN_BOOK);
        livre.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("..."), "?", 0, pages, true));
        return livre;
    }

    private static BlockState pupitre(Direction versLecteur) {
        return Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, versLecteur).setValue(LecternBlock.HAS_BOOK, true);
    }

    private static BlockState coffre(Direction regard) {
        return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, regard);
    }

    private static BlockState panneau(Direction regard) {
        return Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, Math.floorMod(regard.get2DDataValue() * 4, 16));
    }

    private static BlockState panneauMural(Direction regard) {
        return Blocks.DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, regard);
    }

    private void paver(double[][] segments, int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                double bord = 1.4 + Bruit.alea(x, 621, z) * 0.9;
                for (double[] s : segments) {
                    if (Village.distanceSegment(x, z, s[0], s[1], s[2], s[3]) < bord * s[4]) {
                        double g = Bruit.alea(x, 622, z);
                        v.set(x, v.sol, z, g < 0.4 ? Blocks.COBBLESTONE : g < 0.65 ? Blocks.STONE_BRICKS : g < 0.85 ? Blocks.ANDESITE : Blocks.GRAVEL);
                        v.set(x, v.sol + 1, z, Bruit.alea(x, 623, z) < 0.3 ? GenerateurMontagne.neige(1) : AIR);
                        break;
                    }
                }
            }
        }
    }

    /** Barrière au bord d'un replat, du côté du vide seulement. */
    private void rambarde(double[] r, Block bloc) {
        for (int i = 0; i < 720; i++) {
            double a = i * Math.PI / 360;
            double dx = Math.cos(a);
            double dz = Math.sin(a);
            int x = (int) Math.round(r[0] + dx * (r[2] - 1));
            int z = (int) Math.round(r[1] + dz * (r[2] - 1));
            boolean vide = Relief.hauteur(r[0] + dx * (r[2] + r[4]), r[1] + dz * (r[2] + r[4])) < r[3] - 1.5;
            if (vide && distanceChemin(x + 0.5, z + 0.5) > 3.5) {
                v.set(x, v.sol + 1, z, bloc);
                if (i % 60 == 0) {
                    v.set(x, v.sol + 2, z, Village.LANTERNE);
                }
            }
        }
    }

    // ---- Quartier haut ----

    private void quartier() {
        v.sol = 218;
        paver(new double[][] {{34, -72, 34, -86, 1}, {34, -93, 34, -93.1, 3.4}, {34, -98, 34, -106, 1}, {23, -94, 45, -94, 1}, {24, -84, 44, -84, 1},
                {45, -94, 48, -110, 1}}, 10, 60, -122, -72);
        v.chalet(21, -94, Direction.EAST, 4, 8, 4, Village.CLAIR, 3);
        v.chalet(47, -94, Direction.WEST, 4, 8, 4, Village.BOIS, 5);
        v.chalet(23, -82, Direction.EAST, 4, 8, 4, Village.BOIS, 8);
        v.chalet(45, -82, Direction.WEST, 4, 8, 4, Village.PIERRE, 11);
        ecole();
        fontaine(34, -93);
        for (int[] p : new int[][] {{28, -88}, {40, -88}, {28, -98}, {40, -98}, {31, -76}, {37, -76}}) {
            v.lampadaire(p[0], p[1]);
        }
        v.bonhomme(26, -89, Direction.EAST);
        v.bonhomme(43, -102, Direction.WEST);
        v.traineau(41, -80);
        for (int[] p : new int[][] {{16, -104, 9}, {53, -103, 11}, {29, -78, 7}, {54, -88, 8}, {14, -89, 8}}) {
            v.petitSapin(p[0], p[1], p[2]);
        }
        rambarde(QUARTIER, Blocks.SPRUCE_FENCE);
        v.sol = Relief.SOL_VILLAGE;
    }

    /** Une fontaine prise par le gel au milieu de la place. */
    private void fontaine(int x, int z) {
        int y = v.sol;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                double d = Math.hypot(dx, dz);
                if (d < 2.6) {
                    v.set(x + dx, y + 1, z + dz, d > 1.9 ? Blocks.STONE_BRICKS : Blocks.PACKED_ICE);
                    if (d > 1.9) {
                        v.set(x + dx, y + 2, z + dz, GenerateurMontagne.neige(2));
                    }
                }
            }
        }
        for (int k = 1; k <= 3; k++) {
            v.set(x, y + k, z, Blocks.CHISELED_STONE_BRICKS);
        }
        v.set(x, y + 4, z, Village.LANTERNE);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            v.set(x + d.getStepX(), y + 2, z + d.getStepZ(), Blocks.LIGHT_BLUE_STAINED_GLASS_PANE);
        }
    }

    /** L'école : personne n'y est revenu depuis la nuit où tout s'est éteint. */
    private void ecole() {
        int a = 7;
        int p = 13;
        int m = 5;
        v.repere(34, -106, Direction.SOUTH);
        v.coque(a, p, m, new Village.Style(Blocks.STONE_BRICKS, Blocks.SPRUCE_LOG, Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.SPRUCE_PLANKS,
                Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_DOOR, Blocks.DARK_OAK_TRAPDOOR, Blocks.DARK_OAK_FENCE));
        // Les lampes sont mortes ; il ne reste que deux flammes bleues.
        v.l(-1, 2, -1, AIR);
        v.l(1, 2, -1, AIR);
        for (int w = 1; w < p; w += 3) {
            v.l(a + 1, m - 1, w, AIR);
            v.l(-a - 1, m - 1, w, AIR);
        }
        for (int w = 3; w < p; w += 4) {
            for (int u = -a + 1; u < a; u++) {
                v.l(u, m, w, Village.poutre(Blocks.SPRUCE_LOG, v.droite().getAxis()));
            }
        }
        v.l(-4, m - 1, 3, AMES_SUSPENDUE);
        v.l(4, m - 1, 7, AMES_SUSPENDUE);
        texteLocal(2, 2, -1, panneauMural(Direction.SOUTH), "ecole");
        // Tableau noir et estrade
        for (int u = -4; u <= 4; u++) {
            v.l(u, 1, p - 1, Blocks.SPRUCE_SLAB);
            for (int y = 2; y <= 4; y++) {
                v.l(u, y, p, Math.abs(u) == 4 || y == 4 ? Blocks.STRIPPED_SPRUCE_WOOD : Blocks.GREEN_TERRACOTTA);
            }
        }
        texteLocal(-1, 3, p - 1, panneauMural(Direction.SOUTH), "tableau0");
        texteLocal(1, 3, p - 1, panneauMural(Direction.SOUTH), "tableau1");
        // Bureau du maître, avec le cahier resté ouvert
        v.l(4, 1, p - 3, Blocks.DARK_OAK_PLANKS);
        texteLocal(3, 1, p - 3, pupitre(Direction.NORTH), "cahier");
        v.l(5, 1, p - 3, Blocks.DARK_OAK_PLANKS);
        v.l(5, 2, p - 3, Blocks.SKELETON_SKULL);
        // Trois rangs de petits bureaux, dont certains sont renversés
        for (int w = 2; w <= 8; w += 2) {
            for (int u : new int[] {-5, -3, 3, 5}) {
                double g = Bruit.alea(u, 631, w);
                if (g < 0.15) {
                    v.l(u, 1, w, Blocks.COBWEB);
                    continue;
                }
                v.l(u, 1, w + 1, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
                v.l(u, 1, w, Village.marche(Blocks.SPRUCE_STAIRS, v.face, false));
                if (g > 0.75) {
                    v.l(u, 2, w + 1, Blocks.CANDLE);
                } else if (g > 0.6) {
                    v.orner(u, 2, w + 1, "boule_neige", v.face);
                }
            }
        }
        // Les dessins des enfants, tous pareils
        for (int i = 0; i < 3; i++) {
            texteLocal(-a + 1, 2, 4 + i * 3, panneauMural(v.droite()), "dessin" + i);
        }
        // Porte-manteaux, bibliothèque, neige entrée par les vitres cassées
        for (int y = 1; y <= 3; y++) {
            v.l(a - 1, y, p - 1, Blocks.BOOKSHELF);
            v.l(a - 1, y, p - 2, y == 2 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
        }
        texteLocal(-a + 1, 1, p - 1, coffre(v.face), "coffre");
        for (int cote = -1; cote <= 1; cote += 2) {
            v.l(a * cote, 3, 6, AIR);
            v.l((a - 1) * cote, 1, 6, GenerateurMontagne.neige(4));
            v.l((a - 2) * cote, 1, 1, GenerateurMontagne.neige(2));
        }
        v.l(-3, 2, 0, AIR);
        for (int[] c : new int[][] {{-6, 4, 1}, {6, 4, 12}, {-6, 4, 12}, {6, 4, 2}}) {
            v.l(c[0], c[1], c[2], Blocks.COBWEB);
        }
        v.orner(-5, 1, 1, "petit_sapin", v.face);
        // La cour : deux balançoires et des bonshommes sans visage
        for (int u = -12; u <= -8; u++) {
            v.l(u, 4, 4, Village.poutre(Blocks.SPRUCE_LOG, v.droite().getAxis()));
        }
        for (int y = 1; y <= 3; y++) {
            v.l(-12, y, 4, Blocks.SPRUCE_FENCE);
            v.l(-8, y, 4, Blocks.SPRUCE_FENCE);
        }
        for (int u = -11; u <= -9; u += 2) {
            v.l(u, 3, 4, Blocks.CHAIN);
            v.l(u, 2, 4, Blocks.SPRUCE_SLAB);
        }
    }

    // ---- Cimetière ----

    private void cimetiere() {
        v.sol = 213;
        int cx = (int) CIMETIERE[0];
        paver(new double[][] {{cx, -87, cx, -110, 0.8}, {cx, -103, -34, -103, 0.6}, {cx + 1, -106, -27, -114, 0.7}}, -60, -26, -116, -86);
        chapelle(cx, -111);
        int nom = 0;
        for (int x = -56; x <= -28; x += 4) {
            for (int z = -94; z >= -112; z -= 5) {
                double d = Math.hypot(x - CIMETIERE[0], z - CIMETIERE[1]);
                boolean chapelle = Math.abs(x - cx) < 8 && z < -107;
                boolean anna = Math.hypot(x - TOMBE[0], z - TOMBE[1]) < 4.5;
                boolean passage = Village.distanceSegment(x, z, cx + 1, -106, -27, -114) < 3 || Math.abs(x - cx) < 2;
                if (d > 15 || chapelle || anna || passage) {
                    continue;
                }
                tombe(x, z, nom++);
            }
        }
        tombeAnna();
        // Vieil arbre mort au-dessus d'elle
        for (int y = 1; y <= 7; y++) {
            v.set(-30, v.sol + y, -105, Blocks.DARK_OAK_WOOD);
        }
        int[][] branches = {{-31, 5, -105}, {-32, 6, -105}, {-33, 6, -105}, {-29, 6, -105}, {-28, 7, -105}, {-30, 6, -104}, {-30, 7, -103}, {-30, 7, -106}, {-30, 8, -107}, {-30, 8, -105}};
        for (int[] b : branches) {
            v.set(b[0], v.sol + b[1], b[2], Blocks.DARK_OAK_WOOD);
        }
        v.set(-33, v.sol + 5, -105, AMES_SUSPENDUE);
        // Mur d'enceinte et grille
        for (int i = 0; i < 720; i++) {
            double a = i * Math.PI / 360;
            int x = (int) Math.round(cx + Math.cos(a) * 17);
            int z = (int) Math.round(CIMETIERE[1] + Math.sin(a) * 17);
            if (Math.abs(x - cx) <= 2 && z > -100 || Math.hypot(x + 26, z + 114) < 4) {
                continue;
            }
            v.set(x, v.sol, z, Blocks.COBBLESTONE);
            v.set(x, v.sol + 1, z, Bruit.alea(x, 641, z) < 0.3 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
            v.set(x, v.sol + 2, z, (x + z) % 6 == 0 ? Blocks.STONE_BRICK_WALL : Blocks.IRON_BARS);
        }
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int y = 1; y <= 4; y++) {
                v.set(cx + 3 * cote, v.sol + y, -89, Blocks.STONE_BRICKS);
            }
            v.set(cx + 3 * cote, v.sol + 5, -89, AMES);
        }
        for (int x = cx - 2; x <= cx + 2; x++) {
            v.set(x, v.sol + 5, -89, Blocks.IRON_BARS);
        }
        texte(cx + 3, v.sol + 2, -88, panneauMural(Direction.SOUTH), "cimetiere");
        v.sol = Relief.SOL_VILLAGE;
    }

    private void tombe(int x, int z, int numero) {
        int y = v.sol;
        double g = Bruit.alea(x, 643, z);
        Block[] pierres = {Blocks.STONE_BRICK_WALL, Blocks.MOSSY_STONE_BRICKS, Blocks.COBBLESTONE_WALL, Blocks.CHISELED_STONE_BRICKS, Blocks.POLISHED_ANDESITE};
        v.set(x, y + 1, z, pierres[numero % 5]);
        if (numero % 3 == 0) {
            v.set(x, y + 2, z, Blocks.STONE_BRICK_WALL);
        } else if (numero % 3 == 1) {
            v.set(x, y + 2, z, Blocks.STONE_BRICK_SLAB);
        } else {
            v.set(x, y + 2, z, GenerateurMontagne.neige(2));
        }
        if (g < 0.22) {
            // Celle-ci est ouverte, et vide.
            for (int dz = 1; dz <= 2; dz++) {
                for (int dy = 1; dy >= -2; dy--) {
                    v.set(x, y + dy, z + dz, AIR);
                }
                v.set(x, y - 3, z + dz, Blocks.COARSE_DIRT);
                v.set(x + 1, y + 1, z + dz, Blocks.COARSE_DIRT);
            }
            return;
        }
        for (int dz = 1; dz <= 2; dz++) {
            v.set(x, y, z + dz, Blocks.PODZOL);
            v.set(x, y + 1, z + dz, g < 0.6 ? Blocks.COARSE_DIRT.defaultBlockState() : GenerateurMontagne.neige(5));
        }
        if (numero < 6) {
            texte(x, y + 2, z, panneau(Direction.SOUTH), "tombe" + numero);
            v.set(x, y + 1, z, Blocks.CHISELED_STONE_BRICKS);
        } else if (g > 0.85) {
            v.set(x + 1, y + 1, z, AMES);
        }
    }

    private void tombeAnna() {
        int x = TOMBE[0];
        int z = TOMBE[1];
        int y = v.sol;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = 0; dz <= 3; dz++) {
                v.set(x + dx, y, z + dz, Blocks.POLISHED_ANDESITE);
                v.set(x + dx, y + 1, z + dz, AIR);
            }
        }
        v.set(x, y + 1, z, Blocks.CHISELED_STONE_BRICKS);
        v.set(x, y + 2, z, Blocks.CHISELED_STONE_BRICKS);
        v.set(x, y + 3, z, Blocks.STONE_BRICK_WALL);
        for (int cote = -1; cote <= 1; cote += 2) {
            v.set(x + cote, y + 1, z, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, cote < 0 ? Direction.EAST : Direction.WEST));
            v.set(x + cote, y + 1, z + 2, Blocks.WHITE_CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 3));
        }
        texte(x, y + 2, z + 1, panneauMural(Direction.SOUTH), "anna");
    }

    /** Petite chapelle : sa cloche sonne toute seule. */
    private void chapelle(int x, int z) {
        int a = 4;
        int p = 8;
        int m = 5;
        v.repere(x, z, Direction.SOUTH);
        v.coque(a, p, m, Village.PIERRE);
        v.poutresPlafond(a, p, m, Village.PIERRE);
        for (int w = 2; w < p; w += 3) {
            v.l(0, m - 1, w, AMES_SUSPENDUE);
        }
        v.l(-1, 2, -1, AMES_SUSPENDUE);
        v.l(1, 2, -1, AMES_SUSPENDUE);
        for (int w = 2; w <= 5; w++) {
            v.l(0, 1, w, Blocks.RED_CARPET);
            if (w % 2 == 0) {
                for (int u = 2; u <= 3; u++) {
                    v.l(u, 1, w, Village.marche(Blocks.DARK_OAK_STAIRS, v.face, false));
                    v.l(-u, 1, w, Village.marche(Blocks.DARK_OAK_STAIRS, v.face, false));
                }
            }
        }
        for (int u = -1; u <= 1; u++) {
            v.l(u, 1, p - 1, Blocks.POLISHED_BLACKSTONE_BRICKS);
            v.l(u, 2, p - 1, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 2 + Math.abs(u)).setValue(BlockStateProperties.LIT, u != 0));
        }
        texteLocal(-3, 1, p - 1, coffre(v.face), "coffre");
        // Clocheton sur le faîte
        int y = m + a + 2;
        for (int u = -1; u <= 1; u++) {
            for (int w = 0; w <= 2; w++) {
                boolean coin = u != 0 && w != 1;
                for (int k = 0; k < 4; k++) {
                    v.l(u, y + k, w, k == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : coin ? Blocks.STONE_BRICK_WALL.defaultBlockState() : AIR);
                }
                v.l(u, y + 4, w, Blocks.DARK_OAK_PLANKS);
                v.l(u, y + 5, w, u == 0 && w == 1 ? Blocks.DARK_OAK_FENCE.defaultBlockState() : GenerateurMontagne.neige(3));
            }
        }
        v.l(0, y + 3, 1, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING));
    }

    // ---- Mine ----

    private void mine() {
        cadres(TUNNEL, 6, LARGEURS[0]);
        cadres(GALERIE, 7, LARGEURS[1]);
        rails(TUNNEL);
        // Portail de l'entrée
        texte(-26, 215, -110, panneau(Direction.WEST), "mine");
        v.set(-26, 214, -110, Blocks.COBBLESTONE);
        // Rails de la grande salle, jusqu'au tas de charbon
        rails(new double[][] {{-2, -124, 206}, {3, -127, 206}, {8, -126, 206}, {11, -122, 206}});
        tas(12, -119, 4.2, Blocks.COAL_BLOCK, Blocks.BLACK_CONCRETE_POWDER);
        tas(-11, -138, 3.2, Blocks.COAL_BLOCK, Blocks.GRAVEL);
        // Dortoir des enfants punis : cinq petits lits, cinq noms
        for (int i = 0; i < 5; i++) {
            int x = 3 + i * 2;
            int z = -140 + (i > 2 ? i - 2 : 0);
            int y = plat(x, z, 206);
            plat(x, z + 1, y);
            BlockState lit = Blocks.GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH);
            v.set(x, y, z, lit.setValue(BedBlock.PART, BedPart.HEAD));
            v.set(x, y, z + 1, lit);
            if (i % 2 == 0) {
                plat(x + 1, z, y);
                v.set(x + 1, y, z, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, i == 2));
            }
        }
        // Établi, cages et échafaudage
        for (int i = 0; i < 3; i++) {
            int x = -13 + i;
            int z = -122 - i;
            int y = plat(x, z, 206);
            v.set(x, y, z, new Block[] {Blocks.BARREL, Blocks.SMITHING_TABLE, Blocks.CRAFTING_TABLE}[i]);
        }
        cage(-13, -130);
        cage(13, -130);
        for (int y = 206; y < 214; y++) {
            for (int[] c : new int[][] {{-4, -136}, {-1, -136}, {-4, -139}, {-1, -139}}) {
                v.set(c[0], y, c[1], y == 210 || y == 213 ? Blocks.STRIPPED_SPRUCE_LOG : Blocks.SPRUCE_FENCE);
            }
        }
        for (int x = -4; x <= -1; x++) {
            for (int z = -139; z <= -136; z++) {
                v.set(x, 210, z, Bruit.alea(x, 651, z) < 0.15 ? Blocks.COBWEB : Blocks.SPRUCE_PLANKS);
            }
        }
        // Lanternes au bout de longues chaînes
        for (int[] c : new int[][] {{0, -128}, {8, -133}, {-8, -126}, {5, -118}, {-6, -134}}) {
            int bas = 212 + Math.floorMod(c[0], 3);
            int haut = 206 + 4 + (int) (11 * Math.sqrt(Math.max(0, 1 - Math.pow(fractionSalle(SALLE, c[0] + 0.5, c[1] + 0.5), 2))));
            for (int y = bas + 1; y <= haut; y++) {
                v.set(c[0], y, c[1], Blocks.CHAIN);
            }
            v.set(c[0], bas, c[1], c[0] == 0 ? AMES_SUSPENDUE : Village.SUSPENDUE);
        }
        int yCoffre = plat(14, -125, 206);
        texte(14, yCoffre, -125, coffre(Direction.WEST), "coffre");
        for (int i = 0; i < REGISTRES.length; i++) {
            int[] r = REGISTRES[i];
            int y = plat(r[0], r[1], new int[] {213, 206, 221}[i]);
            texte(r[0], y, r[1], pupitre(i < 2 ? Direction.SOUTH : Direction.WEST), "registre" + i);
            v.set(r[0], y + 1, r[1], AIR);
            // Une lanterne à côté, pour qu'on le voie de loin.
            int lx = r[0] + (i == 1 ? 2 : i == 0 ? 1 : 0);
            int lz = r[1] + (i == 2 ? 1 : 0);
            int ly = plat(lx, lz, y);
            v.set(lx, ly, lz, i == 1 ? Blocks.SPRUCE_FENCE.defaultBlockState() : Village.LANTERNE);
            if (i == 1) {
                v.set(lx, ly + 1, lz, Village.LANTERNE);
            }
        }
        v.hote(3, 207 - v.sol, -121, "minecraft:minecart");
        v.hote(-17, 213 - v.sol, -119, "minecraft:minecart");
    }

    /** Aplanit le sol d'une case sous terre et la dégage ; renvoie la hauteur où poser. */
    private int plat(int x, int z, int y) {
        int s = sol(x + 0.5, z + 0.5, y);
        if (s > 900) {
            s = y;
        }
        v.set(x, s - 1, z, Blocks.COBBLESTONE);
        for (int k = 0; k < 3; k++) {
            v.set(x, s + k, z, AIR);
        }
        return s;
    }

    /** Étais en bois tous les {@code pas} blocs : deux poteaux, une poutre, une lanterne. */
    private void cadres(double[][] points, int pas, double largeur) {
        double reste = pas / 2.0;
        int numero = 0;
        for (int i = 0; i + 1 < points.length; i++) {
            double dx = points[i + 1][0] - points[i][0];
            double dz = points[i + 1][1] - points[i][1];
            double l = Math.hypot(dx, dz);
            for (; reste < l; reste += pas) {
                double x = points[i][0] + dx * reste / l;
                double z = points[i][1] + dz * reste / l;
                double y = points[i][2] + (points[i + 1][2] - points[i][2]) * reste / l;
                boolean libre = fractionSalle(SALLE, x, z) > 1.05 || y > 212;
                for (int[] r : REGISTRES) {
                    libre &= Math.hypot(r[0] - x, r[1] - z) > 3.5 || Math.abs(y - sol(r[0] + 0.5, r[1] + 0.5, y)) > 6;
                }
                if (!libre) {
                    continue;
                }
                int s = (int) Math.ceil(y - 0.5);
                for (double e = -largeur; e <= largeur + 0.01; e += 0.5) {
                    int bx = (int) Math.floor(x - dz / l * e);
                    int bz = (int) Math.floor(z + dx / l * e);
                    if (Math.abs(e) > largeur - 0.3) {
                        for (int k = -1; k < 4; k++) {
                            v.set(bx, s + k, bz, Blocks.STRIPPED_SPRUCE_LOG);
                        }
                    } else {
                        v.set(bx, s + 4, bz, Blocks.SPRUCE_PLANKS);
                    }
                }
                v.set((int) Math.floor(x), s + 3, (int) Math.floor(z), numero++ % 3 == 2 ? AMES_SUSPENDUE : Village.SUSPENDUE);
            }
            reste -= l;
        }
    }

    private void rails(double[][] points) {
        List<int[]> cases = new ArrayList<>();
        for (int i = 0; i + 1 < points.length; i++) {
            for (double t = 0; t <= 1; t += 0.01) {
                int x = (int) Math.floor(points[i][0] + (points[i + 1][0] - points[i][0]) * t);
                int z = (int) Math.floor(points[i][1] + (points[i + 1][1] - points[i][1]) * t);
                int[] fin = cases.isEmpty() ? null : cases.get(cases.size() - 1);
                if (fin != null && fin[0] == x && fin[2] == z) {
                    continue;
                }
                double y = points[i][2] + (points[i + 1][2] - points[i][2]) * t;
                if (fin != null && fin[0] != x && fin[2] != z) {
                    cases.add(new int[] {x, fin[1], fin[2]});
                }
                cases.add(new int[] {x, (int) Math.ceil(y - 0.5), z});
            }
        }
        for (int i = 0; i < cases.size(); i++) {
            int[] c = cases.get(i);
            int[] a = i > 0 ? cases.get(i - 1) : null;
            int[] b = i + 1 < cases.size() ? cases.get(i + 1) : null;
            v.set(c[0], c[1] - 1, c[2], Bruit.alea(c[0], 661, c[2]) < 0.4 ? Blocks.SPRUCE_PLANKS : Blocks.GRAVEL);
            v.set(c[0], c[1], c[2], Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, forme(c, a, b)));
            v.set(c[0], c[1] + 1, c[2], AIR);
            v.set(c[0], c[1] + 2, c[2], AIR);
        }
    }

    private static RailShape forme(int[] c, int[] a, int[] b) {
        boolean est = false;
        boolean ouest = false;
        boolean sud = false;
        boolean nord = false;
        for (int[] n : new int[][] {a, b}) {
            if (n == null) {
                continue;
            }
            if (n[1] > c[1]) {
                return n[0] > c[0] ? RailShape.ASCENDING_EAST : n[0] < c[0] ? RailShape.ASCENDING_WEST : n[2] > c[2] ? RailShape.ASCENDING_SOUTH : RailShape.ASCENDING_NORTH;
            }
            est |= n[0] > c[0];
            ouest |= n[0] < c[0];
            sud |= n[2] > c[2];
            nord |= n[2] < c[2];
        }
        if (est || ouest) {
            return sud ? est ? RailShape.SOUTH_EAST : RailShape.SOUTH_WEST : nord ? est ? RailShape.NORTH_EAST : RailShape.NORTH_WEST : RailShape.EAST_WEST;
        }
        return RailShape.NORTH_SOUTH;
    }

    private void tas(int cx, int cz, double rayon, Block coeur, Block poudre) {
        int r = (int) Math.ceil(rayon);
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                double h = (rayon - Math.hypot(dx, dz)) * 0.9 + Bruit.alea(cx + dx, 671, cz + dz) - 0.3;
                int s = sol(cx + dx + 0.5, cz + dz + 0.5, 206);
                for (int y = 0; s < 212 && y < h; y++) {
                    v.set(cx + dx, s + y, cz + dz, Bruit.alea(cx + dx, y, cz + dz) < 0.55 ? coeur : poudre);
                }
            }
        }
    }

    private void cage(int cx, int cz) {
        int s = 206;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                v.set(cx + dx, s - 1, cz + dz, Blocks.POLISHED_DEEPSLATE);
                for (int y = 0; y < 3; y++) {
                    v.set(cx + dx, s + y, cz + dz, dx == 0 && dz == 0 || dz == 0 && y < 2 && dx * cx < 0 ? AIR : Blocks.IRON_BARS.defaultBlockState());
                }
                v.set(cx + dx, s + 3, cz + dz, Blocks.POLISHED_DEEPSLATE_SLAB);
            }
        }
        v.set(cx, s, cz, Blocks.SKELETON_SKULL);
    }

    // ---- Tanière ----

    private void taniere() {
        int s = (int) ANTRE[3];
        int cx = (int) ANTRE[0];
        int cz = (int) ANTRE[1];
        v.repere(cx, cz, Direction.SOUTH);
        // Montagnes de cadeaux et d'os contre les parois
        for (int i = 0; i < 26; i++) {
            double a = i * 2.399;
            double r = 9.6 + Bruit.alea(i, 681, 0) * 2.2;
            int x = (int) Math.round(cx + Math.cos(a) * r);
            int z = (int) Math.round(cz + Math.sin(a) * r);
            boolean passage = Math.hypot(x + 7, z + 118) < 3.5 || Math.hypot(x - 5, z + 127) < 3.5;
            int y = sol(x + 0.5, z + 0.5, s);
            if (passage || y > s + 3 || y < s) {
                continue;
            }
            v.set(x, y - 1, z, Blocks.PACKED_ICE);
            BlockState objet = switch (i % 5) {
                case 0 -> Blocks.BONE_BLOCK.defaultBlockState();
                case 1 -> Village.decor("pile_cadeaux", Direction.from2DDataValue(i));
                case 2 -> Village.decor("cadeau_rouge", Direction.from2DDataValue(i));
                case 3 -> Blocks.SKELETON_SKULL.defaultBlockState();
                default -> Village.decor("cadeau_or", Direction.from2DDataValue(i));
            };
            v.set(x, y, z, objet == null ? Blocks.RED_WOOL.defaultBlockState() : objet);
            if (i % 5 == 0) {
                v.set(x, y + 1, z, Blocks.SKELETON_SKULL);
            }
        }
        // Son trône, au fond : troncs, peaux et crânes
        int tz = cz - 9;
        for (int dx = -2; dx <= 2; dx++) {
            for (int y = 0; y < 7; y++) {
                v.set(cx + dx, s + y, tz - 1, Math.abs(dx) == 2 ? Village.poutre(Blocks.DARK_OAK_LOG, Direction.Axis.Y) : y < 6 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : AIR);
            }
            for (int dz = 0; dz <= 1; dz++) {
                for (int y = 0; y < 2; y++) {
                    v.set(cx + dx, s + y, tz + dz, Math.abs(dx) == 2 ? Village.poutre(Blocks.DARK_OAK_LOG, Direction.Axis.Z) : Blocks.DARK_OAK_PLANKS.defaultBlockState());
                }
                v.set(cx + dx, s + 2, tz + dz, Math.abs(dx) == 2 ? Village.poutre(Blocks.DARK_OAK_LOG, Direction.Axis.Z) : Blocks.RED_CARPET.defaultBlockState());
            }
        }
        for (int cote = -1; cote <= 1; cote += 2) {
            v.set(cx + 2 * cote, s + 7, tz - 1, Blocks.SKELETON_SKULL);
            v.set(cx + 2 * cote, s + 3, tz + 1, AMES);
        }
        // Chaînes du plafond, avec des cages et des lanternes bleues
        for (int i = 0; i < 9; i++) {
            double a = i * 2.399 + 1;
            double r = 2.5 + i * 0.8;
            int x = (int) Math.round(cx + Math.cos(a) * r);
            int z = (int) Math.round(cz + Math.sin(a) * r);
            double f = fractionSalle(ANTRE, x + 0.5, z + 0.5);
            int haut = s + 4 + (int) (9 * Math.sqrt(Math.max(0, 1 - f * f)));
            int bas = Math.max(s + 7, haut - 4 - i % 3);
            for (int y = bas + 1; y <= haut; y++) {
                v.set(x, y, z, Blocks.CHAIN);
            }
            v.set(x, bas, z, i % 3 == 0 ? Blocks.CHAIN.defaultBlockState() : AMES_SUSPENDUE);
        }
        int yc = sol(cx + 5.5, cz - 7.5, s);
        v.set(cx + 5, yc - 1, cz - 8, Blocks.PACKED_ICE);
        texte(cx + 5, yc, cz - 8, coffre(Direction.SOUTH), "coffre");
        // Le balcon regarde le village
        v.sol = 233;
        for (int i = 0; i < 90; i++) {
            double a = i * Math.PI / 45;
            int x = (int) Math.round(BALCON[0] + Math.cos(a) * 3.2);
            int z = (int) Math.round(BALCON[1] + Math.sin(a) * 3.2);
            if (z > -121 && x > 13 && distanceChemin(x + 0.5, z + 0.5) > 2.5) {
                v.set(x, v.sol + 1, z, Blocks.SPRUCE_FENCE);
            }
        }
        v.sol = Relief.SOL_VILLAGE;
    }
}
