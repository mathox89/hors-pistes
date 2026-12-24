package fr.guetteur.client;

import fr.guetteur.RodeurEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Marche, posture courbée et bras tendus, communs aux trois créatures. */
public abstract class RodeurModel<T extends RodeurEntity> extends HierarchicalModel<T> {
    private static final float ANGLE_JAMBES = 0.95F;
    private static final float ANGLE_TORSE = 1.1F;

    private final ModelPart racine;
    protected final ModelPart tete;
    protected final ModelPart corps;
    protected final ModelPart brasDroit;
    protected final ModelPart brasGauche;
    private final ModelPart jambeDroite;
    private final ModelPart jambeGauche;
    private final float baisseHanches;
    private final float baisseCou;
    private final float avanceCou;

    protected RodeurModel(ModelPart racine, float jambes, float torse) {
        this.racine = racine;
        this.tete = racine.getChild("tete");
        this.corps = racine.getChild("corps");
        this.brasDroit = racine.getChild("bras_droit");
        this.brasGauche = racine.getChild("bras_gauche");
        this.jambeDroite = racine.getChild("jambe_droite");
        this.jambeGauche = racine.getChild("jambe_gauche");
        this.baisseHanches = jambes * (1 - Mth.cos(ANGLE_JAMBES));
        this.baisseCou = this.baisseHanches + torse * (1 - Mth.cos(ANGLE_TORSE));
        this.avanceCou = torse * Mth.sin(ANGLE_TORSE);
    }

    /** Pose propre à la créature, avant l'éventuelle courbure. */
    protected abstract void poser(T e, float pas, float age);

    /** Voûte permanente, de 0 à 1. */
    protected float voute() {
        return 0;
    }

    @Override
    public ModelPart root() {
        return this.racine;
    }

    @Override
    public void setupAnim(T e, float marche, float vitesse, float age, float lacet, float tangage) {
        this.racine.getAllParts().forEach(ModelPart::resetPose);
        this.tete.yRot = lacet * Mth.DEG_TO_RAD;
        this.tete.xRot = tangage * Mth.DEG_TO_RAD;
        float pas = Mth.cos(marche * 0.6F) * vitesse;
        this.jambeDroite.xRot = pas;
        this.jambeGauche.xRot = -pas;
        poser(e, pas, age);

        float c = Math.max(voute(), e.courbure(age - e.tickCount));
        if (c > 0) {
            // Plié en avant, jambes écartées et mains au sol : tient dans deux blocs de haut.
            for (ModelPart haut : new ModelPart[] {this.corps, this.tete, this.brasDroit, this.brasGauche}) {
                haut.y += this.baisseCou * c;
                haut.z -= this.avanceCou * c;
            }
            this.corps.xRot = ANGLE_TORSE * c;
            this.brasDroit.xRot = Mth.lerp(c, this.brasDroit.xRot, -0.87F + pas * 0.4F);
            this.brasGauche.xRot = Mth.lerp(c, this.brasGauche.xRot, -0.87F - pas * 0.4F);
            this.jambeDroite.y += this.baisseHanches * c;
            this.jambeGauche.y += this.baisseHanches * c;
            this.jambeDroite.xRot = Mth.lerp(c, this.jambeDroite.xRot, -ANGLE_JAMBES + pas * 0.3F);
            this.jambeGauche.xRot = Mth.lerp(c, this.jambeGauche.xRot, ANGLE_JAMBES + pas * 0.3F);
        }
    }

    protected void tendreBras(float age) {
        this.brasDroit.xRot = -1.5F + Mth.sin(age * 0.7F) * 0.12F;
        this.brasGauche.xRot = -1.5F + Mth.cos(age * 0.8F) * 0.12F;
    }
}
