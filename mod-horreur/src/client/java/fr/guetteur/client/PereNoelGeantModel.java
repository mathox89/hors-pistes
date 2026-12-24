package fr.guetteur.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.guetteur.PereNoelEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/** Le géant de la forêt : de longues enjambées lentes, voûté sous sa hotte qu'il retient d'une main. */
public class PereNoelGeantModel extends RodeurModel<PereNoelEntity> {
    /** Ses jambes sont deux fois plus longues : il fait deux fois moins de pas. */
    private static final float ENJAMBEE = 0.42F;

    public PereNoelGeantModel(Maillage m) {
        super(m);
    }

    @Override
    public void setupAnim(PereNoelEntity e, float marche, float vitesse, float age, float lacet, float tangage) {
        super.setupAnim(e, marche * ENJAMBEE, Math.min(1, vitesse * 1.3F), age, lacet, tangage);
    }

    @Override
    protected float flexion() {
        return 0.14F;
    }

    @Override
    protected void poser(PereNoelEntity e, float pas, float age) {
        this.torse.xRot += 0.36F;
        this.torse.zRot = pas * 0.07F;
        this.tete.xRot = -0.3F;
        this.tete.zRot = 0.22F + Mth.sin(age * 0.04F) * 0.08F;
        this.machoire.xRot = 0.2F + Math.max(0, Mth.sin(age * 0.06F)) * 0.15F;
        // Une main tient la bretelle, l'autre traîne presque par terre.
        this.brasDroit.plier(-0.55F + pas * 0.05F, -2.1F, -0.3F);
        this.brasDroit.haut().zRot = 0.35F;
        this.brasGauche.plier(-0.42F - pas * 0.4F, -0.2F, 0.1F);
        this.brasGauche.haut().zRot = -0.12F;
        if (e.gardien()) {
            combattre(e, pas, age);
        }
    }

    /** Les deux mains libres ; quand il va frapper le sol, il se redresse et lève les poings au-dessus de lui. */
    private void combattre(PereNoelEntity e, float pas, float age) {
        float l = e.leve(age - (int) age);
        this.torse.xRot -= 0.5F * l;
        this.tete.xRot += 0.35F * l;
        this.machoire.xRot = 0.35F + Mth.sin(age * 0.5F) * 0.08F + 0.35F * l;
        this.brasDroit.plier(Mth.lerp(l, -1.1F + pas * 0.35F, -2.7F), -0.5F, 0.1F);
        this.brasGauche.plier(Mth.lerp(l, -1.1F - pas * 0.35F, -2.7F), -0.5F, 0.1F);
        this.brasDroit.haut().zRot = 0.15F;
        this.brasGauche.haut().zRot = -0.15F;
    }

    @Override
    protected float ouvertureMaximale() {
        return 0.8F;
    }

    /** Une main seule, doigts vers le bas, qui se referme ({@code prise} de 0 à 1). */
    void dessinerMain(PoseStack pose, VertexConsumer sortie, boolean droite, float prise, int couleur) {
        this.maillage.reinitialiser();
        Maillage.Os main = (droite ? this.brasDroit : this.brasGauche).bout();
        main.x = 0;
        main.y = 0;
        main.z = 0;
        main.xRot = 0.25F * prise;
        this.maillage.dessiner(main, pose, sortie, Maillage.COMPLET, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, couleur);
    }
}
