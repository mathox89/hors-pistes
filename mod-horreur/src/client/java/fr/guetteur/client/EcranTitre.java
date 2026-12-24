package fr.guetteur.client;

import fr.guetteur.CinematiquePayload;
import fr.guetteur.Guetteur;
import fr.guetteur.Sons;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.SafetyScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.util.Mth;

/** Accueil du mod. Il hérite de l'écran d'origine pour rester reconnu par les autres mods, mais n'en affiche rien. */
public class EcranTitre extends TitleScreen {
    private static final ResourceLocation MONTAGNE = ResourceLocation.fromNamespaceAndPath("montagne_noel", "montagne_noel");
    private static final Music MUSIQUE = new Music(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(Sons.MUSIQUE_NOEL), 0, 40, true);
    private static final int MARGE = 28;

    private final long debut = Util.getMillis();

    @Override
    protected void init() {
        int l = Math.min(190, this.width - 2 * MARGE);
        int pas = Math.min(26, (this.height - 110) / 6);
        int y = Math.max(86, this.height / 2 - 26);
        ajouter("creer", y, l, pas, b -> creerSurvie());
        ajouter("mondes", y + pas, l, pas, b -> this.minecraft.setScreen(new SelectWorldScreen(this)));
        ajouter("multijoueur", y + pas * 2, l, pas, b -> this.minecraft.setScreen(
                this.minecraft.options.skipMultiplayerWarning ? new JoinMultiplayerScreen(this) : new SafetyScreen(this)));
        ajouter("histoire", y + pas * 3, l, pas, b -> this.minecraft.setScreen(new CinematiqueScreen(this, CinematiquePayload.DEBUT)));
        ajouter("options", y + pas * 4, l / 2 - 2, pas, b -> this.minecraft.setScreen(new OptionsScreen(this, this.minecraft.options)));
        addRenderableWidget(new Bouton(MARGE + l / 2 + 2, y + pas * 4, l / 2 - 2, pas - 4, texte("quitter"), b -> this.minecraft.stop()));
    }

    private void ajouter(String cle, int y, int l, int pas, Button.OnPress action) {
        addRenderableWidget(new Bouton(MARGE, y, l, pas - 4, texte(cle), action));
    }

    private static Component texte(String cle) {
        return Component.translatable("titre.guetteur." + cle);
    }

    /** Écran de création habituel, avec le monde de montagne déjà choisi s'il est installé. */
    private void creerSurvie() {
        CreateWorldScreen.openFresh(this.minecraft, this);
        if (this.minecraft.screen instanceof CreateWorldScreen creation) {
            WorldCreationUiState etat = creation.getUiState();
            etat.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
            etat.getNormalPresetList().stream().filter(t -> t.preset() != null && t.preset().is(MONTAGNE)).findFirst().ifPresent(etat::setWorldType);
        }
    }

    @Override
    public void render(GuiGraphics g, int sourisX, int sourisY, float delta) {
        float s = (Util.getMillis() - this.debut) / 1000F;
        g.fill(0, 0, this.width, this.height, 0xFF05070C);
        // Lent va-et-vient sur le village, qui suit aussi un peu la souris.
        Tableau.dessiner(g, "titre", this.width, this.height, 1.09F + Mth.sin(s * 0.09F) * 0.03F,
                Mth.sin(s * 0.06F) * 0.5F + (float) sourisX / this.width - 0.5F, (float) sourisY / this.height - 0.5F, 1);
        Neige.dessiner(g, this.width, this.height, s + 40, 0.9F);
        for (int x = 0; x < this.width * 3 / 5; x += 4) {
            float a = 1 - x / (this.width * 0.6F);
            g.fill(x, 0, x + 4, this.height, (int) (a * a * 205) << 24);
        }
        g.pose().pushPose();
        g.pose().translate(MARGE, Math.max(20, this.height / 2F - 100), 0);
        g.drawString(this.font, texte("surtitre"), 1, 0, 0xFFC9A24A, false);
        g.pose().translate(0, 12, 0);
        g.pose().scale(3.4F, 3.4F, 1);
        // Le titre vacille comme une flamme.
        int feu = (int) (235 + 20 * Mth.sin(s * 9) * Mth.sin(s * 3.7F));
        g.drawString(this.font, texte("titre"), 0, 0, 0xFF000000 | feu << 16 | (feu - 14) << 8 | (feu - 34), true);
        g.pose().popPose();
        g.drawString(this.font, texte("accroche"), MARGE + 1, (int) Math.max(20, this.height / 2F - 100) + 46, 0xFFB8C4D8, false);
        for (var enfant : this.children()) {
            if (enfant instanceof net.minecraft.client.gui.components.Renderable r) {
                r.render(g, sourisX, sourisY, delta);
            }
        }
        g.drawString(this.font, "Minecraft " + net.minecraft.SharedConstants.getCurrentVersion().getName() + " · Mojang AB", MARGE + 1, this.height - 12, 0x70FFFFFF, false);
        float noir = 1 - Mth.clamp(s / 1.5F, 0, 1);
        if (noir > 0.02F) {
            g.fill(0, 0, this.width, this.height, (int) (noir * 255) << 24);
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int sourisX, int sourisY, float delta) {
    }

    @Override
    public void tick() {
    }

    @Override
    public void added() {
    }

    @Override
    public void removed() {
    }

    /** L'écran d'origine y ouvre les crédits au clic sur son copyright, absent ici. */
    @Override
    public boolean mouseClicked(double x, double y, int bouton) {
        for (var enfant : this.children()) {
            if (enfant.mouseClicked(x, y, bouton)) {
                setFocused(enfant);
                return true;
            }
        }
        return false;
    }

    @Override
    public Music getBackgroundMusic() {
        return MUSIQUE;
    }

    /** Bandeau sombre, liseré rouge au survol. */
    static final class Bouton extends Button {
        private float survol;

        Bouton(int x, int y, int l, int h, Component texte, OnPress action) {
            super(x, y, l, h, texte, action, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int sourisX, int sourisY, float delta) {
            this.survol = Mth.approach(this.survol, isHoveredOrFocused() ? 1 : 0, delta * 0.25F);
            int x = getX();
            int y = getY();
            g.fill(x, y, x + this.width, y + this.height, (int) (110 + 70 * this.survol) << 24 | 0x0A0E18);
            g.fill(x, y, x + 2, y + this.height, this.survol > 0 ? 0xFFC0202A : 0x80C9A24A);
            g.fill(x + 2, y + this.height - 1, x + 2 + (int) ((this.width - 2) * this.survol), y + this.height, 0xFFC0202A);
            var police = net.minecraft.client.Minecraft.getInstance().font;
            g.drawString(police, getMessage(), x + 10 + (int) (4 * this.survol), y + (this.height - 8) / 2, this.survol > 0 ? 0xFFFFFFFF : 0xFFD8DEE8, true);
        }
    }
}
