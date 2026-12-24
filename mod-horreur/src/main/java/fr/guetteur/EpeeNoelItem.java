package fr.guetteur;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;

/** Épée faite de cadeaux : un peu mieux que le diamant, et presque deux fois plus forte contre les créatures du mod. */
class EpeeNoelItem extends SwordItem {
    private static final float BONUS = 0.75F;

    EpeeNoelItem() {
        super(Tiers.DIAMOND, new Item.Properties().rarity(Rarity.EPIC).fireResistant()
                .attributes(SwordItem.createAttributes(Tiers.DIAMOND, 4, -2.4F)));
    }

    @Override
    public float getAttackDamageBonus(Entity cible, float degats, DamageSource source) {
        return cible instanceof RodeurEntity ? degats * BONUS : 0;
    }

    @Override
    public void appendHoverText(ItemStack pile, TooltipContext contexte, List<Component> lignes, TooltipFlag options) {
        lignes.add(Component.translatable("item.guetteur.epee_noel.info").withStyle(ChatFormatting.GOLD));
    }
}
