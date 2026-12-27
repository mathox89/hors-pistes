package fr.guetteur;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/**
 * Le temps qu'il fait. Tout est tiré de la graine du monde et du numéro du jour : on connaît donc déjà le lendemain,
 * et une nuit entre deux beaux jours peut avoir son aurore boréale.
 */
public enum Meteo {
    SOLEIL(false, GestionPeur.BRUME_ABSENTE), NUAGES(false, GestionPeur.BRUME_ABSENTE), NEIGE(true, GestionPeur.BRUME_LEGERE),
    PLUIE(true, GestionPeur.BRUME_LEGERE), ORAGE(true, GestionPeur.BRUME_LEGERE), TEMPETE(true, GestionPeur.BRUME_EPAISSE),
    BROUILLARD(false, GestionPeur.BRUME_EPAISSE);

    /** Le temps change au petit matin, à cette heure de la veille. */
    private static final int AUBE = 22800;
    /** Chaque semaine de cinq jours a deux beaux jours de suite, donc au moins une aurore. */
    private static final int SEMAINE = 5;
    private static final int LONGTEMPS = 20 * 60 * 60 * 24;

    public final boolean precipitations;
    final int brume;

    /** Réglés par commande ; null pour laisser faire le calendrier. */
    static Meteo forcee;
    static Boolean auroreForcee;
    private static Meteo appliquee;

    Meteo(boolean precipitations, int brume) {
        this.precipitations = precipitations;
        this.brume = brume;
    }

    /** @param temps numéro de {@link Meteo} */
    public record Bulletin(int temps, boolean aurore) implements CustomPacketPayload {
        public static final Type<Bulletin> TYPE = new Type<>(Guetteur.id("meteo"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Bulletin> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Bulletin::temps, ByteBufCodecs.BOOL, Bulletin::aurore, Bulletin::new);

        @Override
        public Type<Bulletin> type() {
            return TYPE;
        }
    }

    static void initialiser() {
        ServerLifecycleEvents.SERVER_STARTED.register(serveur -> {
            forcee = null;
            auroreForcee = null;
            appliquee = null;
        });
    }

    static boolean active(ServerLevel monde) {
        return monde.dimension() == Level.OVERWORLD && monde.getGameRules().getBoolean(Guetteur.METEO);
    }

    private static long jour(ServerLevel monde) {
        return Math.floorDiv(monde.getDayTime() + 24000 - AUBE, 24000L);
    }

    /** Le temps prévu pour un jour donné. */
    static Meteo prevue(long graine, long jour) {
        long semaine = Math.floorDiv(jour, SEMAINE);
        Random hasard = new Random(graine * 31 + semaine * 7919);
        hasard.nextInt();
        List<Meteo> reste = new ArrayList<>(List.of(NEIGE, hasard.nextBoolean() ? PLUIE : ORAGE,
                List.of(NUAGES, TEMPETE, BROUILLARD).get(hasard.nextInt(3))));
        Collections.shuffle(reste, hasard);
        int beau = hasard.nextInt(SEMAINE - 1);
        int rang = (int) Math.floorMod(jour, (long) SEMAINE);
        if (rang == beau || rang == beau + 1) {
            return SOLEIL;
        }
        return reste.get(rang < beau ? rang : rang - 2);
    }

    static Meteo actuelle(ServerLevel monde) {
        return forcee != null ? forcee : prevue(monde.getSeed(), jour(monde));
    }

    /** Beau aujourd'hui et beau demain : cette nuit, le ciel s'allume. */
    static boolean aurore(ServerLevel monde) {
        if (auroreForcee != null) {
            return auroreForcee;
        }
        return forcee == null && actuelle(monde) == SOLEIL && prevue(monde.getSeed(), jour(monde) + 1) == SOLEIL;
    }

    static void tick(ServerLevel monde) {
        if (monde.getGameTime() % 20 != 0 || !active(monde)) {
            return;
        }
        Meteo voulue = actuelle(monde);
        if (voulue != appliquee) {
            // Seulement au changement de temps : la commande /weather du jeu garde ainsi son effet.
            appliquee = voulue;
            monde.setWeatherParameters(voulue.precipitations ? 0 : LONGTEMPS, voulue.precipitations ? LONGTEMPS : 0, voulue.precipitations, false);
        }
        Bulletin bulletin = new Bulletin(voulue.ordinal(), aurore(monde));
        for (ServerPlayer joueur : monde.players()) {
            if (ServerPlayNetworking.canSend(joueur, Bulletin.TYPE)) {
                ServerPlayNetworking.send(joueur, bulletin);
            }
        }
    }
}
