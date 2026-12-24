package fr.guetteur.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.guetteur.Guetteur;
import fr.guetteur.Sons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * Le jumpscare, en trois temps calés sur {@code sursautN.ogg} : le noir et deux yeux qui approchent par saccades, le visage
 * qui frappe l'écran et hurle, puis les traces qu'il laisse et qui s'effacent pendant que la musique meurt.
 */
final class Sursaut {
    private static final ResourceLocation TRACES = Guetteur.id("textures/gui/sursaut.png");
    private static final Vector3f LUEUR_BASSE = new Vector3f(0.25F, 0.75F, 0.6F).normalize();
    private static final Vector3f LUEUR_COTE = new Vector3f(-0.9F, -0.1F, 0.25F).normalize();
    /** En ticks : le choc, la fin du visage, puis celle des traces. */
    private static final float CHOC = 10;
    private static final float FIN_VISAGE = 34;
    private static final int DUREE = 90;
    /** Instants où l'image saute. */
    private static final int[] COUPURES = {17, 23, 28};

    private static int age = DUREE;
    private static int visage;
    private static final int DUREE_BREF = 13;
    private static int bref = DUREE_BREF;
    private static int cote = 1;

    private Sursaut() {
    }

    /** Apparition brève : le visage surgit sur un côté, sans cacher l'écran. */
    static void lancer(Minecraft client, int numero, boolean court) {
        if (court) {
            if (age >= DUREE) {
                visage = Mth.clamp(numero, 0, GuetteurClient.RENDUS.length - 1);
                bref = 0;
                cote = client.level != null && client.level.random.nextBoolean() ? 1 : -1;
                client.getSoundManager().play(SimpleSoundInstance.forUI(Sons.SURSAUT_BREF, 1F, 1F));
            }
            return;
        }
        bref = DUREE_BREF;
        visage = Mth.clamp(numero, 0, GuetteurClient.RENDUS.length - 1);
        age = 0;
        client.getSoundManager().play(SimpleSoundInstance.forUI(Sons.SURSAUTS[visage], 1F, 0.88F));
    }

    static void arreter() {
        age = DUREE;
        bref = DUREE_BREF;
    }

    static void tick() {
        if (age < DUREE) {
            age++;
        }
        if (bref < DUREE_BREF) {
            bref++;
        }
    }

    static void dessiner(GuiGraphics g, float delta) {
        if (bref < DUREE_BREF) {
            apparition(g, bref + delta);
        }
        if (age >= DUREE) {
            return;
        }
        float t = age + delta;
        int largeur = g.guiWidth();
        int hauteur = g.guiHeight();
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(0, 0, 4000);
        if (t < CHOC) {
            g.fill(0, 0, largeur, hauteur, alpha(t / 2.5F) << 24);
            if (geant()) {
                pencher(g, t);
            } else {
                approche(g, t);
            }
        } else if (t < FIN_VISAGE) {
            visage(g, t);
        } else {
            g.fill(0, 0, largeur, hauteur, alpha(1 - (t - FIN_VISAGE) / 9) << 24);
        }
        if (t >= CHOC) {
            traces(g, t);
        }
        pose.popPose();
    }

    private static void apparition(GuiGraphics g, float t) {
        int largeur = g.guiWidth();
        int hauteur = g.guiHeight();
        // Un battement de noir, le visage, un second battement où il est plus près, puis rien.
        boolean pres = t >= 6;
        float reste = Mth.clamp((DUREE_BREF - t) / 3.5F, 0, 1);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(0, 0, 3000);
        g.fill(0, 0, largeur, hauteur, alpha((t < 1.4F || t >= 5 && t < 6 ? 0.96F : 0.62F) * reste) << 24);
        if (t >= 1 && (t < 5 || pres)) {
            float x = largeur * (0.5F + cote * (pres ? 0.06F : 0.24F)) + Mth.sin(t * 9) * hauteur * 0.012F;
            float y = hauteur * (pres ? 0.52F : 0.47F) + Mth.cos(t * 11) * hauteur * 0.012F;
            tete(g, x, y, hauteur * (pres ? 0.72F : 0.36F) * (1 + t * 0.012F), pres ? 1.1F : 0.35F, cote * (pres ? -0.12F : 0.3F), 0.85F * reste, 0xFFFFFFFF, reste > 0.3F);
        }
        pose.popPose();
    }

