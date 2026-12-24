package fr.montagnenoel;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * La grotte de glace, sous le lac d'arrivée : une crevasse au bord de l'eau, une galerie qui descend en tournant,
 * une grande salle, puis un nid. Comme {@link Relief}, tout est une pure fonction de la position : le générateur s'en sert
 * pour les mondes neufs, et {@link #creuser} l'ajoute à ceux qui avaient déjà le lac.
 */
final class GrotteGlace {
    private static final Logger JOURNAL = LoggerFactory.getLogger("montagne_noel");
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final BlockState GLACE = Blocks.ICE.defaultBlockState();
    private static final BlockState GLACE_CLAIRE = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
    private static final BlockState GLACE_COMPACTE = Blocks.PACKED_ICE.defaultBlockState();
    private static final BlockState GLACE_BLEUE = Blocks.BLUE_ICE.defaultBlockState();
    /** Lueur sans source : assez faible pour ne pas faire fondre la glace. */
    private static final BlockState LUEUR = Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 10);

    static final int BAS = 86;
    static final int HAUT = 145;
    private static final int RAYON = 56;
    /** Épaisseur de glace autour du vide. */
    private static final double PAROI = 3.6;

    private static final double SALLE = 21;
    private static final double SOL_SALLE = 96;
    /** Sol de la galerie : distance au centre du lac, angle depuis le sentier, altitude. */
    private static final double[][] GALERIE = chemin(new double[][] {
            {28, 50, 132}, {35, 50, 132}, {41, 60, 129}, {44, 75, 122}, {42, 92, 115}, {34, 106, 108}, {24, 115, 101}, {15, 120, SOL_SALLE}});
    private static final double[][] BOYAU = chemin(new double[][] {{17, 250, SOL_SALLE}, {27, 253, 95.5}, {37, 258, 95}});
    private static final double[] NID = lieu(42, 259);
    private static final double RAYON_NID = 7;
    private static final double SOL_NID = 95;
    /** Ceux qui ne sont jamais remontés, pris debout dans la glace. */
    private static final int[][] PRISONNIERS = {bloc(12, 20), bloc(14.5, 75), bloc(9, 175), bloc(15, 205), bloc(14, 310)};

    private GrotteGlace() {
    }

    /** Point à cette distance du centre du lac et à cet angle du sentier, en degrés vers l'ouest. */
    private static double[] lieu(double distance, double degres) {
        double[] p = Relief.versSentier(distance);
        double dx = p[0] - Relief.LAC[0];
        double dz = p[1] - Relief.LAC[1];
        double a = Math.toRadians(degres);
        return new double[] {Relief.LAC[0] + dx * Math.cos(a) - dz * Math.sin(a), Relief.LAC[1] + dz * Math.cos(a) + dx * Math.sin(a)};
    }

    private static int[] bloc(double distance, double degres) {
        double[] p = lieu(distance, degres);
        return new int[] {(int) Math.floor(p[0]), (int) Math.floor(p[1])};
    }

    private static double[][] chemin(double[][] etapes) {
        double[][] points = new double[etapes.length][];
        for (int i = 0; i < etapes.length; i++) {
            double[] p = lieu(etapes[i][0], etapes[i][1]);
            points[i] = new double[] {p[0], p[1], etapes[i][2]};
        }
        return points;
    }

    // ------------------------------------------------------------ Forme

    /** Tout ce qui ne dépend que de la colonne. */
    static final class Colonne {
        private final int x;
        private final int z;
        /** Galerie puis boyau : distance horizontale à l'axe, altitude du sol, demi-largeur. */
        private final double[][] couloirs = new double[2][];
        private final double salle;
        private final double nid;
        private final double solSalle;
        private final double voute;
        private final double solNid;
        /** Jusqu'où montent et descendent les aiguilles de glace. */
        private double pointeSol = -1000;
        private double pointeVoute = 1000;
        private int[] prisonnier;

        Colonne(int x, int z) {
            this.x = x;
            this.z = z;
            double px = x + 0.5;
            double pz = z + 0.5;
            this.couloirs[0] = couloir(GALERIE, px, pz, 2.7);
            this.couloirs[1] = couloir(BOYAU, px, pz, 2.1);
            double bosse = Bruit.fractal(307, px / 9, pz / 9, 3);
            this.salle = Math.hypot(px - Relief.LAC[0], pz - Relief.LAC[1]) / (SALLE + bosse * 5);
            this.solSalle = SOL_SALLE + Bruit.fractal(311, px / 8, pz / 8, 2) * 1.6 + 4.5 * Math.pow(Math.min(1.2, this.salle), 9);
            this.voute = SOL_SALLE + 3 + 14 * Math.sqrt(Math.max(0, 1 - this.salle * this.salle)) + bosse * 3;
            this.nid = Math.hypot(px - NID[0], pz - NID[1]) / (RAYON_NID + bosse * 2);
            this.solNid = SOL_NID + 2 * Math.pow(Math.min(1.2, this.nid), 8);
            if (this.salle < 1) {
                aiguilles(px, pz);
                for (int[] p : PRISONNIERS) {
                    if (Math.abs(p[0] - x) <= 1 && Math.abs(p[1] - z) <= 1) {
                        this.prisonnier = p;
                    }
                }
            }
        }

        private void aiguilles(double px, double pz) {
            int cx = Math.floorDiv(this.x, 4);
            int cz = Math.floorDiv(this.z, 4);
            for (int i = cx - 1; i <= cx + 1; i++) {
                for (int j = cz - 1; j <= cz + 1; j++) {
                    double ax = (i + Bruit.alea(i, 311, j)) * 4;
                    double az = (j + Bruit.alea(i, 312, j)) * 4;
                    double d = Math.hypot(px - ax, pz - az);
                    double tirage = Bruit.alea(i, 313, j);
                    double taille = Bruit.alea(i, 314, j);
                    double rayon = 0.8 + taille * 1.3;
                    if (d > rayon) {
                        continue;
                    }
                    if (tirage < 0.7) {
                        this.pointeVoute = Math.min(this.pointeVoute, this.voute - (2 + taille * 8) * (1 - d / rayon));
                    }
                    // Le passage entre la galerie et le nid reste dégagé.
                    boolean libre = distance(GALERIE[GALERIE.length - 1], BOYAU[0], ax, az) > 3.5 && prisonniersLoin(ax, az);
                    if (libre && (tirage < 0.25 || tirage > 0.9)) {
                        double hauteur = tirage < 0.09 ? 30 : 1.5 + taille * 6;
                        this.pointeSol = Math.max(this.pointeSol, this.solSalle + hauteur * (1 - d / rayon * (tirage < 0.09 ? 0.6 : 1)));
                    }
                }
            }
        }

        boolean concernee() {
            return this.salle < 1.25 || this.nid < 1.5 || this.couloirs[0][0] < this.couloirs[0][2] + PAROI + 1
                    || this.couloirs[1][0] < this.couloirs[1][2] + PAROI + 1;
        }

        /** Vrai si ce point est dans le vide, agrandi de {@code marge} dans toutes les directions. */
        private boolean vide(double y, double marge) {
            for (double[] c : this.couloirs) {
                double q = c[0] / (c[2] + marge);
                if (q < 1 && y >= c[1] - marge && y < c[1] + (3.9 + marge) * Math.sqrt(1 - q * q)) {
                    return true;
                }
            }
            double agrandi = this.salle - marge / SALLE;
            if (agrandi < 1 && y >= this.solSalle - marge && y < this.voute + marge) {
                return true;
            }
            return this.nid - marge / RAYON_NID < 1 && y >= this.solNid - marge
                    && y < SOL_NID + 2 + 5 * Math.sqrt(Math.max(0, 1 - this.nid * this.nid)) + marge;
        }

        /** Le bloc de la grotte à cette hauteur ; null là où elle ne change rien. */
        BlockState bloc(int y, BlockState actuel) {
            double py = y + 0.5;
            if (vide(py, 0)) {
                boolean passage = this.couloirs[0][0] < this.couloirs[0][2] && py < this.couloirs[0][1] + 3.9
                        || this.couloirs[1][0] < this.couloirs[1][2] && py < this.couloirs[1][1] + 3.9;
                if (this.salle < 1 && py >= this.solSalle && !passage) {
                    if (this.prisonnier != null) {
                        int sol = solSalle(this.prisonnier);
                        if (y < sol) {
                            return GLACE_COMPACTE;
                        }
                        if (y < sol + 3) {
                            boolean coeur = this.x == this.prisonnier[0] && this.z == this.prisonnier[1] && y < sol + 2;
                            // Face à lui, de la glace assez claire pour qu'on devine son visage.
                            boolean face = (this.x == this.prisonnier[0] || this.z == this.prisonnier[1]) && y < sol + 2;
                            return coeur ? AIR : face ? GLACE_CLAIRE : GLACE;
                        }
                    }
                    if (py < this.pointeSol || py > this.pointeVoute) {
                        return glace(y);
                    }
                }
                boolean pointLumineux = Math.floorMod(this.x, 5) == 2 && Math.floorMod(this.z, 5) == 2 && Math.floorMod(y, 4) == 1;
                return pointLumineux && y < 128 ? LUEUR : AIR;
            }
            if (!vide(py, PAROI) || actuel.isAir() && !actuel.is(Blocks.CAVE_AIR) || actuel.is(Blocks.SNOW) || !actuel.getFluidState().isEmpty()) {
                return null;
            }
            return glace(y);
        }

        private BlockState glace(int y) {
            return Bruit.b3(317, this.x / 5.0, y / 4.0, this.z / 5.0) + (Bruit.alea(this.x, y, this.z) - 0.5) * 0.3 > 0.16 ? GLACE_BLEUE : GLACE_COMPACTE;
        }
    }

    private static boolean prisonniersLoin(double x, double z) {
        for (int[] p : PRISONNIERS) {
            if (Math.hypot(p[0] + 0.5 - x, p[1] + 0.5 - z) < 4) {
                return false;
            }
        }
        return true;
    }

    /** Premier bloc libre au-dessus du sol de la salle. */
    private static int solSalle(int[] p) {
        return (int) Math.ceil(new Colonne(p[0], p[1]).solSalle - 0.5);
    }

    private static double distance(double[] a, double[] b, double x, double z) {
        return couloir(new double[][] {{a[0], a[1], 0}, {b[0], b[1], 0}}, x, z, 0)[0];
    }

    private static double[] couloir(double[][] points, double x, double z, double largeur) {
        double meilleur = Double.MAX_VALUE;
        double sol = 0;
        for (int i = 0; i + 1 < points.length; i++) {
            double[] a = points[i];
            double[] b = points[i + 1];
            double dx = b[0] - a[0];
            double dz = b[1] - a[1];
            double t = Math.max(0, Math.min(1, ((x - a[0]) * dx + (z - a[1]) * dz) / (dx * dx + dz * dz)));
            double d = Math.hypot(x - a[0] - dx * t, z - a[1] - dz * t);
            if (d < meilleur) {
                meilleur = d;
                sol = a[2] + (b[2] - a[2]) * t;
            }
        }
        return new double[] {meilleur, sol, largeur + (largeur > 0 ? Bruit.fractal(337, x / 6, z / 6, 2) * 1.6 : 0)};
    }

    static boolean proche(double x, double z) {
        return Math.hypot(x - Relief.LAC[0], z - Relief.LAC[1]) < RAYON;
    }

    /** Pas d'arbre dans la crevasse. */
    static boolean entree(double x, double z) {
        return proche(x, z) && couloir(new double[][] {GALERIE[0], GALERIE[1], GALERIE[2]}, x, z, 0)[0] < 7;
    }

    // ------------------------------------------------------------ Mondes neufs

    static void sculpter(int x, int z, BlockState[] colonne, int minY) {
        if (!proche(x, z)) {
            return;
        }
        Colonne grotte = new Colonne(x, z);
        if (!grotte.concernee()) {
            return;
        }
        for (int y = BAS; y < HAUT && y - minY < colonne.length; y++) {
            int i = y - minY;
            BlockState nouveau = grotte.bloc(y, colonne[i]);
            if (nouveau != null) {
                colonne[i] = nouveau;
            }
            if (colonne[i].is(Blocks.SNOW) && !porteNeige(colonne[i - 1])) {
                colonne[i] = AIR;
            }
        }
    }

    private static boolean porteNeige(BlockState dessous) {
        return !dessous.isAir() && !dessous.is(Blocks.LIGHT) && !dessous.is(Blocks.SNOW);
    }

    // ------------------------------------------------------------ Mondes déjà commencés

    /** Creuse la grotte, une seule fois, dans un monde qui avait le lac mais pas encore ce qu'il y a dessous. */
    static void creuser(ServerLevel monde) {
        int lx = (int) Math.floor(Relief.LAC[0]);
        int lz = (int) Math.floor(Relief.LAC[1]);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean lac = monde.getFluidState(pos.set(lx, Relief.NIVEAU_LAC_ARRIVEE - 3, lz)).isSource();
        // Il n'y a de glace si bas que dans le sol de la salle.
        boolean faite = monde.getBlockState(pos.set(lx, (int) SOL_SALLE - 2, lz)).is(Blocks.PACKED_ICE)
                || monde.getBlockState(pos).is(Blocks.BLUE_ICE);
        if (!lac || faite) {
            return;
        }
        long debut = System.currentTimeMillis();
        int poses = 0;
        for (int x = lx - RAYON; x <= lx + RAYON; x++) {
            for (int z = lz - RAYON; z <= lz + RAYON; z++) {
                Colonne grotte = proche(x, z) ? new Colonne(x, z) : null;
                if (grotte == null || !grotte.concernee()) {
                    continue;
                }
                for (int y = BAS; y < HAUT; y++) {
                    BlockState actuel = monde.getBlockState(pos.set(x, y, z));
                    BlockState nouveau = grotte.bloc(y, actuel);
                    if (nouveau == null && actuel.is(Blocks.SNOW) && !porteNeige(monde.getBlockState(pos.below()))) {
                        nouveau = AIR;
                    }
                    if (nouveau != null && nouveau != actuel) {
                        monde.setBlock(pos, nouveau, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        poses++;
                    }
                }
            }
        }
        decorer(monde, null);
        JOURNAL.info("Grotte de glace creusée sous le lac : {} blocs en {} ms", poses, System.currentTimeMillis() - debut);
    }

    // ------------------------------------------------------------ Décor

    /** Tout ce qui n'est pas un simple bloc. {@code cp} limite le travail à un chunk ; null pour tout poser. */
    static void decorer(WorldGenLevel monde, ChunkPos cp) {
        if (cp != null && Math.hypot(cp.getMiddleBlockX() - Relief.LAC[0], cp.getMiddleBlockZ() - Relief.LAC[1]) > RAYON + 16) {
            return;
        }
        for (int i = 0; i < PRISONNIERS.length; i++) {
            if (dedans(cp, PRISONNIERS[i])) {
                prisonnier(monde, PRISONNIERS[i], i);
            }
        }
        double[] fond = lieu(46, 260);
        int[] coffre = {(int) Math.floor(fond[0]), (int) Math.floor(fond[1])};
        if (dedans(cp, coffre)) {
            coffre(monde, sol(monde, coffre[0], coffre[1]));
        }
        for (int i = 0; i < 9; i++) {
            int[] p = bloc(38 + Bruit.alea(i, 341, 0) * 8, 251 + Bruit.alea(i, 342, 0) * 17);
            // Rien en travers du chemin du coffre.
            if (dedans(cp, p) && distance(BOYAU[BOYAU.length - 1], fond, p[0] + 0.5, p[1] + 0.5) > 1.8) {
                BlockPos sol = sol(monde, p[0], p[1]);
                monde.setBlock(sol, (i % 3 == 0 ? Blocks.COBWEB : i % 3 == 1 ? Blocks.BONE_BLOCK : Blocks.SKELETON_SKULL).defaultBlockState(), 2);
            }
        }
        // Les lanternes de ceux qui sont descendus la chercher : une au nid, les autres au pied des prisonniers.
        List<int[]> lanternes = new ArrayList<>(List.of(bloc(44, 266)));
        for (int[] p : PRISONNIERS) {
            lanternes.add(new int[] {p[0] + 2, p[1] + (p[1] % 2 == 0 ? 1 : -1)});
        }
        for (int[] p : lanternes) {
            if (dedans(cp, p)) {
                BlockPos sol = sol(monde, p[0], p[1], (int) SOL_SALLE + 4);
                if (monde.isEmptyBlock(sol)) {
                    monde.setBlock(sol, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 2);
                }
            }
        }
        // Une lueur bleue au fond de la crevasse, pour qu'on la remarque depuis le lac.
        for (int i = 0; i < 3; i++) {
            int[] p = bloc(31 + i * 4, i % 2 == 0 ? 53.5 : 47);
            if (dedans(cp, p)) {
                BlockPos sol = sol(monde, p[0], p[1], Relief.NIVEAU_LAC_ARRIVEE + 1);
                if (monde.isEmptyBlock(sol)) {
                    monde.setBlock(sol, Blocks.SOUL_LANTERN.defaultBlockState(), 2);
                }
            }
        }
        int[] panneau = bloc(26, 43);
        if (dedans(cp, panneau)) {
            panneau(monde, sol(monde, panneau[0], panneau[1], Relief.NIVEAU_LAC_ARRIVEE + 4));
        }
    }

    private static boolean dedans(ChunkPos cp, int[] p) {
        return cp == null || p[0] >> 4 == cp.x && p[1] >> 4 == cp.z;
    }

    private static BlockPos sol(WorldGenLevel monde, int x, int z) {
        return sol(monde, x, z, (int) SOL_NID + 3);
    }

    private static BlockPos sol(WorldGenLevel monde, int x, int z, int depart) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, depart, z);
        while (pos.getY() > BAS && !porteNeige(monde.getBlockState(pos.below()))) {
            pos.move(0, -1, 0);
        }
        return pos.immutable();
    }

    private static void prisonnier(WorldGenLevel monde, int[] p, int numero) {
        ArmorStand corps = EntityType.ARMOR_STAND.create(monde.getLevel());
        if (corps == null) {
            return;
        }
        corps.moveTo(p[0] + 0.5, solSalle(p), p[1] + 0.5, numero * 73F, 0);
        CompoundTag nbt = new CompoundTag();
        corps.addAdditionalSaveData(nbt);
        nbt.putBoolean("ShowArms", true);
        nbt.putBoolean("NoBasePlate", true);
        corps.readAdditionalSaveData(nbt);
        corps.setNoGravity(true);
        // Bras levés contre la glace, tête renversée.
        corps.setRightArmPose(new net.minecraft.core.Rotations(-120 - numero * 9, 10, 15));
        corps.setLeftArmPose(new net.minecraft.core.Rotations(-150 + numero * 14, -10, -20));
        corps.setHeadPose(new net.minecraft.core.Rotations(-18, numero * 11 - 20, 8));
        int[] couleurs = {0x7A1A1A, 0x2E4A2E, 0x3A3A5A, 0x5A4030, 0x7A1A1A};
        corps.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.SKELETON_SKULL));
        corps.setItemSlot(EquipmentSlot.CHEST, teint(Items.LEATHER_CHESTPLATE, couleurs[numero]));
        corps.setItemSlot(EquipmentSlot.LEGS, teint(Items.LEATHER_LEGGINGS, 0x2A2420));
        corps.setItemSlot(EquipmentSlot.FEET, teint(Items.LEATHER_BOOTS, 0x1A1614));
        corps.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(numero % 2 == 0 ? Items.LANTERN : Items.FISHING_ROD));
        monde.addFreshEntity(corps);
    }

    private static ItemStack teint(net.minecraft.world.item.Item objet, int couleur) {
        ItemStack pile = new ItemStack(objet);
        pile.set(DataComponents.DYED_COLOR, new DyedItemColor(couleur, false));
        return pile;
    }

    private static void coffre(WorldGenLevel monde, BlockPos pos) {
        double dx = NID[0] - pos.getX();
        double dz = NID[1] - pos.getZ();
        monde.setBlock(pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.getNearest(dx, 0, dz)), 2);
        monde.setBlock(pos.above(), AIR, 2);
        if (!(monde.getBlockEntity(pos) instanceof ChestBlockEntity coffre)) {
            return;
        }
        coffre.setItem(4, carnet());
        coffre.setItem(11, new ItemStack(Items.DIAMOND, 6));
        coffre.setItem(15, new ItemStack(Items.GOLDEN_APPLE, 3));
        coffre.setItem(20, new ItemStack(Items.EMERALD, 12));
        coffre.setItem(24, new ItemStack(Items.EXPERIENCE_BOTTLE, 10));
        // Ces deux-là viennent du mod Le Guetteur, s'il est installé.
        coffre.setItem(13, horreur("coeur_glace", 1));
        coffre.setItem(22, horreur("eclat_ombre", 5));
    }

    private static ItemStack horreur(String nom, int nombre) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath("guetteur", nom))
                .map(objet -> new ItemStack(objet, nombre)).orElse(ItemStack.EMPTY);
    }

    private static ItemStack carnet() {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            pages.add(Filterable.passThrough(Component.translatable("livre.montagne_noel.lac.page." + i)));
        }
        ItemStack livre = new ItemStack(Items.WRITTEN_BOOK);
        livre.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Le lac"), "Anna", 0, pages, true));
        livre.set(DataComponents.ITEM_NAME, Component.translatable("livre.montagne_noel.lac.titre"));
        return livre;
    }

    /** Devant la crevasse, tourné vers le lac. */
    private static void panneau(WorldGenLevel monde, BlockPos pos) {
        double dx = Relief.LAC[0] - pos.getX();
        double dz = Relief.LAC[1] - pos.getZ();
        int rotation = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(-dx, dz)) / 22.5), 16);
        monde.setBlock(pos, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation), 2);
        if (monde.getBlockEntity(pos) instanceof SignBlockEntity panneau) {
            SignText texte = new SignText().setMessage(0, Component.translatable("panneau.montagne_noel.grotte.0"))
                    .setMessage(1, Component.translatable("panneau.montagne_noel.grotte.1"))
                    .setMessage(2, Component.translatable("panneau.montagne_noel.grotte.2")).setHasGlowingText(true).setColor(DyeColor.LIGHT_BLUE);
            CompoundTag donnees = new CompoundTag();
            donnees.put("front_text", SignText.DIRECT_CODEC.encodeStart(NbtOps.INSTANCE, texte).getOrThrow());
            panneau.loadWithComponents(donnees, monde.registryAccess());
        }
    }
}
