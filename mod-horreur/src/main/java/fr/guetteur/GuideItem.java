package fr.guetteur;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Le livre du veilleur : quoi faire le jour et la nuit, la quête en cours et les crafts. */
public class GuideItem extends Item {
    /** Ouvre l'écran du livre ; rempli par le client. */
    public static Runnable ouvrir = () -> {
    };

    public GuideItem(Properties proprietes) {
        super(proprietes);
    }

    /** Chaque joueur en reçoit un, une seule fois. */
    static void offrir(ServerPlayer joueur) {
        if (!joueur.getAttachedOrElse(Guetteur.GUIDE_RECU, false)) {
            joueur.setAttached(Guetteur.GUIDE_RECU, true);
            Histoire.donner(joueur, new ItemStack(Guetteur.GUIDE));
            Histoire.donner(joueur, new ItemStack(Guetteur.CHOCOLAT, 2));
            joueur.sendSystemMessage(Component.translatable("item.guetteur.livre_veilleur.recu").withStyle(ChatFormatting.GOLD));
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level monde, Player joueur, InteractionHand main) {
        if (monde.isClientSide) {
            ouvrir.run();
        }
        return InteractionResultHolder.sidedSuccess(joueur.getItemInHand(main), monde.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack pile, TooltipContext contexte, List<Component> lignes, TooltipFlag flag) {
        lignes.add(Component.translatable("item.guetteur.livre_veilleur.desc").withStyle(ChatFormatting.GRAY));
    }
}
