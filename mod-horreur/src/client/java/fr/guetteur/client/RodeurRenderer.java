package fr.guetteur.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import fr.guetteur.Guetteur;
import fr.guetteur.RodeurEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/** Fichiers attendus : {@code maillages/nom.bin}, {@code nom.png} et {@code nom_yeux.png} (lumineux). */
public class RodeurRenderer<T extends Mob> extends MobRenderer<T, RodeurModel<T>> {
    private static final Map<ResourceLocation, RenderType> PEAUX = new HashMap<>();

    private final ResourceLocation texture;
    private final RenderType peau;
    private final RenderType yeux;

    public RodeurRenderer(EntityRendererProvider.Context contexte, Function<Maillage, ? extends RodeurModel<T>> modele, float ombre, String nom) {
        super(contexte, modele.apply(Maillage.charger(contexte.getResourceManager(), nom)), ombre);
        this.texture = Guetteur.id("textures/entity/" + nom + ".png");
        this.peau = peau(this.texture);
        this.yeux = RenderType.eyes(Guetteur.id("textures/entity/" + nom + "_yeux.png"));
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource tampons, int lumiere, T e, float marche, float vitesse, float delta,
                    float age, float lacet, float tangage) {
                if (e instanceof RodeurEntity r && !e.isInvisible()) {
                    // Regard éteint tant qu'il observe, brûlant dès qu'il chasse.
                    getParentModel().dessinerYeux(pose, tampons.getBuffer(RodeurRenderer.this.yeux), r.enChasse() ? 0xFFFFFFFF : 0xFF909090);
                }
            }
        });
    }

    /** Comme {@code entityCutoutNoCull}, mais avec une texture lissée : le grain fin scintillerait sinon. */
    static RenderType peau(ResourceLocation texture) {
        return PEAUX.computeIfAbsent(texture, RodeurRenderer::creerPeau);
    }

    private static RenderType creerPeau(ResourceLocation texture) {
        return RenderType.create("guetteur_peau", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 18, true, false,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, true, false))
                        .setTransparencyState(RenderStateShard.NO_TRANSPARENCY)
                        .setCullState(RenderStateShard.NO_CULL)
                        .setLightmapState(RenderStateShard.LIGHTMAP)
                        .setOverlayState(RenderStateShard.OVERLAY)
                        .createCompositeState(true));
    }

    @Override
    protected RenderType getRenderType(T e, boolean visible, boolean translucide, boolean contour) {
        return visible ? this.peau : super.getRenderType(e, false, translucide, contour);
    }

    @Override
    public ResourceLocation getTextureLocation(T e) {
        return this.texture;
    }

    RenderType peau() {
        return this.peau;
    }

    RenderType yeux() {
        return this.yeux;
    }
}
