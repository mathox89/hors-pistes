package fr.guetteur;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * La mort du géant, jouée pour de vrai dans le monde pendant que la caméra du joueur s'envole (voir EpilogueScreen, côté
 * client, qui suit les mêmes temps). Passer la scène ne change rien à ce qui se produit.
 */
public final class Epilogue {
    /** Le géant touche terre. */
    public static final int IMPACT = 62;
    /** Il a fini de tomber : la caméra regarde la glace. */
    public static final int GLACE = 110;
    /** La glace éclate. */
    public static final int ECLATS = 150;
    /** La caméra sort sur le balcon. */
    public static final int AUBE = 200;
    public static final int ECOLE = 480;
    public static final int FETE = 690;
    public static final int FIN = 990;
    private static final Vec3 GEANT = new Vec3(-5.5, 234, -130);
    private static final Vec3 BLOC_DE_GLACE = new Vec3(10.5, 235.5, -124.7);
    private static final Vec3 TANIERE = new Vec3(-5.5, 234, -121.5);

    private static boolean enScene;

    private Epilogue() {
    }

    /** Rejoue la scène par commande. Renvoie faux si ce monde n'a pas de tanière. */
    static boolean rejouer(ServerPlayer joueur) {
        ServerLevel monde = joueur.serverLevel();
        if (enScene || !Sommet.bati(monde)) {
            return false;
        }
        if (joueur.position().distanceTo(TANIERE) > 30) {
            joueur.teleportTo(monde, TANIERE.x, TANIERE.y, TANIERE.z, 180, 0);
        }
        Sommet.reboucher(monde);
        Renouveau.eveiller(monde);
        PereNoelEntity geant = Guetteur.PERE_NOEL.create(monde);
        if (geant != null) {
            geant.moveTo(GEANT.x, GEANT.y, GEANT.z, -60, 0);
            geant.garder(1);
            geant.setNoAi(true);
            monde.addFreshEntity(geant);
            geant.setHealth(0);
        }
        jouer(joueur, geant);
        return true;
    }

    static void jouer(ServerPlayer joueur, PereNoelEntity geant) {
        ServerLevel monde = joueur.serverLevel();
        enScene = true;
        if (geant != null) {
            // Un bref passage au noir cache ce déplacement.
            geant.teleportTo(GEANT.x, GEANT.y, GEANT.z);
            geant.setYRot(-60);
            geant.setYBodyRot(-60);
            geant.setYHeadRot(-60);
            geant.setDeltaMovement(Vec3.ZERO);
        }
        joueur.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, FIN + 40, 4, false, false));
        Guetteur.jouerCinematique(joueur, CinematiquePayload.FIN_GEANT);

        // La fin de la nuit défile, puis le soleil se lève.
        long matin = (monde.getDayTime() / 24000 + 1) * 24000;
        Evenements.apres(GLACE, () -> monde.setDayTime(matin - 1300));
        for (int i = GLACE + 1; i < AUBE + 180; i++) {
            Evenements.apres(i, () -> avancer(monde, matin + 900));
        }
        for (int i = 0; i < 4; i++) {
            Evenements.apres(GLACE + 6 + i * 9, () -> {
                monde.playSound(null, BlockPos.containing(BLOC_DE_GLACE), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2F, 0.4F);
                monde.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()),
                        BLOC_DE_GLACE.x - 2, BLOC_DE_GLACE.y, BLOC_DE_GLACE.z, 25, 0.3, 1.2, 1, 0.1);
            });
        }
        Evenements.apres(ECLATS, () -> {
            projeter(monde);
            Sommet.ouvrirBreche(monde);
        });
        Evenements.apres(ECOLE - 8, () -> Renouveau.poserEnClasse(monde, true));
        Evenements.apres(ECOLE + 112, () -> Renouveau.poserEnClasse(monde, false));
        Evenements.apres(AUBE + 20, () -> monde.playSound(null, joueur.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 6F, 0.8F));
        Evenements.apres(FIN + 5, () -> {
            enScene = false;
            ServerPlayer actuel = monde.getServer().getPlayerList().getPlayer(joueur.getUUID());
            if (actuel != null) {
                Histoire.titre(actuel, Component.empty(), Component.translatable("histoire.guetteur.objectif.25"));
            }
        });
    }

    static boolean enScene() {
        return enScene;
    }

    static void oublier() {
        enScene = false;
    }

    private static void avancer(ServerLevel monde, long arrivee) {
        if (monde.getDayTime() < arrivee) {
            monde.setDayTime(Math.min(arrivee, monde.getDayTime() + 6));
            monde.getServer().getPlayerList().broadcastAll(new ClientboundSetTimePacket(monde.getGameTime(), monde.getDayTime(), true), monde.dimension());
        }
    }

    /** Des blocs de glace volent dans la tanière. */
    private static void projeter(ServerLevel monde) {
        RandomSource hasard = monde.getRandom();
        for (BlockPos pos : BlockPos.betweenClosed(9, 234, -128, 9, 239, -121)) {
            if (monde.getBlockState(pos).is(Blocks.BLUE_ICE) && hasard.nextInt(5) < 3) {
                FallingBlockEntity bloc = FallingBlockEntity.fall(monde, pos.immutable(), Blocks.BLUE_ICE.defaultBlockState());
                bloc.disableDrop();
                bloc.setDeltaMovement(-0.35 - hasard.nextDouble() * 0.5, 0.1 + hasard.nextDouble() * 0.3, -0.25 + hasard.nextDouble() * 0.3);
                bloc.hurtMarked = true;
            }
        }
        monde.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLUE_ICE.defaultBlockState()),
                BLOC_DE_GLACE.x - 1, BLOC_DE_GLACE.y, BLOC_DE_GLACE.z, 260, 1, 1.4, 1.2, 0.4);
        monde.sendParticles(ParticleTypes.CLOUD, BLOC_DE_GLACE.x, BLOC_DE_GLACE.y, BLOC_DE_GLACE.z, 40, 1, 1, 1, 0.12);
    }
}
