package fr.guetteur.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.guetteur.Epilogue;
import fr.guetteur.PereNoelEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;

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

            /** Le maître de la tanière tombe en avant, d'un bloc, une fois à genoux. */
            @Override
            protected void setupRotations(PereNoelEntity e, PoseStack pose, float age, float lacet, float delta, float taille) {
                super.setupRotations(e, pose, age, lacet, delta, taille);
                float chute = e.chute(delta);
                if (chute > 0) {
                    float a = Mth.clamp((chute - 46) / (Epilogue.IMPACT - 46), 0, 1);
                    float genoux = Mth.clamp((chute - 24) / 18, 0, 1);
                    pose.translate(0, 0.6F * a - 0.3F * genoux * genoux * (1 - a), 0);
                    pose.mulPose(Axis.XP.rotationDegrees(-84 * a * a));
                }
            }

            @Override
            protected float getFlipDegrees(PereNoelEntity e) {
                return e.gardien() ? 0 : super.getFlipDegrees(e);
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
