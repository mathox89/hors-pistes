package fr.guetteur;

import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** Les décorations de Noël, dont les modèles viennent de {@code outils/noel.py}. */
public final class Decorations {
    public static final Map<String, Block> BLOCS = new LinkedHashMap<>();

    static {
        sol("sapin_noel", SoundType.GRASS, MapColor.PLANT, 11, 3, 2, 0, 2, 14, 24, 14);
        sol("petit_sapin", SoundType.GRASS, MapColor.PLANT, 8, 1, 3, 0, 3, 13, 20, 13);
        sol("cadeau_rouge", SoundType.WOOL, MapColor.COLOR_RED, 0, 1, 2.5, 0, 2.5, 13.5, 10, 13.5);
        sol("cadeau_vert", SoundType.WOOL, MapColor.COLOR_GREEN, 0, 1, 1.75, 0, 3.25, 14.25, 7, 12.75);
        sol("cadeau_bleu", SoundType.WOOL, MapColor.COLOR_BLUE, 0, 1, 4, 0, 4, 12, 13, 12);
        sol("cadeau_or", SoundType.WOOL, MapColor.GOLD, 0, 1, 3, 0, 2, 13, 8.5, 14);
        sol("pile_cadeaux", SoundType.WOOL, MapColor.COLOR_RED, 0, 1, 0, 0, 0, 16, 10, 16);
        mur("guirlande_lumineuse", SoundType.CHAIN, 10, 0, 6.5, 14, 16, 13, 16);
        mur("guirlande_sapin", SoundType.GRASS, 8, 0, 5, 11, 16, 14, 16);
        mur("couronne", SoundType.GRASS, 6, 1, 1, 12, 15, 15, 16);
        mur("chaussette", SoundType.WOOL, 0, 3, 2, 12, 14, 16, 16);
        sol("sucre_orge", SoundType.STONE, MapColor.COLOR_RED, 0, 2, 4, 0, 5, 14, 24, 11);
        sol("bonhomme_neige", SoundType.SNOW, MapColor.SNOW, 0, 2, 2, 0, 2, 14, 24, 14);
        sol("boule_neige", SoundType.GLASS, MapColor.SNOW, 5, 1, 3.5, 0, 3.5, 12.5, 11.5, 12.5);
    }

    private Decorations() {
    }

    static void initialiser() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Guetteur.id("noel"), FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.guetteur.noel"))
                .icon(() -> BLOCS.get("cadeau_rouge").asItem().getDefaultInstance())
                .displayItems((parametres, sortie) -> {
                    BLOCS.values().forEach(sortie::accept);
                    Guetteur.OEUFS.forEach(sortie::accept);
                }).build());
    }

    private static void sol(String nom, SoundType son, MapColor carte, int lumiere, int hauteur, double... boite) {
        poser(nom, new DecorBlock(proprietes(son, carte, lumiere), false, hauteur, boite));
    }

    private static void mur(String nom, SoundType son, int lumiere, double... boite) {
        poser(nom, new DecorBlock(proprietes(son, MapColor.NONE, lumiere).noCollission(), true, 1, boite));
    }

    private static BlockBehaviour.Properties proprietes(SoundType son, MapColor carte, int lumiere) {
        return BlockBehaviour.Properties.of().mapColor(carte).sound(son).strength(0.4F).noOcclusion()
                .lightLevel(e -> lumiere).pushReaction(PushReaction.DESTROY).isViewBlocking((e, m, p) -> false).isSuffocating((e, m, p) -> false);
    }

    private static void poser(String nom, Block bloc) {
        BLOCS.put(nom, Registry.register(BuiltInRegistries.BLOCK, Guetteur.id(nom), bloc));
        Registry.register(BuiltInRegistries.ITEM, Guetteur.id(nom), new BlockItem(bloc, new Item.Properties()));
    }
}
