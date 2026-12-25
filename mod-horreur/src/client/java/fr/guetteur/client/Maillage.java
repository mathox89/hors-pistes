package fr.guetteur.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.guetteur.Guetteur;
import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Corps sculpté : des os emboîtés. Ceux de {@code outils/creatures.py} portent chacun leur surface rigide ;
 * ceux de {@code outils/corps} partagent une {@link Peau} d'un seul tenant, qui se plie avec eux.
 */
public final class Maillage {
    /** Listes de faces d'un os, dans l'ordre du fichier. */
    public static final int COMPLET = 0;
    public static final int LOIN = 1;
    public static final int YEUX = 2;

    private static final int TAILLE_SOMMET = 8;
    /** En tête des fichiers à peau souple, à la place du nombre d'os. */
    private static final int SOUPLE = -2;

    private final Map<String, Os> os = new LinkedHashMap<>();
    private final Os racine;
    /** Sommets transformés de l'os en cours, ou de la peau entière : position puis normale. */
    private final float[] tampon;
    private final Peau peau;

    private Maillage(DataInputStream f) throws IOException {
        int nombre = f.readInt();
        boolean souple = nombre == SOUPLE;
        if (souple) {
            nombre = f.readInt();
        }
        int maximum = 0;
        Os premier = null;
        for (int i = 0; i < nombre; i++) {
            String nom = f.readUTF();
            Os parent = this.os.get(f.readUTF());
            Os o = new Os(f, !souple);
            o.rang = i;
            o.parent = parent;
            this.os.put(nom, o);
            if (parent == null) {
                premier = o;
            } else {
                parent.enfants.add(o);
            }
            if (!souple) {
                maximum = Math.max(maximum, o.sommets[COMPLET].length / TAILLE_SOMMET);
            }
        }
        this.racine = premier;
        this.peau = souple ? new Peau(f, this.os.values()) : null;
        this.tampon = new float[(souple ? this.peau.maximum() : maximum) * 6];
    }

    public static Maillage charger(ResourceManager ressources, String nom) {
        try (DataInputStream f = new DataInputStream(new BufferedInputStream(ressources.open(Guetteur.id("maillages/" + nom + ".bin"))))) {
            return new Maillage(f);
        } catch (IOException e) {
            throw new UncheckedIOException("Maillage illisible : " + nom, e);
        }
    }

    public Os os(String nom) {
        return this.os.get(nom);
    }

    public void reinitialiser() {
        this.os.values().forEach(Os::reinitialiser);
    }

    public void dessiner(PoseStack pose, VertexConsumer sortie, int liste, int lumiere, int teinte, int couleur) {
        if (this.peau != null) {
            this.peau.plier(this.os.values(), pose.last(), liste, this.tampon);
            this.peau.dessiner(sortie, liste, this.tampon, lumiere, teinte, couleur);
            return;
        }
        dessiner(this.racine, pose, sortie, liste, lumiere, teinte, couleur);
    }

    /** Dessine cet os et tous ceux qu'il porte. */
    public void dessiner(Os o, PoseStack pose, VertexConsumer sortie, int liste, int lumiere, int teinte, int couleur) {
        pose.pushPose();
        pose.translate(o.x / 16, o.y / 16, o.z / 16);
        pose.mulPose(new Quaternionf().rotationZYX(o.zRot, o.yRot, o.xRot));
        int[] faces = o.faces[liste];
        if (faces.length > 0) {
            float[] sommets = o.sommets[liste];
            transformer(sommets, pose.last());
            float[] t = this.tampon;
            for (int s : faces) {
                int a = s * 6;
                int b = s * TAILLE_SOMMET;
                sortie.addVertex(t[a], t[a + 1], t[a + 2], couleur, sommets[b + 6], sommets[b + 7], teinte, lumiere, t[a + 3], t[a + 4], t[a + 5]);
            }
        }
        for (Os enfant : o.enfants) {
            dessiner(enfant, pose, sortie, liste, lumiere, teinte, couleur);
        }
        pose.popPose();
    }

