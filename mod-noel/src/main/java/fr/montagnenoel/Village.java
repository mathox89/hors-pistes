package fr.montagnenoel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.storage.loot.LootTable;

/** Plan du village, dessiné une seule fois en mémoire puis recopié chunk par chunk. */
final class Village {
    private static final int S = Relief.SOL_VILLAGE;
    private static final ResourceKey<LootTable> CADEAUX = ResourceKey.create(Registries.LOOT_TABLE, MontagneNoel.id("chests/cadeaux"));
    static final BlockState AIR = Blocks.AIR.defaultBlockState();
    static final BlockState LANTERNE = Blocks.LANTERN.defaultBlockState();
    static final BlockState SUSPENDUE = LANTERNE.setValue(LanternBlock.HANGING, true);
    static final BlockState AIGUILLES = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);

    /** Un style de chalet : soubassement, poutres, murs, toit et boiseries. */
    record Style(Block base, Block poutre, Block mur, Block toit, Block bordure, Block porte, Block volet, Block barriere) {
    }

    static final Style CLAIR = new Style(Blocks.COBBLESTONE, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.WHITE_TERRACOTTA,
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.DARK_OAK_FENCE);
    static final Style BOIS = new Style(Blocks.STONE_BRICKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS,
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR, Blocks.SPRUCE_FENCE);
    static final Style PIERRE = new Style(Blocks.STONE_BRICKS, Blocks.DARK_OAK_LOG, Blocks.STONE_BRICKS,
            Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.DARK_OAK_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.DARK_OAK_FENCE);

    private static Map<Long, Map<BlockPos, BlockState>> parChunk;
    /** Êtres à faire naître avec le village, par chunk. Ceux du mod « guetteur » sont ignorés s'il est absent. */
    private static final Map<Long, List<Hote>> HOTES = new HashMap<>();

    private record Hote(BlockPos pos, String type) {
    }

    private final Map<BlockPos, BlockState> blocs = new LinkedHashMap<>();

    // Repère local du bâtiment en cours : u vers la droite, v vers le fond, façade tournée vers « face ».
    private int ox;
    private int oz;
    Direction face = Direction.SOUTH;
    /** Bloc de sol du quartier en cours. */
    int sol = S;

    static void poser(WorldGenLevel monde, ChunkAccess chunk) {
        ChunkPos cp = chunk.getPos();
        Map<BlockPos, BlockState> liste = plan().get(cp.toLong());
        if (liste == null) {
            return;
        }
        RandomSource hasard = RandomSource.create(cp.toLong());
        liste.forEach((pos, etat) -> {
            monde.setBlock(pos, etat, 2);
            // Raccorde barrières, vitres et escaliers au chargement du chunk.
            chunk.markPosForPostprocessing(pos);
            if (etat.is(Blocks.CHEST) || etat.is(Blocks.BARREL)) {
                RandomizableContainer.setBlockEntityLootTable(monde, hasard, pos, CADEAUX);
            }
            if (etat.is(Blocks.RED_BED) && etat.getValue(BedBlock.PART) == BedPart.FOOT) {
                habitant(monde, pos.above());
            }
        });
        for (Hote h : HOTES.getOrDefault(cp.toLong(), List.of())) {
            BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(h.type)).ifPresent(type -> {
                Entity e = type.create(monde.getLevel());
                if (e != null) {
                    e.moveTo(h.pos.getX() + 0.5, h.pos.getY(), h.pos.getZ() + 0.5, hasard.nextFloat() * 360, 0);
                    if (e instanceof Mob m) {
                        m.setPersistenceRequired();
                    }
                    monde.addFreshEntity(e);
                }
            });
        }
    }

    private static void habitant(WorldGenLevel monde, BlockPos pos) {
        Villager villageois = EntityType.VILLAGER.create(monde.getLevel());
        if (villageois != null) {
            villageois.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
            villageois.setVillagerData(villageois.getVillagerData().setType(VillagerType.SNOW).setProfession(VillagerProfession.NONE));
            villageois.setPersistenceRequired();
            monde.addFreshEntity(villageois);
        }
    }

    private static synchronized Map<Long, Map<BlockPos, BlockState>> plan() {
        if (parChunk == null) {
            Village v = new Village();
            v.dessiner();
            Map<Long, Map<BlockPos, BlockState>> decoupe = new HashMap<>();
            v.blocs.forEach((pos, etat) -> decoupe.computeIfAbsent(ChunkPos.asLong(pos), k -> new LinkedHashMap<>()).put(pos, etat));
            parChunk = decoupe;
        }
        return parChunk;
    }

    private void dessiner() {
        rues();
        // Nord : l'église entre deux chalets.
        eglise(0, -31, Direction.SOUTH);
        chalet(-19, -29, Direction.SOUTH, 4, 9, 4, CLAIR, 1);
        chalet(19, -29, Direction.SOUTH, 4, 9, 4, BOIS, 2);
        // Ouest : l'atelier du père Noël. Est : la taverne.
        atelier(-30, 0, Direction.EAST);
        chalet(30, 0, Direction.WEST, 6, 12, 5, PIERRE, 3);
        chalet(-31, 19, Direction.EAST, 4, 8, 4, BOIS, 4);
        chalet(31, -19, Direction.WEST, 4, 8, 4, CLAIR, 5);
        chalet(31, 19, Direction.WEST, 4, 8, 4, BOIS, 6);
        chalet(-31, -19, Direction.EAST, 4, 8, 4, CLAIR, 7);
        // Sud : deux chalets de part et d'autre de la porte.
        chalet(-14, 29, Direction.NORTH, 4, 9, 4, BOIS, 8);
        chalet(14, 29, Direction.NORTH, 4, 9, 4, CLAIR, 9);
        porteVillage();
        terrasse();
        patinoire(36, 41);
        grandSapin();
        for (int[] e : new int[][] {{-13, -13}, {13, -13}, {-13, 13}, {13, 13}}) {
            etal(e[0], e[1], e[1] < 0 ? Direction.SOUTH : Direction.NORTH);
        }
        for (int i = 0; i < 12; i++) {
            double a = (i + 0.5) * Math.PI / 6;
            lampadaire((int) Math.round(Math.cos(a) * 21), (int) Math.round(Math.sin(a) * 21));
        }
        bonhomme(-8, 21, Direction.NORTH);
        bonhomme(27, 33, Direction.EAST);
        bonhomme(-21, -14, Direction.SOUTH);
        traineau(-22, 8);
        for (int i = 0; i < 4; i++) {
            hote(-23 + i % 2 * 2, 1, 2 + i / 2 * 3, "guetteur:renne");
        }
        sapinsVillage();
        new Sommet(this).dessiner();
    }

    // ---- Outils ----

    void set(int x, int y, int z, BlockState etat) {
        blocs.put(new BlockPos(x, y, z), etat);
    }

    void set(int x, int y, int z, Block bloc) {
        set(x, y, z, bloc.defaultBlockState());
    }

    void repere(int x, int z, Direction versRue) {
        ox = x;
        oz = z;
        face = versRue;
    }

    Direction droite() {
        return face.getCounterClockWise();
    }

    BlockPos position(int u, int y, int v) {
        Direction d = droite();
        return new BlockPos(ox + d.getStepX() * u - face.getStepX() * v, sol + y, oz + d.getStepZ() * u - face.getStepZ() * v);
    }

    void l(int u, int y, int v, BlockState etat) {
        Direction d = droite();
        set(ox + d.getStepX() * u - face.getStepX() * v, sol + y, oz + d.getStepZ() * u - face.getStepZ() * v, etat);
    }

    void l(int u, int y, int v, Block bloc) {
        l(u, y, v, bloc.defaultBlockState());
    }

    static BlockState oriente(Block bloc, Direction d) {
        return bloc.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
    }

    static BlockState marche(Block bloc, Direction d, boolean inverse) {
        return bloc.defaultBlockState().setValue(StairBlock.FACING, d).setValue(StairBlock.HALF, inverse ? Half.TOP : Half.BOTTOM);
    }

    static BlockState poutre(Block bloc, Direction.Axis axe) {
        return bloc.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axe);
    }

    /** Décoration sculptée du mod « guetteur », ou null s'il n'est pas installé. */
    static BlockState decor(String nom, Direction regard) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath("guetteur", nom))
                .map(b -> b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, regard)).orElse(null);
    }

    /** Pose une décoration sculptée, ou rien. */
    void orner(int u, int y, int v, String nom, Direction regard) {
        BlockState etat = decor(nom, regard);
        if (etat != null) {
            l(u, y, v, etat);
        }
    }

    /** Être placé en coordonnées du monde, y compté depuis le sol du village. */
    void hote(int x, int y, int z, String type) {
        BlockPos pos = new BlockPos(x, sol + y, z);
        HOTES.computeIfAbsent(ChunkPos.asLong(pos), k -> new ArrayList<>()).add(new Hote(pos, type));
    }

    void hoteLocal(int u, int y, int v, String type) {
        Direction d = droite();
        hote(ox + d.getStepX() * u - face.getStepX() * v, y, oz + d.getStepZ() * u - face.getStepZ() * v, type);
    }

    // ---- Rues ----

    static double distanceSegment(double x, double z, double ax, double az, double bx, double bz) {
        double t = ((x - ax) * (bx - ax) + (z - az) * (bz - az)) / ((bx - ax) * (bx - ax) + (bz - az) * (bz - az));
        t = Math.max(0, Math.min(1, t));
        return Math.hypot(x - ax - t * (bx - ax), z - az - t * (bz - az));
    }

    private void rues() {
        double[][] segments = {{0, 0, 0, 70}, {-19, -25, -19, -29}, {19, -25, 19, -29}, {0, -20, 0, -31}, {-20, 0, -30, 0}, {20, 0, 30, 0},
            {-25, 19, -31, 19}, {25, 19, 31, 19}, {-25, -19, -31, -19}, {25, -19, 31, -19}, {-14, 24, -14, 29}, {14, 24, 14, 29},
            {-19, -25, 19, -25}, {-25, -19, -25, 19}, {25, -19, 25, 19}, {-14, 24, 14, 24}, {-19, -25, -25, -19}, {19, -25, 25, -19},
            {-25, 19, -14, 24}, {-25, 11, -56, 11}, {-56, 11, -70, 5}, {-70, 5, -84, 2}, {-76, 3, -84, -15}, {25, 19, 14, 24}, {22, 24, 30, 36},
            {25, -22, 28, -36}, {28, -36, 30, -52}, {-25, -22, -28, -36}, {-28, -36, -30, -52}};
        for (int x = -90; x <= 70; x++) {
            for (int z = -70; z <= 70; z++) {
                double bord = Bruit.alea(x, 301, z) * 0.9;
                boolean rue = Math.hypot(x, z) < 17.5 + bord;
                for (double[] s : segments) {
                    rue |= distanceSegment(x, z, s[0], s[1], s[2], s[3]) < 1.5 + bord;
                }
                if (!rue) {
                    continue;
                }
                double g = Bruit.alea(x, 302, z);
                set(x, S, z, g < 0.4 ? Blocks.COBBLESTONE : g < 0.65 ? Blocks.STONE_BRICKS : g < 0.85 ? Blocks.ANDESITE : Blocks.GRAVEL);
                set(x, S + 1, z, Bruit.fractal(303, x / 5.0, z / 5.0, 2) > 0.17 ? GenerateurMontagne.neige(1) : AIR);
            }
        }
    }

    // ---- Bâtiments ----

    /**
     * Murs, toit à deux pans enneigé, porte et fenêtres.
     *
     * @param a demi-largeur, @param p profondeur, @param m hauteur des murs
     */
    void coque(int a, int p, int m, Style s) {
        for (int u = -a - 1; u <= a + 1; u++) {
            for (int v = -1; v <= p + 1; v++) {
                for (int y = 1; y <= m + a + 3; y++) {
                    l(u, y, v, AIR);
                }
                if (Math.abs(u) <= a && v >= 0 && v <= p) {
                    l(u, 0, v, Blocks.SPRUCE_PLANKS);
                    l(u, -1, v, s.base);
                }
            }
        }
        Direction.Axis axeU = droite().getAxis();
        for (int u = -a; u <= a; u++) {
            for (int v = 0; v <= p; v++) {
                boolean mu = Math.abs(u) == a;
                boolean mv = v == 0 || v == p;
                if (!mu && !mv) {
                    continue;
                }
                boolean poteau = mu && mv || mu && v % 4 == 0 || mv && Math.abs(u) == 2 && a > 3;
                for (int y = 1; y <= m; y++) {
                    if (poteau) {
                        l(u, y, v, poutre(s.poutre, Direction.Axis.Y));
                    } else if (y == 1) {
                        l(u, y, v, Bruit.alea(u + ox, y, v + oz) < 0.25 ? Blocks.ANDESITE : s.base);
                    } else {
                        l(u, y, v, s.mur);
                    }
                }
                if (!poteau) {
                    l(u, m, v, poutre(s.poutre, mu ? face.getAxis() : axeU));
                }
                if (mv) {
                    // Pignon triangulaire
                    for (int y = m + 1; y <= m + a - Math.abs(u); y++) {
                        l(u, y, v, u == 0 ? poutre(s.poutre, Direction.Axis.Y) : s.mur.defaultBlockState());
                    }
                }
            }
        }
        // Toit : un rang de bloc plein par marche, coiffé d'une épaisse couche de neige.
        for (int k = 0; k <= a + 1; k++) {
            int y = m + a + 1 - k;
            for (int cote = -1; cote <= 1; cote += 2) {
                int u = k * cote;
                Direction versFaite = cote > 0 ? droite().getOpposite() : droite();
                for (int v = -1; v <= p + 1; v++) {
                    boolean rive = v == -1 || v == p + 1;
                    if (k == 0) {
                        l(u, y, v, s.toit);
                        l(u, y + 1, v, GenerateurMontagne.neige(rive ? 2 : 4));
                    } else if (rive) {
                        l(u, y, v, marche(s.bordure, versFaite, false));
                    } else {
                        l(u, y, v, s.toit);
                        l(u, y + 1, v, GenerateurMontagne.neige(4 + (Bruit.hash(u + ox, 4, v + oz) & 1)));
                    }
                    if (k <= a && k > 0 && rive) {
                        l(u, y - 1, v, marche(s.bordure, versFaite.getOpposite(), true));
                    }
                }
            }
        }
        // Porte, marche d'entrée et guirlande au-dessus
        BlockState porte = s.porte.defaultBlockState().setValue(DoorBlock.FACING, face.getOpposite());
        l(0, 1, 0, porte);
        l(0, 2, 0, porte.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        l(0, 0, -1, s.base);
        for (int u = -1; u <= 1; u++) {
            l(u, 3, -1, AIGUILLES);
        }
        l(-1, 2, -1, SUSPENDUE);
        l(1, 2, -1, SUSPENDUE);
        // Fenêtres de façade, du fond et des côtés, avec volets et jardinière
        if (a > 3) {
            fenetreFace(-3, 0, -1, s);
            fenetreFace(3, 0, -1, s);
            fenetreFace(-3, p, p + 1, s);
        }
        l(0, m + 1, 0, Blocks.GLASS_PANE);
        for (int v = 2; v < p; v += 4) {
            for (int cote = -1; cote <= 1; cote += 2) {
                Direction dehors = cote > 0 ? droite() : droite().getOpposite();
                l(a * cote, 2, v, Blocks.GLASS_PANE);
                l(a * cote, 3, v, m > 4 ? Blocks.GLASS_PANE : s.mur);
                l((a + 1) * cote, 2, v - 1, volet(s, dehors));
                l((a + 1) * cote, 2, v + 1, volet(s, dehors));
            }
        }
        // Guirlande lumineuse sous l'avant-toit
        for (int v = 1; v < p; v += 3) {
            l(a + 1, m - 1, v, SUSPENDUE);
            l(-a - 1, m - 1, v, SUSPENDUE);
        }
    }

    private void fenetreFace(int u, int v, int dehors, Style s) {
        l(u, 2, v, Blocks.GLASS_PANE);
        Direction d = dehors < v ? face : face.getOpposite();
        l(u, 1, dehors, volet(s, d));
        l(u, 3, dehors, volet(s, d));
    }

    private static BlockState volet(Style s, Direction dehors) {
        return s.volet.defaultBlockState().setValue(TrapDoorBlock.FACING, dehors).setValue(TrapDoorBlock.OPEN, true);
    }

    void cheminee(int u, int v, int m, int a) {
        // Foyer à l'intérieur, conduit qui dépasse du toit, fumée de feu de camp.
        int sommet = m + a + 2;
        for (int y = 0; y <= sommet; y++) {
            l(u, y, v, Bruit.alea(u + ox, y, v + oz) < 0.2 ? Blocks.CRACKED_STONE_BRICKS : Blocks.BRICKS);
        }
        l(u, 1, v - 1, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.FACING, face));
        l(u, 0, v - 1, Blocks.STONE_BRICKS);
        for (int cote = -1; cote <= 1; cote += 2) {
            l(u + cote, 1, v - 1, Blocks.BRICKS);
            l(u + cote, 2, v - 1, Blocks.BRICKS);
        }
        l(u, 3, v - 1, Blocks.BRICKS);
        l(u, 0, v, Blocks.BRICKS);
        l(u, sommet + 1, v, Blocks.CAMPFIRE);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Direction dr = droite();
            int du = d.getStepX() * dr.getStepX() + d.getStepZ() * dr.getStepZ();
            int dv = -(d.getStepX() * face.getStepX() + d.getStepZ() * face.getStepZ());
            l(u + du, sommet + 1, v + dv, Blocks.SPRUCE_TRAPDOOR.defaultBlockState()
                    .setValue(TrapDoorBlock.FACING, d).setValue(TrapDoorBlock.OPEN, true));
        }
    }

    void poutresPlafond(int a, int p, int m, Style s) {
        for (int v = 2; v < p; v += 3) {
            for (int u = -a + 1; u < a; u++) {
                l(u, m, v, poutre(s.poutre, droite().getAxis()));
            }
            l(0, m - 1, v, SUSPENDUE);
        }
    }

    void chalet(int x, int z, Direction versRue, int a, int p, int m, Style s, int variante) {
        repere(x, z, versRue);
        coque(a, p, m, s);
        poutresPlafond(a, p, m, s);
        cheminee(0, p - 1, m, a);
        Direction d = droite();
        // Coin nuit
        l(-a + 1, 1, p - 1, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, face.getOpposite()).setValue(BedBlock.PART, BedPart.HEAD));
        l(-a + 1, 1, p - 2, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, face.getOpposite()));
        // Coffre de cadeaux et rangements
        l(a - 1, 1, p - 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, face));
        l(a - 1, 1, p - 2, variante % 2 == 0 ? Blocks.BARREL : Blocks.BOOKSHELF);
        l(a - 1, 2, p - 2, variante % 2 == 0 ? LANTERNE : Blocks.BOOKSHELF.defaultBlockState());
        l(a - 1, 1, 1, Blocks.CRAFTING_TABLE);
        l(a - 1, 1, 2, Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.FurnaceBlock.FACING, d.getOpposite()));
        // Table et chaises
        l(-a + 2, 1, 3, s.barriere);
        l(-a + 2, 2, 3, Blocks.SPRUCE_PRESSURE_PLATE);
        l(-a + 2, 1, 2, marche(s.bordure, face, false));
        l(-a + 2, 1, 4, marche(s.bordure, face.getOpposite(), false));
        for (int u = -1; u <= 1; u++) {
            for (int v = p - 5; v <= p - 3; v++) {
                l(u, 1, v, (u + v) % 2 == 0 ? Blocks.RED_CARPET : Blocks.GREEN_CARPET);
            }
        }
        // Petit sapin décoré près de l'entrée, cadeaux devant la maison
        if (decor("petit_sapin", face) != null) {
            l(-a + 1, 1, 1, decor("petit_sapin", face));
            for (int u = -a + 2; u < a - 1; u++) {
                orner(u, m, -1, "guirlande_lumineuse", face);
            }
        } else {
            l(-a + 1, 1, 1, Blocks.SPRUCE_LOG);
            l(-a + 1, 2, 1, AIGUILLES);
            l(-a + 1, 3, 1, variante % 2 == 0 ? Blocks.GLOWSTONE : Blocks.SHROOMLIGHT);
        }
        cadeau(2, -2, variante);
        // Tas de bois contre le mur
        for (int v = 1; v < 4; v++) {
            l(-a - 1, 1, v, poutre(Blocks.SPRUCE_LOG, droite().getAxis()));
        }
    }

    void cadeau(int u, int v, int variante) {
        String[] sculptes = {"cadeau_rouge", "cadeau_vert", "cadeau_bleu", "cadeau_or", "pile_cadeaux"};
        BlockState sculpte = decor(sculptes[variante % 5], Direction.from2DDataValue(variante * 7 + u + v));
        if (sculpte != null) {
            l(u, 1, v, sculpte);
            return;
        }
        Block[] papiers = {Blocks.RED_WOOL, Blocks.GREEN_WOOL, Blocks.WHITE_WOOL, Blocks.BLUE_WOOL, Blocks.YELLOW_WOOL};
        Block[] rubans = {Blocks.WHITE_CARPET, Blocks.RED_CARPET, Blocks.GREEN_CARPET, Blocks.YELLOW_CARPET, Blocks.RED_CARPET};
        l(u, 1, v, papiers[variante % 5]);
        l(u, 2, v, rubans[variante % 5]);
    }

    private void eglise(int x, int z, Direction versRue) {
        repere(x, z, versRue);
        int a = 5;
        int p = 18;
        int m = 7;
        coque(a, p, m, PIERRE);
        poutresPlafond(a, p, m, PIERRE);
        // Vitraux hauts
        Block[] verres = {Blocks.RED_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS, Blocks.GREEN_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS};
        for (int v = 2; v < p; v += 4) {
            for (int y = 2; y <= 5; y++) {
                l(a, y, v, verres[(y + v) % 4]);
                l(-a, y, v, verres[(y + v + 1) % 4]);
            }
        }
        // Bancs, allée et autel
        for (int v = 3; v < p - 4; v += 2) {
            for (int u = 2; u < a; u++) {
                l(u, 1, v, marche(Blocks.DARK_OAK_STAIRS, face, false));
                l(-u, 1, v, marche(Blocks.DARK_OAK_STAIRS, face, false));
            }
        }
        for (int v = 1; v < p - 2; v++) {
            l(0, 1, v, Blocks.RED_CARPET);
        }
        for (int u = -1; u <= 1; u++) {
            l(u, 1, p - 2, Blocks.CHISELED_STONE_BRICKS);
        }
        l(-1, 2, p - 2, LANTERNE);
        l(1, 2, p - 2, LANTERNE);
        // Clocher accolé au flanc droit
        int c = a + 4;
        int haut = 19;
        for (int u = c - 3; u <= c + 3; u++) {
            for (int v = 1; v <= 7; v++) {
                boolean mur = Math.abs(u - c) == 3 || v == 1 || v == 7;
                boolean angle = Math.abs(u - c) == 3 && (v == 1 || v == 7);
                for (int y = 0; y <= haut; y++) {
                    boolean baie = y >= haut - 4 && y < haut && !angle;
                    if (angle) {
                        l(u, y, v, poutre(Blocks.DARK_OAK_LOG, Direction.Axis.Y));
                    } else if (mur && !baie) {
                        l(u, y, v, Bruit.alea(u + ox, y, v + oz) < 0.25 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
                    } else {
                        l(u, y, v, y == 0 || y == haut - 5 ? Blocks.SPRUCE_PLANKS.defaultBlockState() : AIR);
                    }
                    if (mur && baie && y == haut - 4) {
                        l(u, y, v, Blocks.DARK_OAK_FENCE);
                    }
                }
            }
        }
        l(c, haut - 1, 4, Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT,
                net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
        l(c - 2, haut - 1, 2, SUSPENDUE);
        l(c + 2, haut - 1, 6, SUSPENDUE);
        // Flèche pyramidale élancée
        for (int k = 0; k <= 4; k++) {
            int demi = 4 - k;
            for (int u = c - demi; u <= c + demi; u++) {
                for (int v = 4 - demi; v <= 4 + demi; v++) {
                    boolean bord = Math.abs(u - c) == demi || Math.abs(v - 4) == demi;
                    l(u, haut + k * 2, v, Blocks.DARK_OAK_PLANKS);
                    if (bord && k > 0) {
                        l(u, haut + k * 2 + 1, v, Blocks.DARK_OAK_PLANKS);
                        l(u, haut + k * 2 + 2, v, GenerateurMontagne.neige(3));
                    } else if (bord) {
                        l(u, haut + 1, v, GenerateurMontagne.neige(4));
                    }
                }
            }
        }
        l(c, haut + 10, 4, Blocks.DARK_OAK_FENCE);
        l(c, haut + 11, 4, Blocks.GOLD_BLOCK);
        l(c, haut + 12, 4, LANTERNE);
    }

    /** L'atelier du père Noël : établis, étagères de livres et montagnes de cadeaux. */
    private void atelier(int x, int z, Direction versRue) {
        repere(x, z, versRue);
        int a = 6;
        int p = 15;
        int m = 6;
        Style rouge = new Style(Blocks.STONE_BRICKS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.RED_TERRACOTTA, Blocks.DARK_OAK_PLANKS,
                Blocks.DARK_OAK_STAIRS, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.DARK_OAK_FENCE);
        coque(a, p, m, rouge);
        poutresPlafond(a, p, m, rouge);
        cheminee(0, p - 1, m, a);
        // Allées de bibliothèque au fond
        for (int v = p - 7; v <= p - 3; v++) {
            for (int y = 1; y <= 4; y++) {
                for (int u : new int[] {-5, -3, 3, 5}) {
                    l(u, y, v, y == 1 && (v & 1) == 0 ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
                }
            }
        }
        // Établis à l'avant
        Block[] postes = {Blocks.CRAFTING_TABLE, Blocks.CARTOGRAPHY_TABLE, Blocks.LOOM, Blocks.FLETCHING_TABLE, Blocks.SMITHING_TABLE};
        for (int i = 0; i < 5; i++) {
            l(5, 1, 1 + i, postes[i]);
        }
        for (int i = 0; i < 9; i++) {
            int u = -5 + i % 3;
            int v = 1 + i / 3;
            l(u, 1, v, AIR);
            cadeau(u, v, i);
        }
        l(-5, 1, 5, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, droite()));
        l(5, 2, 3, LANTERNE);
        for (int v = 1; v <= p - 4; v++) {
            l(0, 1, v, Blocks.RED_CARPET);
        }
    }

    // ---- Terrasse de la fabrique ----

    private void terrasse() {
        fabrique(-84, 2, Direction.EAST);
        maisonPereNoel(-84, -17, Direction.SOUTH);
        for (int[] p : new int[][] {{-66, 2}, {-76, 7}, {-80, -9}, {-73, -8}}) {
            lampadaire(p[0], p[1]);
        }
        bonhomme(-74, -14, Direction.SOUTH);
        for (int i = 0; i < 5; i++) {
            hote(-72 + i % 3 * 3, 1, 16 + i / 3 * 3, "guetteur:renne");
        }
        // Rambarde
        for (int i = 0; i < 720; i++) {
            double angle = i * Math.PI / 360;
            int x = Relief.TERRASSE_X + (int) Math.round(Math.cos(angle) * 40);
            int z = Relief.TERRASSE_Z + (int) Math.round(Math.sin(angle) * 40);
            if (Math.hypot(x, z) > 57) {
                set(x, S + 1, z, Blocks.SPRUCE_FENCE);
                if (i % 48 == 0) {
                    set(x, S + 2, z, LANTERNE);
                }
            }
        }
    }

    /** Grande halle de brique : deux chaînes d'emballage, des établis, un bureau en mezzanine et une cave. */
    private void fabrique(int x, int z, Direction versRue) {
        repere(x, z, versRue);
        int a = 10;
        int p = 22;
        int m = 8;
        Style brique = new Style(Blocks.STONE_BRICKS, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.BRICKS, Blocks.DEEPSLATE_TILES,
                Blocks.DEEPSLATE_TILE_STAIRS, Blocks.SPRUCE_DOOR, Blocks.DARK_OAK_TRAPDOOR, Blocks.DARK_OAK_FENCE);
        coque(a, p, m, brique);
        poutresPlafond(a, p, m, brique);
        Direction d = droite();
        for (int u = -a + 1; u < a; u++) {
            for (int v = 1; v < p; v++) {
                l(u, 0, v, (u + v & 1) == 0 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE);
            }
        }
        // Portail à deux battants sous une couronne, cannes de sucre et guirlandes en façade
        l(0, 2, -1, AIR);
        BlockState porte = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, face.getOpposite())
                .setValue(DoorBlock.HINGE, net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT);
        l(1, 1, 0, porte);
        l(1, 2, 0, porte.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        l(1, 0, -1, Blocks.STONE_BRICKS);
        l(1, 2, -1, AIR);
        l(2, 3, -1, AIGUILLES);
        l(2, 2, -1, SUSPENDUE);
        orner(0, 5, -1, "couronne", face);
        orner(-3, 1, -2, "sucre_orge", face);
        orner(4, 1, -2, "sucre_orge", face);
        for (int u = -a + 2; u < a - 1; u++) {
            orner(u, m, -1, "guirlande_lumineuse", face);
        }
        // Hautes fenêtres de façade
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int u = 5; u <= 7; u++) {
                for (int y = 3; y <= 6; y++) {
                    l(u * cote, y, 0, y == 6 && u != 6 ? Blocks.BRICKS : Blocks.GLASS_PANE);
                }
                l(u * cote, 2, -1, marche(Blocks.DEEPSLATE_TILE_STAIRS, face.getOpposite(), true));
            }
        }
        // Grandes verrières et guirlandes intérieures
        for (int v = 2; v < p; v += 4) {
            for (int cote = -1; cote <= 1; cote += 2) {
                l(a * cote, 4, v, Blocks.GLASS_PANE);
                l(a * cote, 5, v, Blocks.GLASS_PANE);
            }
        }
        for (int v = 1; v < p; v++) {
            orner(-a + 1, 6, v, "guirlande_sapin", d);
            orner(a - 1, 6, v, "guirlande_sapin", d.getOpposite());
        }
        // Deux tapis roulants qui mènent aux emballeuses
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int v = 3; v <= 13; v++) {
                l(4 * cote, 1, v, v == 3 ? Blocks.IRON_BLOCK : Blocks.BLACK_CONCRETE);
                l(4 * cote + 1, 1, v, Blocks.POLISHED_DEEPSLATE_SLAB);
                l(4 * cote - 1, 1, v, Blocks.POLISHED_DEEPSLATE_SLAB);
                if (v % 2 == 0) {
                    l(4 * cote, 2, v, AIR);
                    String[] produits = {"cadeau_rouge", "cadeau_bleu", "cadeau_or", "cadeau_vert", "boule_neige", "petit_sapin"};
                    BlockState produit = decor(produits[(v / 2 + (cote > 0 ? 0 : 3)) % 6], d);
                    l(4 * cote, 2, v, produit != null ? produit : Blocks.RED_WOOL.defaultBlockState());
                }
            }
            emballeuse(4 * cote, 15);
        }
        // Établis encombrés le long des murs
        Block[] postes = {Blocks.CRAFTING_TABLE, Blocks.SMITHING_TABLE, Blocks.FLETCHING_TABLE, Blocks.LOOM, Blocks.CARTOGRAPHY_TABLE, Blocks.STONECUTTER};
        String[] jouets = {"petit_sapin", "boule_neige", "cadeau_or", "boule_neige", "cadeau_bleu", "petit_sapin"};
        for (int i = 0; i < 6; i++) {
            int v = 3 + i * 2;
            l(-a + 1, 1, v, postes[i]);
            l(-a + 1, 1, v + 1, Blocks.SPRUCE_PLANKS);
            orner(-a + 1, 2, v + 1, jouets[i], d);
            l(a - 1, 1, v, Blocks.BARREL);
            l(a - 1, 1, v + 1, postes[5 - i]);
            orner(a - 1, 2, v, jouets[5 - i], d.getOpposite());
        }
        // Montagne de cadeaux près de l'entrée
        for (int i = 0; i < 7; i++) {
            cadeau(-8 + i % 4, 1 + i / 4, i * 3 + 4);
        }
        orner(8, 1, 1, "sapin_noel", face);
        // Bureau du contremaître, en mezzanine
        for (int u = -a + 1; u < a; u++) {
            for (int v = 18; v < p; v++) {
                l(u, 5, v, Blocks.DARK_OAK_PLANKS);
            }
            l(u, 6, 18, Blocks.DARK_OAK_FENCE);
            if (u % 6 == 0) {
                for (int y = 1; y < 5; y++) {
                    l(u, y, 18, Blocks.STRIPPED_DARK_OAK_LOG);
                }
                l(u + 1, 4, 19, SUSPENDUE);
            }
        }
        for (int y = 1; y <= 5; y++) {
            l(a - 1, y, p - 2, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, d.getOpposite()));
        }
        l(-1, 6, p - 2, Blocks.DARK_OAK_PLANKS);
        l(0, 6, p - 2, Blocks.LECTERN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face.getOpposite()));
        l(1, 6, p - 2, Blocks.DARK_OAK_PLANKS);
        l(-1, 7, p - 2, LANTERNE);
        orner(1, 7, p - 2, "boule_neige", face);
        for (int u = -5; u <= -2; u++) {
            l(u, 6, p - 1, Blocks.BOOKSHELF);
            l(u, 7, p - 1, Blocks.BOOKSHELF);
        }
        l(3, 6, p - 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, face));
        // Trois hautes cheminées fumantes
        for (int i = -1; i <= 1; i++) {
            int u = i * 6;
            for (int y = 0; y <= m + a + 7; y++) {
                for (int du = 0; du < 2; du++) {
                    for (int dv = 0; dv < 2; dv++) {
                        l(u + du, y, p + 2 + dv, y % 7 == 6 ? Blocks.STONE_BRICKS : Blocks.BRICKS);
                    }
                }
            }
            for (int du = 0; du < 2; du++) {
                for (int dv = 0; dv < 2; dv++) {
                    l(u + du, m + a + 8, p + 2 + dv, Blocks.CAMPFIRE);
                }
            }
        }
        cave(d);
        for (int[] h : new int[][] {{-2, 4}, {2, 6}, {-6, 8}, {6, 8}, {-2, 10}, {6, 12}, {-6, 12}, {0, 14}}) {
            hoteLocal(h[0], 1, h[1], "guetteur:lutin");
        }
    }

    /** Machine de deux blocs de côté, voyants allumés, reliée au plafond par un tuyau de cuivre. */
    private void emballeuse(int u, int v) {
        for (int du = -1; du <= 1; du++) {
            for (int dv = -1; dv <= 1; dv++) {
                for (int y = 1; y <= 3; y++) {
                    boolean coin = du != 0 && dv != 0;
                    l(u + du, y, v + dv, coin ? Blocks.POLISHED_DEEPSLATE : y == 2 ? Blocks.CUT_COPPER : Blocks.IRON_BLOCK);
                }
            }
        }
        l(u, 2, v - 1, Blocks.BLAST_FURNACE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, face).setValue(BlockStateProperties.LIT, true));
        l(u, 3, v - 1, Blocks.SHROOMLIGHT);
        l(u - 1, 4, v, Blocks.LANTERN);
        for (int y = 4; y < 8; y++) {
            l(u, y, v, Blocks.WAXED_WEATHERED_COPPER);
        }
    }

    /** Sous la fabrique, là où finissent les jouets ratés. On y descend par une trappe, au fond à gauche. */
    private void cave(Direction d) {
        for (int u = -7; u <= 7; u++) {
            for (int v = 7; v <= 21; v++) {
                for (int y = -6; y <= -1; y++) {
                    boolean mur = Math.abs(u) == 7 || v == 7 || v == 21 || y == -6 || y == -1;
                    double g = Bruit.alea(u + ox, y, v + oz);
                    l(u, y, v, !mur ? AIR.getBlock() : g < 0.3 ? Blocks.CRACKED_DEEPSLATE_BRICKS : g < 0.4 ? Blocks.COBBLED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS);
                }
            }
        }
        for (int y = -5; y <= -1; y++) {
            l(-6, y, 20, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, face));
        }
        l(-6, 0, 20, Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.FACING, face).setValue(TrapDoorBlock.HALF, Half.TOP));
        l(-6, 1, 20, AIR);
        // Cages, restes de jouets et lumière froide
        for (int v = 9; v <= 15; v += 3) {
            for (int dv = 0; dv <= 2; dv++) {
                for (int y = -5; y <= -2; y++) {
                    l(4, y, v + dv, Blocks.IRON_BARS);
                }
            }
            for (int u = 4; u < 7; u++) {
                for (int y = -5; y <= -2; y++) {
                    l(u, y, v, Blocks.IRON_BARS);
                }
            }
            l(4, -5, v + 1, AIR);
            l(4, -4, v + 1, AIR);
            l(6, -5, v + 1, v == 12 ? Blocks.SKELETON_SKULL : Blocks.REDSTONE_WIRE);
            l(5, -5, v + 2, Blocks.COBWEB);
            l(6, -2, v + 2, Blocks.COBWEB);
        }
        for (int[] s : new int[][] {{-3, 10}, {0, 14}, {-3, 18}}) {
            l(s[0], -2, s[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        String[] restes = {"cadeau_rouge", "chaussette", "cadeau_vert", "boule_neige", "cadeau_or"};
        for (int i = 0; i < 9; i++) {
            int u = -5 + (int) (Bruit.alea(i, 501, 1) * 8);
            int v = 9 + (int) (Bruit.alea(i, 502, 1) * 10);
            if (i % 2 == 0) {
                l(u, -5, v, Blocks.REDSTONE_WIRE);
            } else {
                orner(u, -5, v, restes[i % 5].equals("chaussette") ? "cadeau_bleu" : restes[i % 5], Direction.from2DDataValue(i));
            }
        }
        l(-1, -5, 20, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, face));
        l(1, -5, 20, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, face));
        l(2, -5, 20, Blocks.ANVIL);
        hoteLocal(-2, -5, 12, "guetteur:lutin");
    }

    /** Le salon attend toujours Anselme : fauteuil près du feu, deux couverts mis. */
    private void maisonPereNoel(int x, int z, Direction versRue) {
        repere(x, z, versRue);
        int a = 6;
        int p = 12;
        int m = 5;
        Style style = new Style(Blocks.COBBLESTONE, Blocks.STRIPPED_SPRUCE_LOG, Blocks.RED_TERRACOTTA, Blocks.DARK_OAK_PLANKS,
                Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.DARK_OAK_FENCE);
        coque(a, p, m, style);
        poutresPlafond(a, p, m, style);
        cheminee(0, p - 1, m, a);
        Direction d = droite();
        // Façade
        orner(0, 4, -1, "couronne", face);
        for (int u = -a + 2; u < a - 1; u++) {
            orner(u, m, -1, "guirlande_lumineuse", face);
        }
        orner(-3, 1, -2, "sucre_orge", face);
        orner(3, 1, -2, "sucre_orge", face);
        // Cheminée : chaussettes, guirlande, fauteuils et tapis
        orner(-1, 2, p - 3, "chaussette", face);
        orner(1, 2, p - 3, "chaussette", face);
        orner(0, 3, p - 3, "guirlande_sapin", face);
        for (int u = -2; u <= 2; u++) {
            for (int v = p - 7; v <= p - 4; v++) {
                l(u, 1, v, Math.abs(u) == 2 || v == p - 7 ? Blocks.WHITE_CARPET : Blocks.RED_CARPET);
            }
        }
        l(-2, 1, p - 5, marche(Blocks.CRIMSON_STAIRS, d.getOpposite(), false));
        l(2, 1, p - 5, marche(Blocks.CRIMSON_STAIRS, d, false));
        // Grand sapin et cadeaux
        if (decor("sapin_noel", face) != null) {
            l(-4, 1, 2, decor("sapin_noel", face));
        } else {
            petitSapin(ox - 4 * d.getStepX(), oz - 4 * d.getStepZ() - 2 * face.getStepZ(), 2);
        }
        cadeau(-5, 1, 4);
        cadeau(-3, 1, 0);
        cadeau(-5, 3, 2);
        cadeau(-4, 4, 3);
        // Cuisine et table mise pour deux
        l(5, 1, 1, Blocks.SMOKER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d.getOpposite()));
        l(5, 1, 2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 2));
        l(5, 1, 3, Blocks.BARREL);
        l(5, 1, 4, Blocks.SPRUCE_PLANKS);
        orner(5, 2, 4, "boule_neige", d.getOpposite());
        l(5, 2, 3, Blocks.POTTED_SPRUCE_SAPLING);
        for (int v = 2; v <= 3; v++) {
            l(2, 1, v, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
        }
        l(2, 2, 2, Blocks.CAKE);
        l(2, 2, 3, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true).setValue(BlockStateProperties.CANDLES, 2));
        l(2, 1, 1, marche(Blocks.DARK_OAK_STAIRS, face, false));
        l(2, 1, 4, marche(Blocks.DARK_OAK_STAIRS, face.getOpposite(), false));
        // Lit double, coffre et livres
        for (int u = -5; u <= -4; u++) {
            BlockState lit = Blocks.GREEN_BED.defaultBlockState().setValue(BedBlock.FACING, face.getOpposite());
            l(u, 1, p - 1, lit.setValue(BedBlock.PART, BedPart.HEAD));
            l(u, 1, p - 2, lit);
        }
        l(5, 1, p - 1, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, face));
        for (int y = 1; y <= 3; y++) {
            l(5, y, p - 3, Blocks.BOOKSHELF);
            l(5, y, p - 4, Blocks.BOOKSHELF);
        }
        for (int v = 1; v < p; v++) {
            if (v != p - 3 && v != p - 4) {
                orner(a - 1, 4, v, "guirlande_lumineuse", d.getOpposite());
            }
            orner(-a + 1, 4, v, "guirlande_lumineuse", d);
        }
        cadeau(4, -3, 1);
        hoteLocal(0, 1, 4, "guetteur:mere_noel");
    }

    // ---- Décorations ----

    private void porteVillage() {
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int y = 0; y <= 6; y++) {
                set(4 * cote, S + y, 46, y < 3 ? Blocks.STONE_BRICKS : Blocks.SPRUCE_LOG);
                set(5 * cote, S + Math.min(y, 2), 46, Blocks.COBBLESTONE);
            }
            set(5 * cote, S + 3, 46, GenerateurMontagne.neige(4));
            set(2 * cote, S + 5, 46, SUSPENDUE);
        }
        for (int x = -5; x <= 5; x++) {
            set(x, S + 7, 46, poutre(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X));
            set(x, S + 8, 46, Blocks.DARK_OAK_PLANKS);
            set(x, S + 9, 46, GenerateurMontagne.neige(4));
            if (Math.abs(x) < 4) {
                set(x, S + 6, 46, AIGUILLES);
            }
        }
        // Rambarde au bord du vide, ouverte sur la route
        for (int i = 0; i < 720; i++) {
            double angle = i * Math.PI / 360;
            int x = (int) Math.round(Math.cos(angle) * 56);
            int z = (int) Math.round(Math.sin(angle) * 56);
            if ((z < 0 || Math.abs(x) > 4) && Sommet.distanceChemin(x + 0.5, z + 0.5) > 5 && Math.hypot(x - Relief.TERRASSE_X, z - Relief.TERRASSE_Z) > 41) {
                set(x, S + 1, z, Blocks.SPRUCE_FENCE);
                if (i % 40 == 0) {
                    set(x, S + 2, z, LANTERNE);
                }
            }
        }
    }

    private void patinoire(int cx, int cz) {
        // Trop près du bord pour être ronde : une ellipse de glace bordée de neige tassée.
        for (int x = -8; x <= 8; x++) {
            for (int z = -6; z <= 6; z++) {
                double d = Math.sqrt(x * x / 56.0 + z * z / 30.0);
                if (d < 1 && Math.hypot(cx - 6 + x, cz - 2 + z) < 54) {
                    boolean bord = d > 0.82;
                    set(cx - 6 + x, S, cz - 2 + z, bord ? Blocks.SNOW_BLOCK : Bruit.alea(x, 1, z) < 0.15 ? Blocks.PACKED_ICE : Blocks.ICE);
                    set(cx - 6 + x, S - 1, cz - 2 + z, Blocks.PACKED_ICE);
                    set(cx - 6 + x, S + 1, cz - 2 + z, bord ? GenerateurMontagne.neige(4) : AIR);
                }
            }
        }
        lampadaire(cx - 14, cz - 6);
        lampadaire(cx + 1, cz + 1);
    }

    private void grandSapin() {
        int haut = 32;
        for (int y = 0; y < haut; y++) {
            for (int[] t : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                if (t[0] == 0 && t[1] == 0 || y < 20) {
                    set(t[0], S + 1 + y, t[1], y < 20 ? Blocks.SPRUCE_WOOD : Blocks.SPRUCE_LOG);
                }
            }
        }
        BlockState[] boules = {Blocks.RED_CONCRETE.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState(),
            Blocks.GLOWSTONE.defaultBlockState(), Blocks.RED_CONCRETE.defaultBlockState(), Blocks.BLUE_CONCRETE.defaultBlockState(), Blocks.SHROOMLIGHT.defaultBlockState()};
        for (int y = 4; y <= haut + 1; y++) {
            int depuisCime = haut + 1 - y;
            int etage = depuisCime % 4;
            double rayon = depuisCime < 2 ? 0.5 : 9.2 * Math.pow(depuisCime / (haut - 3.0), 0.9) * (0.58 + 0.14 * etage) + 0.6;
            int max = (int) Math.ceil(rayon);
            for (int x = -max; x <= max; x++) {
                for (int z = -max; z <= max; z++) {
                    double d = Math.hypot(x, z);
                    double branche = 0.92 + 0.12 * Math.sin(Math.atan2(z, x) * 7 + depuisCime / 4);
                    if (d > rayon * branche || blocs.containsKey(new BlockPos(x, S + 1 + y, z)) && !blocs.get(new BlockPos(x, S + 1 + y, z)).isAir()) {
                        continue;
                    }
                    boolean rebord = d > rayon * branche - 1.1;
                    double g = Bruit.alea(x, y + 500, z);
                    // Guirlande lumineuse en spirale autour de l'arbre
                    double spirale = (Math.atan2(z, x) / (Math.PI * 2) + y / 7.0) % 1;
                    if (rebord && spirale < 0.09) {
                        set(x, S + 1 + y, z, Blocks.GLOWSTONE);
                    } else if (rebord && etage == 3 && g < 0.2) {
                        set(x, S + 1 + y, z, boules[Math.floorMod(Bruit.hash(x, y, z), boules.length)]);
                    } else {
                        set(x, S + 1 + y, z, AIGUILLES);
                    }
                }
            }
        }
        // Neige sur les branches
        for (Map.Entry<BlockPos, BlockState> e : List.copyOf(blocs.entrySet())) {
            BlockPos pos = e.getKey();
            if (e.getValue().is(Blocks.SPRUCE_LEAVES) && Math.hypot(pos.getX(), pos.getZ()) < 11 && pos.getY() > S + 4) {
                if (!blocs.containsKey(pos.above()) && Bruit.alea(pos.getX(), pos.getY(), pos.getZ()) < 0.6) {
                    blocs.put(pos.above(), GenerateurMontagne.neige(1));
                }
            }
        }
        // Étoile
        int e = S + haut + 3;
        set(0, e, 0, Blocks.GOLD_BLOCK);
        set(0, e + 1, 0, Blocks.GLOWSTONE);
        set(0, e + 2, 0, Blocks.GLOWSTONE);
        set(1, e + 1, 0, Blocks.GLOWSTONE);
        set(-1, e + 1, 0, Blocks.GLOWSTONE);
        set(0, e + 1, 1, Blocks.GLOWSTONE);
        set(0, e + 1, -1, Blocks.GLOWSTONE);
        // Cadeaux au pied
        repere(0, 0, Direction.SOUTH);
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8 + Bruit.alea(i, 1, 1) * 0.3;
            double r = 2.6 + Bruit.alea(i, 2, 2) * 2.8;
            cadeau((int) Math.round(Math.cos(a) * r), (int) Math.round(Math.sin(a) * r), i);
        }
    }

    private void etal(int x, int z, Direction versRue) {
        repere(x, z, versRue.getOpposite());
        for (int u = -2; u <= 2; u++) {
            for (int v = 0; v <= 2; v++) {
                boolean poteau = Math.abs(u) == 2 && v != 1;
                for (int y = 1; y <= 3; y++) {
                    l(u, y, v, poteau ? Blocks.SPRUCE_FENCE.defaultBlockState() : AIR);
                }
                l(u, 4, v, u % 2 == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL);
                l(u, 5, v, GenerateurMontagne.neige(2));
            }
            if (Math.abs(u) < 2) {
                l(u, 1, 0, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP));
            }
            // Auvent du côté de la place
            l(u, 3, -1, marche(u % 2 == 0 ? Blocks.CRIMSON_STAIRS : Blocks.QUARTZ_STAIRS, face.getOpposite(), false));
        }
        l(-1, 2, 0, Blocks.CAKE);
        l(1, 2, 0, Blocks.POTTED_SPRUCE_SAPLING);
        l(0, 3, 1, SUSPENDUE);
        l(1, 1, 2, Blocks.BARREL);
    }

    void lampadaire(int x, int z) {
        if (occupe(x, z)) {
            return;
        }
        set(x, sol, z, Blocks.STONE_BRICKS);
        set(x, sol + 1, z, Blocks.STONE_BRICK_WALL);
        set(x, sol + 2, z, Blocks.DARK_OAK_FENCE);
        set(x, sol + 3, z, Blocks.DARK_OAK_FENCE);
        set(x, sol + 4, z, Blocks.DARK_OAK_FENCE);
        set(x, sol + 5, z, Blocks.DARK_OAK_PLANKS);
        set(x, sol + 6, z, GenerateurMontagne.neige(2));
        for (int cote = -1; cote <= 1; cote += 2) {
            set(x + cote, sol + 5, z, Blocks.DARK_OAK_SLAB);
            set(x + cote, sol + 4, z, SUSPENDUE);
        }
    }

    void bonhomme(int x, int z, Direction regard) {
        BlockState sculpte = decor("bonhomme_neige", regard);
        if (sculpte != null) {
            set(x, sol + 1, z, sculpte);
            return;
        }
        set(x, sol + 1, z, Blocks.SNOW_BLOCK);
        set(x, sol + 2, z, Blocks.SNOW_BLOCK);
        set(x, sol + 3, z, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, regard));
        set(x, sol + 4, z, Blocks.RED_CARPET);
    }

    void traineau(int x, int z) {
        for (int dz = 0; dz < 5; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                set(x + dx, sol + 1, z + dz, dx == 0 ? AIR : Blocks.DARK_OAK_FENCE.defaultBlockState());
                set(x + dx, sol + 2, z + dz, dx == 0 ? Blocks.SPRUCE_PLANKS : Blocks.RED_CONCRETE);
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            set(x + dx, sol + 3, z + 4, Blocks.RED_CONCRETE);
        }
        set(x, sol + 3, z + 3, marche(Blocks.CRIMSON_STAIRS, Direction.SOUTH, false));
        set(x, sol + 3, z + 1, Blocks.GREEN_WOOL);
        set(x, sol + 4, z + 1, Blocks.RED_CARPET);
        set(x, sol + 3, z, LANTERNE);
    }

    private boolean occupe(int x, int z) {
        for (int y = 2; y < 9; y++) {
            BlockState etat = blocs.get(new BlockPos(x, sol + y, z));
            if (etat != null) {
                return true;
            }
        }
        return false;
    }

    /** Sapins entre les maisons et derrière, là où il reste de la place. */
    private void sapinsVillage() {
        for (int cx = -28; cx <= 11; cx++) {
            for (int cz = -11; cz <= 11; cz++) {
                int x = cx * 5 + (int) (Bruit.alea(cx, 401, cz) * 4);
                int z = cz * 5 + (int) (Bruit.alea(cx, 402, cz) * 4);
                double r = Math.hypot(x, z);
                double t = Math.hypot(x - Relief.TERRASSE_X, z - Relief.TERRASSE_Z);
                if (r < 28 || r > 52 && (t < 12 || t > 36 || x > -84 && Math.abs(z - 2) < 11) || Bruit.alea(cx, 403, cz) > 0.85) {
                    continue;
                }
                boolean libre = true;
                for (int dx = -3; dx <= 3 && libre; dx++) {
                    for (int dz = -3; dz <= 3 && libre; dz++) {
                        libre = !blocs.containsKey(new BlockPos(x + dx, S, z + dz)) && !occupe(x + dx, z + dz);
                    }
                }
                if (libre) {
                    petitSapin(x, z, 7 + (int) (Bruit.alea(cx, 404, cz) * 8));
                }
            }
        }
    }

    void petitSapin(int x, int z, int taille) {
        for (int y = 1; y <= taille; y++) {
            set(x, sol + y, z, Blocks.SPRUCE_LOG);
        }
        for (int y = 2; y <= taille + 2; y++) {
            int depuisCime = taille + 2 - y;
            double rayon = depuisCime < 2 ? 0.3 : (0.8 + depuisCime * 0.24) * (depuisCime % 3 == 0 ? 1.1 : depuisCime % 3 == 2 ? 0.85 : 0.5);
            int max = (int) Math.ceil(rayon);
            for (int dx = -max; dx <= max; dx++) {
                for (int dz = -max; dz <= max; dz++) {
                    BlockPos pos = new BlockPos(x + dx, sol + y, z + dz);
                    BlockState actuel = blocs.get(pos);
                    if (Math.hypot(dx, dz) <= rayon + 0.3 && (actuel == null || actuel.is(Blocks.SNOW))) {
                        blocs.put(pos, AIGUILLES);
                        blocs.putIfAbsent(pos.above(), GenerateurMontagne.neige(1));
                    }
                }
            }
        }
    }
}
