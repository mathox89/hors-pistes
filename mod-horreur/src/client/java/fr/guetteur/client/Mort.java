package fr.guetteur.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.guetteur.Guetteur;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Les façons de montrer la mort. */
interface Mort {
    /** @param x milieu ; @param y ligne de base */
    record Bouton(float x, float y, float corps, String police, int couleur, int vif, float ombre) {
    }

    int numero();

    void dessiner(EcranMort e, GuiGraphics g, float t);

    Bouton bouton(int rang, float l, float h);

    /** Secondes avant que les choix paraissent. */
    default float choix() {
        return 2.2F;
    }

    static Mort choisir() {
        return switch (Integer.getInteger("guetteur.mort", 1)) {
            case 2 -> new Gel();
            case 3 -> new Tombe();
            case 4 -> new Liste();
            case 5 -> new Camera();
            default -> new Visage();
        };
    }

    /** Dans le noir, l'assassin. D'abord ses yeux. */
    final class Visage implements Mort {
        /** Place des yeux sur l'image de chaque visage : x, y, x, y. */
        private static final float[][] YEUX = {
            {0.386F, 0.418F, 0.586F, 0.436F}, {0.396F, 0.468F, 0.571F, 0.471F}, {0.368F, 0.468F, 0.604F, 0.489F},
            {0.386F, 0.461F, 0.593F, 0.468F}, {0.375F, 0.418F, 0.586F, 0.418F}, {0.39F, 0.44F, 0.59F, 0.44F}};

        @Override
        public int numero() {
            return 0;
        }

        @Override
        public void dessiner(EcranMort e, GuiGraphics g, float t) {
            float l = g.guiWidth();
            float h = g.guiHeight();
            int k = Math.max(0, e.tueur);
            ShaderInstance s = EcranMort.visage();
            if (s != null) {
                s.setSampler("Ferme", e.texture(Guetteur.id("textures/gui/visages/" + k + "_0.png")));
                s.setSampler("Ouvert", e.texture(Guetteur.id("textures/gui/visages/" + k + "_1.png")));
                float[] y = YEUX[k];
                EcranMort.couvrir(s, "Temps", t, "Format", l / h, "Ax", y[0], "Ay", y[1], "Bx", y[2], "By", y[3]);
            }
            String titre = I18n.get(e.tueur < 0 ? "guetteur.mort.titre" : e.tueur >= 4 ? "guetteur.mort.elle" : "guetteur.mort.il");
            float a = EcranMort.doux(1.4F, 3.2F, t);
            e.encre.centrer(g, "fell", titre, l * 0.27F, h * 0.46F, h * 0.17F, 0xC9BFB4, a);
            float y = h * 0.55F;
            for (String ligne : e.encre.couper("fell", e.cause, h * 0.042F, l * 0.38F)) {
                e.encre.centrer(g, "fell", ligne, l * 0.27F, y, h * 0.042F, 0x8A2A22, EcranMort.doux(2, 3.6F, t));
                y += h * 0.046F;
            }
        }

        @Override
        public Bouton bouton(int rang, float l, float h) {
            return new Bouton(l * 0.27F, h * (0.76F + 0.075F * rang), h * 0.05F, "fell", rang == 0 ? 0xB5ADA5 : 0x75706B, 0xE0402F, 0);
        }
    }

    /** Le givre gagne l'écran, la respiration s'arrête. */
    final class Gel implements Mort {
        @Override
        public int numero() {
            return 1;
        }