    private static int alpha(float a) {
        return (int) (Mth.clamp(a, 0, 1) * 255);
    }

    private static int gris(float clarte) {
        int c = alpha(clarte);
        return 0xFF000000 | c << 16 | c << 8 | c;
    }

    /** Rien que des yeux dans le noir. Ils ne bougent pas : à chaque battement, ils sont plus près. */
    private static void approche(GuiGraphics g, float t) {
        int saut = (int) (t / 2.6F);
        float taille = g.guiHeight() * (0.1F + 0.085F * saut * saut);
        float x = g.guiWidth() * (0.5F + (saut % 2 == 0 ? -0.09F : 0.07F) * (3 - saut) / 2F);
        boolean clignote = t % 2.6F < 0.5F;
        tete(g, x, g.guiHeight() * 0.5F, taille, 0.1F, saut % 2 == 0 ? 0.35F : -0.3F, clignote ? 0 : 0.05F + 0.03F * saut, 0xFFFFFFFF, !clignote);
    }

    private static boolean geant() {
        return GuetteurClient.RENDUS[visage].getModel() instanceof PereNoelGeantModel;
    }

    /** Le géant : deux braises tout en haut du noir, qui descendent d'un coup à chaque battement. Il se penche. */
    private static void pencher(GuiGraphics g, float t) {
        int saut = (int) (t / 2.6F);
        int hauteur = g.guiHeight();
        boolean clignote = t % 2.6F < 0.3F;
        float x = g.guiWidth() * (0.5F + (saut % 2 == 0 ? 0.05F : -0.05F));
        float taille = hauteur * (0.16F + 0.075F * saut * saut);
        tete(g, x, hauteur * (0.1F + 0.11F * saut), taille, 0.15F, 0.5F - 0.2F * saut, clignote ? 0 : 0.05F + 0.06F * saut, 0xFFFFFFFF, !clignote);
        if (saut >= 2) {
            mains(g, t, (t - 5.2F) / 4.8F, clignote ? 0.05F : 0.4F);
        }
    }

    /** Ses mains agrippent les deux bords de l'écran ; {@code prise} : de 0, dehors, à 1, refermées. */
    private static void mains(GuiGraphics g, float t, float prise, float clarte) {
        PereNoelGeantModel modele = (PereNoelGeantModel) GuetteurClient.RENDUS[visage].getModel();
        float p = Mth.clamp(prise, 0, 1);
        p = 1 - (1 - p) * (1 - p);
        PoseStack pose = g.pose();
        for (int k = -1; k <= 1; k += 2) {
            g.flush();
            pose.pushPose();
            float taille = g.guiHeight() * 0.95F;
            float tremble = Mth.sin(t * 8 + k) * g.guiHeight() * 0.006F;
            pose.translate(g.guiWidth() / 2F + k * (g.guiWidth() / 2F + taille * (0.3F - 0.36F * p)), g.guiHeight() * (k < 0 ? 0.62F : 0.5F) + tremble, 3300);
            pose.scale(taille, taille, taille);
            pose.mulPose(Axis.ZP.rotation(k * (Mth.HALF_PI + 0.18F)));
            pose.mulPose(Axis.YP.rotation(Mth.HALF_PI + k * 0.35F));
            RenderSystem.setShaderLights(LUEUR_BASSE, LUEUR_COTE);
            modele.dessinerMain(pose, g.bufferSource().getBuffer(GuetteurClient.RENDUS[visage].peau()), k < 0, p, gris(clarte));
            g.flush();
            Lighting.setupFor3DItems();
            pose.popPose();
        }
    }

