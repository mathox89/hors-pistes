package fr.guetteur.client;

import com.mojang.blaze3d.systems.RenderSystem;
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
        this(contexte, modele, ombre, nom, false);
    }

    /** {@code percants} : le regard brille à pleine force et se voit à travers le brouillard. */
    protected RodeurRenderer(EntityRendererProvider.Context contexte, Function<Maillage, ? extends RodeurModel<T>> modele, float ombre, String nom, boolean percants) {
        super(contexte, modele.apply(Maillage.charger(contexte.getResourceManager(), nom)), ombre);
        this.texture = Guetteur.id("textures/entity/" + nom + ".png");
        this.peau = peau(this.texture);
        ResourceLocation regard = Guetteur.id("textures/entity/" + nom + "_yeux.png");
        this.yeux = percants ? yeuxPercants(regard) : RenderType.eyes(regard);
        this.addLayer(new RenderLayer<>(this) {
            @Override
            public void render(PoseStack pose, MultiBufferSource tampons, int lumiere, T e, float marche, float vitesse, float delta,
                    float age, float lacet, float tangage) {
                if (e instanceof RodeurEntity r && !e.isInvisible()) {
                    // Regard éteint tant qu'il observe, brûlant dès qu'il chasse.
                    getParentModel().dessinerYeux(pose, tampons.getBuffer(RodeurRenderer.this.yeux), percants || r.enChasse() ? 0xFFFFFFFF : 0xFF909090);
                }
            }
        });
    }

    /** Comme {@code RenderType.eyes}, avec un brouillard repoussé le temps du dessin. */
    private static RenderType yeuxPercants(ResourceLocation texture) {
        float[] brouillard = new float[2];
        return RenderType.create("guetteur_yeux_percants", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1 << 12, false, true,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_EYES_SHADER)
                        .setTextureState(new RenderStateShard.TextureStateShard(texture, false, false))
                        .setTransparencyState(RenderStateShard.ADDITIVE_TRANSPARENCY)
                        .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                        .setLayeringState(new RenderStateShard.LayeringStateShard("guetteur_brouillard_repousse", () -> {
                            brouillard[0] = RenderSystem.getShaderFogStart();
                            brouillard[1] = RenderSystem.getShaderFogEnd();
                            RenderSystem.setShaderFogStart(Math.min(1E6F, brouillard[0] * 1.5F));
                            RenderSystem.setShaderFogEnd(Math.min(1E6F, brouillard[1] * 1.7F));
                        }, () -> {
                            RenderSystem.setShaderFogStart(brouillard[0]);
                            RenderSystem.setShaderFogEnd(brouillard[1]);
                        }))
                        .createCompositeState(false));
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

    @Override
    protected int getBlockLightLevel(T entite, net.minecraft.core.BlockPos pos) {
        return Panique.vision(entite) ? 10 : super.getBlockLightLevel(entite, pos);
    }
}
