package fr.guetteur.client;

import fr.guetteur.CinematiquePayload;
import fr.guetteur.Sons;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

/** L'histoire d'Élias, ou sa conclusion, en plans successifs. Échap, Espace ou Entrée la passent. */
public class CinematiqueScreen extends Screen {
    /** Un plan : image, durée, cadrage de départ et d'arrivée (zoom, x, y), son d'ouverture. */
    private record Plan(String image, float duree, float z1, float x1, float y1, float z2, float x2, float y2, SoundEvent son, float hauteur) {
    }

    private static final List<Plan> PLANS = List.of(
            new Plan("village", 7.5F, 1.05F, -0.6F, 0, 1.25F, 0.3F, -0.2F, SoundEvents.BELL_BLOCK, 0.6F),
            new Plan("lanterne", 7, 1.3F, 0, 0.3F, 1.08F, 0, 0, SoundEvents.LANTERN_PLACE, 0.7F),
            new Plan("vide", 7.5F, 1.08F, 0.5F, 0, 1.22F, -0.4F, 0.2F, SoundEvents.FIRE_EXTINGUISH, 0.6F),
            new Plan("guetteur", 7, 1.02F, 0, 0, 1.45F, 0, 0, SoundEvents.WARDEN_HEARTBEAT, 0.8F),
            new Plan("pere_noel", 7.5F, 1.18F, 0.4F, -2.3F, 1.12F, -0.1F, -2.3F, Sons.GRELOTS, 0.7F),
            new Plan("krampus", 7, 1.25F, 0, 0.4F, 1.1F, 0, -0.2F, Sons.CHAINES, 0.8F),
            new Plan("fabrique", 7.5F, 1.05F, -0.5F, 0, 1.2F, 0.4F, 0, SoundEvents.WITCH_CELEBRATE, 1.8F),
            new Plan("fin", 8, 1.35F, 0, 0, 1.04F, 0, 0, SoundEvents.WOODEN_DOOR_CLOSE, 0.5F));
    private static final List<Plan> FIN = List.of(
            new Plan("fin_ombre", 7.5F, 1.35F, 0, 0.3F, 1.05F, 0, 0, SoundEvents.WARDEN_DEATH, 0.7F),
            new Plan("fin_aube", 7.5F, 1.25F, 0.5F, 0.2F, 1.05F, -0.3F, 0, SoundEvents.BELL_BLOCK, 0.8F),
            new Plan("fin_enfants", 7.5F, 1.05F, 0, 0, 1.3F, 0, -0.4F, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.7F),
            new Plan("fin_anselme", 7.5F, 1.25F, -0.4F, 0, 1.1F, 0.1F, 0, SoundEvents.WOODEN_DOOR_OPEN, 0.8F),
            new Plan("fin_lutins", 7, 1.05F, 0.5F, 0, 1.2F, -0.4F, 0, Sons.GRELOTS, 1),
            new Plan("fin_elias", 8.5F, 1.25F, 0.3F, 0, 1.06F, 0, 0, SoundEvents.LANTERN_PLACE, 0.7F),
            new Plan("fin_fete", 9, 1.3F, 0, -0.3F, 1.04F, 0, 0, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 0.9F),
            // Carton final, sur fond noir.
            new Plan(null, 7, 1, 0, 0, 1, 0, 0, SoundEvents.BELL_BLOCK, 1));
    private static final float FONDU = 1.1F;

    /** Temps pendant lequel les touches sont ignorées : le joueur pouvait être en train de sauter. */
    private static final int DELAI_TOUCHES = 1500;

    private final Screen retour;
    private final int film;
    private final List<Plan> plans;
    private long debut = -1;
    private int entame = -1;
    private SoundInstance musique;

    /** @param retour écran à rouvrir à la fin, ou null pour revenir au jeu */
    public CinematiqueScreen(Screen retour, int film) {
        super(Component.translatable("titre.guetteur.histoire"));
        this.film = film;
        this.plans = film == CinematiquePayload.DEBUT ? PLANS : FIN;
        this.retour = retour;
    }

    @Override
    protected void init() {
        if (this.debut < 0) {
            this.debut = Util.getMillis();
            this.minecraft.getMusicManager().stopPlaying();
            this.musique = SimpleSoundInstance.forMusic(this.film == CinematiquePayload.DEBUT ? Sons.MUSIQUE_NOEL : Sons.AMBIANCE_JOUR);
            this.minecraft.getSoundManager().play(this.musique);
        }
    }

