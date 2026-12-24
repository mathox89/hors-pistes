package fr.guetteur.client;

import fr.guetteur.KrampusEntity;
import fr.guetteur.client.Maillage.Os;
import net.minecraft.util.Mth;

public class KrampusModel extends RodeurModel<KrampusEntity> {
    private final Os langue;
    private final Os cape;

    public KrampusModel(Maillage m) {
        super(m);
        this.langue = m.os("langue");
        this.cape = m.os("cape");
    }

    /** Pattes de bouc, toujours fléchies. */
    @Override
    protected float flexion() {
        return 0.5F;
    }

    @Override
    protected void poser(KrampusEntity e, float pas, float age) {
        this.langue.xRot = Mth.sin(age * 0.3F) * 0.15F;
        this.langue.yRot = Mth.sin(age * 0.17F) * 0.25F;
        this.torse.xRot += 0.42F;
        this.tete.xRot = -0.38F;
        // La cape tombe droit malgré le dos voûté, et se soulève avec la vitesse.
        this.cape.xRot = -0.36F + Math.min(0.7F, Math.abs(pas) * 0.5F) + Mth.sin(age * 0.1F) * 0.03F;
        this.brasDroit.haut().zRot = 0.12F;
        this.brasGauche.haut().zRot = -0.12F;
        if (e.enChasse()) {
            tendreBras(age);
            this.brasDroit.haut().xRot -= 0.45F;
            this.brasGauche.haut().xRot -= 0.45F;
            this.machoire.xRot = 0.55F + Mth.sin(age * 0.9F) * 0.12F;
        } else {
            this.brasDroit.plier(-0.55F + pas * 0.4F, -0.5F, 0.1F);
            this.brasGauche.plier(-0.55F - pas * 0.4F, -0.5F, 0.1F);
            this.machoire.xRot = 0.2F;
        }
    }

    /** De trois quarts : de face, le museau cache les yeux. */
    @Override
    protected float angleJumpscare() {
        return 0.5F;
    }

    @Override
    protected float ouvertureMaximale() {
        return 0.65F;
    }
}
