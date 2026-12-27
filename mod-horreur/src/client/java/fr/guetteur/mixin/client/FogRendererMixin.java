package fr.guetteur.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.guetteur.client.Brouillard;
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
        float densite = Math.min(1, GuetteurClient.brume() * 2);
        if (densite > 0 && camera.getFluidInCamera() == FogType.NONE) {
            // De jour, un blanc laiteux où la neige et le ciel se confondent.
            float jour = Mth.clamp(Mth.cos(monde.getTimeOfDay(delta) * Mth.TWO_PI) * 2 + 0.5F, 0, 1);
            fogRed = Mth.lerp(densite, fogRed, Mth.lerp(jour, 0.17F, 0.66F));
            fogGreen = Mth.lerp(densite, fogGreen, Mth.lerp(jour, 0.18F, 0.70F));
            fogBlue = Mth.lerp(densite, fogBlue, Mth.lerp(jour, 0.20F, 0.75F));
            RenderSystem.clearColor(fogRed, fogGreen, fogBlue, 0F);
        }
    }

    /** Rapproche le brouillard du joueur, sauf quand le shader dessine le sien. */
    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void guetteur$brume(Camera camera, FogRenderer.FogMode mode, float distance, boolean epais, float delta, CallbackInfo ci) {
        if (Brouillard.force() > 0 && camera.getFluidInCamera() == FogType.NONE) {
            // Le shader fond lui-même le lointain dans l'air.
            RenderSystem.setShaderFogStart(Mth.lerp(Brouillard.force(), RenderSystem.getShaderFogStart(), distance * 4));
            RenderSystem.setShaderFogEnd(Mth.lerp(Brouillard.force(), RenderSystem.getShaderFogEnd(), distance * 5));
        }
        float brume = GuetteurClient.brume();
        if (brume > 0 && camera.getFluidInCamera() == FogType.NONE) {
            float densite = Math.min(1, brume * 2) * (1 - Brouillard.force());
            float loin = Mth.lerp(Math.max(0, brume * 2 - 1), 64F, 34F) * (1 + 0.45F * GuetteurClient.lampe());
            float fin = RenderSystem.getShaderFogEnd();
            RenderSystem.setShaderFogStart(Mth.lerp(densite, RenderSystem.getShaderFogStart(), 2F + 5F * GuetteurClient.lampe()));
            RenderSystem.setShaderFogEnd(Mth.lerp(densite, fin, Math.min(loin, fin)));
        }
    }
}
