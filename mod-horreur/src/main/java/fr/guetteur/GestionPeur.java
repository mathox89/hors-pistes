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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Fait monter la peur dans le noir et déclenche ses conséquences. Une passe par seconde et par joueur. */
public final class GestionPeur {
    private static final int LUMIERE_SOMBRE = 4;
    private static final int LUMIERE_SURE = 8;

    /** Secondes de survie nécessaires pour atteindre les phases 1, 2 et 3. */
    private static final int[] SEUILS_PHASE = {8 * 60, 35 * 60, 100 * 60};
    /** Réglée par commande : null laisse la brume se lever d'elle-même. */
    static Boolean brumeForcee;

    private GestionPeur() {
    }

    public static int lire(ServerPlayer joueur) {
        return joueur.getAttachedOrElse(Guetteur.PEUR, 0);
    }

    public static void definir(ServerPlayer joueur, int valeur) {
        int peur = Mth.clamp(valeur, 0, 100);
        joueur.setAttached(Guetteur.PEUR, peur);
        if (ServerPlayNetworking.canSend(joueur, PeurPayload.TYPE)) {
            ServerPlayNetworking.send(joueur, new PeurPayload(peur, brume(joueur)));
        }
    }

    static int phase(ServerPlayer joueur) {
        int tension = joueur.getAttachedOrElse(Guetteur.TENSION, 0);
        int phase = 0;
        while (phase < SEUILS_PHASE.length && tension >= SEUILS_PHASE[phase]) {
            phase++;
        }
        return phase;
    }

    static void definirPhase(ServerPlayer joueur, int phase) {
        joueur.setAttached(Guetteur.TENSION, phase == 0 ? 0 : SEUILS_PHASE[phase - 1]);
    }

    static final int BRUME_ABSENTE = 0;
    /** Le brouillard de tous les jours : on voit à une soixantaine de blocs. */
    static final int BRUME_LEGERE = 1;
    /** On n'y voit plus à trente blocs. */
    static final int BRUME_EPAISSE = 2;

    static int brume(ServerPlayer joueur) {
        if (brumeForcee != null) {
            return brumeForcee ? BRUME_EPAISSE : BRUME_ABSENTE;
        }
        ServerLevel monde = joueur.serverLevel();
        if (monde.dimension() != Level.OVERWORLD) {
            return BRUME_ABSENTE;
        }
        if (!joueur.isCreative() && Montagne.chercheVillage(joueur) || nuitDeBrume(joueur)) {
            return BRUME_EPAISSE;
        }
        if (!monde.getGameRules().getBoolean(Guetteur.BROUILLARD)) {
            return BRUME_ABSENTE;
        }
        return Meteo.active(monde) ? Meteo.actuelle(monde).brume : BRUME_LEGERE;
    }

    /** À partir de la phase 2, une nuit sur trois environ, le brouillard s'épaissit. */
    private static boolean nuitDeBrume(ServerPlayer joueur) {
        ServerLevel monde = joueur.serverLevel();
        long jour = monde.getDayTime() / 24000;
        return phase(joueur) >= 2 && monde.isNight() && !(Meteo.active(monde) && Meteo.actuelle(monde) == Meteo.SOLEIL) && !joueur.isCreative() && !joueur.isSpectator()
                && monde.getDifficulty() != Difficulty.PEACEFUL
                && RandomSource.create(jour * 341873128712L ^ monde.getSeed()).nextInt(3) == 0;
    }

    static void reveil(LivingEntity dormeur, BlockPos lit) {
        if (dormeur instanceof ServerPlayer joueur && !joueur.isCreative() && !joueur.isSpectator()
                && joueur.serverLevel().getDifficulty() != Difficulty.PEACEFUL && !Renouveau.paisible(joueur)
                && phase(joueur) >= 2 && joueur.getRandom().nextInt(4) == 0) {
            // Un temps de retard : le joueur doit être sorti du lit.
            Evenements.apres(10, () -> {
                joueur.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
                Evenements.souffler(joueur, lit);
                faireApparaitre(joueur, Creature.GUETTEUR, 5, 9, 15, phase(joueur));
            });
        }
    }

    static void tick(ServerLevel monde) {
        if (monde.getGameTime() % 20 != 0) {
            return;
        }
        for (ServerPlayer joueur : monde.players()) {
            if (joueur.isAlive()) {
                chaqueSeconde(monde, joueur);
            } else {
                Panique.arreter(joueur);
            }
        }
    }

