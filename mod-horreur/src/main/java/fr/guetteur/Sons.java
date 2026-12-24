package fr.guetteur;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Sons fabriqués par {@code outils/sons.py} et déclarés dans {@code sounds.json}. */
public final class Sons {
    public static final SoundEvent MUSIQUE_NOEL = Registry.register(BuiltInRegistries.SOUND_EVENT,
            // Portée fixe : on l'entend venir de loin, même à faible volume (réglé dans sounds.json).
            Guetteur.id("musique_noel"), SoundEvent.createFixedRangeEvent(Guetteur.id("musique_noel"), 48));
    /** Musiques de fond pendant la partie, choisies par le client. */
    public static final SoundEvent AMBIANCE_JOUR = son("ambiance_jour");
    public static final SoundEvent AMBIANCE_NUIT = son("ambiance_nuit");
    public static final SoundEvent RITUEL = son("rituel");
    public static final SoundEvent CHAINES = son("chaines");
    public static final SoundEvent GRELOTS = son("grelots");

    private Sons() {
    }

    static void initialiser() {
    }

    private static SoundEvent son(String nom) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, Guetteur.id(nom), SoundEvent.createVariableRangeEvent(Guetteur.id(nom)));
    }
}
