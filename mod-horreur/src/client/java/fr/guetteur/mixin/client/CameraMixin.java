package fr.guetteur.mixin.client;

import fr.guetteur.client.Panique;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;

    @Shadow
    protected abstract void setRotation(float lacet, float tangage);

    /** Pendant une crise de panique, le regard tremble ; la visée, elle, ne bouge pas. */
    @Inject(method = "setup", at = @At("TAIL"))
    private void guetteur$trembler(BlockGetter monde, Entity porteur, boolean detachee, boolean miroir, float delta, CallbackInfo ci) {
        float tangage = Panique.tangage(delta);
        float lacet = Panique.lacet(delta);
        if (porteur instanceof LocalPlayer && (tangage != 0 || lacet != 0)) {
            setRotation(this.yRot + lacet, this.xRot + tangage);
        }
    }
}
