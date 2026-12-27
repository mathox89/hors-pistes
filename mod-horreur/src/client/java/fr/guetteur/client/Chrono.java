package fr.guetteur.client;

import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import org.lwjgl.opengl.ARBTimerQuery;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;
import org.slf4j.Logger;

/** Mesure ce que le ciel et la brume coûtent à la carte graphique, et choisit leur finesse pour que le jeu reste fluide. */
final class Chrono {
    private static final Logger JOURNAL = LogUtils.getLogger();
    /** Millisecondes par image : au-dessus on allège, en dessous on peut affiner. */
    private static final double TROP = 5;
    private static final double PEU = 2;
    /** Même au plus léger, c'est encore trop : autant le dire au joueur. */
    private static final double INTENABLE = 14;
    private static final int LEGER = 2;
    /** Millisecondes et images qu'il faut au moins entre deux décisions. */
    private static final long DELAI = 2500;
    private static final int MESURES = 8;
    /** La réponse arrive quelques images plus tard : on ne l'attend jamais. */
    private static final int IMAGES = 6;

    private static final int[][] REPERES = new int[IMAGES][];
    private static final boolean[] POSES = new boolean[IMAGES];
    private static int image;
    private static int niveau;
    private static double somme;
    private static int nombre;
    private static int calme;
    private static long depuis;
    private static boolean intenable;
    private static boolean prevenu;

    private Chrono() {
    }

    /** 0 fin, 2 léger. */
    static int niveau() {
        return niveau;
    }

    /** Vrai une seule fois, quand la machine ne suit pas. */
    static boolean avertir() {
        boolean v = intenable;
        intenable = false;
        return v;
    }

    /** @param rang 0 et 1 encadrent le ciel, 2 et 3 la brume */
    static void repere(int rang) {
        if (!GL.getCapabilities().GL_ARB_timer_query) {
            return;
        }
        if (rang == 0) {
            image = (image + 1) % IMAGES;
            if (REPERES[image] == null) {
                REPERES[image] = new int[4];
                GL15.glGenQueries(REPERES[image]);
            } else if (POSES[image]) {
                lire(REPERES[image]);
            }
            POSES[image] = false;
        }
        if (REPERES[image] != null) {
            ARBTimerQuery.glQueryCounter(REPERES[image][rang], ARBTimerQuery.GL_TIMESTAMP);
            POSES[image] = rang == 3;
        }
    }

    private static void lire(int[] q) {
        if (GL15.glGetQueryObjecti(q[3], GL15.GL_QUERY_RESULT_AVAILABLE) == 0) {
            return;
        }
        long[] t = new long[4];
        for (int i = 0; i < 4; i++) {
            t[i] = ARBTimerQuery.glGetQueryObjecti64(q[i], GL15.GL_QUERY_RESULT);
        }
        // Une image isolée peut traîner pour une autre raison : elle ne doit pas décider seule.
        somme += Math.min(60, (t[1] - t[0] + t[3] - t[2]) / 1e6);
        long maintenant = Util.getMillis();
        if (++nombre < MESURES || maintenant - depuis < DELAI) {
            return;
        }
        depuis = maintenant;
        double cout = somme / nombre;
        somme = 0;
        nombre = 0;
        calme = cout < PEU ? calme + 1 : 0;
        int avant = niveau;
        if (cout > TROP && niveau < LEGER) {
            niveau++;
        } else if (calme >= 5 && niveau > 0) {
            niveau--;
            calme = 0;
        } else if (cout > INTENABLE && niveau == LEGER && !prevenu) {
            prevenu = true;
            intenable = true;
        }
        if (niveau != avant) {
            JOURNAL.info("Ciel et brume : {} ms par image, finesse {} -> {}", String.format("%.1f", cout), avant, niveau);
        }
    }
}
