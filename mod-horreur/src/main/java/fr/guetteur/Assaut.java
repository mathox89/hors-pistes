package fr.guetteur;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

/** Tenir un lieu de la route pendant un temps donné, face à des monstres qui arrivent par vagues. */
final class Assaut {
    /** Un monstre et la seconde où il arrive. */
    record Venue(int seconde, Creature creature) {
    }

    static final Venue[] RELAIS = {new Venue(5, Creature.LUTIN), new Venue(9, Creature.LUTIN), new Venue(22, Creature.PERE_NOEL),
            new Venue(38, Creature.KRAMPUS), new Venue(47, Creature.LUTIN)};
    static final Venue[][] CLOCHE = {
        {new Venue(3, Creature.LUTIN), new Venue(5, Creature.LUTIN), new Venue(12, Creature.LUTIN)},
        {new Venue(3, Creature.KRAMPUS), new Venue(14, Creature.MERE_NOEL)},
        {new Venue(3, Creature.GUETTEUR), new Venue(12, Creature.KRAMPUS), new Venue(22, Creature.LUTIN)},
    };
    static final Venue[] MINE = {new Venue(2, Creature.LUTIN), new Venue(6, Creature.LUTIN), new Venue(14, Creature.LUTIN), new Venue(22, Creature.KRAMPUS)};
    private static final int RAYON = 26;
    private static final int REPIT = 20 * 4;
    private static final Map<UUID, Assaut> EN_COURS = new HashMap<>();

    private ServerPlayer joueur;
    private final ServerLevel monde;
    private final BlockPos lieu;
    private final int duree;
    private final Venue[] venues;
    /** Reçoit le joueur actuel : celui du début n'existe plus s'il est mort entre-temps. */
    private final Consumer<ServerPlayer> victoire;
    private final ServerBossEvent barre = new ServerBossEvent(Component.translatable("histoire.guetteur.assaut.barre"),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private int ticks;
    private int ticksLoin;
    private boolean mort;

    private Assaut(ServerPlayer joueur, BlockPos lieu, int secondes, Venue[] venues, Consumer<ServerPlayer> victoire) {
        this.joueur = joueur;
        this.monde = joueur.serverLevel();
        this.lieu = lieu;
        this.duree = secondes * 20;
        this.venues = venues;
        this.victoire = victoire;
    }

    static void initialiser() {
        ServerPlayerEvents.AFTER_RESPAWN.register((ancien, nouveau, vivant) -> {
            Assaut a = EN_COURS.get(nouveau.getUUID());
            if (a != null) {
                a.joueur = nouveau;
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(serveur -> {
            for (Assaut a : EN_COURS.values().toArray(Assaut[]::new)) {
                a.tick();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(serveur -> {
            for (Assaut a : EN_COURS.values().toArray(Assaut[]::new)) {
                a.arreter();
            }
        });
    }

    static boolean enCours(ServerPlayer joueur) {
        return EN_COURS.containsKey(joueur.getUUID());
    }

    static void commencer(ServerPlayer joueur, BlockPos lieu, int secondes, Venue[] venues, Consumer<ServerPlayer> victoire) {
        ServerLevel monde = joueur.serverLevel();
        if (joueur.isCreative() || monde.getDifficulty() == Difficulty.PEACEFUL) {
            joueur.sendSystemMessage(Component.translatable("histoire.guetteur.pause." + (joueur.isCreative() ? "creatif" : "paisible")).withStyle(ChatFormatting.RED));
            return;
        }
        Assaut a = new Assaut(joueur, lieu.immutable(), secondes, venues, victoire);
        long heure = monde.getDayTime() % 24000;
        if (heure < 13000 || heure > 21000) {
            monde.setDayTime(monde.getDayTime() - heure + (heure < 13000 ? 14000 : 38000));
        }
        a.barre.addPlayer(joueur);
        a.barre.setProgress(0);
        EN_COURS.put(joueur.getUUID(), a);
        a.dire("debut");
    }

    private void tick() {
        if (this.joueur.isDeadOrDying() && !this.joueur.hasDisconnected()) {
            if (!this.mort) {
                this.mort = true;
                GestionPeur.disperser(this.joueur, null);
            }
            return;
        }
        if (this.mort && !this.joueur.isRemoved()) {
            revenir();
            return;
        }
        if (this.joueur.isRemoved() || this.joueur.serverLevel() != this.monde || tropLoin()) {
            arreter();
            if (!this.joueur.isRemoved()) {
                dire("echec");
            }
            return;
        }
        this.ticks++;
        long heure = this.monde.getDayTime() % 24000;
        if (heure > 21000) {
            this.monde.setDayTime(this.monde.getDayTime() - heure + 21000);
        }
        if (this.ticks < 0) {
            return;
        }
        if (this.ticks % (20 * 34) == 1) {
            GestionPeur.son(this.joueur, Sons.RITUEL, this.joueur.position().add(0, 2, 0), 1F, 1F);
        }
        this.barre.setProgress(Math.min(1, this.ticks / (float) this.duree));
        boolean noel = this.monde.getGameRules().getBoolean(Guetteur.NOEL);
        for (Venue v : this.venues) {
            if (this.ticks == v.seconde * 20) {
                RodeurEntity venu = GestionPeur.placer(this.joueur, noel ? v.creature : Creature.GUETTEUR, 9, 20, 15, 2);
                if (venu != null) {
                    venu.chasser();
                }
            }
        }
        if (this.ticks >= this.duree) {
            arreter();
            GestionPeur.definir(this.joueur, 0);
            this.victoire.accept(this.joueur);
        }
    }

    /** Tué, le joueur revient sur place avec ses affaires et l'assaut reprend du début. */
    private void revenir() {
        this.mort = false;
        this.barre.removeAllPlayers();
        if (this.joueur.isSpectator()) {
            arreter();
            return;
        }
        this.barre.addPlayer(this.joueur);
        this.barre.setProgress(0);
        Vec3 place = this.lieu.above().getBottomCenter();
        for (BlockPos pos : BlockPos.withinManhattan(this.lieu, 3, 1, 3)) {
            if (pos.distManhattan(this.lieu) >= 2 && GestionPeur.placeLibre(this.monde, pos)) {
                place = pos.getBottomCenter().add(0, GestionPeur.neige(this.monde, pos), 0);
                break;
            }
        }
        this.joueur.teleportTo(this.monde, place.x, place.y, place.z, this.joueur.getYRot(), 0);
        this.joueur.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, REPIT + 60, 4, false, true));
        this.joueur.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REPIT + 100, 1, false, true));
        this.ticksLoin = 0;
        this.ticks = -REPIT;
        dire("reprise");
    }

    private boolean tropLoin() {
        if (this.joueur.distanceToSqr(this.lieu.getCenter()) <= RAYON * RAYON) {
            this.ticksLoin = 0;
            return false;
        }
        if (this.ticksLoin++ % 20 == 0) {
            this.joueur.displayClientMessage(Component.translatable("histoire.guetteur.assaut.reviens").withStyle(ChatFormatting.RED), true);
        }
        return this.ticksLoin > 200;
    }

    private void dire(String cle) {
        this.joueur.sendSystemMessage(Component.translatable("histoire.guetteur.assaut." + cle).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }

    private void arreter() {
        EN_COURS.remove(this.joueur.getUUID());
        this.barre.removeAllPlayers();
        if (!this.joueur.hasDisconnected()) {
            this.joueur.connection.send(new ClientboundStopSoundPacket(Sons.RITUEL.getLocation(), null));
        }
        GestionPeur.disperser(this.joueur, null);
    }
}
