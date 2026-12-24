package fr.guetteur.client;

import fr.guetteur.Guetteur;
import fr.guetteur.GuetteurEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

public class GuetteurModel extends HierarchicalModel<GuetteurEntity> {
    public static final ModelLayerLocation COUCHE = new ModelLayerLocation(Guetteur.id("guetteur"), "main");

    private final ModelPart racine;
    private final ModelPart tete;
    private final ModelPart corps;
    private final ModelPart brasDroit;
    private final ModelPart brasGauche;
    private final ModelPart jambeDroite;
    private final ModelPart jambeGauche;

    public GuetteurModel(ModelPart racine) {
        this.racine = racine;
        this.tete = racine.getChild("tete");
        this.corps = racine.getChild("corps");
        this.brasDroit = racine.getChild("bras_droit");
        this.brasGauche = racine.getChild("bras_gauche");
        this.jambeDroite = racine.getChild("jambe_droite");
        this.jambeGauche = racine.getChild("jambe_gauche");
    }

    public static LayerDefinition creer() {
        MeshDefinition maillage = new MeshDefinition();
        PartDefinition r = maillage.getRoot();
        r.addOrReplaceChild("tete", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -9, -4, 8, 9, 8), PartPose.offset(0, -10, 0));
        r.addOrReplaceChild("corps", CubeListBuilder.create().texOffs(0, 18).addBox(-4, 0, -2, 8, 14, 4), PartPose.offset(0, -10, 0));
        r.addOrReplaceChild("bras_droit", CubeListBuilder.create().texOffs(32, 18).addBox(-2, -1, -1, 2, 26, 2), PartPose.offset(-4, -8, 0));
        r.addOrReplaceChild("bras_gauche", CubeListBuilder.create().texOffs(32, 18).mirror().addBox(0, -1, -1, 2, 26, 2), PartPose.offset(4, -8, 0));
        r.addOrReplaceChild("jambe_droite", CubeListBuilder.create().texOffs(0, 37).addBox(-1.5F, 0, -1.5F, 3, 20, 3), PartPose.offset(-2.2F, 4, 0));
        r.addOrReplaceChild("jambe_gauche", CubeListBuilder.create().texOffs(0, 37).mirror().addBox(-1.5F, 0, -1.5F, 3, 20, 3), PartPose.offset(2.2F, 4, 0));
        return LayerDefinition.create(maillage, 64, 64);
    }

    @Override
    public ModelPart root() {
        return this.racine;
    }

    @Override
    public void setupAnim(GuetteurEntity e, float marche, float vitesse, float age, float lacet, float tangage) {
        this.racine.getAllParts().forEach(ModelPart::resetPose);
        this.tete.yRot = lacet * Mth.DEG_TO_RAD;
        this.tete.xRot = tangage * Mth.DEG_TO_RAD;

        float pas = Mth.cos(marche * 0.6F) * vitesse;
        this.jambeDroite.xRot = pas;
        this.jambeGauche.xRot = -pas;

        if (e.enChasse()) {
            // Bras tendus vers la proie, tête secouée de spasmes.
            this.brasDroit.xRot = -1.5F + Mth.sin(age * 0.7F) * 0.12F;
            this.brasGauche.xRot = -1.5F + Mth.cos(age * 0.8F) * 0.12F;
            this.tete.zRot = Mth.sin(age * 1.9F) * 0.15F;
        } else {
            this.brasDroit.xRot = -pas * 0.4F;
            this.brasGauche.xRot = pas * 0.4F;
            this.brasDroit.zRot = 0.04F + Mth.sin(age * 0.05F) * 0.02F;
            this.brasGauche.zRot = -this.brasDroit.zRot;
            // Tête penchée, comme s'il t'étudiait.
            this.tete.zRot = 0.22F;
        }

        // Plié en avant, jambes écartées et mains au sol : tient dans deux blocs de haut.
        float c = e.courbure(age - e.tickCount);
        if (c > 0) {
            this.corps.xRot = 1.1F * c;
            this.corps.y += 16.1F * c;
            this.corps.z -= 12.5F * c;
            this.tete.y += 16.1F * c;
            this.tete.z -= 12.5F * c;
            this.brasDroit.y += 16.5F * c;
            this.brasGauche.y += 16.5F * c;
            this.brasDroit.z -= 11F * c;
            this.brasGauche.z -= 11F * c;
            this.brasDroit.xRot = Mth.lerp(c, this.brasDroit.xRot, -0.87F + pas * 0.4F);
            this.brasGauche.xRot = Mth.lerp(c, this.brasGauche.xRot, -0.87F - pas * 0.4F);
            this.jambeDroite.y += 8.4F * c;
            this.jambeGauche.y += 8.4F * c;
            this.jambeDroite.xRot = Mth.lerp(c, this.jambeDroite.xRot, -0.95F + pas * 0.3F);
            this.jambeGauche.xRot = Mth.lerp(c, this.jambeGauche.xRot, 0.95F + pas * 0.3F);
        }
    }
}
