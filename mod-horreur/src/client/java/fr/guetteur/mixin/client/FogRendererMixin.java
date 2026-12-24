package fr.guetteur.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.guetteur.client.GuetteurClient;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
    @Shadow
    private static float fogRed;
    @Shadow
    private static float fogGreen;
    @Shadow
    private static float fogBlue;

    /** Un gris blafard : la couleur nocturne d'origine, presque noire, rendrait la brume invisible. */
    @Inject(method = "setupColor", at = @At("TAIL"))
    private static void guetteur$couleur(Camera camera, float delta, ClientLevel monde, int distance, float assombrissement, CallbackInfo ci) {
        float densite = GuetteurClient.brume();
        if (densite > 0 && camera.getFluidInCamera() == FogType.NONE) {
            fogRed = Mth.lerp(densite, fogRed, 0.17F);
            fogGreen = Mth.lerp(densite, fogGreen, 0.18F);
            fogBlue = Mth.lerp(densite, fogBlue, 0.20F);
            RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0F);
        }
    }

    /** Rapproche le brouillard du joueur les nuits de brume. */
    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void guetteur$brume(Camera camera, FogRenderer.FogMode mode, float distance, boolean epais, float delta, CallbackInfo ci) {
        float densite = GuetteurClient.brume();
        if (densite > 0 && camera.getFluidInCamera() == FogType.NONE) {
            RenderSystem.setShaderFogStart(Mth.lerp(densite, RenderSystem.getShaderFogStart(), 2F));
            RenderSystem.setShaderFogEnd(Mth.lerp(densite, RenderSystem.getShaderFogEnd(), Math.min(34F, RenderSystem.getShaderFogEnd())));
        }
    }
}
