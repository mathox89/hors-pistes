package fr.guetteur;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;

/**
 * Le dernier chapitre : tenir près de la lanterne pendant que les créatures se succèdent, puis décider du sort d'Élias.
 * L'objet n'est jamais consommé : en cas d'échec, on peut recommencer.
 */
final class Rituel {
    private static final int DUREE = 20 * 70;
    private static final int RAYON = 16;
    private static final int DELAI_RETOUR = 20 * 8;
    private static final int DELAI_CHOIX = 20 * 120;
    private static final Map<UUID, Rituel> EN_COURS = new HashMap<>();

    private final ServerPlayer joueur;
    private final ServerLevel monde;
    private final BlockPos lanterne;
    private final ServerBossEvent barre = new ServerBossEvent(Component.translatable("histoire.guetteur.rituel"),
            BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
    private int ticks;
    private int ticksLoin;
    private GuetteurEntity elias;

    private Rituel(ServerPlayer joueur, BlockPos lanterne) {
        this.joueur = joueur;
        this.monde = joueur.serverLevel();
        this.lanterne = lanterne;
    }

    static void initialiser() {
        ServerTickEvents.END_SERVER_TICK.register(serveur -> {
            for (Rituel r : EN_COURS.values().toArray(Rituel[]::new)) {
                r.tick();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(serveur -> {
            for (Rituel r : EN_COURS.values().toArray(Rituel[]::new)) {
                r.arreter();
            }
        });
    }

    static void commencer(ServerPlayer joueur, BlockPos pos) {
        ServerLevel monde = joueur.serverLevel();
        if (EN_COURS.containsKey(joueur.getUUID())) {
            return;
        }
        String refus = null;
        long heure = monde.getDayTime() % 24000;
        if (Histoire.chapitre(joueur) != Histoire.LANTERNE) {
            refus = "histoire.guetteur.refus.chapitre";
        } else if (heure < 13000 || heure > 21500 || !monde.canSeeSky(pos)) {
            refus = "histoire.guetteur.refus.nuit";
        } else if (!monde.getBlockState(pos).canBeReplaced() || !monde.getFluidState(pos).isEmpty()
                || !Blocks.SOUL_LANTERN.defaultBlockState().canSurvive(monde, pos)) {
            refus = "histoire.guetteur.refus.place";
        }
        if (refus != null) {
            joueur.displayClientMessage(Component.translatable(refus), true);
            return;
        }
        monde.setBlockAndUpdate(pos, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        Rituel r = new Rituel(joueur, pos.immutable());
        r.barre.addPlayer(joueur);
        r.barre.setProgress(0);
        EN_COURS.put(joueur.getUUID(), r);
        r.dire("rituel.debut");
    }

    private void tick() {
        this.ticks++;
        if (this.joueur.isRemoved() || !this.joueur.isAlive() || this.joueur.serverLevel() != this.monde
                || !this.monde.getBlockState(this.lanterne).is(Blocks.SOUL_LANTERN) || tropLoin()) {
            echouer();
            return;
        }
        if (this.elias != null) {
            if (this.elias.isRemoved() || this.ticks > DELAI_CHOIX) {
                echouer();
            }
            return;
        }
        this.barre.setProgress(Math.min(1, this.ticks / (float) DUREE));
        if (this.ticks % (20 * 34) == 1) {
            GestionPeur.son(this.joueur, Sons.RITUEL, this.joueur.position().add(0, 2, 0), 1F, 1F);
        }
        if (this.ticks % 10 == 0) {
            this.monde.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.lanterne.getX() + 0.5, this.lanterne.getY() + 0.5, this.lanterne.getZ() + 0.5,
                    1 + 8 * this.ticks / DUREE, 0.3, 0.4, 0.3, 0.02);
        }
        boolean noel = this.monde.getGameRules().getBoolean(Guetteur.NOEL);
        if (this.ticks == 20 * 5) {
            envoyer(noel ? Creature.KRAMPUS : Creature.GUETTEUR);
        } else if (this.ticks == 20 * 24) {
            envoyer(noel ? Creature.PERE_NOEL : Creature.GUETTEUR);
        } else if (this.ticks == 20 * 48) {
            envoyer(Creature.GUETTEUR);
        } else if (this.ticks >= DUREE) {
            apparitionElias();
        }
    }

    /** Un coup peut projeter le joueur hors du cercle : il a quelques secondes pour y revenir. */
    private boolean tropLoin() {
        double distance = Math.sqrt(this.joueur.distanceToSqr(this.lanterne.getCenter()));
        if (distance <= RAYON) {
            if (this.ticksLoin > 0) {
                this.ticksLoin = 0;
                this.barre.setColor(BossEvent.BossBarColor.YELLOW);
            }
            return false;
        }
        if (this.ticksLoin++ % 20 == 0) {
            this.barre.setColor(BossEvent.BossBarColor.RED);
            this.joueur.displayClientMessage(Component.translatable("histoire.guetteur.reviens").withStyle(ChatFormatting.RED), true);
        }
        return distance > 3 * RAYON || this.ticksLoin > DELAI_RETOUR;
    }

    static boolean enCours(ServerPlayer joueur) {
        return EN_COURS.containsKey(joueur.getUUID());
    }

    static boolean eliasPresent(ServerPlayer joueur) {
        Rituel r = EN_COURS.get(joueur.getUUID());
        return r != null && r.elias != null;
    }

    private void envoyer(Creature creature) {
        RodeurEntity venu = GestionPeur.placer(this.joueur, creature, 12, 24, 15, 2);
        if (venu != null) {
            venu.chasser();
        }
    }

    private void apparitionElias() {
        chasserLesCreatures();
        this.barre.removeAllPlayers();
        this.joueur.connection.send(new ClientboundStopSoundPacket(Sons.RITUEL.getLocation(), null));
        this.joueur.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
        RodeurEntity venu = GestionPeur.placer(this.joueur, Creature.GUETTEUR, 4, 7, 15, 0);
        if (!(venu instanceof GuetteurEntity e)) {
            echouer();
            return;
        }
        this.elias = e;
        e.devenirElias(this.joueur);
        this.ticks = 0;
        for (int i = 0; i < 4; i++) {
            int replique = i;
            Evenements.apres(30 + i * 70, () -> {
                if (EN_COURS.get(this.joueur.getUUID()) == this) {
                    dire("elias." + replique);
                }
            });
        }
    }

    private void dire(String cle) {
        this.joueur.sendSystemMessage(Component.translatable("histoire.guetteur." + cle, this.joueur.getGameProfile().getName())
                .withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }

    /** Le joueur a tendu la main à Élias, ou l'a frappé. */
    static void conclure(ServerPlayer joueur, GuetteurEntity elias, boolean pardon) {
        Rituel r = EN_COURS.get(joueur.getUUID());
        if (r == null || r.elias != elias) {
            return;
        }
        r.arreter();
        if (pardon) {
            r.monde.sendParticles(ParticleTypes.END_ROD, elias.getX(), elias.getY() + 1.2, elias.getZ(), 120, 0.4, 0.9, 0.4, 0.08);
            GestionPeur.son(joueur, SoundEvents.BELL_RESONATE, joueur.position(), 2F, 0.8F);
            GestionPeur.definir(joueur, 0);
        } else {
            r.monde.sendParticles(ParticleTypes.SCULK_SOUL, elias.getX(), elias.getY() + 1.2, elias.getZ(), 80, 0.4, 0.9, 0.4, 0.05);
            GestionPeur.son(joueur, SoundEvents.WITHER_SPAWN, joueur.position(), 1F, 0.5F);
            joueur.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 200, 0, false, false));
            GestionPeur.definir(joueur, 100);
            // La lanterne s'éteint pour de bon ; les éclats de l'ombre restent.
            joueur.getInventory().clearOrCountMatchingItems(pile -> pile.is(Guetteur.LANTERNE), 1, joueur.inventoryMenu.getCraftSlots());
            Histoire.donner(joueur, new ItemStack(Guetteur.ECLAT, 8));
        }
        elias.discard();
        r.dire(pardon ? "elias.pardon" : "elias.ombre");
        Histoire.atteindre(joueur, pardon ? Histoire.FIN_PARDON : Histoire.FIN_OMBRE);
    }

    private void echouer() {
        arreter();
        if (!this.joueur.isRemoved()) {
            this.joueur.displayClientMessage(Component.translatable("histoire.guetteur.echec"), false);
        }
    }

    private void arreter() {
        EN_COURS.remove(this.joueur.getUUID());
        this.barre.removeAllPlayers();
        if (this.monde.getBlockState(this.lanterne).is(Blocks.SOUL_LANTERN)) {
            this.monde.removeBlock(this.lanterne, false);
        }
        if (!this.joueur.hasDisconnected()) {
            this.joueur.connection.send(new ClientboundStopSoundPacket(Sons.RITUEL.getLocation(), null));
        }
        chasserLesCreatures();
        if (this.elias != null && !this.elias.isRemoved()) {
            this.elias.disparaitre();
        }
    }

    private void chasserLesCreatures() {
        for (RodeurEntity r : this.monde.getEntitiesOfClass(RodeurEntity.class, this.joueur.getBoundingBox().inflate(80), e -> e != this.elias)) {
            r.disparaitre();
        }
    }
}
