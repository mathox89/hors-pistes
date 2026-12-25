package fr.montagnenoel;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * La grande église du village : deux clochers à flèche, une nef à arcades, deux bas-côtés, un transept, un chœur et son
 * abside. Repère local de {@link Village} : u vers la droite, v vers le fond, 0 sur la façade.
 */
final class Eglise {
    private static final BlockState AIR = Village.AIR;
    /** Demi-largeurs de la nef, des bas-côtés et du transept. */
    private static final int NEF = 5;
    private static final int BAS_COTE = 9;
    private static final int BRAS = 13;
    /** Profondeurs : fin des clochers, transept, centre de l'abside. */
    private static final int CLOCHERS = 6;
    private static final int TRANSEPT = 13;
    private static final int CROISEE = 17;
    private static final int ABSIDE = 25;
    private static final int FOND = 30;
    /** Hauteurs des murs, puis des clochers. */
    private static final int HAUT = 15;
    private static final int BAS = 7;
    private static final int TOUR = 28;
    private static final int BEFFROI = 21;
    private static final Block TUILE = Blocks.DEEPSLATE_TILES;
    private static final Block[] VERRES = {Blocks.RED_STAINED_GLASS, Blocks.YELLOW_STAINED_GLASS, Blocks.BLUE_STAINED_GLASS,
            Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.ORANGE_STAINED_GLASS};

    private final Village v;

    Eglise(Village village) {
        this.v = village;
    }

    void dessiner(int x, int z, Direction versRue) {
        v.repere(x, z, versRue);
        degager();
        murs();
        toits();
        clocher(-1);
        clocher(1);
        facade();
        arcsBoutants();
        nef();
        choeur();
        chapelles();
        orgue();
        lustres();
    }

    // ------------------------------------------------------------ Volumes

    /** Nef, transept, chœur et abside : tout ce qui monte jusqu'aux grands toits. */
    private static boolean grand(int u, int w) {
        return Math.abs(u) <= NEF && w >= 0 && w <= ABSIDE || Math.abs(u) <= BRAS && w >= TRANSEPT && w <= 2 * CROISEE - TRANSEPT
                || w > ABSIDE && Math.hypot(u, w - ABSIDE) < NEF + 0.4;
    }

    private static boolean basCote(int u, int w) {
        return Math.abs(u) > NEF && Math.abs(u) <= BAS_COTE && w > CLOCHERS && w < TRANSEPT;
    }

    private static boolean tour(int u, int w) {
        return Math.abs(u) >= NEF && Math.abs(u) <= NEF + 6 && w >= 0 && w <= CLOCHERS;
    }

    private static boolean dedans(int u, int w) {
        return grand(u, w) || basCote(u, w) || tour(u, w);
    }

    /** Vrai si cette case du grand volume touche l'extérieur de celui-ci. */
    private static boolean bord(int u, int w) {
        for (int du = -1; du <= 1; du++) {
            for (int dw = -1; dw <= 1; dw++) {
                if (!grand(u + du, w + dw)) {
                    return true;
                }
            }
        }
        return false;
    }

    private BlockState pierre(int u, int y, int w) {
        double g = Bruit.alea(u + 97, y, w + 31);
        return (g < 0.12 ? Blocks.CRACKED_STONE_BRICKS : g < 0.24 ? Blocks.ANDESITE : g < 0.3 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS).defaultBlockState();
    }

    private void degager() {
        for (int u = -BRAS - 2; u <= BRAS + 2; u++) {
            for (int w = -2; w <= FOND + 2; w++) {
                boolean pres = false;
                for (int du = -1; du <= 1; du++) {
                    for (int dw = -1; dw <= 1; dw++) {
                        pres |= dedans(u + du, w + dw);
                    }
                }
                if (!pres) {
                    continue;
                }
                for (int y = 1; y <= HAUT + 9; y++) {
                    v.l(u, y, w, AIR);
                }
                if (dedans(u, w)) {
                    for (int y = -7; y < 0; y++) {
                        v.l(u, y, w, Blocks.STONE_BRICKS);
                    }
                    v.l(u, 0, w, Math.floorMod(u + w, 2) == 0 ? Blocks.POLISHED_ANDESITE : Blocks.POLISHED_DIORITE);
                }
            }
        }
    }

