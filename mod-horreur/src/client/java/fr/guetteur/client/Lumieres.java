package fr.guetteur.client;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Repère les lampes autour du joueur pour {@link Brouillard} : les plus utiles, avec leur couleur, sans apparition brutale. */
final class Lumieres {
    static final int NOMBRE = 24;
    private static final int RAYON = 3;
    /** Tronçons relus à chaque tick : tout le voisinage en deux secondes. */
    private static final int LECTURES = 2;
    private static final float PAS = 0.08F;

    /** Une lampe, ou plusieurs qui se touchent. */
    static final class Lampe {
        final Vec3 lieu;
        final float[] couleur;
        final float puissance;
        final boolean flamme;
        float force;
        private float forceAvant;
        /** 1 si rien ne la cache, moins derrière un mur. */
        private float vue;

        private Lampe(Vec3 lieu, float[] couleur, float puissance, boolean flamme) {
            this.lieu = lieu;
            this.couleur = couleur;
            this.puissance = puissance;
            this.flamme = flamme;
        }

        float force(float delta, double secondes) {
            float f = Mth.lerp(delta, this.forceAvant, this.force) * this.puissance;
            double a = secondes * 7 + this.lieu.x * 3.1 + this.lieu.z * 5.3;
            return this.flamme ? f * (float) (0.93 + 0.05 * Math.sin(a) + 0.04 * Math.sin(a * 2.37 + 1)) : f;
        }
    }

    private static final Long2ObjectMap<List<Lampe>> TRONCONS = new Long2ObjectOpenHashMap<>();
    private static final Map<Vec3, Lampe> ACTIVES = new HashMap<>();
    private static ClientLevel monde;
    private static int tour;

    private Lumieres() {
    }

    static Collection<Lampe> actives() {
        return ACTIVES.values();
    }

    static void tick(Minecraft client) {
        if (client.level != monde) {
            monde = client.level;
            TRONCONS.clear();
            ACTIVES.clear();
        }
        if (monde == null) {
            return;
        }
        Vec3 oeil = client.gameRenderer.getMainCamera().getPosition();
        ChunkPos ici = new ChunkPos(BlockPos.containing(oeil));
        int cote = RAYON * 2 + 1;
        for (int i = 0; i < cote * cote; i++) {
            int x = ici.x + i % cote - RAYON;
            int z = ici.z + i / cote - RAYON;
            boolean inconnu = !TRONCONS.containsKey(ChunkPos.asLong(x, z));
            // En arrivant quelque part on lit tout de suite les plus proches, puis chacun à son tour.
            if (inconnu && Math.max(Math.abs(x - ici.x), Math.abs(z - ici.z)) <= 1 || Math.floorMod(i - tour * LECTURES, cote * cote) < LECTURES) {
                lire(x, z);
            }
        }
        tour++;
        TRONCONS.keySet().removeIf((long c) -> Math.abs(ChunkPos.getX(c) - ici.x) > RAYON + 1 || Math.abs(ChunkPos.getZ(c) - ici.z) > RAYON + 1);

        List<Lampe> choix = new ArrayList<>();
        TRONCONS.values().forEach(choix::addAll);
        // Celles déjà allumées gardent un avantage, sinon elles clignoteraient d'un pas à l'autre.
        choix.sort(Comparator.comparingDouble(l -> l.lieu.distanceToSqr(oeil) / l.puissance * (ACTIVES.containsKey(l.lieu) ? 0.8 : 1)));
        Map<Vec3, Lampe> voulues = new HashMap<>();
        for (Lampe l : choix.subList(0, Math.min(NOMBRE, choix.size()))) {
            voulues.put(l.lieu, l);
        }
        ACTIVES.values().removeIf(l -> !voulues.containsKey(l.lieu) && l.force <= 0);
        voulues.forEach((lieu, l) -> {
            if (!ACTIVES.containsKey(lieu) && ACTIVES.size() < NOMBRE) {
                l.vue = visible(oeil, lieu);
                ACTIVES.put(lieu, l);
            }
        });
        int n = 0;
        for (Lampe l : ACTIVES.values()) {
            if ((n++ + tour) % 4 == 0) {
                l.vue = visible(oeil, l.lieu);
            }
            l.forceAvant = l.force;
            l.force = Mth.approach(l.force, voulues.containsKey(l.lieu) ? l.vue : 0, PAS);
        }
    }

