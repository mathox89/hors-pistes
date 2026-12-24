package fr.guetteur;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;

/** La lanterne volée par Krampus. Posée la nuit à ciel ouvert, elle ouvre le dernier chapitre. */
public class LanterneItem extends Item {
    public LanterneItem(Properties proprietes) {
        super(proprietes);
    }

    @Override
    public InteractionResult useOn(UseOnContext contexte) {
        if (contexte.getPlayer() instanceof ServerPlayer joueur) {
            Rituel.commencer(joueur, contexte.getClickedPos().relative(contexte.getClickedFace()));
        }
        return InteractionResult.sidedSuccess(contexte.getLevel().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack pile, TooltipContext contexte, List<Component> lignes, TooltipFlag flag) {
        lignes.add(Component.translatable("item.guetteur.lanterne.desc").withStyle(ChatFormatting.GRAY));
    }
}
