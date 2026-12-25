package fr.guetteur.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.guetteur.RenneEntity;
import fr.guetteur.client.Maillage.Os;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.util.Mth;

public class RenneModel extends EntityModel<RenneEntity> {
    private static final String[] PATTES = {"avd", "avg", "ard", "arg"};
    /** Pas de quatre temps à la marche ; les bipèdes diagonaux se rejoignent au trot. */
    private static final float[] MARCHE = {0.25F, 0.75F, 0, 0.5F};
    private static final float[] TROT = {0, 0.5F, 0.5F, 0};

    private final Maillage maillage;
    private final Os corps;
    private final Os cou;
    private final Os tete;
    private final Os queue;
    private boolean loin;

    public RenneModel(Maillage m) {
        this.maillage = m;
        this.corps = m.os("corps");
        this.cou = m.os("cou");
        this.tete = m.os("tete");
        this.queue = m.os("queue");
    }

    @Override
    public void setupAnim(RenneEntity e, float marche, float vitesse, float age, float lacet, float tangage) {
        this.loin = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(e.position()) > 14 * 14;
        this.maillage.reinitialiser();
        float ampleur = Math.min(vitesse, 1);
        float trot = Mth.clamp((vitesse - 0.45F) * 3, 0, 1);
        float cycle = marche * 0.085F;
        for (int i = 0; i < 4; i++) {
            float phase = (cycle + Mth.lerp(trot, MARCHE[i], TROT[i])) * Mth.TWO_PI;
            Os cuisse = this.maillage.os("cuisse_" + PATTES[i]);
            Os canon = this.maillage.os("canon_" + PATTES[i]);
            float leve = Math.max(0, -Mth.sin(phase)) * ampleur;
            boolean arriere = i > 1;
            cuisse.xRot = -Mth.cos(phase) * 0.55F * ampleur - (arriere ? 0 : leve * 0.25F);
            canon.xRot = leve * (arriere ? 0.75F : 1.05F);
        }
        this.corps.y += Mth.cos(cycle * Mth.TWO_PI * 2) * 0.35F * ampleur;
        this.corps.xRot = Mth.sin(cycle * Mth.TWO_PI * 2) * 0.03F * trot;

        // De temps en temps, à l'arrêt, il baisse la tête pour gratter la neige.
        float envie = Mth.sin(age * 0.011F + e.getId() * 2.3F);
        float broute = Mth.clamp((envie - 0.25F) * 5, 0, 1) * (1 - Math.min(1, vitesse * 6));
        this.cou.xRot = Mth.sin(age * 0.05F) * 0.03F + ampleur * 0.25F + broute * 1.45F;
        this.tete.xRot = tangage * Mth.DEG_TO_RAD * 0.6F * (1 - broute) - ampleur * 0.2F - broute * (0.55F + Mth.sin(age * 0.45F) * 0.09F);
        this.cou.yRot = Mth.clamp(lacet, -50, 50) * Mth.DEG_TO_RAD * 0.45F * (1 - broute);
        this.tete.yRot = Mth.clamp(lacet, -50, 50) * Mth.DEG_TO_RAD * 0.45F * (1 - broute);
        this.queue.zRot = Mth.sin(age * 0.6F) * Math.max(0, Mth.sin(age * 0.05F + e.getId())) * 0.4F;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer sortie, int lumiere, int teinte, int couleur) {
        this.maillage.dessiner(pose, sortie, this.loin ? Maillage.LOIN : Maillage.COMPLET, lumiere, teinte, couleur);
    }
}
