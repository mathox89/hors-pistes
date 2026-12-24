package fr.guetteur.client;

import fr.guetteur.Guetteur;
import fr.guetteur.PereNoelEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

public class PereNoelModel extends RodeurModel<PereNoelEntity> {
    public static final ModelLayerLocation COUCHE = new ModelLayerLocation(Guetteur.id("pere_noel"), "main");

    private final ModelPart machoire;

    public PereNoelModel(ModelPart racine) {
        super(racine, 16, 18);
        this.machoire = this.tete.getChild("machoire");
    }

    public static LayerDefinition creer() {
        MeshDefinition maillage = new MeshDefinition();
        PartDefinition r = maillage.getRoot();
        PartDefinition tete = r.addOrReplaceChild("tete", CubeListBuilder.create().texOffs(0, 0).addBox(-5, -10, -6, 10, 10, 10), PartPose.offset(0, -10, 0));
        PartDefinition machoire = tete.addOrReplaceChild("machoire", CubeListBuilder.create().texOffs(40, 0).addBox(-4, 0, -7.5F, 8, 4, 8), PartPose.offset(0, -1, 1));
        machoire.addOrReplaceChild("barbe", CubeListBuilder.create().texOffs(72, 0).addBox(-5, 0, -1, 10, 11, 2), PartPose.offsetAndRotation(0, 2, -7.5F, 0.1F, 0, 0));
        PartDefinition bonnet = tete.addOrReplaceChild("bonnet", CubeListBuilder.create().texOffs(0, 20).addBox(-5.5F, -3, -5.5F, 11, 3, 11), PartPose.offsetAndRotation(0, -9, -1, -0.08F, 0, 0));
        PartDefinition pointe = bonnet.addOrReplaceChild("pointe", CubeListBuilder.create().texOffs(44, 20).addBox(-4, -5, -4, 8, 5, 8), PartPose.offsetAndRotation(0, -3, 0, 0, 0, 0.2F));
        pointe.addOrReplaceChild("pompon", CubeListBuilder.create().texOffs(76, 20).addBox(-1.5F, -1.5F, -1.5F, 3, 3, 3), PartPose.offset(5, -4, 0));
        PartDefinition corps = r.addOrReplaceChild("corps", CubeListBuilder.create().texOffs(0, 36).addBox(-7, 0, -5, 14, 18, 10), PartPose.offset(0, -10, 0));
        corps.addOrReplaceChild("sac", CubeListBuilder.create().texOffs(0, 66).addBox(-7, -8, 0, 14, 16, 10), PartPose.offsetAndRotation(2, 6, 5, 0.1F, 0, 0.15F));
        r.addOrReplaceChild("bras_droit", CubeListBuilder.create().texOffs(48, 36).addBox(-5, -2, -2.5F, 5, 24, 5), PartPose.offset(-7, -8, 0));
        r.addOrReplaceChild("bras_gauche", CubeListBuilder.create().texOffs(48, 36).mirror().addBox(0, -2, -2.5F, 5, 24, 5), PartPose.offset(7, -8, 0));
        r.addOrReplaceChild("jambe_droite", CubeListBuilder.create().texOffs(68, 36).addBox(-3, 0, -3, 6, 16, 6), PartPose.offset(-3.6F, 8, 0));
        r.addOrReplaceChild("jambe_gauche", CubeListBuilder.create().texOffs(68, 36).mirror().addBox(-3, 0, -3, 6, 16, 6), PartPose.offset(3.6F, 8, 0));
        return LayerDefinition.create(maillage, 128, 128);
    }

    @Override
    protected float voute() {
        return 0.14F;
    }

    @Override
    protected void poser(PereNoelEntity e, float pas, float age) {
        if (e.enChasse()) {
            tendreBras(age);
            this.brasDroit.zRot = 0.25F;
            this.brasGauche.zRot = -0.25F;
            this.machoire.xRot = 0.75F + Mth.sin(age * 0.9F) * 0.12F;
            this.tete.xRot -= 0.2F;
        } else {
            this.brasDroit.xRot = -pas * 0.6F;
            this.brasGauche.xRot = pas * 0.6F;
            this.brasDroit.zRot = 0.12F;
            this.brasGauche.zRot = -0.12F;
            this.machoire.xRot = 0.22F + Mth.sin(age * 0.08F) * 0.05F;
        }
    }
}
