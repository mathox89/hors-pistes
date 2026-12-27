package fr.guetteur.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.guetteur.client.EcranMort;
import fr.guetteur.client.EcranTitre;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    /** Seuls les écrans d'origine sont remplacés ; celui d'un autre mod est laissé en place. */
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen guetteur$titre(Screen ecran) {
        if (ecran != null && ecran.getClass() == DeathScreen.class) {
            return remplacer((DeathScreen) ecran);
        }
        return ecran != null && ecran.getClass() == TitleScreen.class ? new EcranTitre() : ecran;
    }

    @ModifyExpressionValue(method = "setScreen", at = @At(value = "NEW", target = "(Lnet/minecraft/network/chat/Component;Z)Lnet/minecraft/client/gui/screens/DeathScreen;"))
    private DeathScreen guetteur$mortParDefaut(DeathScreen ecran) {
        return remplacer(ecran);
    }

    @Unique
    private static DeathScreen remplacer(DeathScreen ecran) {
        DeathScreenAccessor a = (DeathScreenAccessor) ecran;
        return new EcranMort(a.guetteur$cause(), a.guetteur$definitif());
    }

    @ModifyExpressionValue(method = "setScreen", at = @At(value = "NEW", target = "()Lnet/minecraft/client/gui/screens/TitleScreen;"))
    private TitleScreen guetteur$titreParDefaut(TitleScreen ecran) {
        return new EcranTitre();
    }
}
