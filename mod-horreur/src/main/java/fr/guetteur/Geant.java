package fr.guetteur;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Le combat contre le géant, dans sa tanière. Ses blessures sont gardées si le joueur meurt ou s'enfuit. */
final class Geant {
    private static final int RAYON = 24;
    private static final int REVEIL = 70;
    /** Devant son trône, et là où le joueur revient après sa mort. */
    private static final Vec3 PLACE = new Vec3(-5.5, 234, -134.5);
    private static final Vec3 RETOUR = new Vec3(-6.5, 234, -120.5);
    private static final Map<UUID, Geant> EN_COURS = new HashMap<>();

    private ServerPlayer joueur;
    private final ServerLevel monde;
    private final ServerBossEvent barre = new ServerBossEvent(Component.translatable("histoire.guetteur.geant.nom"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_6);
    private PereNoelEntity geant;
    private int ticks;
    private int ticksLoin;
    /** Nombre de fois où il a appelé ses lutins. */
    private int appels;
    private boolean mort;

    private Geant(ServerPlayer joueur) {
        this.joueur = joueur;
        this.monde = joueur.serverLevel();
    }

    static void initialiser() {
        ServerPlayerEvents.AFTER_RESPAWN.register((ancien, nouveau, vivant) -> {
            Geant g = EN_COURS.get(nouveau.getUUID());
            if (g != null) {
                g.joueur = nouveau;
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(serveur -> {
            for (Geant g : EN_COURS.values().toArray(Geant[]::new)) {
                g.tick();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(serveur -> {
            for (Geant g : EN_COURS.values().toArray(Geant[]::new)) {
                g.arreter();
            }
        });
    }

    static boolean enCours(ServerPlayer joueur) {
        return EN_COURS.containsKey(joueur.getUUID());
    }

    static void commencer(ServerPlayer joueur) {
        ServerLevel monde = joueur.serverLevel();
        // Un seul combat à la fois dans la tanière.
        if (joueur.isCreative() || joueur.isSpectator() || monde.getDifficulty() == Difficulty.PEACEFUL || !EN_COURS.isEmpty()) {
            return;
        }
        Geant g = new Geant(joueur);
        EN_COURS.put(joueur.getUUID(), g);
        g.barre.addPlayer(joueur);
        g.reveiller();
        g.dire(g.vie() < PereNoelEntity.VIE_GARDIEN ? "reprise" : "debut");
    }

    /** Vie qu'il lui reste, gardée dans l'avancement du chapitre. */
    private float vie() {
        int reste = Quetes.progres(this.joueur);
        return reste > 0 ? Math.min(reste, PereNoelEntity.VIE_GARDIEN) : PereNoelEntity.VIE_GARDIEN;
    }

    private void reveiller() {
        GestionPeur.disperser(this.joueur, null);
        this.ticks = 0;
        this.geant = Guetteur.PERE_NOEL.create(this.monde);
        if (this.geant == null) {
            return;
        }
        GestionPeur.creer(this.geant, this.joueur, BlockPos.containing(PLACE), 1);
        this.geant.garder(vie());
        this.geant.setNoAi(true);
        this.monde.addFreshEntity(this.geant);
        this.appels = vie() < seuil(1) ? 2 : vie() < seuil(0) ? 1 : 0;
        this.barre.setProgress(vie() / PereNoelEntity.VIE_GARDIEN);
        GestionPeur.son(this.joueur, Sons.JOYEUX_NOEL, PLACE.add(0, 4, 0), 4F, 0.85F);
    }

    private static float seuil(int appel) {
        return PereNoelEntity.VIE_GARDIEN * (appel == 0 ? 0.66F : 0.33F);
    }

    private void tick() {
        if (this.joueur.isDeadOrDying() && !this.joueur.hasDisconnected()) {
            if (!this.mort) {
                this.mort = true;
                GestionPeur.disperser(this.joueur, null);
                this.geant = null;
            }
            return;
        }
        if (this.mort && !this.joueur.isRemoved()) {
            revenir();
            return;
        }
        if (this.joueur.isRemoved() || this.joueur.serverLevel() != this.monde || this.monde.getDifficulty() == Difficulty.PEACEFUL || tropLoin()) {
            arreter();
            if (!this.joueur.isRemoved()) {
                dire("echec");
            }
            return;
        }
        if (this.geant == null || this.geant.isRemoved() && !this.geant.isDeadOrDying()) {
            reveiller(); // Perdu en route : il revient avec ses blessures.
            return;
        }
        if (this.geant.isDeadOrDying()) {
            gagner();
            return;
        }
        this.ticks++;
        if (this.ticks == REVEIL) {
            this.geant.setNoAi(false);
        }
        if (this.ticks % (20 * 34) == 1) {
            GestionPeur.son(this.joueur, Sons.RITUEL, this.joueur.position().add(0, 2, 0), 1F, 1F);
        }
        float vie = this.geant.getHealth();
        this.barre.setProgress(Mth.clamp(vie / PereNoelEntity.VIE_GARDIEN, 0, 1));
        this.barre.setColor(this.geant.estGele() ? BossEvent.BossBarColor.BLUE : BossEvent.BossBarColor.RED);
        this.joueur.setAttached(Guetteur.PROGRES, Math.max(1, Mth.ceil(vie)));
        // Tombé dans la galerie ou coincé derrière un tas d'os, il revient au milieu de sa tanière.
        if (this.geant.getY() < 231 || this.ticks % 20 == 0 && this.geant.position().distanceTo(Sommet.TANIERE.getBottomCenter()) > 15) {
            this.geant.teleportTo(-5.5, 234.1, -128.5);
        }
        if (this.appels < 2 && vie < seuil(this.appels)) {
            dire("appel" + this.appels++);
            GestionPeur.son(this.joueur, Sons.RIRE_NOEL, this.geant.position().add(0, 4, 0), 4F, 0.8F);
            for (int i = 0; i < 2; i++) {
                RodeurEntity lutin = GestionPeur.placer(this.joueur, Creature.LUTIN, 5, 11, 15, 1);
                if (lutin != null) {
                    // Leurs visages en plein écran cacheraient le géant.
                    lutin.prochainJumpscare = Integer.MAX_VALUE;
                    lutin.chasser();
                }
            }
        }
    }

    private void revenir() {
        this.mort = false;
        this.barre.removeAllPlayers();
        if (this.joueur.isSpectator()) {
            arreter();
            return;
        }
        this.barre.addPlayer(this.joueur);
        this.joueur.teleportTo(this.monde, RETOUR.x, RETOUR.y, RETOUR.z, 180, 0);
        this.joueur.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, REVEIL + 80, 4, false, true));
        this.joueur.addEffect(new MobEffectInstance(MobEffects.REGENERATION, REVEIL + 80, 1, false, true));
        this.ticksLoin = 0;
        reveiller();
        dire("reprise");
    }

    private boolean tropLoin() {
        if (this.joueur.position().distanceTo(Sommet.TANIERE.getBottomCenter()) <= RAYON) {
            this.ticksLoin = 0;
            return false;
        }
        if (this.ticksLoin++ % 20 == 0) {
            this.joueur.displayClientMessage(Component.translatable("histoire.guetteur.assaut.reviens").withStyle(ChatFormatting.RED), true);
        }
        return this.ticksLoin > 200;
    }

    private void gagner() {
        PereNoelEntity vaincu = this.geant;
        this.geant = null;
        arreter(vaincu);
        GestionPeur.definir(this.joueur, 0);
        Sommet.ouvrirBreche(this.monde);
        // L'aube : par la brèche, on voit tout le village.
        this.monde.setDayTime((this.monde.getDayTime() / 24000 + 1) * 24000 + 200);
        for (int i = 0; i < 24; i++) {
            Evenements.apres(60 + i * 20, () -> Finale.feuArtifice(this.monde, new Vec3(14, 236, -84)));
        }
        for (ItemStack cadeau : Sommet.recompenses()) {
            Histoire.donner(this.joueur, cadeau);
        }
        this.joueur.setAttached(Guetteur.SOMMET_FINI, true);
        Histoire.atteindre(this.joueur, Histoire.VRAI_NOEL);
        GestionPeur.son(this.joueur, SoundEvents.BELL_BLOCK, this.joueur.position(), 3F, 1F);
    }

    private void dire(String cle) {
        this.joueur.sendSystemMessage(Component.translatable("histoire.guetteur.geant." + cle).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }

    private void arreter() {
        arreter(null);
    }

    private void arreter(RodeurEntity sauf) {
        EN_COURS.remove(this.joueur.getUUID());
        this.barre.removeAllPlayers();
        if (!this.joueur.hasDisconnected()) {
            this.joueur.connection.send(new ClientboundStopSoundPacket(Sons.RITUEL.getLocation(), null));
        }
        GestionPeur.disperser(this.joueur, sauf);
    }
}
