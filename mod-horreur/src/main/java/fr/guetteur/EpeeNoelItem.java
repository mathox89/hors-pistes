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
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;

/** Épées faites de cadeaux, une par couleur et de plus en plus fortes, surtout contre les créatures du mod. */
class EpeeNoelItem extends SwordItem {
    private final int degats;
    private final int contreMonstres;

    /** @param degats coup normal, à comparer aux 6 d'une épée en fer ; {@code contreMonstres} contre les créatures du mod */
    EpeeNoelItem(Tier matiere, Rarity rarete, int degats, int contreMonstres) {
        super(matiere, new Item.Properties().rarity(rarete).fireResistant()
                .attributes(SwordItem.createAttributes(matiere, degats - 1 - (int) matiere.getAttackDamageBonus(), -2.4F)));
        this.degats = degats;
        this.contreMonstres = contreMonstres;
    }

    @Override
    public float getAttackDamageBonus(Entity cible, float degats, DamageSource source) {
        return cible instanceof RodeurEntity ? degats * (this.contreMonstres / (float) this.degats - 1) : 0;
    }

    @Override
    public void appendHoverText(ItemStack pile, TooltipContext contexte, List<Component> lignes, TooltipFlag options) {
        lignes.add(Component.translatable("item.guetteur.epee_noel.info", this.contreMonstres).withStyle(ChatFormatting.GOLD));
    }
}