    private static void chaqueSeconde(ServerLevel monde, ServerPlayer joueur) {
        if (joueur.isCreative() || joueur.isSpectator() || monde.getDifficulty() == Difficulty.PEACEFUL) {
            Panique.arreter(joueur);
            definir(joueur, 0);
            Histoire.montrerObjectif(joueur);
            return;
        }
        Renouveau.chaqueSeconde(monde, joueur);
        if (Renouveau.paisible(joueur) && !Histoire.epreuve(joueur)) {
            // Chez lui, dans un village libéré : la peur retombe et rien ne vient.
            Panique.arreter(joueur);
            definir(joueur, lire(joueur) - 3);
            LampeItem.offrir(joueur);
            GuideItem.offrir(joueur);
            Histoire.chaqueSeconde(monde, joueur);
            Histoire.montrerObjectif(joueur);
            return;
        }
        joueur.setAttached(Guetteur.TENSION, joueur.getAttachedOrElse(Guetteur.TENSION, 0) + 1);
        int phase = phase(joueur);
        int peur = lire(joueur);
        int lumiere = monde.getMaxLocalRawBrightness(BlockPos.containing(joueur.getEyePosition()));
        if (!Panique.enCrise(joueur)) {
            int calme = calme(monde, joueur, lumiere);
            if (calme > 0) {
                peur -= calme;
            } else if (lumiere <= LUMIERE_SOMBRE) {
                peur += TalismanItem.proteger(joueur, 1) ? -1 : frisson(joueur);
            }
            if (Panique.enRepit(joueur)) {
                peur = Math.min(peur, Panique.PLAFOND);
            }
        }
        definir(joueur, peur);
        peur = lire(joueur);

        LampeItem.offrir(joueur);
        GuideItem.offrir(joueur);
        Histoire.chaqueSeconde(monde, joueur);
        Histoire.montrerObjectif(joueur);
        if (Histoire.epreuve(joueur)) {
            Panique.arreter(joueur);
            return; // Elle a sa propre mise en scène.
        }
        if (Panique.chaqueSeconde(monde, joueur, !Grotte.dedans(joueur) && !Montagne.chercheVillage(joueur))) {
            return; // Rien d'autre n'arrive pendant la crise.
        }
        if (Grotte.chaqueSeconde(monde, joueur)) {
            return;
        }
        Montagne.bruits(monde, joueur);
        boolean recherche = Montagne.chercheVillage(joueur);
        if (recherche || !monde.isNight() || Histoire.attendue(joueur) == null) {
            Montagne.guetterCortege(monde, joueur, recherche);
        }
        if (recherche) {
            return; // Rien n'attaque avant le village.
        }

        RandomSource hasard = joueur.getRandom();
        // La nuit, la créature attendue par l'histoire vient d'elle-même, en une dizaine de secondes.
        Creature attendue = Histoire.attendue(joueur);
        if (attendue != null && monde.isNight() && hasard.nextInt(10) == 0 && Histoire.indice(joueur) == null) {
            envoyerAttendue(joueur, attendue);
        }
        // De toutes les 10 minutes (phase 0) à toutes les 2 min 30 (phase 3), deux fois moins de jour.
        float niveau = Niveau.de(monde).rarete;
        int rarete = Math.round(600 * niveau) / (phase + 1) * (monde.isDay() && lumiere > LUMIERE_SOMBRE ? 2 : 1);
        if (hasard.nextInt(rarete) == 0) {
            Evenements.auHasard(monde, joueur, phase);
        }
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
        // À 100 de peur, une apparition toutes les 25 secondes en moyenne ; la nuit, toutes les 90 secondes même sans avoir peur.
        if (peur >= 30 && hasard.nextInt(Math.round(2500 * niveau)) < peur || monde.isNight() && hasard.nextInt(Math.round(90 * niveau)) == 0) {
            // Celle que l'histoire attend passe toujours en premier.
            if (attendue == null || !monde.isNight()) {
                faireApparaitre(joueur, Creature.auHasard(hasard, phase, monde.getGameRules().getBoolean(Guetteur.NOEL)), 12, 26, 7, phase);
            }
        }
    }