        @Override
        public void dessiner(EcranMort e, GuiGraphics g, float t) {
            float l = g.guiWidth();
            float h = g.guiHeight();
            ShaderInstance s = EcranMort.gel();
            if (s != null) {
                s.setSampler("Image", e.monde().getColorTextureId());
                ResourceLocation givre = Guetteur.id("textures/gui/mort/givre.png");
                e.texture(givre);
                net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(givre).setFilter(true, false);
                s.setSampler("Givre", e.texture(givre));
                EcranMort.couvrir(s, "Temps", t, "Format", l / h);
            }
            float a = EcranMort.doux(1.8F, 3.4F, t);
            String titre = I18n.get("guetteur.mort.gel");
            e.encre.centrer(g, "cinzel", titre, l / 2 + h * 0.004F, h * 0.474F, h * 0.115F, 0x06121F, a * 0.8F);
            e.encre.centrer(g, "cinzel", titre, l / 2, h * 0.47F, h * 0.115F, 0xEAF6FF, a);
            float y = h * 0.555F;
            for (String ligne : e.encre.couper("fell", e.cause, h * 0.045F, l * 0.6F)) {
                e.encre.centrer(g, "fell", ligne, l / 2, y, h * 0.045F, 0xA9C6DC, EcranMort.doux(2.2F, 3.8F, t));
                y += h * 0.05F;
            }
        }

        @Override
        public Bouton bouton(int rang, float l, float h) {
            return new Bouton(l / 2 + (rang == 0 ? -1 : 1) * h * 0.24F, h * 0.76F, h * 0.046F, "cinzel", 0xBFD8EA, 0xFFFFFF, 0.8F);
        }
    }

    /** Une pierre dans la neige, à ton nom. */
    final class Tombe implements Mort {
        private static final ResourceLocation IMAGE = Guetteur.id("textures/gui/mort/tombe.png");
        private static final ResourceLocation HALO = Guetteur.id("textures/gui/halo.png");

        @Override
        public int numero() {
            return 2;
        }

        @Override
        public void dessiner(EcranMort e, GuiGraphics g, float t) {
            Cadre c = Cadre.couvrir(g, 1.0F + 0.05F * EcranMort.doux(0, 14, t));
            net.minecraft.client.Minecraft.getInstance().getTextureManager().getTexture(IMAGE).setFilter(true, false);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF000000);
            float clair = EcranMort.doux(0.2F, 2.2F, t);
            float feu = 0.9F + 0.06F * Mth.sin(t * 9) + 0.05F * Mth.sin(t * 23.7F + 1);
            EcranMort.image(g, IMAGE, c.x, c.y, c.l, c.h, clair, clair, clair, 1, false);
            // La lanterne vacille.
            lueur(g, c, 0.172F, 0.80F, 0.75F, 1F, 0.52F, 0.18F, clair * 0.30F * feu);
            lueur(g, c, 0.172F, 0.80F, 0.16F, 1F, 0.70F, 0.35F, clair * 0.55F * feu);
            // Entre les arbres, quelque chose attend que tu partes.
            float yeux = EcranMort.doux(4.5F, 6.5F, t) * (t % 5.3F < 0.16F ? 0 : 1);
            for (int i = 0; i < 2; i++) {
                float x = 0.772F + 0.0125F * i;
                lueur(g, c, x, 0.262F + 0.002F * i, 0.055F, 1F, 0.25F, 0.12F, yeux * 0.35F);
                lueur(g, c, x, 0.262F + 0.002F * i, 0.014F, 1F, 0.85F, 0.7F, yeux);
            }
            float h = c.h;
            float a = EcranMort.doux(0.9F, 2.4F, t);
            graver(e, g, "cinzel", I18n.get("guetteur.mort.repose"), c.x + c.l * 0.5F, c.y + h * 0.305F, h * 0.052F, a);
            float corps = h * 0.105F;
            float place = c.l * 0.285F;
            float large = e.encre.largeur("cinzel", e.nom(), corps);
            corps *= Math.min(1, place / Math.max(1, large));
            graver(e, g, "cinzel", e.nom(), c.x + c.l * 0.5F, c.y + h * 0.43F, corps, a);
            float y = c.y + h * 0.54F;
            for (String ligne : e.encre.couper("fell", e.cause, h * 0.056F, place)) {
                graver(e, g, "fell", ligne, c.x + c.l * 0.5F, y, h * 0.056F, a);
                y += h * 0.06F;
            }
            graver(e, g, "cinzel", I18n.get("guetteur.mort.jour", e.jour()), c.x + c.l * 0.5F, y + h * 0.05F, h * 0.046F, a);
            neige(e, g, c, t, clair);
            g.fillGradient(0, (int) (g.guiHeight() * 0.84F), g.guiWidth(), g.guiHeight(), 0, 0xB0000208);
        }

