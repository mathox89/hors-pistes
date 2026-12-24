package fr.guetteur;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** La grotte de glace de la Montagne de Noël, sous le lac d'arrivée : c'est là, et là seulement, que rôde la Noyée. */
final class Grotte {
    /** Centre du lac, comme dans le mod de la montagne. */
    private static final double X = 89.3;
    private static final double Z = -225.5;
    private static final double RAYON = 54;
    private static final int BAS = 88;
    /** Au-dessus, on est remonté dans la galerie : elle abandonne. */
    static final int SORTIE = 122;
    /** Endroits où elle peut sortir de l'eau : le nid, puis les quatre coins de la salle. */
    private static final int[][] SOURCES = {{41, -14}, {-14, 0}, {0, -14}, {12, 0}, {0, 13}, {4, 2}};
    private static final int REPOS = 40;
    private static final int REPOS_MORT = 60 * 10;

    private static final Set<UUID> VISITEURS = new HashSet<>();
    private static final Map<UUID, Integer> ATTENTES = new HashMap<>();
    private static UUID noyee;
    private static int repos;

    private Grotte() {
    }

    static void oublier(ServerPlayer joueur) {
        VISITEURS.remove(joueur.getUUID());
        ATTENTES.remove(joueur.getUUID());
    }

    static void vider() {
        VISITEURS.clear();
        ATTENTES.clear();
        noyee = null;
        repos = 0;
    }

    static boolean dedans(Entity e) {
        return e.level() instanceof ServerLevel monde && monde.dimension() == Level.OVERWORLD && e.getY() > BAS && e.getY() < SORTIE
                && Math.hypot(e.getX() - X, e.getZ() - Z) < RAYON && Route.montagne(monde) && !monde.canSeeSky(e.blockPosition());
    }

    /** Vrai si le joueur est dans la grotte : rien d'autre ne doit alors l'y déranger. */
    static boolean chaqueSeconde(ServerLevel monde, ServerPlayer joueur) {
        if (!dedans(joueur)) {
            ATTENTES.remove(joueur.getUUID());
            return false;
        }
        int secondes = ATTENTES.merge(joueur.getUUID(), 1, Integer::sum);
        if (secondes == 1 && VISITEURS.add(joueur.getUUID())) {
            Histoire.titre(joueur, Component.translatable("grotte.guetteur.titre").withStyle(ChatFormatting.AQUA),
                    Component.translatable("grotte.guetteur.sous_titre").withStyle(ChatFormatting.GRAY));
            joueur.sendSystemMessage(Component.translatable("grotte.guetteur.conseil").withStyle(ChatFormatting.GOLD));
        }
        Entity presente = noyee == null ? null : monde.getEntity(noyee);
        if (presente != null && presente.isAlive()) {
            return true;
        }
        if (noyee != null) {
            // Tuée, elle met longtemps à revenir ; seulement repartie, elle guette déjà.
            repos = presente instanceof NoyeeEntity n && n.isDeadOrDying() ? REPOS_MORT : REPOS;
            noyee = null;
        }
        // Une seule par grotte, quel que soit le nombre de joueurs.
        if (repos > 0) {
            repos--;
        } else if (secondes > 4 && Sommet.annaPerdue(joueur)) {
            apparaitre(monde, joueur);
        }
        return true;
    }

    /** Elle sort de l'eau le plus loin possible du joueur. */
    private static void apparaitre(ServerLevel monde, ServerPlayer joueur) {
        BlockPos meilleur = null;
        for (int[] s : SOURCES) {
            for (int y = 101; y > 93; y--) {
                BlockPos pos = new BlockPos(Mth.floor(X + s[0]), y, Mth.floor(Z + s[1]));
                if (GestionPeur.placeLibre(monde, pos)) {
                    if (meilleur == null || pos.distSqr(joueur.blockPosition()) > meilleur.distSqr(joueur.blockPosition())) {
                        meilleur = pos;
                    }
                    break;
                }
            }
        }
        NoyeeEntity n = meilleur == null ? null : Guetteur.NOYEE.create(monde);
        if (n != null) {
            GestionPeur.creer(n, joueur, meilleur, 1);
            n.captive = true;
            if (monde.addFreshEntity(n)) {
                noyee = n.getUUID();
                GestionPeur.sursauter(joueur, n);
            }
        }
    }
}
