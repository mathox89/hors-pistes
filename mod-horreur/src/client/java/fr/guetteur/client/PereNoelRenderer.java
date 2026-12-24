package fr.guetteur.client;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.guetteur.PereNoelEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** Au village il a la taille d'un homme ; dans la forêt, c'est un géant. */
public class PereNoelRenderer extends RodeurRenderer<PereNoelEntity> {
    private static final float TAILLE = 1.2F;

    private final RodeurRenderer<PereNoelEntity> geant;

    public PereNoelRenderer(EntityRendererProvider.Context contexte) {
        super(contexte, PereNoelModel::new, 0.8F, "pere_noel");
        this.geant = new RodeurRenderer<>(contexte, PereNoelGeantModel::new, 1.3F, "pere_noel_geant", true) {
            @Override
            protected void scale(PereNoelEntity e, PoseStack pose, float delta) {
                pose.scale(TAILLE, TAILLE, TAILLE);
            }
        };
    }

    /** C'est son visage à lui qui surgit à l'écran. */
    RodeurRenderer<PereNoelEntity> geant() {
        return this.geant;
    }

    @Override
    public void render(PereNoelEntity e, float lacet, float delta, PoseStack pose, MultiBufferSource tampons, int lumiere) {
        if (e.geant()) {
            this.geant.render(e, lacet, delta, pose, tampons, lumiere);
        } else {
            super.render(e, lacet, delta, pose, tampons, lumiere);
        }
    }
}