        private static void lueur(GuiGraphics g, Cadre c, float x, float y, float taille, float r, float v, float b, float a) {
            float d = taille * c.h;
            EcranMort.image(g, HALO, c.x + c.l * x - d / 2, c.y + c.h * y - d / 2, d, d, r, v, b, a, true);
        }

        /** Le creux est sombre, son bord du bas accroche la lumière. */
        private static void graver(EcranMort e, GuiGraphics g, String police, String texte, float x, float y, float corps, float a) {
            float d = Math.max(corps * 0.028F, 0.25F);
            e.encre.centrer(g, police, texte, x + d, y + d * 1.2F, corps, 0xC9D4E4, a * 0.55F);
            e.encre.centrer(g, police, texte, x - d * 0.6F, y - d * 0.6F, corps, 0x000000, a * 0.55F);
            e.encre.centrer(g, police, texte, x, y, corps, 0x030406, a);
        }

        private static void neige(EcranMort e, GuiGraphics g, Cadre c, float t, float a) {
            Random hasard = new Random(e.graine);
            float l = g.guiWidth();
            float h = g.guiHeight();
            for (int i = 0; i < 150; i++) {
                float pres = hasard.nextFloat();
                pres *= pres * pres;
                float vitesse = 0.05F + 0.16F * pres + 0.03F * hasard.nextFloat();
                float y = (hasard.nextFloat() + t * vitesse) % 1.1F - 0.05F;
                float x = hasard.nextFloat() * 1.2F - 0.1F + 0.012F * Mth.sin(t * (0.5F + hasard.nextFloat()) + i) - 0.10F * y;
                float d = h * (0.010F + 0.045F * pres);
                EcranMort.image(g, HALO, x * l - d / 2, y * h - d / 2, d, d, 0.85F, 0.92F, 1F, a * (0.75F - 0.45F * pres), true);
            }
        }

