package fr.guetteur.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.guetteur.Guetteur;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** La peur, en forme de cœur, à gauche de la vie : il se remplit, rougit, bat puis tremble. */
final class Jauge {
    private static final ResourceLocation COEUR = Guetteur.id("textures/gui/peur.png");
    static final int LARGEUR = 23;
    static final int HAUTEUR = 21;

    private Jauge() {
    }

    static void dessiner(GuiGraphics g, float peur, float delta) {
        Minecraft client = Minecraft.getInstance();
        if (client.options.hideGui || client.player == null || client.gameMode == null || !client.gameMode.canHurtPlayer()) {
            return;
        }
        float t = client.player.tickCount + delta;
        float x = g.guiWidth() / 2F - 91 - LARGEUR - 4;
        float y = g.guiHeight() - 24 - HAUTEUR;
        if (peur >= 60) {
            float ampleur = (peur - 50) / 50 * 1.1F;
            x += Mth.sin(t * 2.9F) * ampleur;
            y += Mth.sin(t * 3.7F + 1) * ampleur;
        }
        // Le cœur bat de plus en plus vite.
        float pouls = peur < 30 ? 0 : (float) Math.pow(Math.max(0, Mth.sin(t * (0.2F + peur * 0.004F))), 6);
        g.pose().pushPose();
        g.pose().translate(x + LARGEUR / 2F, y + HAUTEUR / 2F, 0);
        g.pose().scale(1 + pouls * 0.14F, 1 + pouls * 0.14F, 1);
        g.pose().translate(-LARGEUR / 2F, -HAUTEUR / 2F, 0);
        coeur(g, 0, 0, peur);
        g.pose().popPose();
    }

    /** Le cœur rempli à hauteur de {@code peur}, avec sa valeur au milieu. */
    static void coeur(GuiGraphics g, int x, int y, float peur) {
        RenderSystem.enableBlend();
        g.blit(COEUR, x, y, 0, 0, LARGEUR, HAUTEUR, 64, 32);
        int plein = Math.round((HAUTEUR - 3) * Mth.clamp(peur / 100, 0, 1));
        if (plein > 0) {
            // Du violet de l'inquiétude au rouge de la panique
            float a = Mth.clamp(peur / 80, 0, 1);
            g.setColor(Mth.lerp(a, 0.5F, 1), Mth.lerp(a, 0.42F, 0.12F), Mth.lerp(a, 0.82F, 0.1F), 1);
            int haut = HAUTEUR - 1 - plein;
            g.blit(COEUR, x, y + haut, 32, haut, LARGEUR, plein, 64, 32);
            g.setColor(1, 1, 1, 1);
        }
        Font police = Minecraft.getInstance().font;
        String texte = Integer.toString(Math.round(peur));
        g.pose().pushPose();
        g.pose().translate(x + LARGEUR / 2F, y + 6, 0);
        g.pose().scale(0.8F, 0.8F, 1);
        g.drawString(police, texte, -police.width(texte) / 2, 0, 0xFFFFFFFF);
        g.pose().popPose();
    }
}