    private void transformer(float[] s, PoseStack.Pose pose) {
        Matrix4f m = pose.pose();
        Matrix3f n = pose.normal();
        float[] t = this.tampon;
        for (int i = 0, j = 0; i < s.length; i += TAILLE_SOMMET, j += 6) {
            float x = s[i];
            float y = s[i + 1];
            float z = s[i + 2];
            t[j] = m.m00() * x + m.m10() * y + m.m20() * z + m.m30();
            t[j + 1] = m.m01() * x + m.m11() * y + m.m21() * z + m.m31();
            t[j + 2] = m.m02() * x + m.m12() * y + m.m22() * z + m.m32();
            x = s[i + 3];
            y = s[i + 4];
            z = s[i + 5];
            t[j + 3] = n.m00() * x + n.m10() * y + n.m20() * z;
            t[j + 4] = n.m01() * x + n.m11() * y + n.m21() * z;
            t[j + 5] = n.m02() * x + n.m12() * y + n.m22() * z;
        }
    }

    /** Position et angles modifiables à chaque image ; mêmes conventions que les modèles du jeu. */
    public static final class Os {
        private final float[] repos = new float[6];
        /** Par liste : une version lointaine ne calcule que les sommets qu'elle dessine. */
        private final float[][] sommets = new float[3][];
        private final int[][] faces = new int[3][];
        private final List<Os> enfants = new ArrayList<>();
        private Os parent;
        private int rang;
        public float x;
        public float y;
        public float z;
        public float xRot;
        public float yRot;
        public float zRot;

        private Os(DataInputStream f, boolean surface) throws IOException {
            for (int i = 0; i < 6; i++) {
                this.repos[i] = f.readFloat();
            }
            reinitialiser();
            if (!surface) {
                return;
            }
            float[] tous = new float[f.readInt() * TAILLE_SOMMET];
            for (int i = 0; i < tous.length; i++) {
                tous[i] = f.readFloat();
            }
            this.sommets[COMPLET] = tous;
            for (int l = 0; l < 3; l++) {
                this.faces[l] = new int[f.readInt() * 4];
                for (int i = 0; i < this.faces[l].length; i++) {
                    this.faces[l][i] = f.readInt();
                }
                if (l != COMPLET) {
                    this.sommets[l] = extraire(tous, this.faces[l]);
                }
            }
        }

        /** Ne garde que les sommets utiles à ces faces, qui sont renumérotées. */
        private static float[] extraire(float[] tous, int[] faces) {
            int[] numeros = new int[tous.length / TAILLE_SOMMET];
            float[] gardes = new float[tous.length];
            int nombre = 0;
            for (int i = 0; i < faces.length; i++) {
                int s = faces[i];
                if (numeros[s] == 0) {
                    System.arraycopy(tous, s * TAILLE_SOMMET, gardes, nombre * TAILLE_SOMMET, TAILLE_SOMMET);
                    numeros[s] = ++nombre;
                }
                faces[i] = numeros[s] - 1;
            }
            return Arrays.copyOf(gardes, nombre * TAILLE_SOMMET);
        }

        /** Oublie la pose sculptée : les modèles partent d'os droits, comme ceux du jeu. */
        void redresser() {
            this.repos[3] = 0;
            this.repos[4] = 0;
            this.repos[5] = 0;
            reinitialiser();
        }

        /** Matrice de l'os dans le repère du corps ; celle du parent doit être à jour dans {@code toutes}. */
        void placer(Matrix4f[] toutes) {
            Matrix4f m = toutes[this.rang];
            if (this.parent == null) {
                m.identity();
            } else {
                m.set(toutes[this.parent.rang]);
            }
            m.translate(this.x / 16, this.y / 16, this.z / 16).rotateZYX(this.zRot, this.yRot, this.xRot);
        }

        private void reinitialiser() {
            this.x = this.repos[0];
            this.y = this.repos[1];
            this.z = this.repos[2];
            this.xRot = this.repos[3];
            this.yRot = this.repos[4];
            this.zRot = this.repos[5];
        }
    }
}
