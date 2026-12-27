package fr.guetteur.client;

import fr.guetteur.Meteo;
import fr.guetteur.Sons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;

/** Le temps qu'il fait chez le joueur : les changements arrivent doucement, les éclairs non. */
public final class Temps {
    private static Meteo meteo;
    private static boolean aurorePrevue;
    private static ClientLevel monde;
    private static float nuages;
    private static float nuagesAvant;
    private static float aurore;
    private static float auroreAvant;
    private static float eclair;
    private static float eclairAvant;
    private static int prochainEclair = 100;
    private static int tonnerre = -1;
    private static int prochainVent;

    private Temps() {
    }

    static void recevoir(Meteo.Bulletin bulletin) {
        meteo = Meteo.values()[Mth.clamp(bulletin.temps(), 0, Meteo.values().length - 1)];
        aurorePrevue = bulletin.aurore();
    }

    static void oublier() {
        meteo = null;
        aurorePrevue = false;
    }

    /** De la pluie, même dans un pays froid où le jeu ferait tomber de la neige. */
    public static boolean pluie() {
        return meteo == Meteo.PLUIE || meteo == Meteo.ORAGE;
    }

    /** De combien la neige et la pluie penchent, par bourrasques. */
    public static float vent(float delta) {
        if (monde == null) {
            return 0;
        }
        float t = (monde.getGameTime() % 72000 + delta) / 20F;
        float souffle = 0.75F + 0.2F * Mth.sin(t * 0.7F) + 0.15F * Mth.sin(t * 1.9F + 1);
        return souffle * (meteo == Meteo.TEMPETE ? 0.75F : meteo == Meteo.ORAGE ? 0.22F : 0.07F);
    }

    /** Part du ciel couverte, de 0 à 1. */
    static float nuages(float delta) {
        return Mth.lerp(delta, nuagesAvant, nuages);
    }

    static float aurore(float delta) {
        // Elle attend la nuit noire et s'efface avant l'aube.
        float nuit = monde == null ? 0 : Mth.clamp((-Mth.cos(monde.getSunAngle(delta)) - 0.22F) * 4, 0, 1);
        return Mth.lerp(delta, auroreAvant, aurore) * nuit;
    }

    static float eclair(float delta) {
        return Mth.lerp(delta, eclairAvant, eclair);
    }

    private static float nuagesVoulus(Minecraft client) {
        if (client.screen instanceof EpilogueScreen) {
            return 0.15F + 0.8F * monde.getRainLevel(1);
        }
        float voulus = meteo == null ? 0.25F : switch (meteo) {
            case SOLEIL -> 0.2F;
            case NUAGES -> 0.62F;
            case NEIGE, BROUILLARD -> 0.9F;
            case PLUIE, ORAGE, TEMPETE -> 1F;
        };
        // La commande /weather du jeu compte aussi.
        return Math.max(voulus, 0.9F * monde.getRainLevel(1));
    }

    static void tick(Minecraft client) {
        boolean arrivee = client.level != monde;
        monde = client.level;
        if (monde == null || client.player == null) {
            return;
        }
        nuagesAvant = nuages;
        nuages = arrivee ? nuagesVoulus(client) : Mth.approach(nuages, nuagesVoulus(client), 0.004F);
        auroreAvant = aurore;
        aurore = Mth.approach(aurore, aurorePrevue ? 1 : 0, 0.005F);

        float dehors = monde.getBrightness(LightLayer.SKY, BlockPos.containing(client.player.getEyePosition())) / 15F;
        eclairAvant = eclair;
        eclair *= 0.66F;
        if (meteo == Meteo.ORAGE && --prochainEclair <= 0) {
            // Souvent deux coups rapprochés, puis une longue attente.
            eclair = 0.6F + 0.4F * monde.random.nextFloat();
            prochainEclair = monde.random.nextInt(3) == 0 ? 4 + monde.random.nextInt(5) : 90 + monde.random.nextInt(210);
            if (tonnerre < 0) {
                tonnerre = 15 + monde.random.nextInt(50);
            }
        }
        if (meteo == Meteo.TEMPETE && dehors > 0 && --prochainVent <= 0) {
            // Chaque bourrasque dure neuf secondes : elles se recouvrent.
            prochainVent = 130;
            monde.playLocalSound(client.player.getX(), client.player.getY() + 8, client.player.getZ(), Sons.VENT, SoundSource.WEATHER, 0.9F * dehors,
                    0.85F + 0.3F * monde.random.nextFloat(), false);
        }
        if (tonnerre >= 0 && tonnerre-- == 0) {
            monde.playLocalSound(client.player.getX(), client.player.getY() + 30, client.player.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER,
                    SoundSource.WEATHER, 5F, 0.6F + 0.25F * monde.random.nextFloat(), false);
        }
    }
}
