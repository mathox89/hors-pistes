package fr.guetteur.client;

import fr.guetteur.KrampusEntity;
import fr.guetteur.PereNoelEntity;
import fr.guetteur.RodeurEntity;
import fr.guetteur.Sons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** Musique de fond de la partie : un air le jour, un autre la nuit. Elle s'efface devant celle des créatures. */
public final class Ambiance extends AbstractTickableSoundInstance {
    /** Fondu de quatre secondes. */
    private static final float PAS = 1 / 80F;
    private static final int DELAI_REPRISE = 100;

    private static Ambiance enCours;
    private static boolean creatureProche;
    private static int attente;
    private static final long DUREE_FETE = 35_000;
    private static boolean ecoute;
    private static long finFete;

    private final boolean nuit;
    private float niveau;

    private Ambiance(SoundEvent son, boolean nuit) {
        super(son, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
        this.nuit = nuit;
        this.looping = true;
        this.relative = true;
        this.attenuation = Attenuation.NONE;
        this.volume = 0;
    }

    /** Vrai pendant une partie : la musique ordinaire du jeu se tait alors. */
    public static boolean active() {
        return Minecraft.getInstance().level != null;
    }

    static void tickClient(Minecraft client) {
        if (!ecoute) {
            ecoute = true;
            // L'air de fête du village prend le pas sur la musique de fond.
            client.getSoundManager().addListener((son, sons, portee) -> {
                if (son.getLocation().equals(Sons.FETE.getLocation())) {
                    finFete = System.currentTimeMillis() + DUREE_FETE;
                }
            });
        }
        if (client.level == null) {
            if (enCours != null) {
                client.getSoundManager().stop(enCours);
                enCours = null;
            }
            attente = 0;
            return;
        }
        if (client.player != null && client.level.getGameTime() % 10 == 0) {
            // Le père Noël et Krampus arrivent avec leur propre boîte à musique ; en chasse, toutes font taire l'air.
            creatureProche = !client.level.getEntitiesOfClass(RodeurEntity.class, client.player.getBoundingBox().inflate(48),
                    r -> r instanceof PereNoelEntity || r instanceof KrampusEntity || r.enChasse()).isEmpty();
        }
        if (enCours != null && (enCours.isStopped() || !client.getSoundManager().isActive(enCours))) {
            enCours = null;
        }
        // Le curseur « Musique » à zéro arrête le son : on réessaie de temps en temps.
        if (enCours == null && --attente <= 0) {
            attente = DELAI_REPRISE;
            boolean nuit = nuit(client);
            enCours = new Ambiance(nuit ? Sons.AMBIANCE_NUIT : Sons.AMBIANCE_JOUR, nuit);
            client.getMusicManager().stopPlaying();
            client.getSoundManager().play(enCours);
        }
    }

    private static boolean nuit(Minecraft client) {
        long heure = client.level.getDayTime() % 24000;
        return heure >= 12800 && heure < 23200;
    }

    @Override
    public void tick() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            stop();
            return;
        }
        boolean changer = nuit(client) != this.nuit;
        boolean muet = changer || creatureProche || Panique.active() || Carte.rituel() || client.screen instanceof CinematiqueScreen
                || client.screen instanceof EpilogueScreen || System.currentTimeMillis() < finFete;
        this.niveau = Mth.approach(this.niveau, muet ? 0 : 1, PAS);
        this.volume = this.niveau;
        if (changer && this.niveau == 0) {
            attente = 0;
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
