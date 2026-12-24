package fr.guetteur.client;

import fr.guetteur.GuetteurEntity;
import net.minecraft.util.Mth;

public class GuetteurModel extends RodeurModel<GuetteurEntity> {
    public GuetteurModel(Maillage m) {
        super(m);
    }

    @Override
    protected void poser(GuetteurEntity e, float pas, float age) {
        this.torse.xRot += 0.16F;
        this.tete.xRot = -0.12F;
        if (e.enChasse()) {
            this.torse.xRot += 0.22F;
            tendreBras(age);
            this.machoire.xRot = 0.6F + Mth.sin(age * 0.9F) * 0.12F;
            // Secousses brèves et irrégulières de la tête.
            float spasme = Mth.sin(age * 0.37F) * Mth.sin(age * 0.23F);
            this.tete.zRot = spasme > 0.55F ? Mth.sin(age * 4) * 0.25F : 0;
        } else {
            this.machoire.xRot = 0.08F;
            // Tête penchée, immobile : il observe.
            this.tete.zRot = 0.22F + Mth.sin(age * 0.03F) * 0.06F;
        }
    }
}
