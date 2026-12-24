package fr.guetteur;

import java.util.function.Supplier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;

/** Les créatures qui peuvent venir chercher un joueur, avec leur poids dans le tirage. */
enum Creature {
    GUETTEUR(() -> Guetteur.ENTITE, 40),
    PERE_NOEL(() -> Guetteur.PERE_NOEL, 20),
    KRAMPUS(() -> Guetteur.KRAMPUS, 20),
    LUTIN(() -> Guetteur.LUTIN_HORREUR, 12),
    MERE_NOEL(() -> Guetteur.MERE_NOEL_HORREUR, 8);

    private final Supplier<EntityType<? extends RodeurEntity>> type;
    private final int poids;

    Creature(Supplier<EntityType<? extends RodeurEntity>> type, int poids) {
        this.type = type;
        this.poids = poids;
    }

    EntityType<? extends RodeurEntity> type() {
        return this.type.get();
    }

    /** En phase 0, seul le Guetteur se montre. */
    static Creature auHasard(RandomSource hasard, int phase, boolean noel) {
        if (phase == 0 || !noel) {
            return GUETTEUR;
        }
        int tirage = hasard.nextInt(100);
        for (Creature c : values()) {
            tirage -= c.poids;
            if (tirage < 0) {
                return c;
            }
        }
        return GUETTEUR;
    }
}
