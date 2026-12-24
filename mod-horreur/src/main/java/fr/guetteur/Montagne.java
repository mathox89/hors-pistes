package fr.guetteur;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Les bruits de la montagne, et le début de la partie : perdu sur un lac gelé, dans le brouillard, il faut trouver le village. */
final class Montagne {
    /** Secondes de silence garanties entre deux bruits, puis durée moyenne d'attente en plus. */
    private static final int SILENCE = 45;
    private static final int ATTENTE = 50;
    /** On est arrivé dès qu'on passe la porte sud. */
    private static final double RAYON_VILLAGE = 70;

    private static final Map<UUID, Integer> SILENCES = new HashMap<>();
    /** Secondes passées à chercher le village. */
    private static final Map<UUID, Integer> EN_ROUTE = new HashMap<>();

    private static final Map<UUID, Integer> CORTEGES = new HashMap<>();
    private static final Set<UUID> CROISES = new HashSet<>();

    private Montagne() {
    }

    static void oublier(ServerPlayer joueur) {
        SILENCES.remove(joueur.getUUID());
        EN_ROUTE.remove(joueur.getUUID());
        CORTEGES.remove(joueur.getUUID());
        CROISES.remove(joueur.getUUID());
        Grotte.oublier(joueur);
    }

    // ------------------------------------------------------------ Bruits

    /** De temps en temps, quelque part dans la neige. Rien sous terre ni au chaud d'un autre climat. */
    static void bruits(ServerLevel monde, ServerPlayer joueur) {
        int silence = SILENCES.merge(joueur.getUUID(), -1, Integer::sum);
        if (silence > 0 || joueur.getRandom().nextInt(ATTENTE) != 0 || monde.dimension() != Level.OVERWORLD
                || !monde.getBiome(joueur.blockPosition()).value().coldEnoughToSnow(joueur.blockPosition())
                || joueur.getY() < monde.getSeaLevel() - 12) {
            return;
        }
        SILENCES.put(joueur.getUUID(), SILENCE);
        jouer(joueur, joueur.getRandom().nextInt(Sons.MONTAGNE.length));
    }

    static void jouer(ServerPlayer joueur, int numero) {
        RandomSource hasard = joueur.getRandom();
        Vec3 source = joueur.position().add(Vec3.directionFromRotation(-15, hasard.nextFloat() * 360).scale(12));
        GestionPeur.son(joueur, Sons.MONTAGNE[numero], source, 2F, 0.92F + hasard.nextFloat() * 0.14F);
    }

    // ------------------------------------------------------------ Cortège

    /** Secondes avant le premier cortège quand on cherche le village, puis entre deux cortèges. */
    private static final int PREMIER_CORTEGE = 25;
    private static final int ENTRE_CORTEGES = 80;

    /** De temps en temps, le père Noël et deux lutins traversent la forêt. */
    static void guetterCortege(ServerLevel monde, ServerPlayer joueur, boolean recherche) {
        int attente = CORTEGES.computeIfAbsent(joueur.getUUID(), u -> recherche ? PREMIER_CORTEGE : ENTRE_CORTEGES) - 1;
        CORTEGES.put(joueur.getUUID(), attente);
        // La première fois, presque aussitôt ; ensuite, au hasard.
        boolean premier = recherche && !CROISES.contains(joueur.getUUID());
        if (attente <= 0 && enForet(monde, joueur) && joueur.getRandom().nextInt(premier ? 3 : recherche ? 35 : 120) == 0 && cortege(monde, joueur)) {
            CORTEGES.put(joueur.getUUID(), ENTRE_CORTEGES);
            CROISES.add(joueur.getUUID());
        }
    }

    private static boolean enForet(ServerLevel monde, ServerPlayer joueur) {
        BlockPos pos = joueur.blockPosition();
        return monde.dimension() == Level.OVERWORLD && monde.canSeeSky(pos) && monde.getBiome(pos).value().coldEnoughToSnow(pos)
                && !(Route.montagne(monde) && Math.hypot(joueur.getX(), joueur.getZ()) < RAYON_VILLAGE);
    }

