package fr.guetteur.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.guetteur.RodeurEntity;
import fr.guetteur.client.Maillage.Os;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/** Marche, posture courbée et bras tendus, communs à tous les personnages. */
public abstract class RodeurModel<T extends Mob> extends EntityModel<T> {
    private static final double DISTANCE_DETAILS = 20;

    protected final Maillage maillage;
    protected final Os bassin;
    protected final Os torse;
    protected final Os tete;
    protected final Os machoire;
    protected final Membre brasDroit;
    protected final Membre brasGauche;
    protected final Membre jambeDroite;
    protected final Membre jambeGauche;
    private boolean loin;

    /** Os supérieur, os inférieur et extrémité. */
    protected record Membre(Os haut, Os bas, Os bout) {
        void plier(float haut, float bas, float bout) {
            this.haut.xRot = haut;
            this.bas.xRot = bas;
            this.bout.xRot = bout;
        }

        void vers(float c, float haut, float bas, float bout) {
            plier(Mth.lerp(c, this.haut.xRot, haut), Mth.lerp(c, this.bas.xRot, bas), Mth.lerp(c, this.bout.xRot, bout));
        }

        /** Hauteur perdue par une jambe pliée, le pied restant à plat. */
        float raccourcissement() {
            return this.bas.y * (1 - Mth.cos(this.haut.xRot)) + this.bout.y * (1 - Mth.cos(this.haut.xRot + this.bas.xRot));
        }
    }

    protected RodeurModel(Maillage m) {
        this.maillage = m;
        this.bassin = m.os("bassin");
        this.torse = m.os("torse");
        this.tete = m.os("tete");
        this.machoire = m.os("machoire");
        this.brasDroit = new Membre(m.os("bras_droit"), m.os("avant_bras_droit"), m.os("main_droit"));
        this.brasGauche = new Membre(m.os("bras_gauche"), m.os("avant_bras_gauche"), m.os("main_gauche"));
        this.jambeDroite = new Membre(m.os("cuisse_droit"), m.os("tibia_droit"), m.os("pied_droit"));
        this.jambeGauche = new Membre(m.os("cuisse_gauche"), m.os("tibia_gauche"), m.os("pied_gauche"));
    }

    /** Pose propre à la créature, avant l'éventuelle courbure. {@code pas} va de -1 à 1. */
    protected abstract void poser(T e, float pas, float age);

    /** Flexion permanente des jambes, en radians. */
    protected float flexion() {
        return 0.06F;
    }

    @Override
    public void setupAnim(T e, float marche, float vitesse, float age, float lacet, float tangage) {
        // Un lutin, deux fois plus petit, perd ses détails deux fois plus tôt.
        double details = DISTANCE_DETAILS * Math.min(1, e.getBbHeight() / 1.9);
        this.loin = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(e.position()) > details * details;
        this.maillage.reinitialiser();
        float phase = marche * 0.6F;
        float ampleur = Math.min(vitesse, 1);
        marcher(this.jambeDroite, phase, ampleur);
        marcher(this.jambeGauche, phase + Mth.PI, ampleur);
        float pas = Mth.cos(phase) * ampleur;
        // Les épaules tournent à l'inverse du bassin.
        this.bassin.yRot = pas * 0.12F;
        this.torse.yRot = -pas * 0.24F;
        // Respiration
        this.torse.xRot = Mth.sin(age * 0.09F) * 0.02F;
        this.brasDroit.plier(pas * 0.5F, -0.25F, 0);
        this.brasGauche.plier(-pas * 0.5F, -0.25F, 0);
        poser(e, pas, age);

        float c = e instanceof RodeurEntity r ? r.courbure(age - e.tickCount) : 0;
        if (c > 0) {
            // Accroupi, buste à l'horizontale et mains au sol : tient dans deux blocs de haut.
            this.torse.xRot = Mth.lerp(c, this.torse.xRot, 1.3F);
            this.tete.xRot = Mth.lerp(c, this.tete.xRot, -1.2F);
            this.brasDroit.vers(c, -1.5F + pas * 0.4F, -0.5F, 0.3F);
            this.brasGauche.vers(c, -1.5F - pas * 0.4F, -0.5F, 0.3F);
            this.jambeDroite.vers(c, -1.25F - pas * 0.3F, 2.1F, 0);
            this.jambeGauche.vers(c, -1.25F + pas * 0.3F, 2.1F, 0);
        }
        this.tete.yRot += lacet * Mth.DEG_TO_RAD;
        this.tete.xRot += tangage * Mth.DEG_TO_RAD;
        poserPieds();
    }

    private void marcher(Membre jambe, float phase, float ampleur) {
        float f = flexion();
        // Le genou se plie quand la jambe revient vers l'avant.
        jambe.plier(-f - Mth.cos(phase) * 0.62F * ampleur, 2 * f + Math.max(0, -Mth.sin(phase)) * 1.0F * ampleur, 0);
    }

    /** Pieds à plat, bassin abaissé pour que la jambe la plus tendue touche le sol. */
    private void poserPieds() {
        this.jambeDroite.bout.xRot = -(this.jambeDroite.haut.xRot + this.jambeDroite.bas.xRot) * 0.9F;
        this.jambeGauche.bout.xRot = -(this.jambeGauche.haut.xRot + this.jambeGauche.bas.xRot) * 0.9F;
        this.bassin.y += Math.min(this.jambeDroite.raccourcissement(), this.jambeGauche.raccourcissement());
    }

    protected void tendreBras(float age) {
        this.brasDroit.plier(-1.35F + Mth.sin(age * 0.35F) * 0.12F, -0.35F + Mth.sin(age * 0.5F) * 0.12F, -0.35F);
        this.brasGauche.plier(-1.25F + Mth.cos(age * 0.31F) * 0.12F, -0.45F + Mth.cos(age * 0.45F) * 0.12F, -0.35F);
        this.brasDroit.haut.yRot = -0.15F;
        this.brasGauche.haut.yRot = 0.15F;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer sortie, int lumiere, int teinte, int couleur) {
        this.maillage.dessiner(pose, sortie, this.loin ? Maillage.LOIN : Maillage.COMPLET, lumiere, teinte, couleur);
    }

    public void dessinerYeux(PoseStack pose, VertexConsumer sortie, int couleur) {
        this.maillage.dessiner(pose, sortie, Maillage.YEUX, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, couleur);
    }

    /** Tête seule, face à l'écran, gueule plus ou moins ouverte (0 à 1). */
    public void dessinerTete(PoseStack pose, VertexConsumer sortie, float ouverture, float penche, int couleur) {
        preparerTete(ouverture, penche);
        this.maillage.dessiner(this.tete, pose, sortie, Maillage.COMPLET, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, couleur);
    }

    public void dessinerYeuxTete(PoseStack pose, VertexConsumer sortie, float ouverture, float penche, int couleur) {
        preparerTete(ouverture, penche);
        this.maillage.dessiner(this.tete, pose, sortie, Maillage.YEUX, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, couleur);
    }

    private void preparerTete(float ouverture, float penche) {
        this.maillage.reinitialiser();
        this.tete.x = 0;
        this.tete.y = 4;
        this.tete.z = 0;
        this.tete.zRot = penche;
        this.tete.yRot = angleJumpscare();
        this.machoire.xRot = ouvertureMaximale() * ouverture;
    }

    /** Lacet de la tête pendant le jumpscare. */
    protected float angleJumpscare() {
        return 0;
    }

    protected float ouvertureMaximale() {
        return 0.75F;
    }
}