    private static void visage(GuiGraphics g, float t) {
        int largeur = g.guiWidth();
        int hauteur = g.guiHeight();
        float e = t - CHOC;
        boolean coupure = false;
        for (int c : COUPURES) {
            coupure |= t >= c && t < c + 1.1F;
        }
        // Éclair rouge au moment du choc, puis à chaque saut d'image
        g.fill(0, 0, largeur, hauteur, e < 1.2F ? 0xFFB00808 : coupure ? 0xFF2A0000 : 0xFF000000);
        float elan = 1 - (float) Math.pow(1 - Math.min(1, e / 2.5F), 3);
        float taille = hauteur * (0.35F + 0.85F * elan + e * 0.022F);
        float secousse = hauteur * (0.05F * Math.max(0, 1 - e / 8) + 0.016F);
        float x = largeur / 2F + Mth.sin(t * 5.3F) * secousse;
        float y = hauteur / 2F + Mth.cos(t * 6.7F) * secousse;
        if (geant()) {
            // Il tombe d'en haut, et reste suspendu au-dessus du joueur.
            y -= hauteur * (0.55F * (1 - elan) + 0.1F);
        }
        // La tête tressaute trop vite pour un cou.
        float penche = Mth.sin(t * 2.6F) * 0.08F + (Mth.sin(t * 1.1F) > 0.55F ? Mth.sin(t * 9) * 0.28F : 0);
        float gueule = Math.min(1.5F, e / 2.2F) + Mth.sin(t * 4.1F) * 0.12F;
        float clarte = Mth.clamp((FIN_VISAGE - t) / 4, 0, 1);
        if (geant() && !coupure) {
            mains(g, t, 1, 0.9F * clarte);
        }
        if (coupure) {
            // Une image de trop : renversée, énorme, presque éteinte.
            tete(g, x, y + hauteur * 0.05F, taille * 1.7F, gueule, Mth.PI + penche, 0.45F * clarte, 0xFFFF2020, true);
            return;
        }
        if (e > 2) {
            // Images fantômes rouges, en retard d'un battement
            float ecart = hauteur * 0.055F * (1 + Mth.sin(t * 7));
            int fantome = 0xFF000000 | alpha(0.42F * clarte) << 16;
            tete(g, x - ecart, y - ecart * 0.3F, taille * 1.08F, gueule * 0.6F, penche - 0.12F, fantome, 0xFF500000, false);
            tete(g, x + ecart, y + ecart * 0.3F, taille * 1.08F, gueule * 0.6F, penche + 0.12F, fantome, 0xFF500000, false);
            g.pose().translate(0, 0, 1500);
        }
        float vacille = Mth.sin(t * 11) > 0.82F ? 0.35F : 1;
        tete(g, x, y, taille, gueule, penche, clarte * vacille, 0xFFFFFFFF, true);
    }

    private static void tete(GuiGraphics g, float x, float y, float taille, float ouverture, float penche, float clarte, int regard, boolean yeux) {
        tete(g, x, y, taille, ouverture, penche, gris(clarte), regard, yeux);
    }

    /** La vraie tête de la créature, éclairée par en dessous. */
    private static void tete(GuiGraphics g, float x, float y, float taille, float ouverture, float penche, int couleur, int regard, boolean yeux) {
        RodeurRenderer<?> rendu = GuetteurClient.RENDUS[visage];
        PoseStack pose = g.pose();
        g.flush();
        pose.pushPose();
        pose.translate(x, y, 2000);
        pose.scale(taille, taille, taille);
        pose.mulPose(Axis.YP.rotation(Mth.PI));
        RenderSystem.setShaderLights(LUEUR_BASSE, LUEUR_COTE);
        rendu.getModel().dessinerTete(pose, g.bufferSource().getBuffer(rendu.peau()), ouverture, penche, couleur);
        if (yeux) {
            rendu.getModel().dessinerYeuxTete(pose, g.bufferSource().getBuffer(rendu.yeux()), ouverture, penche, regard);
        }
        g.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
    }

    /** Griffures et sang sur les bords de l'écran. */
    private static void traces(GuiGraphics g, float t) {
        float a = Mth.clamp((DUREE - t) / (DUREE - FIN_VISAGE), 0, 1);
        g.pose().translate(0, 0, 4000);
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        g.setColor(1, 1, 1, a);
        g.blit(TRACES, 0, 0, g.guiWidth(), g.guiHeight(), 0, 0, 512, 288, 512, 288);
        g.setColor(1, 1, 1, 1);
        RenderSystem.enableDepthTest();
    }
}
