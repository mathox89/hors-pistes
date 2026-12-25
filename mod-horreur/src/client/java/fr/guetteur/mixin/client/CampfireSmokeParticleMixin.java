package fr.guetteur.mixin.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.CampfireSmokeParticle;
import net.minecraft.client.particle.TextureSheetParticle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Le village a une dizaine de cheminées : leur fumée ne cherche plus les murs, sauf de près. */
@Mixin(CampfireSmokeParticle.class)
abstract class CampfireSmokeParticleMixin extends TextureSheetParticle {
    private CampfireSmokeParticleMixin(ClientLevel monde, double x, double y, double z) {
        super(monde, x, y, z);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void guetteur$alleger(CallbackInfo info) {
        this.hasPhysics = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(this.x, this.y, this.z) < 12 * 12;
    }
}