    private void murs() {
        for (int u = -BRAS; u <= BRAS; u++) {
            for (int w = 0; w <= FOND; w++) {
                int a = Math.abs(u);
                if (basCote(u, w) && a == BAS_COTE) {
                    for (int y = 1; y <= BAS; y++) {
                        boolean vitrail = (w == 8 || w == 11) && y >= 3 && y <= 5;
                        v.l(u, y, w, vitrail ? VERRES[(y + w) % VERRES.length].defaultBlockState() : pierre(u, y, w));
                    }
                }
                if (!grand(u, w) || !bord(u, w)) {
                    continue;
                }
                boolean arcade = a == NEF && w > CLOCHERS && w < TRANSEPT;
                for (int y = 1; y <= HAUT; y++) {
                    boolean pilier = arcade && (w == CLOCHERS + 1 || w == 10 || w == TRANSEPT - 1);
                    if (pilier && y < BAS) {
                        v.l(u, y, w, y == 1 || y == BAS - 1 ? Blocks.CHISELED_STONE_BRICKS : Blocks.POLISHED_ANDESITE);
                    } else if (arcade && y < BAS) {
                        v.l(u, y, w, AIR);
                    } else if (vitrail(u, y, w)) {
                        v.l(u, y, w, VERRES[Math.floorMod(y * 2 + u + w, VERRES.length)]);
                    } else {
                        v.l(u, y, w, y == HAUT || y == BAS ? Blocks.POLISHED_ANDESITE.defaultBlockState() : pierre(u, y, w));
                    }
                }
            }
        }
    }

    /** Hautes fenêtres étroites, arrondies en haut par le mur. */
    private static boolean vitrail(int u, int y, int w) {
        int a = Math.abs(u);
        if (a == NEF && w > CLOCHERS && w < TRANSEPT) {
            return (w == 8 || w == 9 || w == 11) && y >= 12 && y <= 14;
        }
        if (a == BRAS) {
            // Les deux bouts du transept : trois lancettes, celle du milieu plus haute.
            return w == CROISEE && y >= 3 && y <= 13 || Math.abs(w - CROISEE) == 2 && y >= 3 && y <= 11;
        }
        if (w == TRANSEPT || w == 2 * CROISEE - TRANSEPT) {
            return a == 9 && y >= 9 && y <= 13;
        }
        if (w > 2 * CROISEE - TRANSEPT) {
            return y >= 4 && y <= 12 && (w <= ABSIDE ? w == 23 : a != 2 && a != 4);
        }
        return false;
    }

    // ------------------------------------------------------------ Toits

    private static int toit(int u, int w) {
        int h = -1;
        int a = Math.abs(u);
        if (a <= NEF + 1 && w >= -1 && w <= ABSIDE) {
            h = HAUT + 6 - a;
        }
        if (a <= BRAS + 1 && Math.abs(w - CROISEE) <= 5) {
            h = Math.max(h, HAUT + 5 - Math.abs(w - CROISEE));
        }
        double d = Math.hypot(u, w - ABSIDE);
        if (w > ABSIDE && d < NEF + 1.5) {
            h = Math.max(h, HAUT + 6 - (int) Math.round(d));
        }
        return h;
    }

