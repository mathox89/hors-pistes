package fr.guetteur.client;

import fr.guetteur.Guetteur;
import fr.guetteur.GuetteurEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

public class GuetteurRenderer extends MobRenderer<GuetteurEntity, GuetteurModel> {
    private static final ResourceLocation CALME = Guetteur.id("textures/entity/guetteur.png");
    private static final ResourceLocation CHASSE = Guetteur.id("textures/entity/guetteur_chasse.png");
    private static final RenderType YEUX = RenderType.eyes(Guetteur.id("textures/entity/guetteur_yeux.png"));

    public GuetteurRenderer(EntityRendererProvider.Context contexte) {
        super(contexte, new GuetteurModel(contexte.bakeLayer(GuetteurModel.COUCHE)), 0.4F);
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return YEUX;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(GuetteurEntity e) {
        return e.enChasse() ? CHASSE : CALME;
    }
}
