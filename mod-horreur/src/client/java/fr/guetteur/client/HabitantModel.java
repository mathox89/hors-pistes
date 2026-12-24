package fr.guetteur.client;

import fr.guetteur.HabitantEntity;
import net.minecraft.util.Mth;

/** Lutins et mère Noël au quotidien. */
public class HabitantModel<T extends HabitantEntity> extends RodeurModel<T> {
    private final boolean travaille;

    public HabitantModel(Maillage m, boolean travaille) {
        super(m);
        this.travaille = travaille;
    }

    @Override
    protected void poser(T e, float pas, float age) {
        this.brasDroit.haut().zRot = 0.1F;
        this.brasGauche.haut().zRot = -0.1F;
        this.tete.zRot = Mth.sin(age * 0.06F + e.getId()) * 0.05F;
        if (e.estFige()) {
            // Raide, la tête secouée de tremblements trop rapides.
            this.brasDroit.plier(0, 0, 0);
            this.brasGauche.plier(0, 0, 0);
            this.tete.zRot = 0.35F + Mth.sin(age * 3.1F) * 0.07F;
            this.machoire.xRot = 0.25F;
        } else if (this.travaille && Math.abs(pas) < 0.05F && Mth.sin(age * 0.013F + e.getId() * 1.7F) > 0.1F) {
            // Coups de marteau sur l'ouvrage tenu de l'autre main.
            float coup = Math.abs(Mth.sin(age * 0.28F + e.getId()));
            this.torse.xRot += 0.18F;
            this.tete.xRot += 0.2F;
            this.brasDroit.plier(-0.7F - coup * 0.7F, -1.0F - coup * 0.4F, 0);
            this.brasGauche.plier(-0.75F, -0.9F, 0);
            this.brasGauche.haut().yRot = -0.25F;
        } else if (!this.travaille && Math.abs(pas) < 0.05F) {
            // Mains jointes sur le tablier.
            this.brasDroit.plier(-0.45F, -0.85F, 0);
            this.brasGauche.plier(-0.45F, -0.85F, 0);
            this.brasDroit.haut().yRot = -0.55F;
            this.brasGauche.haut().yRot = 0.55F;
        }
    }
}
