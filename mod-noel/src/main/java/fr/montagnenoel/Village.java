package fr.montagnenoel;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.EntityType;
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
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.storage.loot.LootTable;

/** Plan du village, dessiné une seule fois en mémoire puis recopié chunk par chunk. */
final class Village {
    private static final int S = Relief.SOL_VILLAGE;
    private static final ResourceKey<LootTable> CADEAUX = ResourceKey.create(Registries.LOOT_TABLE, MontagneNoel.id("chests/cadeaux"));
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState LANTERNE = Blocks.LANTERN.defaultBlockState();
    private static final BlockState SUSPENDUE = LANTERNE.setValue(LanternBlock.HANGING, true);
    private static final BlockState AIGUILLES = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);

    /** Un style de chalet : soubassement, poutres, murs, toit et boiseries. */
    private record Style(Block base, Block poutre, Block mur, Block toit, Block bordure, Block porte, Block volet, Block barriere) {
    }

    private static final Style CLAIR = new Style(Blocks.COBBLESTONE, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.WHITE_TERRACOTTA,
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.SPRUCE_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.DARK_OAK_FENCE);
    private static final Style BOIS = new Style(Blocks.STONE_BRICKS, Blocks.SPRUCE_LOG, Blocks.SPRUCE_PLANKS,
            Blocks.DARK_OAK_PLANKS, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_DOOR, Blocks.DARK_OAK_TRAPDOOR, Blocks.SPRUCE_FENCE);
    private static final Style PIERRE = new Style(Blocks.STONE_BRICKS, Blocks.DARK_OAK_LOG, Blocks.STONE_BRICKS,
            Blocks.SPRUCE_PLANKS, Blocks.SPRUCE_STAIRS, Blocks.DARK_OAK_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.DARK_OAK_FENCE);

    private static Map<Long, Map<BlockPos, BlockState>> parChunk;

    private final Map<BlockPos, BlockState> blocs = new LinkedHashMap<>();

    // Repère local du bâtiment en cours : u vers la droite, v vers le fond, façade tournée vers « face ».
    private int ox;
    private int oz;
    private Direction face = Direction.SOUTH;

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
        sapinsVillage();
    }

    // ---- Outils ----

    private void set(int x, int y, int z, BlockState etat) {
        blocs.put(new BlockPos(x, y, z), etat);
    }

    private void set(int x, int y, int z, Block bloc) {
        set(x, y, z, bloc.defaultBlockState());
    }

    private void repere(int x, int z, Direction versRue) {
        ox = x;
        oz = z;
        face = versRue;
    }

    private Direction droite() {
        return face.getCounterClockWise();
    }

    private void l(int u, int y, int v, BlockState etat) {
        Direction d = droite();
        set(ox + d.getStepX() * u - face.getStepX() * v, S + y, oz + d.getStepZ() * u - face.getStepZ() * v, etat);
    }

    private void l(int u, int y, int v, Block bloc) {
        l(u, y, v, bloc.defaultBlockState());
    }

    private static BlockState oriente(Block bloc, Direction d) {
        return bloc.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, d);
    }

    private static BlockState marche(Block bloc, Direction d, boolean inverse) {
        return bloc.defaultBlockState().setValue(StairBlock.FACING, d).setValue(StairBlock.HALF, inverse ? Half.TOP : Half.BOTTOM);
    }

    private static BlockState poutre(Block bloc, Direction.Axis axe) {
        return bloc.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axe);
    }

    // ---- Rues ----

    private static double distanceSegment(double x, double z, double ax, double az, double bx, double bz) {
        double t = ((x - ax) * (bx - ax) + (z - az) * (bz - az)) / ((bx - ax) * (bx - ax) + (bz - az) * (bz - az));
        t = Math.max(0, Math.min(1, t));
        return Math.hypot(x - ax - t * (bx - ax), z - az - t * (bz - az));
    }

    private void rues() {
        double[][] segments = {{0, 0, 0, 70}, {-19, -25, -19, -29}, {19, -25, 19, -29}, {0, -20, 0, -31}, {-20, 0, -30, 0}, {20, 0, 30, 0},
            {-25, 19, -31, 19}, {25, 19, 31, 19}, {-25, -19, -31, -19}, {25, -19, 31, -19}, {-14, 24, -14, 29}, {14, 24, 14, 29},
            {-19, -25, 19, -25}, {-25, -19, -25, 19}, {25, -19, 25, 19}, {-14, 24, 14, 24}, {-19, -25, -25, -19}, {19, -25, 25, -19},
            {-25, 19, -14, 24}, {25, 19, 14, 24}, {22, 24, 30, 36}};
        for (int x = -70; x <= 70; x++) {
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
    private void coque(int a, int p, int m, Style s) {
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

    private void cheminee(int u, int v, int m, int a) {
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

    private void poutresPlafond(int a, int p, int m, Style s) {
        for (int v = 2; v < p; v += 3) {
            for (int u = -a + 1; u < a; u++) {
                l(u, m, v, poutre(s.poutre, droite().getAxis()));
            }
            l(0, m - 1, v, SUSPENDUE);
        }
    }

    private void chalet(int x, int z, Direction versRue, int a, int p, int m, Style s, int variante) {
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
        l(-a + 1, 1, 1, Blocks.SPRUCE_LOG);
        l(-a + 1, 2, 1, AIGUILLES);
        l(-a + 1, 3, 1, variante % 2 == 0 ? Blocks.GLOWSTONE : Blocks.SHROOMLIGHT);
        cadeau(2, -2, variante);
        // Tas de bois contre le mur
        for (int v = 1; v < 4; v++) {
            l(-a - 1, 1, v, poutre(Blocks.SPRUCE_LOG, droite().getAxis()));
        }
    }

    private void cadeau(int u, int v, int variante) {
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
            if (z < 0 || Math.abs(x) > 4) {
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

    private void lampadaire(int x, int z) {
        if (occupe(x, z)) {
            return;
        }
        set(x, S, z, Blocks.STONE_BRICKS);
        set(x, S + 1, z, Blocks.STONE_BRICK_WALL);
        set(x, S + 2, z, Blocks.DARK_OAK_FENCE);
        set(x, S + 3, z, Blocks.DARK_OAK_FENCE);
        set(x, S + 4, z, Blocks.DARK_OAK_FENCE);
        set(x, S + 5, z, Blocks.DARK_OAK_PLANKS);
        set(x, S + 6, z, GenerateurMontagne.neige(2));
        for (int cote = -1; cote <= 1; cote += 2) {
            set(x + cote, S + 5, z, Blocks.DARK_OAK_SLAB);
            set(x + cote, S + 4, z, SUSPENDUE);
        }
    }

    private void bonhomme(int x, int z, Direction regard) {
        set(x, S + 1, z, Blocks.SNOW_BLOCK);
        set(x, S + 2, z, Blocks.SNOW_BLOCK);
        set(x, S + 3, z, Blocks.CARVED_PUMPKIN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, regard));
        set(x, S + 4, z, Blocks.RED_CARPET);
    }

    private void traineau(int x, int z) {
        for (int dz = 0; dz < 5; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                set(x + dx, S + 1, z + dz, dx == 0 ? AIR : Blocks.DARK_OAK_FENCE.defaultBlockState());
                set(x + dx, S + 2, z + dz, dx == 0 ? Blocks.SPRUCE_PLANKS : Blocks.RED_CONCRETE);
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            set(x + dx, S + 3, z + 4, Blocks.RED_CONCRETE);
        }
        set(x, S + 3, z + 3, marche(Blocks.CRIMSON_STAIRS, Direction.SOUTH, false));
        set(x, S + 3, z + 1, Blocks.GREEN_WOOL);
        set(x, S + 4, z + 1, Blocks.RED_CARPET);
        set(x, S + 3, z, LANTERNE);
    }

    private boolean occupe(int x, int z) {
        for (int y = 2; y < 9; y++) {
            BlockState etat = blocs.get(new BlockPos(x, S + y, z));
            if (etat != null) {
                return true;
            }
        }
        return false;
    }

    /** Sapins entre les maisons et derrière, là où il reste de la place. */
    private void sapinsVillage() {
        for (int cx = -11; cx <= 11; cx++) {
            for (int cz = -11; cz <= 11; cz++) {
                int x = cx * 5 + (int) (Bruit.alea(cx, 401, cz) * 4);
                int z = cz * 5 + (int) (Bruit.alea(cx, 402, cz) * 4);
                double r = Math.hypot(x, z);
                if (r < 28 || r > 52 || Bruit.alea(cx, 403, cz) > 0.85) {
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

    private void petitSapin(int x, int z, int taille) {
        for (int y = 1; y <= taille; y++) {
            set(x, S + y, z, Blocks.SPRUCE_LOG);
        }
        for (int y = 2; y <= taille + 2; y++) {
            int depuisCime = taille + 2 - y;
            double rayon = depuisCime < 2 ? 0.3 : (0.8 + depuisCime * 0.24) * (depuisCime % 3 == 0 ? 1.1 : depuisCime % 3 == 2 ? 0.85 : 0.5);
            int max = (int) Math.ceil(rayon);
            for (int dx = -max; dx <= max; dx++) {
                for (int dz = -max; dz <= max; dz++) {
                    BlockPos pos = new BlockPos(x + dx, S + y, z + dz);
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
