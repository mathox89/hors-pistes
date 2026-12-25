package fr.guetteur.client;

import fr.guetteur.Niveau;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Le choix de la difficulté, au début de la partie. Échap garde celle qui est déjà réglée. */
public class NiveauScreen extends Screen {
    private static final int[] COULEURS = {0xFF7FC98B, 0xFFF0D080, 0xFFE0404A};
    private static final int LARGEUR = 260;
    private static final int PAS = 58;

    private final int actuel;
    private boolean envoye;

    public NiveauScreen(int actuel) {
        super(Component.translatable("niveau.guetteur.titre"));
        this.actuel = actuel;
    }

    private int haut() {
        return Math.max(52, this.height / 2 - 72);
    }

    @Override
    protected void init() {
        int l = Math.min(LARGEUR, this.width - 40);
        for (Niveau n : Niveau.values()) {
            EcranTitre.Bouton bouton = new EcranTitre.Bouton((this.width - l) / 2, haut() + n.ordinal() * PAS, l, 20, Component.translatable(n.cle()), b -> choisir(n.ordinal()));
            addRenderableWidget(bouton);
            if (n.ordinal() == this.actuel) {
                setInitialFocus(bouton);
            }
        }
    }

    private void choisir(int niveau) {
        if (!this.envoye && ClientPlayNetworking.canSend(Niveau.Choix.TYPE)) {
            this.envoye = true;
            ClientPlayNetworking.send(new Niveau.Choix(niveau));
        }
        this.minecraft.setScreen(null);
    }

    @Override
    public void onClose() {
        choisir(this.actuel);
    }

    @Override
    public void render(GuiGraphics g, int sourisX, int sourisY, float delta) {
        super.render(g, sourisX, sourisY, delta);
        g.pose().pushPose();
        g.pose().translate(this.width / 2F, haut() - 40, 0);
        g.pose().scale(1.8F, 1.8F, 1);
        g.drawCenteredString(this.font, this.title, 0, 0, 0xFFF4EEDF);
        g.pose().popPose();
        g.drawCenteredString(this.font, Component.translatable("niveau.guetteur.aide"), this.width / 2, haut() - 18, 0xFF9AA6B8);
        int l = Math.min(LARGEUR, this.width - 40);
        for (Niveau n : Niveau.values()) {
            int y = haut() + n.ordinal() * PAS;
            g.fill((this.width - l) / 2 - 5, y, (this.width - l) / 2 - 2, y + 20, COULEURS[n.ordinal()]);
            y += 24;
            for (FormattedCharSequence ligne : this.font.split(Component.translatable(n.cle() + ".detail"), l)) {
                g.drawString(this.font, ligne, (this.width - l) / 2 + 2, y, 0xFFB8C4D8, true);
                y += 10;
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int sourisX, int sourisY, float delta) {
        g.fill(0, 0, this.width, this.height, 0xF005070C);
    }
}
