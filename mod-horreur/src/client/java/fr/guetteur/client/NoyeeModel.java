package fr.guetteur.client;

import fr.guetteur.NoyeeEntity;
import net.minecraft.util.Mth;

/** Elle erre voûtée, bras ballants, la tête qui cherche d'où vient le bruit ; en chasse, {@code courbure} la met à quatre pattes. */
public class NoyeeModel extends RodeurModel<NoyeeEntity> {
    public NoyeeModel(Maillage m) {
        super(m);
    }

    @Override
    protected void poser(NoyeeEntity e, float pas, float age) {
        this.torse.xRot += 0.38F;
        this.tete.xRot = -0.2F;
        this.brasDroit.plier(-0.45F + pas * 0.25F, -0.3F, 0.2F);
        this.brasGauche.plier(-0.35F - pas * 0.25F, -0.2F, 0.2F);
        if (e.enChasse()) {
            this.machoire.xRot = 0.75F + Mth.sin(age * 1.1F) * 0.15F;
            this.tete.zRot = Mth.sin(age * 0.5F) * 0.14F;
        } else {
            this.machoire.xRot = 0.15F + Math.max(0, Mth.sin(age * 0.05F)) * 0.2F;
            // Par à-coups, comme un oiseau qui écoute.
            this.tete.zRot = Math.round(Mth.sin(age * 0.045F) * 2.4F) * 0.2F;
            this.tete.yRot = Math.round(Mth.sin(age * 0.031F + 1) * 1.6F) * 0.3F;
        }
    }

    @Override
    protected float ouvertureMaximale() {
        return 1.05F;
    }
}
