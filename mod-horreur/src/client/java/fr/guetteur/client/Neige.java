package fr.guetteur.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/** Flocons des écrans du mod : chaque flocon est une pure fonction du temps. */
final class Neige {
    private Neige() {
    }

    static void dessiner(GuiGraphics g, int largeur, int hauteur, float secondes, float opacite) {
        for (int i = 0; i < 110; i++) {
            float a = Mth.frac(i * 0.6180340F);
            float b = Mth.frac(i * 0.7548777F);
            float proche = Mth.frac(i * 0.5698403F);
            float chute = Mth.frac(b + secondes * (0.03F + 0.07F * proche));
            float x = Mth.frac(a + secondes * (0.008F + 0.02F * proche) + Mth.sin(secondes * (0.4F + a) + i) * 0.012F) * largeur;
            int taille = proche > 0.8F ? 2 : 1;
            int alpha = (int) (opacite * (70 + 150 * proche));
            g.pose().pushPose();
            g.pose().translate(x, chute * (hauteur + 4) - 2, 0);
            g.fill(0, 0, taille, taille, alpha << 24 | 0xF2F6FF);
            g.pose().popPose();
        }
    }
}
