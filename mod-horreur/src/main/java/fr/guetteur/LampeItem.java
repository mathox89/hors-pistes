package fr.guetteur;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Lampe torche : tenue en main, elle éclaire ce que l'on regarde et perce un peu le brouillard. Clic droit : allumer, éteindre. */
public class LampeItem extends Item {
    public LampeItem(Properties proprietes) {
        super(proprietes);
    }

    public static boolean allumee(ItemStack pile) {
        return pile.is(Guetteur.LAMPE) && pile.getOrDefault(Guetteur.ALLUMEE, true);
    }

    public static boolean eclaire(LivingEntity porteur) {
        return allumee(porteur.getMainHandItem()) || allumee(porteur.getOffhandItem());
    }

    /** Chaque joueur en reçoit une, une seule fois. */
    static void offrir(ServerPlayer joueur) {
        if (!joueur.getAttachedOrElse(Guetteur.LAMPE_RECUE, false)) {
            joueur.setAttached(Guetteur.LAMPE_RECUE, true);
            Histoire.donner(joueur, new ItemStack(Guetteur.LAMPE));
            joueur.sendSystemMessage(Component.translatable("item.guetteur.lampe_torche.recue").withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level monde, Player joueur, InteractionHand main) {
        ItemStack pile = joueur.getItemInHand(main);
        boolean allumer = !allumee(pile);
        if (!monde.isClientSide) {
            pile.set(Guetteur.ALLUMEE, allumer);
            monde.playSound(null, joueur.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.PLAYERS, 0.5F, allumer ? 1.9F : 1.5F);
        }
        return InteractionResultHolder.sidedSuccess(pile, false);
    }

    /** Sans quoi la main redescendrait à chaque clic. */
    @Override
    public boolean allowComponentsUpdateAnimation(Player joueur, InteractionHand main, ItemStack avant, ItemStack apres) {
        return false;
    }

    @Override
    public void appendHoverText(ItemStack pile, TooltipContext contexte, List<Component> lignes, TooltipFlag flag) {
        lignes.add(Component.translatable("item.guetteur.lampe_torche.desc").withStyle(ChatFormatting.GRAY));
    }
}
