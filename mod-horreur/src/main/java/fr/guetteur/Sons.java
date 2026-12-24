package fr.guetteur;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** Sons fabriqués par {@code outils/sons.py} et déclarés dans {@code sounds.json}. */
final class Sons {
    static final SoundEvent MUSIQUE_NOEL = son("musique_noel");
    static final SoundEvent RITUEL = son("rituel");
    static final SoundEvent CHAINES = son("chaines");
    static final SoundEvent GRELOTS = son("grelots");

    private Sons() {
    }

    static void initialiser() {
    }

    private static SoundEvent son(String nom) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, Guetteur.id(nom), SoundEvent.createVariableRangeEvent(Guetteur.id(nom)));
    }
}
