package fr.guetteur.mixin.client;

import fr.guetteur.client.GuetteurClient;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
    /** La brume cache le ciel, la lune et les étoiles (paramètre « isFoggy »). */
    @ModifyVariable(method = "renderSky", at = @At("HEAD"), argsOnly = true)
    private boolean guetteur$cacherCiel(boolean brumeux) {
        return brumeux || GuetteurClient.brume() > 0.3F;
    }
}
