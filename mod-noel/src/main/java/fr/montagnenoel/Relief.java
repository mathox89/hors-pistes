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

    /** Lac gelé où l'on arrive : au creux d'un replat, en contrebas de la route. */
    private static final double LAC_AVANCEMENT = 0.44;
    private static final double RIVE = 30;
    static final double[] LAC = bordRoute(LAC_AVANCEMENT, 50);
    static final int NIVEAU_LAC_ARRIVEE = (int) Math.floor(hauteurRoute(LAC[0], LAC[1])) - 13;
    /** Le sentier monte de la rive à la route. */
    private static final double[] SENTIER_HAUT = bordRoute(0.4, 0);
    static final double[] SENTIER_BAS = versSentier(RIVE - 3);

    private Relief() {
    }

    /** Point à cette distance du centre du lac, dans la direction du sentier. */
    static double[] versSentier(double distance) {
        double dx = SENTIER_HAUT[0] - LAC[0];
        double dz = SENTIER_HAUT[1] - LAC[1];
        double l = Math.hypot(dx, dz);
        return new double[] {LAC[0] + dx / l * distance, LAC[1] + dz / l * distance};
    }

    /** Distance au centre du lac d'arrivée, rives irrégulières comprises. */
    private static double distanceLac(double x, double z) {
        double d = Math.hypot(x - LAC[0], z - LAC[1]);
        return d > 100 ? d : d + Bruit.fractal(151, x / 24, z / 24, 2) * 7 * Bruit.rampe(6, 20, d);
    }

    /** Niveau de la glace dans cette colonne, s'il y a un lac. */
    static int niveauEau(double x, double z) {
        return Math.hypot(x - LAC[0], z - LAC[1]) < RIVE + 12 ? NIVEAU_LAC_ARRIVEE : NIVEAU_LACS;
    }

    /** Avancement sur le sentier : 0 sur la rive, 1 sur la route. */
    private static double avancementSentier(double x, double z) {
        double dx = SENTIER_HAUT[0] - SENTIER_BAS[0];
        double dz = SENTIER_HAUT[1] - SENTIER_BAS[1];
        return Math.max(0, Math.min(1, ((x - SENTIER_BAS[0]) * dx + (z - SENTIER_BAS[1]) * dz) / (dx * dx + dz * dz)));
    }

    static double[] pointSentier(double t) {
        return new double[] {SENTIER_BAS[0] + (SENTIER_HAUT[0] - SENTIER_BAS[0]) * t, SENTIER_BAS[1] + (SENTIER_HAUT[1] - SENTIER_BAS[1]) * t};
    }

    private static double distanceSentier(double x, double z) {
        double[] p = pointSentier(avancementSentier(x, z));
        return Math.hypot(x - p[0], z - p[1]);
    }

    /** Distance à la route ou au sentier du lac. */
    static double distanceChemin(double x, double z) {
        return Math.min(Math.min(distanceRoute(x, z), distanceSentier(x, z)), Sommet.distanceChemin(x, z));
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

        double lac = distanceLac(x, z);
        if (lac < 80) {
            double creux = NIVEAU_LAC_ARRIVEE + 1.5 - 8 * (1 - Bruit.rampe(RIVE - 12, RIVE, lac));
            h = creux + (h - creux) * Bruit.rampe(RIVE + 3, 80, lac);
        }
        double route = distanceRoute(x, z);
        if (route < 16) {
            h += (hauteurRoute(x, z) - h) * (1 - Bruit.rampe(2.5, 16, route));
        }
        if (lac < 100 && lac > RIVE - 4) {
            double sentier = distanceSentier(x, z);
            if (sentier < 9) {
                double pente = NIVEAU_LAC_ARRIVEE + 1.3
                        + (hauteurRoute(SENTIER_HAUT[0], SENTIER_HAUT[1]) - NIVEAU_LAC_ARRIVEE - 1.3) * avancementSentier(x, z);
                h += (pente - h) * (1 - Bruit.rampe(2, 9, sentier)) * Bruit.rampe(RIVE - 4, RIVE, lac);
            }
        }
        double bord = Bruit.rampe(RAYON_PLATEAU - 8, RAYON_PLATEAU + 5, r + (Bruit.b2(5, x / 14, z / 14) * 4 - 16 * Math.max(0, Bruit.fractal(7, x / 38, z / 38, 3) + 0.2)) * Bruit.rampe(4, 20, route));
        return Sommet.amenager(x, z, plateau(x, z) + (h - plateau(x, z)) * bord);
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
