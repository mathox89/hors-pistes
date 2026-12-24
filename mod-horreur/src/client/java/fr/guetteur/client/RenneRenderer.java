package fr.guetteur.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.guetteur.Guetteur;
import fr.guetteur.RenneEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class RenneRenderer extends MobRenderer<RenneEntity, RenneModel> {
    private static final ResourceLocation TEXTURE = Guetteur.id("textures/entity/renne.png");

    public RenneRenderer(EntityRendererProvider.Context contexte) {
        super(contexte, new RenneModel(Maillage.charger(contexte.getResourceManager(), "renne")), 0.7F);
    }

    @Override
    protected void scale(RenneEntity e, PoseStack pose, float delta) {
        float taille = e.isBaby() ? 0.5F : 1;
        pose.scale(taille, taille, taille);
    }

    @Override
    protected RenderType getRenderType(RenneEntity e, boolean visible, boolean translucide, boolean contour) {
        return visible ? RodeurRenderer.peau(TEXTURE) : super.getRenderType(e, false, translucide, contour);
    }

    @Override
    public ResourceLocation getTextureLocation(RenneEntity e) {
        return TEXTURE;
    }
}
