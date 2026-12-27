package fr.guetteur.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.guetteur.Guetteur;
import fr.guetteur.Sons;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Le jumpscare, calé sur {@code sursautN.ogg} : dans le noir, le visage fixe le joueur et se rapproche à chaque battement ;
 * une image de vide ; puis il hurle contre l'écran. Il revient une dernière fois quand on croit que c'est fini.
 * Les images viennent de {@code outils/visages}.
 */
final class Sursaut {
    private static final ResourceLocation TRACES = Guetteur.id("textures/gui/sursaut.png");
    private static final int IMAGES = 5;
    private static final ResourceLocation[][] VISAGES = new ResourceLocation[Sons.SURSAUTS.length][IMAGES];
    /** En ticks : le choc, la fin du visage, son retour, puis la fin des traces. */
    private static final float CHOC = 10;
    private static final float FIN_VISAGE = 36;
    private static final float RETOUR = 50;
    private static final float FIN_RETOUR = 53;
    private static final int DUREE = 90;
    /** Ordre des images pendant le cri : la bouche s'ouvre, la tête se débat, puis il se jette en avant. */
    private static final int[] CRI = {1, 2, 4, 3, 2, 3, 4, 2, 3, 2, 4, 3, 4, 4};
    private static final float PAS_CRI = 1.9F;
    /** L'instant où l'image saute. Un seul : une suite d'éclairs serait dangereuse pour les yeux sensibles. */
    private static final float COUPURE = 23;
    private static final int DUREE_BREF = 13;

    private static final boolean[] PRETS = new boolean[Sons.SURSAUTS.length];
    private static int age = DUREE;
    private static int visage;
    private static int bref = DUREE_BREF;
    private static int cote = 1;

    static {
        for (int i = 0; i < VISAGES.length; i++) {
            for (int k = 0; k < IMAGES; k++) {
                VISAGES[i][k] = Guetteur.id("textures/gui/visages/" + i + "_" + k + ".png");
            }
        }
    }

    private Sursaut() {
    }

    /** Charge à l'avance les images d'une créature qui vient d'apparaître, pour que rien ne saccade au moment du cri. */
    static void preparer(Minecraft client, int numero) {
        if (numero >= 0 && numero < PRETS.length && !PRETS[numero]) {
            PRETS[numero] = true;
            for (ResourceLocation image : VISAGES[numero]) {
                client.getTextureManager().preload(image, Util.backgroundExecutor());
            }
        }
    }

    /** Hors d'une partie, ces images ne servent plus : elles rendent leur mémoire. */
    static void oublier(Minecraft client) {
        arreter();
        for (int i = 0; i < PRETS.length; i++) {
            if (PRETS[i]) {
                PRETS[i] = false;
                for (ResourceLocation image : VISAGES[i]) {
                    client.getTextureManager().release(image);
                }
            }
        }
    }

    /** Apparition brève : le visage surgit sur un côté, sans cacher l'écran. */
    static void lancer(Minecraft client, int numero, boolean court) {
        int choisi = Mth.clamp(numero, 0, VISAGES.length - 1);
        if (court) {
            if (age >= DUREE) {
                visage = choisi;
                preparer(client, visage);
                bref = 0;
                cote = client.level != null && client.level.random.nextBoolean() ? 1 : -1;
                client.getSoundManager().play(SimpleSoundInstance.forUI(Sons.SURSAUT_BREF, 1F, 1F));
            }
            return;
        }
        bref = DUREE_BREF;
        visage = choisi;
        preparer(client, visage);
        age = 0;
        client.getSoundManager().play(SimpleSoundInstance.forUI(Sons.SURSAUTS[visage], 1F, 0.88F));
    }

    static void arreter() {
        age = DUREE;
        bref = DUREE_BREF;
    }

