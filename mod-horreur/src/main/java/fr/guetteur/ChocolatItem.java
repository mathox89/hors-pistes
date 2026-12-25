package fr.guetteur;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Chocolat chaud : retire {@value #CALME} de peur et met fin à une crise de panique. */
public class ChocolatItem extends Item {
    private static final int CALME = 50;

    public ChocolatItem(Properties proprietes) {
        super(proprietes);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack pile, Level monde, LivingEntity buveur) {
        if (buveur instanceof ServerPlayer joueur) {
            int peur = GestionPeur.lire(joueur);
            Panique.arreter(joueur);
            GestionPeur.definir(joueur, peur - CALME);
        }
        return super.finishUsingItem(pile, monde, buveur);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack pile) {
        return UseAnim.DRINK;
    }

    @Override
    public SoundEvent getEatingSound() {
        return SoundEvents.GENERIC_DRINK;
    }

    @Override
    public void appendHoverText(ItemStack pile, TooltipContext contexte, List<Component> lignes, TooltipFlag flag) {
        lignes.add(Component.translatable("item.guetteur.chocolat_chaud.desc").withStyle(ChatFormatting.GRAY));
    }
}
