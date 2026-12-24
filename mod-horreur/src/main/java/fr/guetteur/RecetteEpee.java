package fr.guetteur;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

/** Amélioration d'une épée de Noël : la nouvelle garde les enchantements et le nom de l'ancienne. */
class RecetteEpee extends ShapedRecipe {
    static final RecipeSerializer<RecetteEpee> TYPE = new RecipeSerializer<>() {
        private final MapCodec<RecetteEpee> codec = RecordCodecBuilder.mapCodec(i -> i.group(
                ShapedRecipePattern.MAP_CODEC.forGetter(r -> r.motif),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(r -> r.produit)).apply(i, RecetteEpee::new));
        private final StreamCodec<RegistryFriendlyByteBuf, RecetteEpee> reseau = StreamCodec.composite(
                ShapedRecipePattern.STREAM_CODEC, r -> r.motif, ItemStack.STREAM_CODEC, r -> r.produit, RecetteEpee::new);

        @Override
        public MapCodec<RecetteEpee> codec() {
            return this.codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, RecetteEpee> streamCodec() {
            return this.reseau;
        }
    };

    private final ShapedRecipePattern motif;
    private final ItemStack produit;

    private RecetteEpee(ShapedRecipePattern motif, ItemStack produit) {
        super("", CraftingBookCategory.EQUIPMENT, motif, produit);
        this.motif = motif;
        this.produit = produit;
    }

    @Override
    public ItemStack assemble(CraftingInput grille, HolderLookup.Provider registres) {
        ItemStack epee = super.assemble(grille, registres);
        for (ItemStack pile : grille.items()) {
            if (pile.getItem() instanceof EpeeNoelItem) {
                garder(pile, epee, DataComponents.ENCHANTMENTS);
                garder(pile, epee, DataComponents.CUSTOM_NAME);
                garder(pile, epee, DataComponents.REPAIR_COST);
            }
        }
        return epee;
    }

    private static <T> void garder(ItemStack ancienne, ItemStack nouvelle, DataComponentType<T> donnee) {
        T valeur = ancienne.get(donnee);
        if (valeur != null) {
            nouvelle.set(donnee, valeur);
        }
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return TYPE;
    }
}
