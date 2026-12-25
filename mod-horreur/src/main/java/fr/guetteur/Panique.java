package fr.guetteur;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** À 100 de peur, le joueur craque : dix secondes de panique, puis un vrai monstre dans son dos, et la peur retombe à moitié. */
final class Panique {
    private static final int SECONDES = 10;
    private static final int PEUR_APRES = 50;
    /** Secondes de répit après une crise : la peur ne remonte alors pas au-delà de {@link #PLAFOND}. */
    private static final int REPIT = 150;
    static final int PLAFOND = 95;

    /** Secondes de crise restantes, puis celles de répit. */
    private static final Map<UUID, Integer> CRISES = new HashMap<>();
    private static final Map<UUID, Integer> REPITS = new HashMap<>();

    private Panique() {
    }

    static boolean enCrise(ServerPlayer joueur) {
        return CRISES.containsKey(joueur.getUUID());
    }

    static boolean enRepit(ServerPlayer joueur) {
        return REPITS.containsKey(joueur.getUUID());
    }

    /**
     * Une passe par seconde.
     *
     * @param danger faux là où rien ne doit attaquer : la crise se termine alors sans monstre
     * @return vrai tant que la crise dure
     */
    static boolean chaqueSeconde(ServerLevel monde, ServerPlayer joueur, boolean danger) {
        UUID id = joueur.getUUID();
        REPITS.computeIfPresent(id, (cle, reste) -> reste > 1 ? reste - 1 : null);
        Integer reste = CRISES.get(id);
        if (reste == null) {
            if (GestionPeur.lire(joueur) < 100) {
                return false;
            }
            CRISES.put(id, SECONDES);
            envoyer(joueur, SECONDES * 20);
            joueur.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SECONDES * 20, 0, false, false, false));
            return true;
        }
        if (reste > 1) {
            CRISES.put(id, reste - 1);
            return true;
        }
        CRISES.remove(id);
        soulager(monde, joueur);
        if (danger) {
            GestionPeur.surgirDerriere(joueur);
        }
        return false;
    }

    private static void soulager(ServerLevel monde, ServerPlayer joueur) {
        REPITS.put(joueur.getUUID(), Math.round(REPIT * Niveau.de(monde).rarete));
        GestionPeur.definir(joueur, Math.min(PEUR_APRES, GestionPeur.lire(joueur)));
    }

    /** Coupe court à la crise, sans monstre : le joueur s'est calmé, ou il n'est plus en état d'avoir peur. */
    static void arreter(ServerPlayer joueur) {
        if (CRISES.remove(joueur.getUUID()) != null) {
            envoyer(joueur, 0);
            joueur.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
            soulager(joueur.serverLevel(), joueur);
        }
    }

    static void oublier(ServerPlayer joueur) {
        CRISES.remove(joueur.getUUID());
        REPITS.remove(joueur.getUUID());
    }

    /** La commande de test doit pouvoir déclencher une crise à tout moment. */
    static void sansRepit(ServerPlayer joueur) {
        REPITS.remove(joueur.getUUID());
    }

    private static void envoyer(ServerPlayer joueur, int duree) {
        if (ServerPlayNetworking.canSend(joueur, PaniquePayload.TYPE)) {
            ServerPlayNetworking.send(joueur, new PaniquePayload(duree, joueur.serverLevel().getGameRules().getBoolean(Guetteur.NOEL)));
        }
    }
}
