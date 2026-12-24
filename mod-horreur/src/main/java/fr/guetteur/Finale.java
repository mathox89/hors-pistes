package fr.guetteur;

import it.unimi.dsi.fastutil.ints.IntList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;

/**
 * La nuit de Noël : défendre le grand sapin contre des vagues de créatures, puis vaincre l'Ombre.
 * Mourir n'arrête pas le combat : le joueur revient près du sapin, face à l'Ombre seule, qui garde ses blessures.
 * La vie qu'il lui reste est conservée dans {@link Guetteur#PROGRES} ; 0 tant qu'elle n'est pas venue.
 */
final class Finale {
    private static final int RAYON = 28;
    private static final int DELAI_RETOUR = 20 * 10;
    private static final int ARRIVEE_OMBRE = 20 * 75;
    /** Répit après une mort, avant le retour de l'Ombre. */
    private static final int REPIT = 20 * 5;
    /** La nuit n'avance plus au-delà de cette heure pendant le combat. */
    private static final int HEURE_MAX = 21000;
    private static final Map<UUID, Finale> EN_COURS = new HashMap<>();

    private ServerPlayer joueur;
    private final ServerLevel monde;
    private final BlockPos sapin;
    private final ServerBossEvent barre = new ServerBossEvent(Component.translatable("histoire.guetteur.finale.vagues"),
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_6);
    private int ticks;
    private int ticksLoin;
    private int renforts;
    private boolean mort;
    private GuetteurEntity ombre;

    private Finale(ServerPlayer joueur, BlockPos sapin) {
        this.joueur = joueur;
        this.monde = joueur.serverLevel();
        this.sapin = sapin;
    }

