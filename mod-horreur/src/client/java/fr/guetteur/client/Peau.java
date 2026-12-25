package fr.guetteur.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.guetteur.client.Maillage.Os;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.Collection;
import org.joml.Matrix4f;

/** Surface continue d'un monstre : chaque sommet suit jusqu'à quatre os, à parts inégales. */
final class Peau {
    private static final int LISTES = 3;
    private static final int OS_PAR_SOMMET = 4;
    /** Position, normale, coordonnées de texture. */
    private static final int REELS = 8;
    private static final int COEFFICIENTS = 12;

    private final float[][] sommets = new float[LISTES][];
    private final byte[][] os = new byte[LISTES][];
    private final float[][] parts = new float[LISTES][];
    private final int[][] faces = new int[LISTES][];
    /** Ramène du corps sculpté, bras écartés, au repère de chaque os. */
    private final Matrix4f[] inverses;
    private final Matrix4f[] matrices;
    /** Déplacement complet de chaque os, trois lignes de quatre. */
    private final float[] deplacements;

    /** Lit la suite du fichier ; les os sont encore dans la pose sculptée, qu'ils quittent ici. */
    Peau(DataInputStream f, Collection<Os> squelette) throws IOException {
        int n = squelette.size();
        this.inverses = new Matrix4f[n];
        this.matrices = new Matrix4f[n];
        this.deplacements = new float[n * COEFFICIENTS];
        for (int i = 0; i < n; i++) {
            this.matrices[i] = new Matrix4f();
        }
        for (Os o : squelette) {
            o.placer(this.matrices);
        }
        for (int i = 0; i < n; i++) {
            this.inverses[i] = this.matrices[i].invertAffine(new Matrix4f());
        }
        for (Os o : squelette) {
            o.redresser();
        }
        for (int l = 0; l < LISTES; l++) {
            int nombre = f.readInt();
            this.sommets[l] = new float[nombre * REELS];
            this.os[l] = new byte[nombre * OS_PAR_SOMMET];
            this.parts[l] = new float[nombre * OS_PAR_SOMMET];
            for (int i = 0; i < nombre; i++) {
                for (int k = 0; k < REELS; k++) {
                    this.sommets[l][i * REELS + k] = f.readFloat();
                }
                f.readFully(this.os[l], i * OS_PAR_SOMMET, OS_PAR_SOMMET);
                for (int k = 0; k < OS_PAR_SOMMET; k++) {
                    this.parts[l][i * OS_PAR_SOMMET + k] = f.readUnsignedByte() / 255F;
                }
            }
            this.faces[l] = new int[f.readInt() * 4];
            for (int i = 0; i < this.faces[l].length; i++) {
                this.faces[l][i] = f.readInt();
            }
        }
    }

    int maximum() {
        int m = 0;
        for (float[] s : this.sommets) {
            m = Math.max(m, s.length / REELS);
        }
        return m;
    }

    /** Écrit dans {@code t} la position et la normale de chaque sommet pour la pose actuelle des os. */
    void plier(Collection<Os> squelette, PoseStack.Pose pose, int liste, float[] t) {
        for (Os o : squelette) {
            o.placer(this.matrices);
        }
        float[] d = this.deplacements;
        Matrix4f m = new Matrix4f();
        for (int i = 0; i < this.matrices.length; i++) {
            pose.pose().mulAffine(this.matrices[i], m).mulAffine(this.inverses[i]);
            int k = i * COEFFICIENTS;
            d[k] = m.m00();
            d[k + 1] = m.m10();
            d[k + 2] = m.m20();
            d[k + 3] = m.m30();
            d[k + 4] = m.m01();
            d[k + 5] = m.m11();
            d[k + 6] = m.m21();
            d[k + 7] = m.m31();
            d[k + 8] = m.m02();
            d[k + 9] = m.m12();
            d[k + 10] = m.m22();
            d[k + 11] = m.m32();
        }
        float[] s = this.sommets[liste];
        byte[] qui = this.os[liste];
        float[] parts = this.parts[liste];
        for (int i = 0, a = 0, c = 0, j = 0; a < s.length; i++, a += REELS, c += OS_PAR_SOMMET, j += 6) {
            float x = s[a];
            float y = s[a + 1];
            float z = s[a + 2];
            float u = s[a + 3];
            float v = s[a + 4];
            float w = s[a + 5];
            float px = 0;
            float py = 0;
            float pz = 0;
            float nx = 0;
            float ny = 0;
            float nz = 0;
            for (int k = c; k < c + OS_PAR_SOMMET; k++) {
                float p = parts[k];
                if (p == 0) {
                    break;
                }
                int b = qui[k] * COEFFICIENTS;
                px += p * (d[b] * x + d[b + 1] * y + d[b + 2] * z + d[b + 3]);
                py += p * (d[b + 4] * x + d[b + 5] * y + d[b + 6] * z + d[b + 7]);
                pz += p * (d[b + 8] * x + d[b + 9] * y + d[b + 10] * z + d[b + 11]);
                nx += p * (d[b] * u + d[b + 1] * v + d[b + 2] * w);
                ny += p * (d[b + 4] * u + d[b + 5] * v + d[b + 6] * w);
                nz += p * (d[b + 8] * u + d[b + 9] * v + d[b + 10] * w);
            }
            float l = 1 / (float) Math.sqrt(Math.max(1E-12F, nx * nx + ny * ny + nz * nz));
            t[j] = px;
            t[j + 1] = py;
            t[j + 2] = pz;
            t[j + 3] = nx * l;
            t[j + 4] = ny * l;
            t[j + 5] = nz * l;
        }
    }

    void dessiner(VertexConsumer sortie, int liste, float[] t, int lumiere, int teinte, int couleur) {
        float[] s = this.sommets[liste];
        for (int i : this.faces[liste]) {
            int a = i * 6;
            int b = i * REELS;
            sortie.addVertex(t[a], t[a + 1], t[a + 2], couleur, s[b + 6], s[b + 7], teinte, lumiere, t[a + 3], t[a + 4], t[a + 5]);
        }
    }
}
