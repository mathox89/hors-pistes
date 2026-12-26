package fr.guetteur.mixin.client;

import fr.guetteur.client.Brouillard;
import fr.guetteur.client.GuetteurClient;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    /** La brume ordinaire cache le ciel, la lune et les étoiles (paramètre « isFoggy »). */
    @ModifyVariable(method = "renderSky", at = @At("HEAD"), argsOnly = true)
    private boolean guetteur$cacherCiel(boolean brumeux) {
        return brumeux || GuetteurClient.brume() > 0.3F && Brouillard.force() < 0.5F;
    }

    @Inject(method = "renderLevel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;renderSnowAndRain(Lnet/minecraft/client/renderer/LightTexture;FDDD)V"))
    private void guetteur$brume(DeltaTracker temps, boolean contour, Camera camera, GameRenderer rendu, LightTexture lumiere, Matrix4f vue,
            Matrix4f projection, CallbackInfo ci) {
        Brouillard.avantNeige(temps, camera, vue, projection);
    }
}
