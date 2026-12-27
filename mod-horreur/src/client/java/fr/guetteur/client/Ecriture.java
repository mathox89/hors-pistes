package fr.guetteur.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import fr.guetteur.Guetteur;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.stb.STBTTFontinfo;
import org.lwjgl.stb.STBTruetype;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

/** Texte tracé au pixel près dans une vraie police : celles du jeu sont trop grossières pour une pierre gravée ou une plume. */
final class Ecriture implements AutoCloseable {
    private static final int MARGE = 4;

    private record Police(ByteBuffer donnees, STBTTFontinfo infos) {
    }

    /** @param haut distance du haut de l'image à la ligne de base, en pixels */
    private record Mot(ResourceLocation image, int largeur, int hauteur, int haut) {
    }

    private final Map<String, Police> polices = new HashMap<>();
    private final Map<String, Mot> mots = new HashMap<>();

    /** Largeur du texte, dans les unités de l'interface. */
    float largeur(String police, String texte, float corps) {
        Mot m = mot(police, texte, corps);
        return m == null ? 0 : (m.largeur - 2 * MARGE) / echelle();
    }

    /**
     * @param x bord gauche ; @param y ligne de base ; @param corps hauteur des lettres, accents compris
     * @param part part du texte déjà écrite, de gauche à droite
     */
    void ecrire(GuiGraphics g, String police, String texte, float x, float y, float corps, int couleur, float opacite, float part) {
        Mot m = mot(police, texte, corps);
        if (m == null || opacite <= 0.004F || part <= 0) {
            return;
        }
        float e = echelle();
        float visible = Mth.clamp(part, 0, 1);
        PoseStack pose = g.pose();
        pose.pushPose();
        // Calé sur les pixels de l'écran : les lettres restent nettes.
        pose.translate(Math.round(x * e - MARGE) / e, Math.round(y * e - m.haut) / e, 0);
        pose.scale(1 / e, 1 / e, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor((couleur >> 16 & 255) / 255F, (couleur >> 8 & 255) / 255F, (couleur & 255) / 255F, Mth.clamp(opacite, 0, 1));
        g.blit(m.image, 0, 0, 0, 0, Mth.ceil(m.largeur * visible), m.hauteur, m.largeur, m.hauteur);
        g.setColor(1, 1, 1, 1);
        pose.popPose();
    }

    void centrer(GuiGraphics g, String police, String texte, float x, float y, float corps, int couleur, float opacite) {
        ecrire(g, police, texte, x - largeur(police, texte, corps) / 2, y, corps, couleur, opacite, 1);
    }

    /** Coupe un texte trop long en plusieurs lignes. */
    List<String> couper(String police, String texte, float corps, float place) {
        List<String> lignes = new ArrayList<>();
        String ligne = "";
        for (String mot : texte.split(" ")) {
            String essai = ligne.isEmpty() ? mot : ligne + " " + mot;
            if (!ligne.isEmpty() && mesurer(police, essai, corps) > place) {
                lignes.add(ligne);
                ligne = mot;
            } else {
                ligne = essai;
            }
        }
        lignes.add(ligne);
        return lignes;
    }

    private static float echelle() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale();
    }

    private float mesurer(String police, String texte, float corps) {
        Police p = police(police);
        if (p == null) {
            return 0;
        }
        float k = STBTruetype.stbtt_ScaleForPixelHeight(p.infos, corps);
        float x = 0;
        try (MemoryStack pile = MemoryStack.stackPush()) {
            var avance = pile.mallocInt(1);
            for (int c : texte.codePoints().toArray()) {
                STBTruetype.stbtt_GetCodepointHMetrics(p.infos, c, avance, null);
                x += avance.get(0) * k;
            }
        }
        return x;
    }

    private Mot mot(String police, String texte, float corps) {
        int pixels = Math.max(6, Math.round(corps * echelle()));
        return texte.isBlank() ? null : this.mots.computeIfAbsent(police + "|" + pixels + "|" + texte, c -> tracer(police, texte, pixels));
    }

