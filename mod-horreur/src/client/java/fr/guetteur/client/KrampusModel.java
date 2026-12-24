package fr.guetteur.client;

import fr.guetteur.Guetteur;
import fr.guetteur.KrampusEntity;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

public class KrampusModel extends RodeurModel<KrampusEntity> {
    public static final ModelLayerLocation COUCHE = new ModelLayerLocation(Guetteur.id("krampus"), "main");

    private final ModelPart machoire;
    private final ModelPart langue;
    private final ModelPart cape;

    public KrampusModel(ModelPart racine) {
        super(racine, 20, 16);
        this.machoire = this.tete.getChild("machoire");
        this.langue = this.machoire.getChild("langue");
        this.cape = this.corps.getChild("cape");
    }

    public static LayerDefinition creer() {
        MeshDefinition maillage = new MeshDefinition();
        PartDefinition r = maillage.getRoot();
        PartDefinition tete = r.addOrReplaceChild("tete", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8), PartPose.offset(0, -12, 0));
        tete.addOrReplaceChild("museau", CubeListBuilder.create().texOffs(32, 0).addBox(-2.5F, 0, -5, 5, 4, 5), PartPose.offset(0, -5, -4));
        PartDefinition machoire = tete.addOrReplaceChild("machoire", CubeListBuilder.create().texOffs(52, 0).addBox(-2.5F, 0, -6, 5, 2, 6), PartPose.offset(0, -1, -3));
        machoire.addOrReplaceChild("langue", CubeListBuilder.create().texOffs(74, 0).addBox(-1, 0, -7, 2, 1, 7), PartPose.offsetAndRotation(0, -0.5F, -4, 0.5F, 0, 0));
        for (int cote = -1; cote <= 1; cote += 2) {
            String nom = cote < 0 ? "droite" : "gauche";
            // Cornes en trois segments, courbées vers l'arrière puis vers le haut.
            PartDefinition base = tete.addOrReplaceChild("corne_" + nom, CubeListBuilder.create().texOffs(0, 20).addBox(-1.5F, -6, -1.5F, 3, 6, 3),
                    PartPose.offsetAndRotation(3 * cote, -7, -1, -0.5F, 0, 0.55F * cote));
            PartDefinition milieu = base.addOrReplaceChild("milieu", CubeListBuilder.create().texOffs(12, 20).addBox(-1, -6, -1, 2, 6, 2),
                    PartPose.offsetAndRotation(0, -5.5F, 0, -0.5F, 0, -0.2F * cote));
            milieu.addOrReplaceChild("pointe", CubeListBuilder.create().texOffs(20, 20).addBox(-0.5F, -5, -0.5F, 1, 5, 1),
                    PartPose.offsetAndRotation(0, -5.5F, 0, 0.7F, 0, -0.5F * cote));
        }
        PartDefinition bonnet = tete.addOrReplaceChild("bonnet", CubeListBuilder.create().texOffs(0, 62).addBox(-4.5F, -2, -4.5F, 9, 2, 9), PartPose.offset(0, -7.5F, 0));
        bonnet.addOrReplaceChild("pointe", CubeListBuilder.create().texOffs(36, 62).addBox(-3, -4, -3, 6, 4, 6), PartPose.offsetAndRotation(0, -2, 0, -0.2F, 0, 0.2F));
        PartDefinition corps = r.addOrReplaceChild("corps", CubeListBuilder.create().texOffs(0, 36).addBox(-5, 0, -3, 10, 16, 6), PartPose.offset(0, -12, 0));
        corps.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(60, 36).addBox(-7, 0, 0, 14, 22, 1), PartPose.offsetAndRotation(0, 0, 3, 0.15F, 0, 0));
        r.addOrReplaceChild("bras_droit", CubeListBuilder.create().texOffs(32, 36).addBox(-3, -1, -1.5F, 3, 24, 3), PartPose.offset(-5, -10, 0));
        r.addOrReplaceChild("bras_gauche", CubeListBuilder.create().texOffs(32, 36).mirror().addBox(0, -1, -1.5F, 3, 24, 3), PartPose.offset(5, -10, 0));
        r.addOrReplaceChild("jambe_droite", CubeListBuilder.create().texOffs(44, 36).addBox(-2, 0, -2, 4, 20, 4), PartPose.offset(-2.8F, 4, 0));
        r.addOrReplaceChild("jambe_gauche", CubeListBuilder.create().texOffs(44, 36).mirror().addBox(-2, 0, -2, 4, 20, 4), PartPose.offset(2.8F, 4, 0));
        return LayerDefinition.create(maillage, 128, 128);
    }

    @Override
    protected float voute() {
        return 0.38F;
    }

    @Override
    protected void poser(KrampusEntity e, float pas, float age) {
        this.langue.xRot = 0.5F + Mth.sin(age * 0.3F) * 0.25F;
        this.langue.yRot = Mth.sin(age * 0.17F) * 0.3F;
        // La cape se soulève avec la vitesse.
        this.cape.xRot = 0.15F + Math.min(0.9F, Math.abs(pas) * 0.6F) + Mth.sin(age * 0.1F) * 0.04F;
        if (e.enChasse()) {
            tendreBras(age);
            this.brasDroit.xRot -= 0.5F;
            this.brasGauche.xRot -= 0.5F;
            this.machoire.xRot = 0.7F + Mth.sin(age * 1.3F) * 0.15F;
        } else {
            this.brasDroit.xRot = -0.3F - pas * 0.4F;
            this.brasGauche.xRot = -0.3F + pas * 0.4F;
            this.machoire.xRot = 0.25F;
        }
    }
}
