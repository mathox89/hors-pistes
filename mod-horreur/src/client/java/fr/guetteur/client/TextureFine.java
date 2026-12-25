package fr.guetteur.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.MipmapGenerator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Texture haute définition avec ses versions réduites : de loin, le grain de la peau se fond au lieu de scintiller. */
final class TextureFine extends AbstractTexture {
    private static final int NIVEAUX = 4;

    private final ResourceLocation lieu;

    private TextureFine(ResourceLocation lieu) {
        this.lieu = lieu;
    }

    static void inscrire(ResourceLocation lieu) {
        Minecraft.getInstance().getTextureManager().register(lieu, new TextureFine(lieu));
    }

    @Override
    public void load(ResourceManager ressources) throws IOException {
        NativeImage image;
        try (InputStream f = ressources.open(this.lieu)) {
            image = NativeImage.read(f);
        }
        if (RenderSystem.isOnRenderThreadOrInit()) {
            envoyer(image);
        } else {
            RenderSystem.recordRenderCall(() -> envoyer(image));
        }
    }

    private void envoyer(NativeImage image) {
        NativeImage[] niveaux = MipmapGenerator.generateMipLevels(new NativeImage[] {image}, NIVEAUX);
        TextureUtil.prepareImage(getId(), NIVEAUX, image.getWidth(), image.getHeight());
        for (int i = 0; i < niveaux.length; i++) {
            niveaux[i].upload(i, 0, 0, 0, 0, niveaux[i].getWidth(), niveaux[i].getHeight(), true, true, true, true);
        }
    }
}