    static void initialiser() {
        ServerPlayerEvents.AFTER_RESPAWN.register((ancien, nouveau, vivant) -> {
            Finale f = EN_COURS.get(nouveau.getUUID());
            if (f != null) {
                // Il ne sera ramené qu'au tick suivant, une fois sa connexion et ses données transférées.
                f.joueur = nouveau;
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(serveur -> {
            for (Finale f : EN_COURS.values().toArray(Finale[]::new)) {
                f.tick();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(serveur -> {
            for (Finale f : EN_COURS.values().toArray(Finale[]::new)) {
                f.arreter();
            }
        });
    }

    static boolean enCours(ServerPlayer joueur) {
        return EN_COURS.containsKey(joueur.getUUID());
    }

    static void commencer(ServerPlayer joueur, BlockPos sapin) {
        if (enCours(joueur)) {
            return;
        }
        ServerLevel monde = joueur.serverLevel();
        long heure = monde.getDayTime() % 24000;
        if (heure < 13000 || heure > 20000 || !monde.canSeeSky(sapin)) {
            joueur.displayClientMessage(Component.translatable("histoire.guetteur.finale.refus"), true);
            return;
        }
        Finale f = new Finale(joueur, sapin.immutable());
        f.barre.addPlayer(joueur);
        f.barre.setProgress(0);
        EN_COURS.put(joueur.getUUID(), f);
        if (Quetes.progres(joueur) > 0) {
            f.affronterOmbre();
        } else {
            f.dire("debut");
        }
    }

    /** Passe les vagues : il ne reste que l'Ombre, sans renforts. */
    private void affronterOmbre() {
        this.ticks = ARRIVEE_OMBRE - REPIT;
        this.renforts = 2;
        this.ombre = null;
        this.barre.setName(Component.translatable("histoire.guetteur.finale.nom"));
        this.barre.setColor(BossEvent.BossBarColor.RED);
        this.barre.setProgress(vieOmbre() / GuetteurEntity.VIE_OMBRE);
        dire("reprise");
    }

    private float vieOmbre() {
        int reste = Quetes.progres(this.joueur);
        return reste > 0 ? Math.min(reste, GuetteurEntity.VIE_OMBRE) : GuetteurEntity.VIE_OMBRE;
    }

    /** Le joueur vient d'être tué : tout s'arrête jusqu'à son retour. */
    private void suspendre() {
        this.mort = true;
        if (this.ombre == null) {
            this.joueur.setAttached(Guetteur.PROGRES, (int) vieOmbre());
        }
        GestionPeur.disperser(this.joueur, null);
        this.ombre = null;
    }

    /** Ramène près du sapin le joueur qui vient de réapparaître. */
    private void revenir() {
        this.mort = false;
        this.barre.removeAllPlayers();
        this.barre.addPlayer(this.joueur);
        if (this.joueur.isSpectator()) {
            echouer(); // Mode extrême : pas de seconde chance.
            return;
        }
        Vec3 place = this.sapin.above().getBottomCenter();
        for (BlockPos pos : BlockPos.withinManhattan(this.sapin, 4, 2, 4)) {
            if (pos.distManhattan(this.sapin) >= 2 && GestionPeur.placeLibre(this.monde, pos)) {
                place = pos.getBottomCenter();
                break;
            }
        }
        this.joueur.teleportTo(this.monde, place.x, place.y, place.z, this.joueur.getYRot(), 0);
        this.joueur.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, REPIT + 60, 4, false, true));
        this.ticksLoin = 0;
        affronterOmbre();
    }

    private void tick() {
        if (this.joueur.isDeadOrDying() && !this.joueur.hasDisconnected()) {
            if (!this.mort) {
                suspendre();
            }
            return;
        }
        if (this.mort && !this.joueur.isRemoved()) {
            revenir();
            return;
        }
        this.ticks++;
        if (this.joueur.isRemoved() || this.joueur.serverLevel() != this.monde
                || !this.monde.getBlockState(this.sapin).is(Decorations.BLOCS.get("sapin_noel")) || tropLoin()) {
            echouer();
            return;
        }
        long heure = this.monde.getDayTime() % 24000;
        if (heure > HEURE_MAX) {
            this.monde.setDayTime(this.monde.getDayTime() - heure + HEURE_MAX);
        }
        if (this.ticks % (20 * 34) == 1) {
            GestionPeur.son(this.joueur, Sons.RITUEL, this.joueur.position().add(0, 2, 0), 1F, 1F);
        }
        if (this.ticks % 20 == 0) {
            this.monde.sendParticles(ParticleTypes.WAX_ON, this.sapin.getX() + 0.5, this.sapin.getY() + 1.2, this.sapin.getZ() + 0.5, 8, 0.6, 0.8, 0.6, 0.1);
            // La lumière du sapin soigne ceux qui restent près de lui.
            if (this.joueur.distanceToSqr(this.sapin.getCenter()) < 36) {
                this.joueur.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 1, true, true));
            }
        }
        if (this.ombre != null) {
            combattre();
            return;
        }
        if (Quetes.progres(this.joueur) == 0) {
            this.barre.setProgress(Math.min(1, this.ticks / (float) ARRIVEE_OMBRE));
        }
        boolean noel = this.monde.getGameRules().getBoolean(Guetteur.NOEL);
        switch (this.ticks) {
            case 20 * 4, 20 * 7 -> envoyer(noel ? Creature.LUTIN : Creature.GUETTEUR);
            case 20 * 24 -> envoyer(noel ? Creature.KRAMPUS : Creature.GUETTEUR);
            case 20 * 42, 20 * 44 -> envoyer(noel ? Creature.LUTIN : Creature.GUETTEUR);
            case 20 * 55 -> envoyer(Creature.GUETTEUR);
            case ARRIVEE_OMBRE - 80 -> {
                GestionPeur.disperser(this.joueur, null);
                dire("ombre");
                this.joueur.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
                GestionPeur.son(this.joueur, SoundEvents.WARDEN_EMERGE, this.joueur.position(), 2F, 0.6F);
            }
            default -> {
                if (this.ticks >= ARRIVEE_OMBRE) {
                    appelerOmbre(vieOmbre());
                }
            }
        }
    }

    private void appelerOmbre(float vie) {
        if (this.ticks % 10 == 0 && GestionPeur.placer(this.joueur, Creature.GUETTEUR, 8, 16, 15, 1) instanceof GuetteurEntity venu) {
            venu.devenirOmbre(vie);
            this.ombre = venu;
            this.barre.setName(Component.translatable("histoire.guetteur.finale.nom"));
            this.barre.setColor(BossEvent.BossBarColor.RED);
        }
    }

    private void combattre() {
        if (this.ombre.isDeadOrDying()) {
            gagner();
            return;
        }
        if (this.ombre.isRemoved()) {
            // Perdue en route (zone déchargée) : elle revient avec les blessures qu'elle avait.
            appelerOmbre(this.ombre.getHealth());
            return;
        }
        float reste = this.ombre.getHealth() / this.ombre.getMaxHealth();
        this.barre.setProgress(reste);
        this.joueur.setAttached(Guetteur.PROGRES, Math.max(1, Mth.ceil(this.ombre.getHealth())));
        // À deux tiers puis à un tiers de sa vie, elle appelle les lutins.
        if (this.renforts < 2 && reste < (this.renforts == 0 ? 0.66F : 0.33F)) {
            this.renforts++;
            dire("renforts");
            envoyer(this.monde.getGameRules().getBoolean(Guetteur.NOEL) ? Creature.LUTIN : Creature.GUETTEUR);
        }
        if (this.ticks % (20 * 9) == 0) {
            this.ombre.surgir(this.joueur);
        }
    }

    private void envoyer(Creature creature) {
        RodeurEntity venu = GestionPeur.placer(this.joueur, creature, 10, 20, 15, 1);
        if (venu != null) {
            venu.chasser();
        }
    }

    private boolean tropLoin() {
        double distance = Math.sqrt(this.joueur.distanceToSqr(this.sapin.getCenter()));
        if (distance <= RAYON) {
            this.ticksLoin = 0;
            return false;
        }
        if (this.ticksLoin++ % 20 == 0) {
            this.joueur.displayClientMessage(Component.translatable("histoire.guetteur.finale.reviens").withStyle(ChatFormatting.RED), true);
        }
        return distance > 3 * RAYON || this.ticksLoin > DELAI_RETOUR;
    }

    private void dire(String cle) {
        this.joueur.sendSystemMessage(Component.translatable("histoire.guetteur.finale." + cle).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }

    private void gagner() {
        arreter();
        GestionPeur.definir(this.joueur, 0);
        this.joueur.removeEffect(MobEffects.DARKNESS);
        // L'aube se lève sur le matin de Noël.
        this.monde.setDayTime((this.monde.getDayTime() / 24000 + 1) * 24000 + 200);
        for (int i = 0; i < 10; i++) {
            Evenements.apres(10 + i * 14, this::feuArtifice);
        }
        for (ItemStack cadeau : List.of(new ItemStack(Items.DIAMOND, 6), new ItemStack(Items.EMERALD, 12), new ItemStack(Items.TOTEM_OF_UNDYING),
                new ItemStack(Quetes.objet("pile_cadeaux"), 2), new ItemStack(Quetes.objet("guirlande_lumineuse"), 8))) {
            Histoire.donner(this.joueur, cadeau);
        }
        Histoire.atteindre(this.joueur, Histoire.JOYEUX_NOEL);
    }

    private void feuArtifice() {
        var hasard = this.joueur.getRandom();
        int couleur = hasard.nextBoolean() ? 0xD01820 : hasard.nextBoolean() ? 0x1E9A3C : 0xF6D048;
        ItemStack fusee = new ItemStack(Items.FIREWORK_ROCKET);
        fusee.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(new FireworkExplosion(
                hasard.nextBoolean() ? FireworkExplosion.Shape.STAR : FireworkExplosion.Shape.LARGE_BALL,
                IntList.of(couleur), IntList.of(0xFFFFFF), true, true))));
        Vec3 centre = this.sapin.getCenter();
        this.monde.addFreshEntity(new FireworkRocketEntity(this.monde, centre.x + hasard.nextInt(13) - 6, centre.y + 2, centre.z + hasard.nextInt(13) - 6, fusee));
    }

    private void echouer() {
        arreter();
        if (!this.joueur.isRemoved()) {
            dire("echec");
        }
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
