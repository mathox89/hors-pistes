package fr.guetteur.client;

import fr.guetteur.PereNoelEntity;
import net.minecraft.util.Mth;

public class PereNoelModel extends RodeurModel<PereNoelEntity> {
    public PereNoelModel(Maillage m) {
        super(m);
    }

    @Override
    protected void poser(PereNoelEntity e, float pas, float age) {
        // Démarche lourde : tout le corps bascule d'une jambe sur l'autre.
        this.torse.zRot = pas * 0.09F;
        this.tete.zRot = -pas * 0.06F + Mth.sin(age * 0.05F) * 0.05F;
        this.brasDroit.haut().zRot = 0.2F;
        this.brasGauche.haut().zRot = -0.2F;
        if (e.enChasse()) {
            this.torse.xRot += 0.12F;
            tendreBras(age);
            this.machoire.xRot = 0.42F + Mth.sin(age * 0.8F) * 0.1F;
        } else {
            this.machoire.xRot = 0.12F;
        }
    }

    @Override
    protected float ouvertureMaximale() {
        return 0.55F;
    }
}
