package fr.guetteur.client;

import fr.guetteur.KrampusEntity;
import fr.guetteur.PereNoelEntity;
import fr.guetteur.RodeurEntity;
import fr.guetteur.Sons;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;

/** Musique de fond de la partie : plusieurs airs pour le jour, la nuit et les grottes, un autre quand on est chassé. */
public final class Ambiance extends AbstractTickableSoundInstance {
    private enum Moment {
        // Fondus de quatre secondes ; la poursuite, elle, arrive d'un coup.
        JOUR(Sons.MUSIQUES_JOUR, 1 / 80F), NUIT(Sons.MUSIQUES_NUIT, 1 / 80F), GROTTE(Sons.MUSIQUES_GROTTE, 1 / 80F),
        POURSUITE(Sons.MUSIQUES_POURSUITE, 1 / 12F);

        private final SoundEvent[] airs;
        private final float entree;

        Moment(SoundEvent[] airs, float entree) {
            this.airs = airs;
            this.entree = entree;
        }
    }

    private static final int DELAI_REPRISE = 100;
    private static final float PAS_SORTIE = 1 / 80F;
    private static final float PAS_COUPURE = 1 / 16F;
    /** La poursuite tient encore cinq secondes après la dernière chasse vue, la grotte trois après la sortie. */
    private static final int TENUE_POURSUITE = 100;
    private static final int TENUE_GROTTE = 60;
    /** Épaisseur de terrain, en blocs, au-dessus de la tête pour se croire sous terre : plus que n'importe quel toit. */
    private static final int PLAFOND = 5;
    private static final long DUREE_FETE = 35_000;

    private static Ambiance enCours;
    /** Le dernier air joué, à ne pas rejouer aussitôt. */
    private static SoundEvent dernier;
    private static boolean themeProche;
    private static int poursuite;
    private static int grotte;
    private static int attente;
    private static boolean ecoute;
    private static long finFete;

    private final Moment moment;
    private float niveau;

    private Ambiance(SoundEvent son, Moment moment) {
        super(son, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
        this.moment = moment;
        this.looping = moment == Moment.POURSUITE;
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
            poursuite = 0;
            grotte = 0;
            return;
        }
        if (client.isPaused()) {
            return;
        }
        poursuite = Math.max(0, poursuite - 1);
        grotte = Math.max(0, grotte - 1);
        if (client.player != null && client.level.getGameTime() % 10 == 0) {
            observer(client);
        }
        if (enCours != null && (enCours.isStopped() || !client.getSoundManager().isActive(enCours))) {
            // Un silence entre deux airs, sauf quand le moment vient de changer.
            attente = enCours.moment == moment(client) ? DELAI_REPRISE + client.level.random.nextInt(DELAI_REPRISE) : 0;
            enCours = null;
        }
        if (poursuite > 0) {
            attente = 0;
        }
        // Le curseur « Musique » à zéro arrête le son : on réessaie de temps en temps.
        if (enCours == null && --attente <= 0) {
            attente = DELAI_REPRISE;
            Moment moment = moment(client);
            SoundEvent air;
            do {
                air = moment.airs[client.level.random.nextInt(moment.airs.length)];
            } while (moment.airs.length > 1 && air == dernier);
            dernier = air;
            enCours = new Ambiance(air, moment);
            client.getMusicManager().stopPlaying();
            client.getSoundManager().play(enCours);
        }
    }

    private static void observer(Minecraft client) {
        List<RodeurEntity> proches = client.level.getEntitiesOfClass(RodeurEntity.class, client.player.getBoundingBox().inflate(48));
        // Le père Noël et Krampus arrivent avec leur propre boîte à musique.
        themeProche = proches.stream().anyMatch(r -> r instanceof PereNoelEntity || r instanceof KrampusEntity);
        if (proches.stream().anyMatch(RodeurEntity::enChasse)) {
            poursuite = TENUE_POURSUITE;
        }
        if (sousTerre(client)) {
            grotte = TENUE_GROTTE;
        }
    }

    private static boolean sousTerre(Minecraft client) {
        BlockPos tete = BlockPos.containing(client.player.getEyePosition());
        int surface = client.level.getHeight(Heightmap.Types.MOTION_BLOCKING, tete.getX(), tete.getZ());
        int plein = 0;
        BlockPos.MutableBlockPos pos = tete.mutable();
        for (int y = tete.getY() + 1; y < surface && plein < PLAFOND; y++) {
            if (!client.level.getBlockState(pos.setY(y)).isAir()) {
                plein++;
            }
        }
        return plein >= PLAFOND;
    }

    private static Moment moment(Minecraft client) {
        if (poursuite > 0) {
            return Moment.POURSUITE;
        }
        if (grotte > 0) {
            return Moment.GROTTE;
        }
        long heure = client.level.getDayTime() % 24000;
        return heure >= 12800 && heure < 23200 ? Moment.NUIT : Moment.JOUR;
    }

    @Override
    public void tick() {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) {
            stop();
            return;
        }
        Moment voulu = moment(client);
        boolean changer = voulu != this.moment;
        boolean muet = changer || themeProche || Panique.active() || Carte.rituel() || client.screen instanceof CinematiqueScreen
                || client.screen instanceof EpilogueScreen || System.currentTimeMillis() < finFete;
        this.niveau = Mth.approach(this.niveau, muet ? 0 : 1, !muet ? this.moment.entree : voulu == Moment.POURSUITE ? PAS_COUPURE : PAS_SORTIE);
        this.volume = this.niveau;
        if (changer && this.niveau == 0) {
            stop();
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }
}
