package fr.guetteur;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** Protège son porteur tant qu'il est dans l'inventaire, mais s'use à chaque seconde de protection. */
public class TalismanItem extends Item {
    public TalismanItem(Properties properties) {
        super(properties);
    }

    /** Use un talisman porté par le joueur. Renvoie false s'il n'en a pas. */
    public static boolean proteger(ServerPlayer joueur, int usure) {
        Inventory inventaire = joueur.getInventory();
        // Rallumée et pardonnée, la lanterne protège sans jamais s'user.
        if ((Histoire.chapitre(joueur) == Histoire.FIN_PARDON || joueur.getAttachedOrElse(Guetteur.PARDON, false)) && inventaire.contains(pile -> pile.is(Guetteur.LANTERNE))) {
            return true;
        }
        for (int i = 0; i < inventaire.getContainerSize(); i++) {
            ItemStack pile = inventaire.getItem(i);
            if (pile.is(Guetteur.TALISMAN)) {
                pile.hurtAndBreak(usure, joueur.serverLevel(), joueur, objet -> { });
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isValidRepairItem(ItemStack objet, ItemStack reparation) {
        return reparation.is(Guetteur.ECLAT);
    }

    @Override
    public void appendHoverText(ItemStack pile, TooltipContext contexte, List<Component> lignes, TooltipFlag flag) {
        lignes.add(Component.translatable("item.guetteur.talisman.desc").withStyle(ChatFormatting.GRAY));
    }
}