    /** Derrière un mur, il ne reste qu'une lueur. */
    private static float visible(Vec3 oeil, Vec3 lampe) {
        BlockHitResult impact = monde.clip(new ClipContext(oeil, lampe, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return impact.getType() == HitResult.Type.MISS || impact.getLocation().distanceToSqr(lampe) < 2.2 ? 1 : 0.3F;
    }

    private static void lire(int x, int z) {
        LevelChunk troncon = monde.getChunkSource().getChunkNow(x, z);
        if (troncon == null) {
            TRONCONS.remove(ChunkPos.asLong(x, z));
            return;
        }
        // Les blocs lumineux voisins (grand sapin, âtre, lave) comptent pour une seule lampe.
        Map<BlockPos, List<BlockPos>> amas = new HashMap<>();
        Map<BlockPos, BlockState> etats = new HashMap<>();
        troncon.findBlocks(e -> e.getLightEmission() >= 6 && !e.is(Blocks.LIGHT), (pos, etat) -> {
            BlockPos cle = new BlockPos(Math.floorDiv(pos.getX(), 3), Math.floorDiv(pos.getY(), 3), Math.floorDiv(pos.getZ(), 3));
            amas.computeIfAbsent(cle, c -> new ArrayList<>()).add(pos.immutable());
            etats.putIfAbsent(cle, etat);
        });
        List<Lampe> lampes = new ArrayList<>();
        amas.forEach((cle, blocs) -> {
            Vec3 somme = Vec3.ZERO;
            for (BlockPos b : blocs) {
                somme = somme.add(b.getX() + 0.5, b.getY() + 0.45, b.getZ() + 0.5);
            }
            Vec3 centre = somme.scale(1.0 / blocs.size());
            Lampe connue = ACTIVES.get(centre);
            BlockState etat = etats.get(cle);
            lampes.add(connue != null ? connue : new Lampe(centre, couleur(etat),
                    etat.getLightEmission() / 15F * Math.min(1.7F, 0.8F + 0.2F * blocs.size()), flamme(etat)));
        });
        TRONCONS.put(ChunkPos.asLong(x, z), lampes);
    }

    private static boolean flamme(BlockState e) {
        return e.is(Blocks.LANTERN) || e.is(Blocks.TORCH) || e.is(Blocks.WALL_TORCH) || e.is(Blocks.CAMPFIRE) || e.is(Blocks.FIRE)
                || e.is(Blocks.SOUL_LANTERN) || e.is(Blocks.SOUL_TORCH) || e.is(Blocks.SOUL_WALL_TORCH) || e.is(Blocks.SOUL_CAMPFIRE);
    }

    private static float[] couleur(BlockState e) {
        if (e.is(Blocks.SOUL_LANTERN) || e.is(Blocks.SOUL_TORCH) || e.is(Blocks.SOUL_WALL_TORCH) || e.is(Blocks.SOUL_CAMPFIRE) || e.is(Blocks.SOUL_FIRE)) {
            return new float[] {0.22F, 0.72F, 0.86F};
        }
        if (e.is(Blocks.SEA_LANTERN) || e.is(Blocks.BEACON) || e.is(Blocks.END_ROD)) {
            return new float[] {0.70F, 0.88F, 1};
        }
        if (e.is(Blocks.REDSTONE_TORCH) || e.is(Blocks.REDSTONE_WALL_TORCH) || e.is(Blocks.REDSTONE_LAMP)) {
            return new float[] {1, 0.34F, 0.16F};
        }
        if (e.is(Blocks.LAVA) || e.is(Blocks.FIRE) || e.is(Blocks.CAMPFIRE) || e.is(Blocks.MAGMA_BLOCK)) {
            return new float[] {1, 0.42F, 0.12F};
        }
        return new float[] {1, 0.60F, 0.26F};
    }
}