    /** Le visage est à l'écran, ou va y revenir. */
    static boolean crie() {
        return age < FIN_RETOUR;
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
            g.fill(0, 0, largeur, hauteur, alpha(t / 2F) << 24);
            approche(g, t);
        } else if (t < FIN_VISAGE) {
            cri(g, t);
        } else {
            boolean retour = t >= RETOUR && t < FIN_RETOUR;
            g.fill(0, 0, largeur, hauteur, alpha(retour ? 0.93F : 1 - (t - FIN_VISAGE) / 9) << 24);
            traces(g, t);
            if (retour) {
                // On croyait que c'était fini. Il n'a pas bougé ; il regarde.
                image(g, 0, largeur * 0.5F, hauteur * 0.52F, hauteur * 1.55F, 0, 0.55F, 0.5F, 0.5F, false);
            }
        }
        pose.popPose();
    }

    private static void apparition(GuiGraphics g, float t) {
        int largeur = g.guiWidth();
        int hauteur = g.guiHeight();
        // Un battement de noir, le visage qui fixe, un second battement où il hurle tout près, puis rien.
        boolean pres = t >= 6;
        float reste = Mth.clamp((DUREE_BREF - t) / 3.5F, 0, 1);
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(0, 0, 3000);
        g.fill(0, 0, largeur, hauteur, alpha((t < 1.4F || t >= 5 && t < 6 ? 0.97F : 0.75F) * reste) << 24);
        if (t >= 1 && (t < 5 || pres)) {
            float x = largeur * (0.5F + cote * (pres ? 0.05F : 0.22F)) + Mth.sin(t * 9) * hauteur * 0.012F;
            float y = hauteur * 0.5F + Mth.cos(t * 11) * hauteur * 0.012F;
            float c = 0.95F * reste;
            image(g, pres ? (int) t % 2 == 0 ? 2 : 3 : 0, x, y, hauteur * (pres ? 1.25F : 0.75F) * (1 + t * 0.012F), cote * 0.06F, c, c, c, false);
        }
        pose.popPose();
    }

    private static int alpha(float a) {
        return (int) (Mth.clamp(a, 0, 1) * 255);
    }

    /** Il fixe, bouche fermée. Il ne bouge pas : à chaque battement, il est plus près. Puis plus rien, une fraction de seconde. */
    private static void approche(GuiGraphics g, float t) {
        int saut = (int) (t / 2.8F);
        if (saut > 2 || t % 2.8F < 0.7F) {
            return;
        }
        int hauteur = g.guiHeight();
        float x = g.guiWidth() * (0.5F + (saut == 0 ? -0.12F : saut == 1 ? 0.08F : 0));
        float c = 0.16F + 0.15F * saut;
        image(g, 0, x, hauteur * 0.5F, hauteur * (0.42F + 0.26F * saut * saut), saut == 1 ? 0.1F : -0.05F, c, c, c * 1.1F, false);
    }

    private static void cri(GuiGraphics g, float t) {
        int largeur = g.guiWidth();
        int hauteur = g.guiHeight();
        float e = t - CHOC;
        g.fill(0, 0, largeur, hauteur, 0xFF000000);
        int rang = Math.min((int) (e / PAS_CRI), CRI.length - 1);
        float elan = 1 - (float) Math.pow(1 - Math.min(1, e / 2F), 3);
        // Il recule un peu à chaque image pour mieux se jeter à la suivante.
        float bond = e / PAS_CRI % 1;
        float taille = hauteur * (0.8F + 0.55F * elan + e * 0.014F + 0.07F * bond);
        float secousse = hauteur * (0.05F * Math.max(0, 1 - e / 8) + 0.017F);
        float x = largeur / 2F + Mth.sin(t * 5.3F) * secousse;
        float y = hauteur * 0.5F + Mth.cos(t * 6.7F) * secousse;
        float penche = Mth.sin(t * 2.6F) * 0.05F + (Mth.sin(t * 1.1F) > 0.55F ? Mth.sin(t * 9) * 0.12F : 0);
        float clarte = Mth.clamp((FIN_VISAGE - t) / 2, 0, 1) * (0.88F + 0.12F * Mth.sin(t * 5));
        if (t >= COUPURE && t < COUPURE + 1.3F) {
            // Une image de trop : ses yeux, énormes, dans un rouge sombre.
            image(g, 4, x, y + taille * 0.35F, taille * 2.1F, 0, 0.6F, 0.06F, 0.05F, false);
            return;
        }
        image(g, CRI[rang], x, y, taille, penche, clarte, clarte, clarte, false);
        if (e > 1) {
            // Un reflet rouge en retard d'une image, qui déborde du visage
            float ecart = hauteur * 0.03F * (1 + Mth.sin(t * 7));
            image(g, CRI[Math.max(0, rang - 1)], x + ecart, y - ecart * 0.4F, taille * 1.1F, penche * 0.5F, 0.2F * clarte, 0.01F, 0.01F, true);
        }
    }

    /** Une image du visage, centrée. {@code ajoutee} : s'additionne à ce qui est déjà là au lieu de le couvrir. */
    private static void image(GuiGraphics g, int numero, float x, float y, float taille, float angle, float r, float v, float b, boolean ajoutee) {
        PoseStack pose = g.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.mulPose(Axis.ZP.rotation(angle));
        pose.scale(taille / 256, taille / 256, 1);
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        // Le noir de l'image est transparent : elle s'ajoute au noir déjà posé, sans bord visible.
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, ajoutee ? GlStateManager.DestFactor.ONE : GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR);
        g.setColor(r, v, b, 1);
        g.blit(VISAGES[visage][numero], -128, -128, 256, 256, 0, 0, 256, 256, 256, 256);
        g.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        pose.popPose();
    }

    /** Griffures et sang sur les bords de l'écran. */
    private static void traces(GuiGraphics g, float t) {
        float a = Mth.clamp((DUREE - t) / (DUREE - FIN_VISAGE), 0, 1);
        RenderSystem.enableBlend();
        RenderSystem.disableDepthTest();
        g.setColor(1, 1, 1, a);
        g.blit(TRACES, 0, 0, g.guiWidth(), g.guiHeight(), 0, 0, 512, 288, 512, 288);
        g.setColor(1, 1, 1, 1);
        RenderSystem.enableDepthTest();
    }
}