    /** Ce que le joueur perd de peur en une seconde grâce à ce qui l'entoure ; 0 si rien ne le rassure. */
    private static int calme(ServerLevel monde, ServerPlayer joueur, int lumiere) {
        BlockPos ici = joueur.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(ici.offset(-4, -2, -4), ici.offset(4, 2, 4))) {
            if (CampfireBlock.isLitCampfire(monde.getBlockState(pos))) {
                return 4;
            }
        }
        if (!monde.getEntitiesOfClass(LivingEntity.class, joueur.getBoundingBox().inflate(6), e -> e.isAlive() && (e instanceof Villager || e instanceof HabitantEntity)).isEmpty()) {
            return 3;
        }
        return lumiere >= LUMIERE_SURE ? 2 : 0;
    }

    /** Ce qu'il gagne de peur en une seconde dans le noir : moins en Facile, et moitié moins lampe torche en main. */
    private static int frisson(ServerPlayer joueur) {
        float dose = Niveau.de(joueur.level()).peur * (LampeItem.eclaire(joueur) ? 0.5F : 1);
        return (int) (dose + joueur.getRandom().nextFloat());
    }

    /** À la fin d'une crise de panique, un vrai monstre est là, dans le dos du joueur. */
    static void surgirDerriere(ServerPlayer joueur) {
        if (dejaPresent(joueur)) {
            return;
        }
        ServerLevel monde = joueur.serverLevel();
        RandomSource hasard = joueur.getRandom();
        Creature attendue = monde.isNight() && Histoire.indice(joueur) == null ? Histoire.attendue(joueur) : null;
        int phase = Math.max(1, phase(joueur));
        Creature creature = attendue != null ? attendue : Creature.auHasard(hasard, phase, monde.getGameRules().getBoolean(Guetteur.NOEL));
        for (int essai = 0; essai < 60; essai++) {
            // De plus en plus loin du dos quand la place manque.
            double angle = Math.toRadians(joueur.getYRot() - 90 + (hasard.nextDouble() - 0.5) * (50 + essai * 4));
            double distance = 6 + hasard.nextDouble() * 5;
            BlockPos colonne = BlockPos.containing(joueur.getX() + Math.cos(angle) * distance, joueur.getY() + 3, joueur.getZ() + Math.sin(angle) * distance);
            for (int dy = 0; dy < 7; dy++) {
                BlockPos pos = colonne.below(dy);
                if (monde.isLoaded(pos) && placeLibre(monde, pos) && !(monde.isDay() && monde.canSeeSky(pos))) {
                    RodeurEntity rodeur = creature.type().create(monde);
                    if (rodeur != null && monde.addFreshEntity(creer(rodeur, joueur, pos, phase))) {
                        sursauter(joueur, rodeur);
                    }
                    return;
                }
            }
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

    static boolean estTorche(BlockState etat) {
        return etat.is(Blocks.TORCH) || etat.is(Blocks.WALL_TORCH);
    }

    private static void eteindreTorche(ServerLevel monde, ServerPlayer joueur) {
        if (Evenements.peutModifier(monde)) {
            Evenements.chercher(monde, joueur, 8, GestionPeur::estTorche).stream().findFirst().ifPresent(t -> eteindre(monde, t));
        }
    }

    /** Fait tomber une torche au sol, sans la détruire. */
    static void eteindre(ServerLevel monde, BlockPos torche) {
        if (monde.isLoaded(torche) && estTorche(monde.getBlockState(torche))) {
            monde.destroyBlock(torche, true);
            monde.playSound(null, torche, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.6F, 0.8F);
        }
    }

    /** Chasse toutes les créatures autour du joueur, sauf une éventuelle. */
    static void disperser(ServerPlayer joueur, RodeurEntity sauf) {
        for (RodeurEntity r : joueur.serverLevel().getEntitiesOfClass(RodeurEntity.class, joueur.getBoundingBox().inflate(80), e -> e != sauf && e.isAlive() && !(e instanceof NoyeeEntity))) {
            r.disparaitre();
        }
    }

    /** La Noyée ne compte pas : elle reste dans sa grotte. */
    static boolean dejaPresent(ServerPlayer joueur) {
        return !joueur.serverLevel().getEntitiesOfClass(RodeurEntity.class, joueur.getBoundingBox().inflate(80), e -> !(e instanceof NoyeeEntity)).isEmpty();
    }

    /** Épaisseur de neige à cet endroit : on se tient dessus, pas dedans. */
    static double neige(ServerLevel monde, BlockPos pos) {
        BlockState etat = monde.getBlockState(pos);
        return etat.is(Blocks.SNOW) ? Math.max(0, etat.getCollisionShape(monde, pos).max(Direction.Axis.Y)) : 0;
    }

    static boolean placeLibre(ServerLevel monde, BlockPos pos) {
        BlockPos sol = pos.below();
        return monde.getBlockState(sol).isFaceSturdy(monde, sol, Direction.UP)
                && monde.getFluidState(pos).isEmpty()
                && monde.noCollision(Guetteur.ENTITE.getSpawnAABB(pos.getX() + 0.5, pos.getY() + neige(monde, pos), pos.getZ() + 0.5)
                        .expandTowards(0, 0.8, 0));
    }

    /** Place une créature face au joueur, sans encore l'ajouter au monde. */
    static <T extends RodeurEntity> T creer(T rodeur, ServerPlayer joueur, BlockPos pos, int phase) {
        rodeur.definirPhase(phase);
        rodeur.moveTo(pos.getX() + 0.5, pos.getY() + neige(joueur.serverLevel(), pos), pos.getZ() + 0.5, 0, 0);
        rodeur.lookAt(joueur, 360, 360);
        rodeur.setYHeadRot(rodeur.getYRot());
        rodeur.setYBodyRot(rodeur.getYRot());
        return rodeur;
    }

    /** Invocation par commande : toujours capable d'attaquer. */
    static boolean invoquer(ServerPlayer joueur, Creature creature) {
        return faireApparaitre(joueur, creature, 12, 26, 7, Math.max(1, phase(joueur)));
    }

    /** Fait venir la créature attendue par l'histoire ; dans un village éclairé, elle ose la lumière. */
    static boolean envoyerAttendue(ServerPlayer joueur, Creature creature) {
        int phase = Math.max(1, phase(joueur));
        return faireApparaitre(joueur, creature, 14, 26, 7, phase) || faireApparaitre(joueur, creature, 10, 26, 15, phase);
    }

    private static boolean faireApparaitre(ServerPlayer joueur, Creature creature, int min, int max, int lumiereMax, int phase) {
        RodeurEntity rodeur = dejaPresent(joueur) ? null : placer(joueur, creature, min, max, lumiereMax, phase);
        if (rodeur != null) {
            sursauter(joueur, rodeur);
        }
        return rodeur != null;
    }

    /** Le visage de celui qui vient d'apparaître traverse l'écran, le temps d'un battement. */
    static void sursauter(ServerPlayer joueur, RodeurEntity rodeur) {
        if (Niveau.de(joueur.level()) == Niveau.FACILE && joueur.getRandom().nextBoolean()) {
            return;
        }
        Evenements.apres(8, () -> {
            if (rodeur.isAlive() && joueur.isAlive() && joueur.serverLevel().getGameRules().getBoolean(Guetteur.JUMPSCARES)
                    && ServerPlayNetworking.canSend(joueur, JumpscarePayload.TYPE)) {
                ServerPlayNetworking.send(joueur, new JumpscarePayload(rodeur.visage(), true));
            }
        });
    }

    /** Renvoie la créature ajoutée au monde, ou null si aucun endroit ne convient. */
    static RodeurEntity placer(ServerPlayer joueur, Creature creature, int min, int max, int lumiereMax, int phase) {
        ServerLevel monde = joueur.serverLevel();
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 60; essai++) {
            double angle = hasard.nextDouble() * Math.PI * 2;
            double distance = min + hasard.nextDouble() * (max - min);
            BlockPos colonne = BlockPos.containing(
                    joueur.getX() + Math.cos(angle) * distance, joueur.getY() + 6, joueur.getZ() + Math.sin(angle) * distance);
            if (!monde.isLoaded(colonne)) {
                continue;
            }
            for (int dy = 0; dy < 14; dy++) {
                BlockPos pos = colonne.below(dy);
                if (monde.getMaxLocalRawBrightness(pos) <= lumiereMax && placeLibre(monde, pos)) {
                    RodeurEntity rodeur = creature.type().create(monde);
                    return rodeur != null && monde.addFreshEntity(creer(rodeur, joueur, pos, phase)) ? rodeur : null;
                }
            }
        }
        return null;
    }
}