    private void toits() {
        for (int u = -BRAS - 1; u <= BRAS + 1; u++) {
            for (int w = -1; w <= FOND + 2; w++) {
                int a = Math.abs(u);
                int h = toit(u, w);
                if (h > 0 && !(tour(u, w) && a > NEF)) {
                    // Pignons de la façade et du transept
                    if (w == 0 || a == BRAS) {
                        for (int y = HAUT + 1; y < h; y++) {
                            v.l(u, y, w, pierre(u, y, w));
                        }
                    }
                    v.l(u, h, w, TUILE);
                    v.l(u, h + 1, w, GenerateurMontagne.neige(3 + (Bruit.hash(u, 5, w) & 1)));
                }
                if (a > NEF && a <= BAS_COTE + 1 && w > CLOCHERS && w < TRANSEPT) {
                    int y = BAS + BAS_COTE + 1 - a;
                    v.l(u, y, w, TUILE);
                    v.l(u, y + 1, w, GenerateurMontagne.neige(3 + (Bruit.hash(u, 6, w) & 1)));
                }
            }
        }
        for (int cote = -1; cote <= 1; cote += 2) {
            v.l(BRAS * cote, HAUT + 2, CROISEE, Blocks.YELLOW_STAINED_GLASS);
        }
        // Une flèche fine au-dessus de la croisée
        for (int y = HAUT + 6; y <= HAUT + 10; y++) {
            v.l(0, y, CROISEE, TUILE);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (y < HAUT + 9) {
                    v.l(d.getStepX(), y, CROISEE + d.getStepZ(), TUILE);
                }
            }
        }
        for (int y = HAUT + 11; y <= HAUT + 14; y++) {
            v.l(0, y, CROISEE, y == HAUT + 14 ? Blocks.LIGHTNING_ROD : Blocks.DEEPSLATE_TILE_WALL);
        }
    }

    // ------------------------------------------------------------ Clochers

    private void clocher(int cote) {
        int c = 8 * cote;
        int m = 3;
        for (int du = -3; du <= 3; du++) {
            for (int dw = -3; dw <= 3; dw++) {
                int a = Math.max(Math.abs(du), Math.abs(dw));
                boolean angle = Math.abs(du) == 3 && Math.abs(dw) == 3;
                boolean axe = du == 0 || dw == 0;
                for (int y = 0; y <= TOUR; y++) {
                    int u = c + du;
                    int w = m + dw;
                    boolean cordon = y == 9 || y == BEFFROI - 1 || y == TOUR;
                    boolean baie = y > BEFFROI && y < TOUR - 1 && !angle && Math.min(Math.abs(du), Math.abs(dw)) <= (y < TOUR - 2 ? 1 : 0);
                    if (a < 3) {
                        boolean plancher = y == 0 || y == BAS || y == BEFFROI || y == TOUR;
                        v.l(u, y, w, plancher ? Blocks.SPRUCE_PLANKS.defaultBlockState() : AIR);
                    } else if (angle) {
                        v.l(u, y, w, cordon ? Blocks.CHISELED_STONE_BRICKS : Blocks.POLISHED_ANDESITE);
                    } else if (baie) {
                        v.l(u, y, w, y == BEFFROI + 1 ? Blocks.STONE_BRICK_WALL.defaultBlockState() : AIR);
                    } else if (axe && (y >= 4 && y <= 6 || y >= 12 && y <= 16)) {
                        v.l(u, y, w, Blocks.LIGHT_BLUE_STAINED_GLASS);
                    } else {
                        v.l(u, y, w, cordon ? Blocks.POLISHED_ANDESITE.defaultBlockState() : pierre(u, y, w));
                    }
                }
            }
        }
        // Passages : depuis la nef en bas, vers la tribune d'orgue à l'étage
        for (int y = 1; y <= 3; y++) {
            v.l(c - 3 * cote, y, m + 1, y < 3 ? AIR : Village.LANTERNE.setValue(BlockStateProperties.HANGING, true));
            v.l(c - 3 * cote, y + BAS, m - 1, AIR);
        }
        v.l(c - 3 * cote, 3, m + 1, pierre(c, 3, m));
        // L'axe donne sur la nef : pas de vitrail à l'intérieur
        for (int y = 4; y <= 16; y++) {
            v.l(c - 3 * cote, y, m, pierre(c, y, m));
        }
        Direction versNef = cote > 0 ? v.droite().getOpposite() : v.droite();
        for (int y = 1; y <= BEFFROI; y++) {
            v.l(c + 2 * cote, y, m + 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, versNef));
        }
        // L'échelle s'appuie sur le mur, vitraux compris
        v.l(c, BAS - 1, m, Village.SUSPENDUE);
        v.l(c, BEFFROI - 1, m, Village.SUSPENDUE);
        v.l(c, TOUR - 1, m, Blocks.BELL.defaultBlockState().setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.CEILING));
        v.l(c - 2, TOUR - 1, m - 2, Village.SUSPENDUE);
        v.l(c + 2, TOUR - 1, m + 2, Village.SUSPENDUE);
        fleche(c, m);
    }

    private void fleche(int c, int m) {
        for (int k = 0; k <= 4; k++) {
            int demi = 4 - k;
            int base = TOUR + 1 + k * 3;
            for (int du = -demi; du <= demi; du++) {
                for (int dw = -demi; dw <= demi; dw++) {
                    boolean bord = Math.max(Math.abs(du), Math.abs(dw)) == demi;
                    for (int y = 0; y < (k == 0 ? 1 : 3); y++) {
                        int yy = k == 0 ? base : base - 2 + y;
                        v.l(c + du, yy, m + dw, TUILE);
                    }
                    if (bord) {
                        v.l(c + du, base + 1, m + dw, GenerateurMontagne.neige(k == 0 ? 4 : 3));
                    }
                }
            }
        }
        for (int du = -4; du <= 4; du += 8) {
            for (int dw = -4; dw <= 4; dw += 8) {
                v.l(c + du, TOUR + 2, m + dw, Blocks.DEEPSLATE_TILE_WALL);
                v.l(c + du, TOUR + 3, m + dw, Village.LANTERNE);
            }
        }
        int sommet = TOUR + 14;
        v.l(c, sommet, m, Blocks.DEEPSLATE_TILE_WALL);
        v.l(c, sommet + 1, m, Blocks.GOLD_BLOCK);
        v.l(c, sommet + 2, m, Blocks.LIGHTNING_ROD);
    }

    // ------------------------------------------------------------ Façade

    private void facade() {
        // Rosace
        for (int u = -4; u <= 4; u++) {
            for (int y = 7; y <= 15; y++) {
                double d = Math.hypot(u, y - 11);
                if (d < 0.5) {
                    v.l(u, y, 0, Blocks.YELLOW_STAINED_GLASS);
                } else if (d < 3.4) {
                    int part = (int) Math.floor((Math.atan2(y - 11, u) / Math.PI + 1) * 4 + 0.5);
                    v.l(u, y, 0, d < 1.6 ? Blocks.ORANGE_STAINED_GLASS : part % 2 == 0 ? Blocks.RED_STAINED_GLASS : Blocks.BLUE_STAINED_GLASS);
                } else if (d < 4.3) {
                    v.l(u, y, 0, Blocks.POLISHED_ANDESITE);
                }
            }
        }
        v.l(0, HAUT + 3, 0, Blocks.YELLOW_STAINED_GLASS);
        // Trois portes sous un porche
        for (int u = -1; u <= 1; u++) {
            BlockState porte = Blocks.DARK_OAK_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, v.face.getOpposite());
            v.l(u, 1, 0, porte);
            v.l(u, 2, 0, porte.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
            v.l(u, 3, 0, u == 0 ? Blocks.YELLOW_STAINED_GLASS : Blocks.RED_STAINED_GLASS);
            v.l(u, 4, 0, Blocks.CHISELED_STONE_BRICKS);
            v.l(u, 0, -1, Blocks.POLISHED_ANDESITE);
            v.l(u, 0, -2, Blocks.POLISHED_ANDESITE);
        }
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int y = 0; y <= 4; y++) {
                v.l(3 * cote, y, -2, y == 0 || y == 4 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICK_WALL);
            }
            v.l(2 * cote, 4, -2, Village.marche(Blocks.STONE_BRICK_STAIRS, cote > 0 ? v.droite() : v.droite().getOpposite(), true));
        }
        for (int u = -4; u <= 4; u++) {
            int y = 6 - Math.abs(u) / 2;
            for (int w = -2; w <= -1; w++) {
                v.l(u, y, w, TUILE);
                v.l(u, y + 1, w, GenerateurMontagne.neige(3));
                if (Math.abs(u) <= 1 && w == -2) {
                    v.l(u, y - 1, w, u == 0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
                }
            }
        }
        v.l(0, 5, -1, Village.SUSPENDUE);
        for (int cote = -1; cote <= 1; cote += 2) {
            v.orner(2 * cote, 2, -1, "couronne", v.face);
            v.orner(4 * cote, 1, -2, "petit_sapin", v.face);
        }
    }

    private void arcsBoutants() {
        // Contreforts des clochers, en façade et sur les flancs : deux ressauts enneigés
        for (int cote = -1; cote <= 1; cote += 2) {
            Direction dehors = cote > 0 ? v.droite() : v.droite().getOpposite();
            for (int y = -4; y <= 19; y++) {
                contrefort(5 * cote, y, -1, v.face);
                contrefort(11 * cote, y, -1, v.face);
                contrefort(12 * cote, y, 0, dehors);
                contrefort(12 * cote, y, CLOCHERS, dehors);
            }
        }
        for (int cote = -1; cote <= 1; cote += 2) {
            Direction versNef = cote > 0 ? v.droite().getOpposite() : v.droite();
            for (int w = 7; w <= 12; w += 5) {
                for (int y = -1; y <= 9; y++) {
                    v.l((BAS_COTE + 1) * cote, y, w, y == 9 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
                }
                v.l((BAS_COTE + 1) * cote, 10, w, GenerateurMontagne.neige(3));
                for (int k = 0; k < 4; k++) {
                    v.l((BAS_COTE - k) * cote, 10 + k, w, Village.marche(Blocks.STONE_BRICK_STAIRS, versNef, false));
                    v.l((BAS_COTE - k) * cote, 9 + k, w, k == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : Village.marche(Blocks.STONE_BRICK_STAIRS, versNef.getOpposite(), true));
                }
            }
        }
        // Contreforts du transept et de l'abside
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int w : new int[] {TRANSEPT, 2 * CROISEE - TRANSEPT}) {
                for (int y = -1; y <= HAUT - 3; y++) {
                    v.l((BRAS + 1) * cote, y, w, Blocks.STONE_BRICKS);
                }
                v.l((BRAS + 1) * cote, HAUT - 2, w, GenerateurMontagne.neige(4));
            }
        }
    }

    private void contrefort(int u, int y, int w, Direction dehors) {
        if (y == 19 || y == 10) {
            v.l(u, y, w, Village.marche(Blocks.STONE_BRICK_STAIRS, dehors.getOpposite(), y == 10));
        } else if (y < 19) {
            v.l(u, y, w, y == 9 || y == 0 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
        }
    }

    // ------------------------------------------------------------ Intérieur

    private void nef() {
        for (int w = 1; w <= 20; w++) {
            for (int u = -1; u <= 1; u++) {
                v.l(u, 1, w, Blocks.RED_CARPET);
            }
        }
        for (int w = 5; w < TRANSEPT; w += 2) {
            for (int u = 2; u < NEF; u++) {
                v.l(u, 1, w, Village.marche(Blocks.DARK_OAK_STAIRS, v.face, false));
                v.l(-u, 1, w, Village.marche(Blocks.DARK_OAK_STAIRS, v.face, false));
            }
        }
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int w = 7; w <= 12; w++) {
                v.l(8 * cote, 1, w, w % 3 == 0 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : Village.marche(Blocks.SPRUCE_STAIRS, cote > 0 ? v.droite() : v.droite().getOpposite(), false));
                if (w % 3 == 0) {
                    v.l(8 * cote, 2, w, cierges(4));
                }
            }
            v.l(7 * cote, BAS, 8, Village.SUSPENDUE);
            v.l(7 * cote, BAS, 11, Village.SUSPENDUE);
            v.l(7 * cote, BAS + 1, 8, Blocks.CHAIN);
            v.l(7 * cote, BAS + 1, 11, Blocks.CHAIN);
            v.l(7 * cote, BAS + 2, 8, Blocks.CHAIN);
            v.l(7 * cote, BAS + 2, 11, Blocks.CHAIN);
        }
        // Nervures de la voûte, à l'aplomb des piliers
        for (int w : new int[] {4, 7, 10, 12, 22}) {
            for (int cote = -1; cote <= 1; cote += 2) {
                v.l(4 * cote, 13, w, Village.marche(Blocks.STONE_BRICK_STAIRS, cote > 0 ? v.droite() : v.droite().getOpposite(), true));
                v.l(4 * cote, 14, w, Blocks.STONE_BRICKS);
                v.l(4 * cote, 15, w, Blocks.STONE_BRICKS);
                v.l(3 * cote, 15, w, Village.marche(Blocks.STONE_BRICK_STAIRS, cote > 0 ? v.droite() : v.droite().getOpposite(), true));
                v.l(3 * cote, 16, w, Blocks.STONE_BRICKS);
                v.l(2 * cote, 17, w, Blocks.STONE_BRICKS);
                v.l(cote, 18, w, Blocks.STONE_BRICKS);
            }
            v.l(0, 19, w, Blocks.CHISELED_STONE_BRICKS);
        }
    }

    private static BlockState cierges(int nombre) {
        return Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, nombre).setValue(BlockStateProperties.LIT, true);
    }

    private void choeur() {
        for (int u = -NEF + 1; u < NEF; u++) {
            v.l(u, 1, 21, Village.marche(Blocks.POLISHED_ANDESITE_STAIRS, v.face.getOpposite(), false));
            for (int w = 22; w < FOND; w++) {
                if (grand(u, w) && !bord(u, w)) {
                    v.l(u, 1, w, Math.abs(u) <= 1 ? Blocks.RED_WOOL : Blocks.POLISHED_DIORITE);
                }
            }
        }
        // L'autel, et l'étoile d'or au-dessus
        for (int u = -2; u <= 2; u++) {
            v.l(u, 2, 26, Math.abs(u) == 2 ? Blocks.QUARTZ_PILLAR : Blocks.CHISELED_QUARTZ_BLOCK);
            if (Math.abs(u) == 1) {
                v.l(u, 3, 26, cierges(4));
            }
        }
        v.l(-2, 3, 26, Village.LANTERNE);
        v.l(2, 3, 26, Village.LANTERNE);
        for (int y = 12; y <= 20; y++) {
            v.l(0, y, 26, Blocks.CHAIN);
        }
        for (int[] e : new int[][] {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {0, 2}, {0, -2}}) {
            v.l(e[0], 10 + e[1], 26, e[0] == 0 && e[1] == 0 ? Blocks.GLOWSTONE : Blocks.GOLD_BLOCK);
        }
        // Stalles
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int w = 22; w <= 25; w++) {
                v.l(4 * cote, 2, w, w == 25 ? Blocks.BOOKSHELF.defaultBlockState() : Village.marche(Blocks.DARK_OAK_STAIRS, cote > 0 ? v.droite() : v.droite().getOpposite(), false));
            }
            v.l(4 * cote, 3, 25, Village.LANTERNE);
        }
        v.l(2, 2, 22, Blocks.LECTERN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, v.face));
    }

    /** Un bras du transept abrite la crèche, l'autre le sapin de l'église. */
    private void chapelles() {
        for (int u = -12; u <= -9; u++) {
            for (int w = 15; w <= 19; w++) {
                v.l(u, 1, w, w == 15 || w == 19 ? Blocks.SPRUCE_FENCE.defaultBlockState() : Blocks.HAY_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
                if (w == 15 || w == 19) {
                    v.l(u, 2, w, Blocks.SPRUCE_FENCE);
                    v.l(u, 3, w, Blocks.SPRUCE_FENCE);
                }
                v.l(u, 4 + (w == CROISEE ? 1 : 0), w, Blocks.SPRUCE_SLAB);
            }
        }
        // La barrière est posée sur la paille : à même le sol, les moutons l'enjambaient
        for (int w = 15; w <= 19; w++) {
            v.l(-8, 1, w, Blocks.HAY_BLOCK);
        }
        v.l(-7, 1, CROISEE, Village.marche(Blocks.SPRUCE_STAIRS, v.droite().getOpposite(), false));
        v.l(-11, 2, CROISEE, Blocks.CAULDRON);
        v.l(-11, 4, CROISEE, Village.SUSPENDUE);
        v.l(-12, 2, 16, cierges(3));
        v.l(-12, 2, 18, cierges(3));
        for (int i = 0; i < 2; i++) {
            v.hoteLocal(-10, 2, 16 + i * 2, "minecraft:sheep");
        }
        v.l(-8, 2, 16, Blocks.SPRUCE_FENCE);
        v.l(-8, 2, 18, Blocks.SPRUCE_FENCE);
        v.l(-8, 2, 15, Blocks.SPRUCE_FENCE);
        v.l(-8, 2, 19, Blocks.SPRUCE_FENCE);
        v.l(-8, 2, CROISEE, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, v.droite()));
        // Le sapin
        for (int y = 1; y <= 9; y++) {
            v.l(10, y, CROISEE, Blocks.SPRUCE_LOG);
        }
        for (int y = 3; y <= 11; y++) {
            int r = y > 9 ? 0 : y == 9 || y == 6 ? 1 : y == 3 || y == 4 ? 2 : (12 - y) / 3;
            for (int du = -r; du <= r; du++) {
                for (int dw = -r; dw <= r; dw++) {
                    boolean coin = Math.abs(du) + Math.abs(dw) == 2 * r && r > 1;
                    if (coin || du == 0 && dw == 0 && y <= 9) {
                        continue;
                    }
                    v.l(10 + du, y, CROISEE + dw, Math.max(Math.abs(du), Math.abs(dw)) == r && Bruit.alea(du, y, dw) < 0.2
                            ? (Bruit.alea(dw, y, du) < 0.5 ? Blocks.RED_WOOL : Blocks.YELLOW_WOOL).defaultBlockState() : Village.AIGUILLES);
                }
            }
        }
        v.l(10, 12, CROISEE, Blocks.GLOWSTONE);
        String[] cadeaux = {"cadeau_rouge", "cadeau_vert", "cadeau_bleu", "pile_cadeaux"};
        int[][] pieds = {{8, 17}, {9, 15}, {9, 19}, {11, 15}};
        for (int i = 0; i < 4; i++) {
            v.orner(pieds[i][0], 1, pieds[i][1], cadeaux[i], v.face);
        }
        v.l(12, 1, 20, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, v.face));
    }

    /** Tribune au-dessus de l'entrée : les tuyaux encadrent la rosace. */
    private void orgue() {
        for (int u = -NEF + 1; u < NEF; u++) {
            for (int w = 1; w <= 3; w++) {
                v.l(u, BAS, w, Blocks.DARK_OAK_PLANKS);
            }
            v.l(u, BAS + 1, 3, Blocks.DARK_OAK_FENCE);
        }
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int y = BAS + 1; y <= 14; y++) {
                v.l(4 * cote, y, 1, y == BAS + 1 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.QUARTZ_PILLAR.defaultBlockState());
                if (y <= 12) {
                    v.l(3 * cote, y, 1, y == BAS + 1 ? Blocks.DARK_OAK_PLANKS.defaultBlockState() : Blocks.LIGHTNING_ROD.defaultBlockState());
                }
            }
            v.l(2 * cote, BAS + 1, 1, Village.LANTERNE);
            v.l(2 * cote, BAS - 1, 2, Village.SUSPENDUE);
        }
        v.l(0, BAS + 1, 1, Blocks.NOTE_BLOCK);
        v.l(0, BAS + 1, 2, Village.marche(Blocks.DARK_OAK_STAIRS, v.face.getOpposite(), false));
    }

    private void lustres() {
        for (int w : new int[] {5, 9, CROISEE, 23}) {
            int faite = HAUT + 6;
            for (int y = 11; y < faite; y++) {
                v.l(0, y, w, Blocks.CHAIN);
            }
            v.l(0, 10, w, Blocks.DARK_OAK_PLANKS);
            v.l(0, 9, w, Village.SUSPENDUE);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                for (int k = 1; k <= 2; k++) {
                    v.l(d.getStepX() * k, 10, w + d.getStepZ() * k, Blocks.DARK_OAK_FENCE);
                }
                v.l(d.getStepX() * 2, 11, w + d.getStepZ() * 2, cierges(3));
                v.l(d.getStepX() * 2, 9, w + d.getStepZ() * 2, Village.SUSPENDUE);
            }
        }
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int y = 13; y < HAUT + 5; y++) {
                v.l(8 * cote, y, CROISEE, Blocks.CHAIN);
            }
            v.l(8 * cote, 12, CROISEE, Village.SUSPENDUE);
        }
    }
}
