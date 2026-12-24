package fr.montagnenoel;

/**
 * Forme du terrain. Le mont du village est centré sur (0, 0) ; une vallée l'entoure, puis des chaînes de
 * montagnes à l'infini. Tout est une pure fonction de (x, z).
 */
final class Relief {
    static final int NIVEAU_LACS = 74;
    /** Bloc de sol du village : on marche à SOL_VILLAGE + 1. */
    static final int SOL_VILLAGE = 211;
    static final double RAYON_PLATEAU = 66;
    private static final double PIED = 440;
    private static final double ROUTE_DEBUT = 66;
    private static final double ROUTE_FIN = 350;

    /** Terrasse de la fabrique, accolée au village par l'ouest. */
    static final int TERRASSE_X = -94;
    static final int TERRASSE_Z = 2;
    private static final double RAYON_TERRASSE = 46;

    private Relief() {
    }

    /**
     * Distance au centre du village, comme si la terrasse en faisait partie : moins de {@link #RAYON_PLATEAU}
     * signifie qu'on est sur l'un ou l'autre. Les flancs du mont s'en déduisent, puis tout redevient circulaire.
     */
    static double rayon(double x, double z) {
        double r = Math.sqrt(x * x + z * z);
        double d = Math.hypot(x - TERRASSE_X, z - TERRASSE_Z);
        double avecTerrasse = Math.min(r, d + RAYON_PLATEAU - RAYON_TERRASSE);
        return avecTerrasse + (r - avecTerrasse) * Bruit.rampe(60, 150, d);
    }

    /** Altitude réelle du sol ; la partie décimale devient l'épaisseur de la neige. */
    static double hauteur(double x, double z) {
        double r = rayon(x, z);
        if (r < RAYON_PLATEAU - 8) {
            return plateau(x, z);
        }
        // Déformation du domaine : évite les formes trop rondes.
        double dx = Bruit.fractal(11, x / 170, z / 170, 3) * 42;
        double dz = Bruit.fractal(23, x / 170, z / 170, 3) * 42;

        double mont = profil(r + Bruit.fractal(31, x / 90, z / 90, 3) * 46 * Bruit.rampe(70, 150, r));
        double flancs = Bruit.rampe(76, 160, r) * (1 - Bruit.rampe(330, PIED + 60, r));
        mont += (Bruit.cretes(41, (x + dx) / 150, (z + dz) / 150, 5) - 0.55) * 62 * flancs;

        // Une crête rocheuse domine le village au nord et l'abrite du vent.
        double crete = Math.exp(-(Math.pow((x + 15 + dx * 0.4) / 95, 2) + Math.pow((z + 128 + dz * 0.3) / 42, 2)));
        mont += crete * (38 + 62 * Bruit.cretes(47, (x + dx) / 85, (z + dz) / 85, 5)) * Bruit.rampe(66, 100, r);

        double chaine = 0;
        double lointain = Bruit.rampe(400, 820, r);
        if (lointain > 0) {
            double massif = 0.5 + 0.5 * Bruit.rampe(-0.32, 0.3, Bruit.fractal(53, x / 800, z / 800, 2));
            double cretes = Bruit.cretes(61, (x + dx) / 520, (z + dz) / 520, 7);
            chaine = Math.pow(Math.max(0, cretes - 0.12), 1.25) * 325 * massif * lointain;
        }
        double h = mont + chaine + Bruit.fractal(71, x / 60, z / 60, 4) * 7 * Bruit.rampe(70, 130, r)
                - 10 * Bruit.rampe(330, 480, r);
        // Plafond adouci : les plus hauts sommets restent sous la limite du monde.
        if (h > 260) {
            h = 260 + 44 * (1 - Math.exp(-(h - 260) / 44));
        }

        double route = distanceRoute(x, z);
        if (route < 16) {
            h += (hauteurRoute(x, z) - h) * (1 - Bruit.rampe(2.5, 16, route));
        }
        double bord = Bruit.rampe(RAYON_PLATEAU - 8, RAYON_PLATEAU + 5, r + (Bruit.b2(5, x / 14, z / 14) * 4 - 16 * Math.max(0, Bruit.fractal(7, x / 38, z / 38, 3) + 0.2)) * Bruit.rampe(4, 20, route));
        return plateau(x, z) + (h - plateau(x, z)) * bord;
    }

    private static double plateau(double x, double z) {
        return SOL_VILLAGE + 1.35 + 0.3 * Bruit.b2(3, x / 9, z / 9);
    }

    private static double profil(double r) {
        double t = Math.max(0, Math.min(1, (r - RAYON_PLATEAU) / (PIED - RAYON_PLATEAU)));
        return SOL_VILLAGE + 1.35 - 124 * (1 - Math.pow(1 - t, 1.9));
    }

    // La route part de la porte sud (0, 66) et descend en un tour de montagne.

    /** Avancement sur la route, de 0 (village) à 1 (vallée), selon l'angle. */
    private static double avancement(double x, double z) {
        double angle = Math.atan2(x, z) / (Math.PI * 2);
        return angle < 0 ? angle + 1 : angle;
    }

    private static double rayonRoute(double t) {
        double a = t * Math.PI * 2;
        double ondulation = (Math.sin(a * 7) * 9 + Math.sin(a * 13 + 1) * 4) * Bruit.rampe(0.03, 0.15, t);
        return ROUTE_DEBUT + (ROUTE_FIN - ROUTE_DEBUT) * t + ondulation;
    }

    static double distanceRoute(double x, double z) {
        double r = Math.sqrt(x * x + z * z);
        if (r < 40 || r > ROUTE_FIN + 40) {
            return 1000;
        }
        return Math.abs(r - rayonRoute(avancement(x, z)));
    }

    private static double hauteurRoute(double x, double z) {
        double t = avancement(x, z);
        // Le profil sans les ondulations : pente régulière.
        return profil(ROUTE_DEBUT + (ROUTE_FIN - ROUTE_DEBUT) * t) - 0.3;
    }

    /** Point au bord de la route pour l'avancement t, décalé vers l'extérieur. */
    static double[] bordRoute(double t, double decalage) {
        double a = t * Math.PI * 2;
        double r = rayonRoute(t) + decalage;
        return new double[] {Math.sin(a) * r, Math.cos(a) * r};
    }

    static double pente(double x, double z) {
        double gx = hauteur(x + 1.5, z) - hauteur(x - 1.5, z);
        double gz = hauteur(x, z + 1.5) - hauteur(x, z - 1.5);
        return Math.sqrt(gx * gx + gz * gz) / 3;
    }
}
