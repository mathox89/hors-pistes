package fr.guetteur.client;

import fr.guetteur.Guetteur;
import fr.guetteur.RodeurEntity;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** Textures attendues : {@code nom.png}, {@code nom_yeux.png} (lumineux) et {@code nom_chasse.png}. */
public class RodeurRenderer<T extends RodeurEntity> extends MobRenderer<T, RodeurModel<T>> {
    private final ResourceLocation calme;
    private final ResourceLocation chasse;

    public RodeurRenderer(EntityRendererProvider.Context contexte, RodeurModel<T> modele, float ombre, String nom) {
        super(contexte, modele, ombre);
        this.calme = Guetteur.id("textures/entity/" + nom + ".png");
        this.chasse = Guetteur.id("textures/entity/" + nom + "_chasse.png");
        RenderType yeux = RenderType.eyes(Guetteur.id("textures/entity/" + nom + "_yeux.png"));
        this.addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return yeux;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(T e) {
        return e.enChasse() ? this.chasse : this.calme;
    }
}
