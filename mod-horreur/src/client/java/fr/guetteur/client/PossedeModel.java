package fr.guetteur.client;

import fr.guetteur.RodeurEntity;
import net.minecraft.util.Mth;

/** Formes monstrueuses du lutin et de la mère Noël. */
public class PossedeModel<T extends RodeurEntity> extends RodeurModel<T> {
    private final float voute;
    private final float gueule;

    public PossedeModel(Maillage m, float voute, float gueule) {
        super(m);
        this.voute = voute;
        this.gueule = gueule;
    }

    @Override
    protected void poser(T e, float pas, float age) {
        this.torse.xRot += this.voute;
        this.tete.xRot = -this.voute * 0.8F;
        float spasme = Mth.sin(age * 0.41F + e.getId()) * Mth.sin(age * 0.19F);
        if (e.enChasse()) {
            tendreBras(age);
            this.machoire.xRot = this.gueule * (0.75F + Mth.sin(age * 0.9F) * 0.2F);
            this.tete.zRot = spasme > 0.5F ? Mth.sin(age * 4) * 0.3F : 0;
        } else {
            this.brasDroit.plier(-0.35F + pas * 0.3F, -0.9F, -0.3F);
            this.brasGauche.plier(-0.35F - pas * 0.3F, -0.9F, -0.3F);
            this.machoire.xRot = this.gueule * 0.25F;
            this.tete.zRot = 0.4F + spasme * 0.1F;
        }
    }

    @Override
    protected float flexion() {
        return 0.2F;
    }

    @Override
    protected float ouvertureMaximale() {
        return this.gueule;
    }
}
