package fr.guetteur.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.systems.RenderSystem;
import fr.guetteur.Guetteur;
import fr.guetteur.client.Brouillard;
import fr.guetteur.client.GuetteurClient;
import fr.guetteur.client.Temps;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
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
    private void guetteur$brume(CallbackInfo ci) {
        Brouillard.avantNeige();
    }

    /** Le ciel réaliste a ses propres nuages. */
    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void guetteur$nuages(CallbackInfo ci) {
        if (Brouillard.force() > 0.5F) {
            ci.cancel();
        }
    }

    /** Dans un pays froid, le jeu ne connaît que la neige : la pluie de {@link Temps} passe outre. */
    @ModifyExpressionValue(method = {"renderSnowAndRain", "tickRain"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/Biome;getPrecipitationAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/biome/Biome$Precipitation;"))
    private Biome.Precipitation guetteur$pluie(Biome.Precipitation prevue) {
        return prevue == Biome.Precipitation.SNOW && Temps.pluie() ? Biome.Precipitation.RAIN : prevue;
    }

    /** Des gouttes fines et de vrais flocons au lieu des gros pixels. */
    @ModifyArg(method = "renderSnowAndRain", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V"))
    private ResourceLocation guetteur$flocons(ResourceLocation image) {
        return Guetteur.id(image.getPath());
    }

    /** Le vent couche la neige et la pluie. */
    @Inject(method = "renderSnowAndRain", at = @At("HEAD"))
    private void guetteur$pencher(LightTexture lumiere, float delta, double x, double y, double z, CallbackInfo ci) {
        float vent = Temps.vent(delta);
        RenderSystem.getModelViewStack().pushMatrix().mul(new Matrix4f().m10(vent).m12(vent * 0.4F));
        RenderSystem.applyModelViewMatrix();
    }

    @Inject(method = "renderSnowAndRain", at = @At("RETURN"))
    private void guetteur$redresser(LightTexture lumiere, float delta, double x, double y, double z, CallbackInfo ci) {
        RenderSystem.getModelViewStack().popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
}