    @Override
    public void render(GuiGraphics g, int sourisX, int sourisY, float delta) {
        float s = (Util.getMillis() - this.debut) / 1000F;
        float t = s;
        int i = 0;
        while (i < this.plans.size() && t >= this.plans.get(i).duree) {
            t -= this.plans.get(i).duree;
            i++;
        }
        g.fill(0, 0, this.width, this.height, 0xFF000000);
        if (i == this.plans.size()) {
            onClose();
            return;
        }
        Plan p = this.plans.get(i);
        if (this.entame != i) {
            this.entame = i;
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(p.son, p.hauteur, 0.6F));
        }
        // Chaque plan sort du noir et y retourne.
        float voile = Math.min(1, Math.min(t / FONDU, (p.duree - t) / FONDU));
        float a = t / p.duree;
        if (p.image == null) {
            carton(g, s, t, voile);
            return;
        }
        Tableau.dessiner(g, p.image, this.width, this.height, Mth.lerp(a, p.z1, p.z2), Mth.lerp(a, p.x1, p.x2), Mth.lerp(a, p.y1, p.y2), voile);
        Neige.dessiner(g, this.width, this.height, s, 0.75F * voile);

        int bande = this.height / 8;
        g.fill(0, 0, this.width, bande, 0xFF000000);
        g.fill(0, this.height - bande, this.width, this.height, 0xFF000000);
        g.fillGradient(0, this.height - bande - 70, this.width, this.height - bande, 0, 0xD0000000);

        float lisible = Mth.clamp(Math.min((t - 0.7F) / 0.9F, (p.duree - t - 0.2F) / 0.8F), 0, 1);
        int alpha = (int) (lisible * 255);
        if (alpha > 8) {
            sousTitre(g, this.font, Component.translatable(texte(i)), this.width, this.height - bande, alpha);
        }
        g.drawString(this.font, Component.translatable("cinematique.guetteur.passer"),
                this.width - 12 - this.font.width(Component.translatable("cinematique.guetteur.passer")), this.height - 14, 0x80FFFFFF, false);
    }

    /** Phrase centrée, juste au-dessus de {@code bas}. */
    static void sousTitre(GuiGraphics g, Font police, Component texte, int largeur, int bas, int alpha) {
        List<FormattedCharSequence> lignes = police.split(texte, Math.min(largeur - 60, 300));
        float taille = largeur >= 420 ? 1.35F : 1;
        g.pose().pushPose();
        g.pose().translate(largeur / 2F, bas - 12 - lignes.size() * 11 * taille, 0);
        g.pose().scale(taille, taille, 1);
        for (int n = 0; n < lignes.size(); n++) {
            g.drawString(police, lignes.get(n), -police.width(lignes.get(n)) / 2, n * 11, alpha << 24 | 0xF4EEDF, true);
        }
        g.pose().popPose();
    }

    private String texte(int plan) {
        if (this.film == CinematiquePayload.DEBUT) {
            return "cinematique.guetteur." + plan;
        }
        // Le plan de la tombe d'Élias dépend du choix fait au rituel.
        String cle = "cinematique.guetteur.fin." + plan;
        return this.film == CinematiquePayload.FIN_OMBRE && "fin_elias".equals(this.plans.get(plan).image) ? cle + ".ombre" : cle;
    }

    /** « Fin », sous la neige. */
    private void carton(GuiGraphics g, float s, float t, float voile) {
        Neige.dessiner(g, this.width, this.height, s, 0.75F * voile);
        int alpha = (int) (Mth.clamp(voile, 0, 1) * 255);
        if (alpha > 8) {
            carton(g, this.font, this.width, this.height, alpha);
        }
    }

    static void carton(GuiGraphics g, Font police, int largeur, int hauteur, int alpha) {
        g.pose().pushPose();
        g.pose().translate(largeur / 2F, hauteur / 2F - 34, 0);
        g.pose().scale(4, 4, 1);
        g.drawCenteredString(police, Component.translatable("cinematique.guetteur.fin.titre"), 0, 0, alpha << 24 | 0xF0D080);
        g.pose().popPose();
        g.drawCenteredString(police, Component.translatable("cinematique.guetteur.fin.merci"), largeur / 2, hauteur / 2 + 14, alpha << 24 | 0xF4EEDF);
    }

    @Override
    public void renderBackground(GuiGraphics g, int sourisX, int sourisY, float delta) {
    }

    @Override
    public boolean keyPressed(int touche, int code, int modificateurs) {
        if (Util.getMillis() - this.debut < DELAI_TOUCHES) {
            return true;
        }
        if (touche == org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE || touche == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER) {
            onClose();
            return true;
        }
        return super.keyPressed(touche, code, modificateurs);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(this.retour);
    }

    @Override
    public void removed() {
        this.minecraft.getSoundManager().stop(this.musique);
    }
}
