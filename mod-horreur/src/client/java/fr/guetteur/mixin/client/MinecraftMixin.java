package fr.guetteur.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.guetteur.client.EcranTitre;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    /** Seul l'écran titre d'origine est remplacé ; celui d'un autre mod est laissé en place. */
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen guetteur$titre(Screen ecran) {
        return ecran != null && ecran.getClass() == TitleScreen.class ? new EcranTitre() : ecran;
    }

    @ModifyExpressionValue(method = "setScreen", at = @At(value = "NEW", target = "()Lnet/minecraft/client/gui/screens/TitleScreen;"))
    private TitleScreen guetteur$titreParDefaut(TitleScreen ecran) {
        return new EcranTitre();
    }
}