    private Mot tracer(String police, String texte, int pixels) {
        Police p = police(police);
        if (p == null) {
            return null;
        }
        int[] codes = texte.codePoints().toArray();
        float k = STBTruetype.stbtt_ScaleForPixelHeight(p.infos, pixels);
        try (MemoryStack pile = MemoryStack.stackPush()) {
            var a = pile.mallocInt(1);
            var b = pile.mallocInt(1);
            var c = pile.mallocInt(1);
            var d = pile.mallocInt(1);
            STBTruetype.stbtt_GetFontVMetrics(p.infos, a, b, null);
            int haut = Math.round(a.get(0) * k) + MARGE;
            int hauteur = haut - Math.round(b.get(0) * k) + MARGE;
            float[] places = new float[codes.length + 1];
            for (int i = 0; i < codes.length; i++) {
                STBTruetype.stbtt_GetCodepointHMetrics(p.infos, codes[i], a, null);
                int crenage = i + 1 < codes.length ? STBTruetype.stbtt_GetCodepointKernAdvance(p.infos, codes[i], codes[i + 1]) : 0;
                places[i + 1] = places[i] + (a.get(0) + crenage) * k;
            }
            int largeur = Mth.ceil(places[codes.length]) + 2 * MARGE;
            NativeImage image = new NativeImage(largeur, hauteur, true);
            for (int i = 0; i < codes.length; i++) {
                float x = places[i] + MARGE;
                float reste = x - Mth.floor(x);
                STBTruetype.stbtt_GetCodepointBitmapBoxSubpixel(p.infos, codes[i], k, k, reste, 0, a, b, c, d);
                int l = c.get(0) - a.get(0);
                int h = d.get(0) - b.get(0);
                if (l <= 0 || h <= 0) {
                    continue;
                }
                ByteBuffer lettre = MemoryUtil.memCalloc(l * h);
                STBTruetype.stbtt_MakeCodepointBitmapSubpixel(p.infos, lettre, l, h, l, k, k, reste, 0, codes[i]);
                for (int v = 0; v < h; v++) {
                    for (int u = 0; u < l; u++) {
                        int px = Mth.floor(x) + a.get(0) + u;
                        int py = haut + b.get(0) + v;
                        int force = lettre.get(v * l + u) & 255;
                        if (force > 0 && px >= 0 && py >= 0 && px < largeur && py < hauteur) {
                            image.setPixelRGBA(px, py, Math.max(force, image.getPixelRGBA(px, py) >>> 24) << 24 | 0xFFFFFF);
                        }
                    }
                }
                MemoryUtil.memFree(lettre);
            }
            // Le blanc transparent autour des lettres évite un liseré sombre.
            for (int v = 0; v < hauteur; v++) {
                for (int u = 0; u < largeur; u++) {
                    image.setPixelRGBA(u, v, image.getPixelRGBA(u, v) | 0xFFFFFF);
                }
            }
            DynamicTexture t = new DynamicTexture(image);
            t.setFilter(true, false);
            return new Mot(Minecraft.getInstance().getTextureManager().register("guetteur_mot", t), largeur, hauteur, haut);
        }
    }

    private Police police(String nom) {
        return this.polices.computeIfAbsent(nom, n -> {
            try (InputStream f = Minecraft.getInstance().getResourceManager().open(Guetteur.id("font/" + n + ".ttf"))) {
                byte[] lu = f.readAllBytes();
                ByteBuffer donnees = MemoryUtil.memAlloc(lu.length).put(lu).flip();
                STBTTFontinfo infos = STBTTFontinfo.create();
                if (STBTruetype.stbtt_InitFont(infos, donnees)) {
                    return new Police(donnees, infos);
                }
                MemoryUtil.memFree(donnees);
            } catch (IOException e) {
                LogUtils.getLogger().warn("Police {} illisible", n, e);
            }
            return null;
        });
    }

    /** À un changement de taille de fenêtre, les mots sont à retracer. */
    void effacer() {
        this.mots.values().forEach(m -> Minecraft.getInstance().getTextureManager().release(m.image));
        this.mots.clear();
    }

    @Override
    public void close() {
        effacer();
        this.polices.values().forEach(p -> MemoryUtil.memFree(p.donnees));
        this.polices.clear();
    }
}
