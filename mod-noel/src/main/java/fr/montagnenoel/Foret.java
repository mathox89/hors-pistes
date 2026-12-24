package fr.montagnenoel;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/**
 * Forêt de sapins enneigés. Chaque arbre est déterminé par sa case de grille : chaque chunk redessine les arbres
 * voisins et n'écrit que ses propres blocs, donc rien n'est coupé aux frontières.
 */
final class Foret {
    private static final int CASE = 5;
    private static final int MARGE = 8;
    private static final BlockState TRONC = Blocks.SPRUCE_LOG.defaultBlockState();
    private static final BlockState ECORCE = Blocks.SPRUCE_WOOD.defaultBlockState();
    private static final BlockState AIGUILLES = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);

    private final WorldGenLevel monde;
    private final ChunkPos cp;
    private final List<BlockPos> feuilles = new ArrayList<>();

    private Foret(WorldGenLevel monde, ChunkPos cp) {
        this.monde = monde;
        this.cp = cp;
    }

    static void planter(WorldGenLevel monde, ChunkAccess chunk) {
        Foret f = new Foret(monde, chunk.getPos());
        int x0 = Math.floorDiv(f.cp.getMinBlockX() - MARGE, CASE);
        int x1 = Math.floorDiv(f.cp.getMaxBlockX() + MARGE, CASE);
        int z0 = Math.floorDiv(f.cp.getMinBlockZ() - MARGE, CASE);
        int z1 = Math.floorDiv(f.cp.getMaxBlockZ() + MARGE, CASE);
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                f.caseForet(cx, cz);
            }
        }
        f.enneiger();
        f.lanternesRoute();
    }

    private void caseForet(int cx, int cz) {
        int x = cx * CASE + (int) (Bruit.alea(cx, 201, cz) * CASE);
        int z = cz * CASE + (int) (Bruit.alea(cx, 202, cz) * CASE);
        double r = Relief.rayon(x, z);
        if (r < Relief.RAYON_PLATEAU + 4 || Relief.distanceChemin(x + 0.5, z + 0.5) < 5 || GrotteGlace.entree(x, z) || Sommet.bati(x, z)) {
            return;
        }
        double h = Relief.hauteur(x + 0.5, z + 0.5);
        if (h < Relief.niveauEau(x + 0.5, z + 0.5) + 1.2) {
            return;
        }
        double pente = Relief.pente(x + 0.5, z + 0.5);
        double altitude = Bruit.rampe(150, 200 + Bruit.fractal(97, x / 40.0, z / 40.0, 3) * 30, h);
        double densite = 0.62 + Bruit.fractal(211, x / 75.0, z / 75.0, 3) * 1.3;
        densite = Math.min(0.9, densite) * (1 - altitude) * (1 - Bruit.rampe(0.95, 1.5, pente));
        int sol = (int) Math.floor(h) - 1;
        double tirage = Bruit.alea(cx, 203, cz);

        if (tirage < densite) {
            double age = 0.5 + Bruit.fractal(223, x / 50.0, z / 50.0, 2) * 0.8 + (Bruit.alea(cx, 204, cz) - 0.5) * 0.75;
            age = Math.max(0, Math.min(1, age)) * (1 - altitude * 0.75);
            double sorte = Bruit.alea(cx, 205, cz);
            int taille = 4 + (int) (age * 23);
            if (sorte < 0.035 && taille > 9) {
                mort(x, sol, z, taille * 2 / 3);
            } else if (sorte < 0.06 && pente < 0.5) {
                couche(x, sol, z, 5 + (int) (age * 5), sorte < 0.048);
            } else {
                sapin(x, sol, z, taille);
            }
        } else if (tirage > 0.985 && pente < 1.2) {
            rocher(x, sol, z, 1.2 + Bruit.alea(cx, 206, cz) * 1.6);
        }
    }

    private void sapin(int x, int sol, int z, int taille) {
        int graine = Bruit.hash(x, 5, z);
        double alea = Bruit.alea(x, 6, z);
        int base = taille < 8 ? 1 : 2 + (int) (taille * (0.06 + alea * 0.2));
        double rayonMax = Math.min(5.6, 1.3 + taille * (0.15 + alea * 0.05));
        for (int i = 0; i < taille; i++) {
            poser(x, sol + 1 + i, z, TRONC, true);
        }
        poser(x, sol, z, Blocks.DIRT.defaultBlockState(), true);
        if (taille > 16) {
            // Racines apparentes sur les vieux arbres.
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (Bruit.alea(x, d.get2DDataValue() + 20, z) < 0.65) {
                    poser(x + d.getStepX(), sol + 1, z + d.getStepZ(), ECORCE, true);
                    poser(x + d.getStepX(), sol, z + d.getStepZ(), ECORCE, true);
                }
            }
        }
        int cime = taille + 2;
        for (int i = base; i <= cime; i++) {
            int depuisCime = cime - i;
            double cone = rayonMax * Math.pow((double) depuisCime / (cime - base), 0.8);
            // Étages de branches : larges en bas de chaque verticille, serrés en haut.
            int etage = depuisCime % 3;
            double rayon = depuisCime < 2 ? 0.3 : cone * (etage == 0 ? 1.0 : etage == 2 ? 0.8 : 0.5) + 0.35;
            int max = (int) Math.ceil(rayon);
            for (int dx = -max; dx <= max; dx++) {
                for (int dz = -max; dz <= max; dz++) {
                    double angle = Math.atan2(dz, dx);
                    double branche = 0.82 + 0.28 * Math.sin(angle * 5 + graine % 7 + i * 1.7);
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d > rayon * branche + 0.15) {
                        continue;
                    }
                    if (d > 1.5 && Bruit.alea(x + dx, sol + i, z + dz) < 0.14) {
                        continue;
                    }
                    // Le bout des longues branches ploie sous la neige.
                    int chute = d > 2.6 && d > rayon * 0.72 ? 1 : 0;
                    feuille(x + dx, sol + 1 + i - chute, z + dz);
                }
            }
        }
    }

    /** Arbre mort encore debout, avec quelques moignons de branches. */
    private void mort(int x, int sol, int z, int taille) {
        for (int i = 1; i <= taille; i++) {
            poser(x, sol + i, z, i % 5 == 0 ? ECORCE : TRONC, true);
            if (i > 3 && i < taille && Bruit.alea(x, i, z) < 0.35) {
                Direction d = Direction.from2DDataValue(Bruit.hash(x, i, z) & 3);
                poser(x + d.getStepX(), sol + i, z + d.getStepZ(), TRONC.setValue(RotatedPillarBlock.AXIS, d.getAxis()), true);
            }
        }
    }

    /** Tronc tombé, à moitié enfoui. */
    private void couche(int x, int sol, int z, int longueur, boolean axeX) {
        BlockState tronc = TRONC.setValue(RotatedPillarBlock.AXIS, axeX ? Direction.Axis.X : Direction.Axis.Z);
        for (int i = 0; i < Math.min(longueur, MARGE); i++) {
            int px = axeX ? x + i : x;
            int pz = axeX ? z : z + i;
            int y = (int) Math.floor(Relief.hauteur(px + 0.5, pz + 0.5));
            if (Math.abs(y - sol - 1) > 1) {
                return;
            }
            poser(px, y, pz, tronc, true);
            poser(px, y + 1, pz, GenerateurMontagne.neige(1 + (Bruit.hash(px, 3, pz) & 1)), false);
        }
    }

    private void rocher(int x, int sol, int z, double rayon) {
        int m = (int) Math.ceil(rayon);
        for (int dx = -m; dx <= m; dx++) {
            for (int dz = -m; dz <= m; dz++) {
                int haut = Integer.MIN_VALUE;
                for (int dy = -m; dy <= m; dy++) {
                    double d = Math.sqrt(dx * dx + dy * dy * 1.7 + dz * dz) + Bruit.alea(x + dx, dy, z + dz) * 0.5;
                    if (d <= rayon) {
                        double g = Bruit.alea(x + dx, dy + 9, z + dz);
                        poser(x + dx, sol + 1 + dy, z + dz, (g < 0.5 ? Blocks.ANDESITE : g < 0.8 ? Blocks.STONE : Blocks.MOSSY_COBBLESTONE).defaultBlockState(), true);
                        haut = dy;
                    }
                }
                if (haut >= 0) {
                    poser(x + dx, sol + 2 + haut, z + dz, GenerateurMontagne.neige(2), false);
                }
            }
        }
    }

    private boolean dedans(int x, int z) {
        return x >> 4 == cp.x && z >> 4 == cp.z;
    }

    private void poser(int x, int y, int z, BlockState etat, boolean ecraser) {
        if (dedans(x, z)) {
            BlockPos pos = new BlockPos(x, y, z);
            if (ecraser || monde.isEmptyBlock(pos)) {
                monde.setBlock(pos, etat, 2);
            }
        }
    }

    private void feuille(int x, int y, int z) {
        if (!dedans(x, z)) {
            return;
        }
        BlockPos pos = new BlockPos(x, y, z);
        BlockState actuel = monde.getBlockState(pos);
        if (actuel.isAir() || actuel.is(Blocks.SNOW)) {
            monde.setBlock(pos, AIGUILLES, 2);
            feuilles.add(pos);
        }
    }

    /** Une fois tous les arbres posés, la neige se dépose sur chaque branche dégagée. */
    private void enneiger() {
        for (BlockPos pos : feuilles) {
            BlockPos dessus = pos.above();
            if (monde.isEmptyBlock(dessus) && Bruit.alea(pos.getX(), pos.getY() + 40, pos.getZ()) < 0.86) {
                boolean ciel = monde.isEmptyBlock(pos.above(2)) && monde.isEmptyBlock(pos.above(3));
                monde.setBlock(dessus, GenerateurMontagne.neige(ciel ? 1 + (Bruit.hash(pos.getX(), 8, pos.getZ()) & 1) : 1), 2);
            }
        }
    }

    private void lanternesRoute() {
        for (int i = 1; i < 76; i++) {
            lanterne(Relief.bordRoute(i / 76.0, i % 2 == 0 ? 3.6 : -3.6));
        }
        // Le sentier du lac : assez de lanternes pour en apercevoir toujours une dans le brouillard.
        double dx = Relief.pointSentier(1)[0] - Relief.pointSentier(0)[0];
        double dz = Relief.pointSentier(1)[1] - Relief.pointSentier(0)[1];
        double l = Math.hypot(dx, dz);
        for (int i = 0; i < 5; i++) {
            double[] p = Relief.pointSentier(0.06 + i * 0.19);
            for (int cote = -1; cote <= 1; cote += 2) {
                if (i == 0 || cote == (i % 2 == 0 ? 1 : -1)) {
                    lanterne(new double[] {p[0] - dz / l * 3.2 * cote, p[1] + dx / l * 3.2 * cote});
                }
            }
        }
        panneau(dx, dz);
    }

    private void lanterne(double[] p) {
        int x = (int) Math.floor(p[0]);
        int z = (int) Math.floor(p[1]);
        int y = (int) Math.floor(Relief.hauteur(x + 0.5, z + 0.5));
        if (dedans(x, z) && y > Relief.niveauEau(x + 0.5, z + 0.5)) {
            poser(x, y - 1, z, Blocks.COBBLESTONE.defaultBlockState(), true);
            poser(x, y, z, Blocks.SPRUCE_FENCE.defaultBlockState(), true);
            poser(x, y + 1, z, Blocks.SPRUCE_FENCE.defaultBlockState(), true);
            poser(x, y + 2, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), true);
        }
    }

    /** Au bas du sentier, tourné vers le lac. */
    private void panneau(double dx, double dz) {
        double[] p = Relief.pointSentier(0.12);
        double l = Math.hypot(dx, dz);
        int x = (int) Math.floor(p[0] + dz / l * 2.2);
        int z = (int) Math.floor(p[1] - dx / l * 2.2);
        if (!dedans(x, z)) {
            return;
        }
        int y = (int) Math.floor(Relief.hauteur(x + 0.5, z + 0.5));
        int rotation = Math.floorMod((int) Math.round(Math.toDegrees(Math.atan2(dx, -dz)) / 22.5), 16);
        poser(x, y - 1, z, Blocks.COBBLESTONE.defaultBlockState(), true);
        poser(x, y, z, Blocks.SPRUCE_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation), true);
        if (monde.getBlockEntity(new BlockPos(x, y, z)) instanceof SignBlockEntity panneau) {
            // setText préviendrait un monde qui n'existe pas encore : on passe par les données enregistrées.
            SignText texte = new SignText().setMessage(1, Component.literal("Village de Noël")).setMessage(2, Component.literal("↑"))
                    .setHasGlowingText(true).setColor(DyeColor.WHITE);
            CompoundTag donnees = new CompoundTag();
            donnees.put("front_text", SignText.DIRECT_CODEC.encodeStart(NbtOps.INSTANCE, texte).getOrThrow());
            panneau.loadWithComponents(donnees, monde.registryAccess());
        }
    }
}
