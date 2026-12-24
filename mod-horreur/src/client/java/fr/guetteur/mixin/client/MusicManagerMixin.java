package fr.guetteur.mixin.client;

import fr.guetteur.client.Ambiance;
import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MusicManager.class)
abstract class MusicManagerMixin {
    /** En partie, {@link Ambiance} tient la musique : les deux se superposeraient. */
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void guetteur$taire(CallbackInfo info) {
        if (Ambiance.active()) {
            info.cancel();
        }
    }
}