        @Override
        public Bouton bouton(int rang, float l, float h) {
            return new Bouton(l / 2 + (rang == 0 ? -1 : 1) * h * 0.24F, h * 0.955F, h * 0.042F, "cinzel", 0xD5DDE8, 0xFFB45A, 0.9F);
        }
    }

    /** La liste du Père Noël : une plume ajoute un nom, puis le raye. */
    final class Liste implements Mort {
        private static final ResourceLocation IMAGE = Guetteur.id("textures/gui/mort/liste.png");
        private static final ResourceLocation TRAIT = Guetteur.id("textures/gui/mort/trait.png");
        private static final ResourceLocation HALO = Guetteur.id("textures/gui/halo.png");
        private static final String[] NOMS = {"Elias", "Jeanne", "Paul", "Rose", "Anselme"};
        private static final float ECRIT = 1.0F;
        private static final float RAYE = 2.7F;

        @Override
        public int numero() {
            return 3;
        }

        @Override
        public void dessiner(EcranMort e, GuiGraphics g, float t) {
            Cadre c = Cadre.couvrir(g, 1.0F + 0.06F * EcranMort.doux(0, 4, t));
            var textures = net.minecraft.client.Minecraft.getInstance().getTextureManager();
            textures.getTexture(IMAGE).setFilter(true, false);
            textures.getTexture(TRAIT).setFilter(true, false);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0xFF000000);
            float flamme = 0.93F + 0.04F * Mth.sin(t * 8) + 0.04F * Mth.sin(t * 19.3F + 2);
            float clair = EcranMort.doux(0, 1, t) * flamme;
            EcranMort.image(g, IMAGE, c.x, c.y, c.l, c.h, clair, clair, clair, 1, false);
            float d = c.h * 0.9F;
            EcranMort.image(g, HALO, c.x + c.l * 0.075F - d / 2, c.y + c.h * 0.36F - d / 2, d, d, 1, 0.5F, 0.16F, clair * 0.20F, true);
            // La flamme, vue d'en haut.
            float f = c.h * (0.060F + 0.010F * Mth.sin(t * 11));
            EcranMort.image(g, HALO, c.x + c.l * 0.0575F - f / 2, c.y + c.h * 0.355F - f / 2, f, f, 1, 0.85F, 0.45F, clair, true);
            float h = c.h;
            float x = c.x + c.l * 0.5F;
            e.encre.centrer(g, "fell", I18n.get("guetteur.mort.liste"), x, c.y + h * 0.175F, h * 0.090F, 0x1C0A04, clair);
            Random hasard = new Random(5);
            float corps = h * 0.070F;
            float bord = c.x + c.l * 0.325F;
            for (int i = 0; i < NOMS.length; i++) {
                float y = c.y + h * (0.285F + 0.078F * i);
                float dx = h * 0.03F * hasard.nextFloat();
                e.encre.ecrire(g, "plume", NOMS[i], bord + dx, y, corps, 0x1A0D06, clair * 0.95F, 1);
                float l = e.encre.largeur("plume", NOMS[i], corps);
                raye(g, bord + dx - h * 0.02F, y - corps * 0.52F, l + h * 0.04F, corps * 0.50F, 1, 0.30F, 0.05F, 0.03F, clair * 0.72F);
            }
            float y = c.y + h * 0.71F;
            float grand = h * 0.105F;
            float place = c.l * 0.36F;
            grand *= Math.min(1, place / Math.max(1, e.encre.largeur("plume", e.nom(), grand)));
            e.encre.ecrire(g, "plume", e.nom(), bord, y, grand, 0x170A06, clair * 0.95F, (t - ECRIT) / 1.3F);
            float l = e.encre.largeur("plume", e.nom(), grand);
            float coup = Mth.clamp((t - RAYE) / 0.28F, 0, 1);
            raye(g, bord - h * 0.035F, y - grand * 0.66F, l + h * 0.08F, grand * 0.95F, coup, 0.52F, 0.02F, 0.01F, clair * 0.88F);
            float yc = y + h * 0.075F;
            for (String ligne : e.encre.couper("fell", e.cause, h * 0.046F, c.l * 0.38F)) {
                e.encre.centrer(g, "fell", ligne, x, yc, h * 0.046F, 0x4A0A05, clair * EcranMort.doux(RAYE + 0.3F, RAYE + 1.2F, t));
                yc += h * 0.04F;
            }
        }

        /** @param part longueur déjà tracée */
        private static void raye(GuiGraphics g, float x, float y, float l, float h, float part, float r, float v, float b, float a) {
            if (part <= 0) {
                return;
            }
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(x, y, 0);
            pose.scale(l / 256, h / 256, 1);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.setColor(r, v, b, a);
            g.blit(TRAIT, 0, 0, 0, 0, Mth.ceil(256 * part), 256, 256, 256);
            g.setColor(1, 1, 1, 1);
            pose.popPose();
        }

        @Override
        public Bouton bouton(int rang, float l, float h) {
            return new Bouton(l / 2 + (rang == 0 ? -1 : 1) * h * 0.20F, h * 0.925F, h * 0.050F, "fell", 0x140703, 0xA01208, 0);
        }
    }

    /** La caméra tombe, l'image se brouille ; quelqu'un la ramasse. */
    final class Camera implements Mort {
        @Override
        public int numero() {
            return 4;
        }

        @Override
        public float choix() {
            return 3.2F;
        }

        @Override
        public void dessiner(EcranMort e, GuiGraphics g, float t) {
            float l = g.guiWidth();
            float h = g.guiHeight();
            ShaderInstance s = EcranMort.camera();
            if (s != null) {
                s.setSampler("Image", e.monde().getColorTextureId());
                s.setSampler("Visage", e.texture(Guetteur.id("textures/gui/visages/" + Math.max(0, e.tueur) + "_2.png")));
                EcranMort.couvrir(s, "Temps", t, "Format", l / h);
            }
            boolean perdu = t > 3.1F;
            float corps = h * 0.06F;
            int total = (int) (Math.min(t, 3.1F) * 25) + 8425;
            String heure = String.format("%02d:%02d:%02d:%02d", 3, total / 1500 % 60, total / 25 % 60, total % 25);
            if (!perdu && t % 1 < 0.6F) {
                pastille(g, l * 0.078F, h * 0.12F, h * 0.016F);
                ligne(e, g, "REC", l * 0.105F, h * 0.14F, corps, 0xE84038);
            } else if (perdu) {
                carre(g, l * 0.078F, h * 0.12F, h * 0.028F, h * 0.028F, 0xE0D8D8D8);
                ligne(e, g, "STOP", l * 0.105F, h * 0.14F, corps, 0xD8D8D8);
            }
            ligne(e, g, heure, l * 0.075F, h * 0.90F, corps, 0xD8D8D8);
            String jour = I18n.get("guetteur.mort.jour", e.jour()).toUpperCase(java.util.Locale.ROOT);
            ligne(e, g, jour, l * 0.925F - e.encre.largeur("ecran", jour, corps), h * 0.90F, corps, 0xD8D8D8);
            if (perdu) {
                float a = EcranMort.doux(3.1F, 3.3F, t) * (t % 2.2F > 0.12F ? 1 : 0.4F);
                String titre = I18n.get("guetteur.mort.signal");
                float x = l / 2 + (Mth.sin(t * 37) > 0.96F ? h * 0.02F : 0);
                e.encre.centrer(g, "ecran", titre, x - h * 0.005F, h * 0.47F, h * 0.19F, 0xC02828, a * 0.6F);
                e.encre.centrer(g, "ecran", titre, x + h * 0.005F, h * 0.47F, h * 0.19F, 0x2890C8, a * 0.6F);
                e.encre.centrer(g, "ecran", titre, x, h * 0.47F, h * 0.19F, 0xEDEDED, a);
                float y = h * 0.56F;
                for (String morceau : e.encre.couper("ecran", e.cause, h * 0.055F, l * 0.7F)) {
                    e.encre.centrer(g, "ecran", morceau, l / 2, y, h * 0.055F, 0xB8B8B8, a);
                    y += h * 0.055F;
                }
            }
        }

        private static void pastille(GuiGraphics g, float x, float y, float rayon) {
            int n = 9;
            for (int i = 0; i < n; i++) {
                float v = (i + 0.5F) / n * 2 - 1;
                float m = rayon * Mth.sqrt(1 - v * v);
                carre(g, x + rayon * 0.9F, y + v * rayon, m * 2, rayon * 2 / n, 0xF0E84038);
            }
        }

        private static void carre(GuiGraphics g, float x, float y, float l, float h, int couleur) {
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(x - l / 2, y - h / 2, 0);
            pose.scale(l, h, 1);
            g.fill(0, 0, 1, 1, couleur);
            g.flush();
            pose.popPose();
        }

        private static void ligne(EcranMort e, GuiGraphics g, String texte, float x, float y, float corps, int couleur) {
            float d = corps * 0.04F;
            e.encre.ecrire(g, "ecran", texte, x + d, y + d, corps, 0, 0.7F, 1);
            e.encre.ecrire(g, "ecran", texte, x, y, corps, couleur, 0.92F, 1);
        }

        @Override
        public Bouton bouton(int rang, float l, float h) {
            return new Bouton(l / 2 + (rang == 0 ? -1 : 1) * h * 0.24F, h * 0.75F, h * 0.062F, "ecran", 0xC8C8C8, 0xFF5548, 0.7F);
        }
    }

    /** Où se trouve une image seize neuvièmes qui remplit l'écran. */
    record Cadre(float x, float y, float l, float h) {
        static Cadre couvrir(GuiGraphics g, float zoom) {
            float l = Math.max(g.guiWidth(), g.guiHeight() * 16F / 9) * zoom;
            float h = l * 9 / 16;
            return new Cadre((g.guiWidth() - l) / 2, (g.guiHeight() - h) / 2, l, h);
        }
    }
}
