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
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.level.block.Block;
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
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_12);
    private int ticks;
    private int ticksLoin;
    /** 1 : elle attaque. 2 : elle disparaît dans le noir. 3 : elle se cache parmi ses doubles. 0 : pas encore là. */
    private int etape;
    private int ticksEtape;
    /** Ticks avant qu'elle ne réapparaisse. */
    private int eclipse;
    private float derniereVie;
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
        String refus = joueur.isCreative() ? "creatif" : monde.getDifficulty() == Difficulty.PEACEFUL ? "paisible" : monde.canSeeSky(sapin) ? null : "refus";
        if (refus != null) {
            prevenir(joueur, refus);
            return;
        }
        Finale f = new Finale(joueur, sapin.immutable());
        long heure = monde.getDayTime() % 24000;
        if (heure < 13000 || heure > 20000) {
            // L'Ombre n'attend pas le soir : elle l'apporte.
            monde.setDayTime(monde.getDayTime() - heure + (heure < 13000 ? 14000 : 38000));
            f.dire("nuit");
        }
        f.barre.addPlayer(joueur);
        f.barre.setProgress(0);
        EN_COURS.put(joueur.getUUID(), f);
        if (Quetes.progres(joueur) > 0) {
            f.affronterOmbre();
        } else {
            f.dire("debut");
        }
    }

    /** Explique, dans le chat et en rouge, pourquoi rien ne se passe. */
    static void prevenir(ServerPlayer joueur, String cle) {
        joueur.sendSystemMessage(Component.translatable("histoire.guetteur.finale." + cle).withStyle(ChatFormatting.RED));
    }

    /** Commande : dresse un sapin à côté du joueur si besoin et fait venir l'Ombre, sans les vagues. Réservé à la fin de l'histoire. */
    static boolean provoquer(ServerPlayer joueur) {
        if (enCours(joueur)) {
            return false;
        }
        if (Histoire.chapitre(joueur) < Histoire.DERNIER_NOEL) {
            prevenir(joueur, "trop_tot");
            return false;
        }
        int chapitre = Histoire.chapitre(joueur);
        if (chapitre > Histoire.JOYEUX_NOEL && chapitre < Histoire.DERNIERE_LETTRE) {
            prevenir(joueur, "route"); // Y revenir maintenant effacerait ce qui a été fait sur la route.
            return false;
        }
        if (chapitre > Histoire.DERNIERE_LETTRE && chapitre < Histoire.VRAI_NOEL) {
            prevenir(joueur, "sommet");
            return false;
        }
        ServerLevel monde = joueur.serverLevel();
        Block sapin = Decorations.BLOCS.get("sapin_noel");
        BlockPos place = null;
        for (BlockPos pos : BlockPos.withinManhattan(joueur.blockPosition(), 8, 4, 8)) {
            if (!monde.canSeeSky(pos)) {
                continue;
            }
            if (monde.getBlockState(pos).is(sapin)) {
                place = pos.immutable();
                break;
            }
            if (place == null && pos.distManhattan(joueur.blockPosition()) >= 3 && monde.getBlockState(pos).canBeReplaced() && GestionPeur.placeLibre(monde, pos)) {
                place = pos.immutable();
            }
        }
        if (place == null) {
            prevenir(joueur, "refus");
            return false;
        }
        if (joueur.isCreative() || monde.getDifficulty() == Difficulty.PEACEFUL) {
            commencer(joueur, place); // Dira pourquoi c'est impossible.
            return false;
        }
        if (!monde.getBlockState(place).is(sapin)) {
            monde.setBlockAndUpdate(place, sapin.defaultBlockState());
        }
        if (Histoire.chapitre(joueur) != Histoire.DERNIER_NOEL) {
            Histoire.atteindre(joueur, Histoire.DERNIER_NOEL);
        }
        if (Quetes.progres(joueur) == 0) {
            joueur.setAttached(Guetteur.PROGRES, (int) GuetteurEntity.VIE_OMBRE);
        }
        commencer(joueur, place);
        return enCours(joueur);
    }

    /** Passe les vagues : il ne reste que l'Ombre. */
    private void affronterOmbre() {
        this.ticks = ARRIVEE_OMBRE - REPIT;
        oublier();
        this.barre.setName(Component.translatable("histoire.guetteur.finale.nom"));
        this.barre.setColor(BossEvent.BossBarColor.RED);
        this.barre.setProgress(vieOmbre() / GuetteurEntity.VIE_OMBRE);
        dire(vieOmbre() < GuetteurEntity.VIE_OMBRE ? "reprise" : "face");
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
        oublier();
    }

    private void oublier() {
        this.ombre = null;
        this.etape = 0;
        this.eclipse = 0;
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
                place = pos.getBottomCenter().add(0, GestionPeur.neige(this.monde, pos), 0);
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
        if (this.ticks % 10 != 0) {
            return;
        }
        GuetteurEntity venu = (GuetteurEntity) GestionPeur.placer(this.joueur, Creature.GUETTEUR, 8, 16, 15, 1);
        if (venu == null) {
            venu = forcerVenue();
        }
        if (venu != null) {
            venu.devenirOmbre(vie);
            oublier();
            this.ombre = venu;
            this.derniereVie = vie;
            this.barre.setName(Component.translatable("histoire.guetteur.finale.nom"));
            this.barre.setColor(BossEvent.BossBarColor.RED);
        }
    }

    /** Terrain difficile : elle se glisse partout où elle tient debout, même tout près. */
    private GuetteurEntity forcerVenue() {
        GuetteurEntity venu = Guetteur.ENTITE.create(this.monde);
        if (venu != null) {
            venu.moveTo(this.joueur.position());
            for (int angle = 0; angle < 360; angle += 30) {
                if (venu.rejoindre(this.joueur, angle, 10)) {
                    venu.definirPhase(1);
                    this.monde.addFreshEntity(venu);
                    return venu;
                }
            }
        }
        return null;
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
        int voulue = reste > 0.5F ? 1 : reste > 0.25F ? 2 : 3;
        boolean blessee = this.ombre.getHealth() < this.derniereVie;
        this.derniereVie = this.ombre.getHealth();
        if (this.eclipse > 0) {
            if (--this.eclipse == 0) {
                reapparaitre();
            }
            return;
        }
        this.ticksEtape++;
        if (voulue > this.etape) {
            changerEtape(voulue);
            return;
        }
        switch (this.etape) {
            case 1 -> {
                if (this.ticksEtape % (20 * 9) == 0) {
                    this.ombre.surgir(this.joueur);
                }
            }
            case 2 -> {
                if (this.ticksEtape % 60 == 0) {
                    obscurcir();
                }
                if (this.ticksEtape >= 90) {
                    eclipser(30);
                }
            }
            default -> {
                if (this.ticksEtape % 4 == 0) {
                    this.ombre.saigner();
                }
                if (this.ticksEtape % 20 == 0) {
                    this.joueur.removeEffect(MobEffects.DARKNESS); // Il faut y voir pour reconnaître la vraie.
                }
                // Touchée, elle se cache de nouveau parmi ses doubles.
                if (this.ticksEtape >= 20 * 11 || blessee && this.ticksEtape >= 50) {
                    eclipser(20);
                }
            }
        }
    }

    private void changerEtape(int etape) {
        this.etape = etape;
        this.ticksEtape = 0;
        if (etape == 1) {
            return;
        }
        dire("etape" + etape);
        this.barre.setColor(etape == 2 ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.WHITE);
        GestionPeur.son(this.joueur, SoundEvents.WARDEN_ROAR, this.joueur.position(), 2F, 0.6F);
        if (etape == 2) {
            obscurcir();
        } else {
            this.joueur.removeEffect(MobEffects.DARKNESS);
            this.ombre.ralentir();
        }
        eclipser(40);
    }

    private void obscurcir() {
        this.joueur.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120, 0, false, false));
    }

    /** L'Ombre disparaît un instant ; ses doubles aussi. */
    private void eclipser(int duree) {
        GestionPeur.disperser(this.joueur, this.ombre);
        this.ombre.effacer(true);
        this.eclipse = duree;
    }

    private void reapparaitre() {
        this.ticksEtape = 0;
        if (this.etape < 3) {
            this.ombre.rejoindre(this.joueur, this.joueur.getYRot() + 180, 4);
            this.ombre.effacer(false);
            GestionPeur.son(this.joueur, SoundEvents.WARDEN_ANGRY, this.ombre.position().add(0, 2, 0), 2F, 0.7F);
            return;
        }
        // Quatre silhouettes en cercle, la vraie à une place tirée au sort.
        int vraie = this.joueur.getRandom().nextInt(4);
        for (int i = 0; i < 4; i++) {
            float angle = this.joueur.getYRot() + 45 + i * 90;
            if (i == vraie) {
                this.ombre.rejoindre(this.joueur, angle, 8);
                this.ombre.effacer(false);
                continue;
            }
            GuetteurEntity double_ = Guetteur.ENTITE.create(this.monde);
            if (double_ != null) {
                double_.moveTo(this.joueur.position());
                double_.devenirLeurre(this.ombre.getHealth());
                if (double_.rejoindre(this.joueur, angle, 8)) {
                    double_.definirPhase(1);
                    double_.ralentir();
                    this.monde.addFreshEntity(double_);
                }
            }
        }
        GestionPeur.son(this.joueur, Sons.CRI_GUETTEUR, this.joueur.position(), 1.5F, 0.8F);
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
            Evenements.apres(10 + i * 14, () -> feuArtifice(this.monde, this.sapin.getCenter()));
        }
        for (ItemStack cadeau : List.of(new ItemStack(Items.DIAMOND, 6), new ItemStack(Items.EMERALD, 12), new ItemStack(Items.TOTEM_OF_UNDYING),
                new ItemStack(Quetes.objet("pile_cadeaux"), 2), new ItemStack(Quetes.objet("guirlande_lumineuse"), 8))) {
            Histoire.donner(this.joueur, cadeau);
        }
        Histoire.atteindre(this.joueur, Histoire.JOYEUX_NOEL);
    }

    static void feuArtifice(ServerLevel monde, Vec3 centre) {
        var hasard = monde.getRandom();
        int couleur = hasard.nextBoolean() ? 0xD01820 : hasard.nextBoolean() ? 0x1E9A3C : 0xF6D048;
        ItemStack fusee = new ItemStack(Items.FIREWORK_ROCKET);
        fusee.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(new FireworkExplosion(
                hasard.nextBoolean() ? FireworkExplosion.Shape.STAR : FireworkExplosion.Shape.LARGE_BALL,
                IntList.of(couleur), IntList.of(0xFFFFFF), true, true))));
        monde.addFreshEntity(new FireworkRocketEntity(monde, centre.x + hasard.nextInt(13) - 6, centre.y + 2, centre.z + hasard.nextInt(13) - 6, fusee));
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
