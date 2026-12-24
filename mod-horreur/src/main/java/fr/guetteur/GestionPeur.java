package fr.guetteur;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Fait monter la peur dans le noir et déclenche ses conséquences. Une passe par seconde et par joueur. */
public final class GestionPeur {
    private static final int LUMIERE_SOMBRE = 4;
    private static final int LUMIERE_SURE = 8;

    private GestionPeur() {
    }

    public static int lire(ServerPlayer joueur) {
        return joueur.getAttachedOrElse(Guetteur.PEUR, 0);
    }

    public static void definir(ServerPlayer joueur, int valeur) {
        int peur = Mth.clamp(valeur, 0, 100);
        joueur.setAttached(Guetteur.PEUR, peur);
        if (ServerPlayNetworking.canSend(joueur, PeurPayload.TYPE)) {
            ServerPlayNetworking.send(joueur, new PeurPayload(peur));
        }
    }

    static void tick(ServerLevel monde) {
        if (monde.getGameTime() % 20 != 0) {
            return;
        }
        for (ServerPlayer joueur : monde.players()) {
            if (joueur.isAlive()) {
                chaqueSeconde(monde, joueur);
            }
        }
    }

    private static void chaqueSeconde(ServerLevel monde, ServerPlayer joueur) {
        if (joueur.isCreative() || joueur.isSpectator() || monde.getDifficulty() == Difficulty.PEACEFUL) {
            definir(joueur, 0);
            return;
        }
        int peur = lire(joueur);
        int lumiere = monde.getMaxLocalRawBrightness(BlockPos.containing(joueur.getEyePosition()));
        if (lumiere <= LUMIERE_SOMBRE) {
            peur += TalismanItem.proteger(joueur, 1) ? -1 : 1;
        } else if (lumiere >= LUMIERE_SURE) {
            peur -= 2;
        }
        definir(joueur, peur);
        peur = lire(joueur);

        RandomSource hasard = joueur.getRandom();
        if (peur >= 20 && hasard.nextInt(25) == 0) {
            bruitDerriere(joueur);
        }
        if (peur >= 50 && monde.getGameTime() % 40 == 0) {
            son(joueur, SoundEvents.WARDEN_HEARTBEAT, joueur.position(), peur / 100F, 1F);
        }
        if (peur >= 60 && hasard.nextInt(30) == 0) {
            eteindreTorche(monde, joueur);
        }
        if (peur >= 80 && hasard.nextInt(20) == 0) {
            joueur.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120, 0, false, false));
        }
        // À 100 de peur, une apparition toutes les 50 secondes en moyenne.
        if (peur >= 30 && hasard.nextInt(5000) < peur) {
            faireApparaitre(joueur);
        }
    }

    private static void bruitDerriere(ServerPlayer joueur) {
        RandomSource hasard = joueur.getRandom();
        Vec3 regard = Vec3.directionFromRotation(0, joueur.getYRot());
        Vec3 position = joueur.position().subtract(regard.scale(4 + hasard.nextInt(5)));
        switch (hasard.nextInt(5)) {
            case 0 -> son(joueur, SoundEvents.AMBIENT_CAVE.value(), position, 1F, 0.8F);
            case 1 -> son(joueur, SoundEvents.WOODEN_DOOR_OPEN, position, 0.7F, 0.6F);
            case 2 -> son(joueur, SoundEvents.STONE_STEP, position, 1F, 0.7F);
            case 3 -> son(joueur, SoundEvents.ENDERMAN_AMBIENT, position, 0.4F, 0.5F);
            default -> son(joueur, SoundEvents.WARDEN_NEARBY_CLOSE, position, 0.6F, 0.7F);
        }
    }

    /** Joue un son que seul ce joueur entend. */
    static void son(ServerPlayer joueur, SoundEvent son, Vec3 position, float volume, float hauteur) {
        Holder<SoundEvent> holder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(son);
        joueur.connection.send(new ClientboundSoundPacket(holder, SoundSource.HOSTILE,
                position.x, position.y, position.z, volume, hauteur, joueur.getRandom().nextLong()));
    }

    /** Fait tomber une torche proche au sol, sans la détruire. Respecte la règle mobGriefing. */
    private static void eteindreTorche(ServerLevel monde, ServerPlayer joueur) {
        if (!monde.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
            return;
        }
        BlockPos centre = joueur.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-8, -3, -8), centre.offset(8, 4, 8))) {
            BlockState etat = monde.getBlockState(pos);
            if (etat.is(Blocks.TORCH) || etat.is(Blocks.WALL_TORCH)) {
                BlockPos torche = pos.immutable();
                monde.destroyBlock(torche, true);
                monde.playSound(null, torche, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.6F, 0.8F);
                return;
            }
        }
    }

    public static boolean faireApparaitre(ServerPlayer joueur) {
        ServerLevel monde = joueur.serverLevel();
        if (!monde.getEntitiesOfClass(GuetteurEntity.class, joueur.getBoundingBox().inflate(64)).isEmpty()) {
            return false;
        }
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 60; essai++) {
            double angle = hasard.nextDouble() * Math.PI * 2;
            double distance = 12 + hasard.nextDouble() * 14;
            BlockPos colonne = BlockPos.containing(
                    joueur.getX() + Math.cos(angle) * distance, joueur.getY() + 6, joueur.getZ() + Math.sin(angle) * distance);
            if (!monde.hasChunkAt(colonne)) {
                continue;
            }
            for (int dy = 0; dy < 14; dy++) {
                BlockPos pos = colonne.below(dy);
                BlockPos sol = pos.below();
                if (monde.getBlockState(sol).isFaceSturdy(monde, sol, Direction.UP)
                        && monde.getFluidState(pos).isEmpty()
                        && monde.getMaxLocalRawBrightness(pos) <= 7
                        && monde.noCollision(Guetteur.ENTITE.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))) {
                    GuetteurEntity guetteur = Guetteur.ENTITE.create(monde);
                    if (guetteur == null) {
                        return false;
                    }
                    guetteur.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
                    guetteur.lookAt(joueur, 360, 360);
                    guetteur.setYHeadRot(guetteur.getYRot());
                    guetteur.setYBodyRot(guetteur.getYRot());
                    return monde.addFreshEntity(guetteur);
                }
            }
        }
        return false;
    }
}
