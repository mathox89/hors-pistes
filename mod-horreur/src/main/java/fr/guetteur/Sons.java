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
    /** Fabriquées par {@code outils/musiques.py}. */
    public static final SoundEvent[] MUSIQUES_JOUR = {AMBIANCE_JOUR, son("jour_neige"), son("jour_veillee"), son("jour_marche")};
    private static final SoundEvent NUIT_CHOEUR = son("nuit_choeur");
    private static final SoundEvent NUIT_PROFONDEURS = son("nuit_profondeurs");
    public static final SoundEvent[] MUSIQUES_NUIT = {son("nuit_berceuse"), NUIT_CHOEUR, AMBIANCE_NUIT, NUIT_PROFONDEURS};
    public static final SoundEvent[] MUSIQUES_GROTTE = {NUIT_PROFONDEURS, NUIT_CHOEUR};
    public static final SoundEvent[] MUSIQUES_POURSUITE = {son("poursuite")};
    public static final SoundEvent RITUEL = son("rituel");
    /** L'air de fête du quartier haut, une fois le village libéré. */
    public static final SoundEvent FETE = son("fete");
    public static final SoundEvent CHAINES = son("chaines");
    public static final SoundEvent GRELOTS = son("grelots");
    /** Le père Noël monstrueux : sa musique, son rire, son souffle et son cri. */
    public static final SoundEvent THEME_PERE_NOEL = Registry.register(BuiltInRegistries.SOUND_EVENT,
            Guetteur.id("theme_pere_noel"), SoundEvent.createFixedRangeEvent(Guetteur.id("theme_pere_noel"), 48));
    public static final SoundEvent RIRE_NOEL = son("rire_noel");
    public static final SoundEvent SOUFFLE_NOEL = son("souffle_noel");
    public static final SoundEvent HURLEMENT_NOEL = son("hurlement_noel");
    static final SoundEvent JOYEUX_NOEL = son("joyeux_noel");
    /** La même voix, étouffée par la distance et renvoyée par les arbres. */
    static final SoundEvent JOYEUX_NOEL_LOIN = son("joyeux_noel_loin");
    /** La Noyée : ses sanglots pleins d'eau, et le cri qu'elle pousse en entendant quelqu'un. */
    static final SoundEvent NOYEE = son("noyee");
    static final SoundEvent CRI_NOYEE = son("noyee_cri");
    /** Les autres voix : murmures, grognements, rires et cris. */
    static final SoundEvent MURMURE_GUETTEUR = son("guetteur_murmure");
    static final SoundEvent CRI_GUETTEUR = son("guetteur_cri");
    static final SoundEvent GROGNEMENT_KRAMPUS = son("krampus_grogne");
    static final SoundEvent CRI_KRAMPUS = son("krampus_cri");
    static final SoundEvent RIRE_LUTIN = son("lutin_rire");
    static final SoundEvent CRI_LUTIN = son("lutin_cri");
    static final SoundEvent RIRE_MERE = son("mere_rire");
    static final SoundEvent AIR_MERE = son("mere_fredonne");
    static final SoundEvent CRI_MERE = son("mere_cri");
    /** Un son par visage de {@link JumpscarePayload} : le choc tombe une demi-seconde après le début. */
    public static final SoundEvent[] SURSAUTS = {son("sursaut0"), son("sursaut1"), son("sursaut2"), son("sursaut3"), son("sursaut4"), son("sursaut5")};
    public static final SoundEvent SURSAUT_BREF = son("sursaut_bref");
    /** Souffle court, cœur emballé et oreilles qui sifflent, le temps d'une crise de panique. */
    /** Un par écran de mort. */
    public static final SoundEvent[] MORTS = {son("mort_visage"), son("mort_gel"), son("mort_tombe"), son("mort_liste"), son("mort_camera")};
    public static final SoundEvent PANIQUE = son("panique");
    /** Ce qu'on entend au loin dans la montagne. */
    public static final SoundEvent VENT = son("montagne_vent");
    static final SoundEvent[] MONTAGNE = {VENT, son("montagne_hurlement"), son("montagne_avalanche"),
            son("montagne_trompe"), son("montagne_comptine")};

    private Sons() {
    }

    static void initialiser() {
    }

    private static SoundEvent son(String nom) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, Guetteur.id(nom), SoundEvent.createVariableRangeEvent(Guetteur.id(nom)));
    }
}
