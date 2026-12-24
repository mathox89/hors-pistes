package fr.guetteur.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.guetteur.Guetteur;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Image du jeu en plein écran, au format 16:9, toujours recadrée pour couvrir la fenêtre. */
final class Tableau {
    private Tableau() {
    }

    /** @param zoom 1 = juste couvrant ; @param dx, dy visée, de -1 (gauche, haut) à 1 */
    static void dessiner(GuiGraphics g, String nom, int largeur, int hauteur, float zoom, float dx, float dy, float opacite) {
        ResourceLocation image = Guetteur.id("textures/gui/scenes/" + nom + ".png");
        float h = Math.max(hauteur, largeur * 9 / 16F) * zoom;
        float l = h * 16 / 9;
        g.pose().pushPose();
        g.pose().translate((largeur - l) / 2 * (1 + dx), (hauteur - h) / 2 * (1 + dy), 0);
        g.pose().scale(l / 160, h / 90, 1);
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, opacite);
        g.blit(image, 0, 0, 0, 0, 160, 90, 160, 90);
        g.setColor(1, 1, 1, 1);
        g.pose().popPose();
    }
}