    /** Ils passent devant le joueur, de gauche à droite ou l'inverse, à une vingtaine de blocs. */
    static boolean cortege(ServerLevel monde, ServerPlayer joueur) {
        if (GestionPeur.dejaPresent(joueur) || !monde.getGameRules().getBoolean(Guetteur.NOEL)) {
            return false;
        }
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 40; essai++) {
            int cote = hasard.nextBoolean() ? 1 : -1;
            float lacet = joueur.getYRot() + hasard.nextInt(50) - 25;
            Vec3 depart = joueur.position().add(Vec3.directionFromRotation(0, lacet + 42 * cote).scale(17 + hasard.nextInt(6)));
            Vec3 arrivee = joueur.position().add(Vec3.directionFromRotation(0, lacet - 42 * cote).scale(17));
            Vec3 cap = arrivee.subtract(depart).multiply(1, 0, 1).normalize();
            RodeurEntity pere = marcheur(monde, joueur, Guetteur.PERE_NOEL, depart, cap);
            if (pere == null) {
                continue;
            }
            pere.defiler(cap, null, 0);
            monde.addFreshEntity(pere);
            for (int i = 1; i <= 2; i++) {
                RodeurEntity lutin = marcheur(monde, joueur, Guetteur.LUTIN_HORREUR, depart.subtract(cap.scale(2.2 * i)), cap);
                if (lutin == null) {
                    lutin = marcheur(monde, joueur, Guetteur.LUTIN_HORREUR, depart, cap);
                }
                if (lutin != null) {
                    lutin.defiler(cap, pere, 2.2 * i);
                    monde.addFreshEntity(lutin);
                }
            }
            return true;
        }
        return false;
    }

    private static RodeurEntity marcheur(ServerLevel monde, ServerPlayer joueur, EntityType<? extends RodeurEntity> type, Vec3 lieu, Vec3 cap) {
        BlockPos colonne = BlockPos.containing(lieu);
        if (!monde.isLoaded(colonne)) {
            return null;
        }
        BlockPos pos = monde.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, colonne);
        RodeurEntity m = Math.abs(pos.getY() - joueur.getY()) > 9 || !GestionPeur.placeLibre(monde, pos) ? null : type.create(monde);
        if (m != null) {
            GestionPeur.creer(m, joueur, pos, 0);
            float lacet = (float) Math.toDegrees(Math.atan2(-cap.x, cap.z));
            m.setYRot(lacet);
            m.setYHeadRot(lacet);
            m.setYBodyRot(lacet);
        }
        return m;
    }

    // ------------------------------------------------------------ Arrivée

    /** Vrai tant que le joueur n'a pas encore trouvé le village. */
    static boolean chercheVillage(ServerPlayer joueur) {
        ServerLevel monde = joueur.serverLevel();
        return Histoire.chapitre(joueur) == Histoire.DEBUT && Histoire.active(joueur) && monde.dimension() == Level.OVERWORLD
                && Route.montagne(monde) && Math.hypot(joueur.getX(), joueur.getZ()) > RAYON_VILLAGE;
    }

    /** Virage suivant de la route, puis le village. */
    static BlockPos versVillage(ServerPlayer joueur) {
        return Route.guide(joueur, new BlockPos(0, joueur.getBlockY(), -23));
    }

    static void chercher(ServerLevel monde, ServerPlayer joueur) {
        int secondes = EN_ROUTE.merge(joueur.getUUID(), 1, Integer::sum);
        // La cloche du village, étouffée par la neige, donne la direction.
        if (secondes % 20 == 8) {
            Vec3 direction = Vec3.atCenterOf(versVillage(joueur)).subtract(joueur.position()).multiply(1, 0, 1).normalize();
            GestionPeur.son(joueur, SoundEvents.BELL_BLOCK, joueur.position().add(direction.scale(14)), 1.2F, 0.55F);
        }
        if (secondes == 30) {
            jouer(joueur, 3);
        }
        if (secondes > 45 && joueur.getRandom().nextInt(40) == 0) {
            Evenements.SILHOUETTE.lancer(monde, joueur);
        }
    }

    /** Appelée au début de l'histoire : salue celui qui vient d'atteindre le village. */
    static void arriver(ServerPlayer joueur) {
        if (EN_ROUTE.remove(joueur.getUUID()) == null) {
            return;
        }
        // Le journal attend que le joueur ait vu où il est.
        joueur.setAttached(Guetteur.TENSION, 0);
        Histoire.titre(joueur, Component.translatable("histoire.guetteur.arrivee.titre").withStyle(ChatFormatting.RED),
                Component.translatable("histoire.guetteur.arrivee.sous_titre").withStyle(ChatFormatting.GRAY));
        joueur.sendSystemMessage(Component.translatable("histoire.guetteur.arrivee.recit").withStyle(ChatFormatting.GOLD));
        GestionPeur.son(joueur, SoundEvents.BELL_BLOCK, joueur.position(), 2F, 0.6F);
        GestionPeur.son(joueur, Sons.GRELOTS, joueur.position(), 1F, 0.7F);
    }
}
