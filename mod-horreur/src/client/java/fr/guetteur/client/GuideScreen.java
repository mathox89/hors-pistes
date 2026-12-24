package fr.guetteur.client;

import fr.guetteur.Guetteur;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;

/** Guide des fabrications : à gauche les objets du mod, à droite comment les poser sur l'établi. */
class GuideScreen extends Screen {
    /** Objets utiles à l'histoire, dans l'ordre où elle les demande. Les autres recettes sont des décorations. */
    private static final List<String> HISTOIRE = List.of("lampe_torche", "talisman", "lanterne", "sucre_orge", "boule_neige", "petit_sapin", "sapin_noel", "journal",
            "epee_noel_verte", "epee_noel", "epee_noel_bleue", "epee_noel_or");
    private static final int LARGEUR = 312;
    private static final int HAUTEUR = 196;
    private static final int CASE = 22;
    private static final int COLONNES = 4;
    private static final int COLONNE_DROITE = 112;

    private static String choix = HISTOIRE.get(0);

    private final Map<String, CraftingRecipe> recettes = new LinkedHashMap<>();
    private final List<Zone> zones = new ArrayList<>();
    private int x;
    private int y;

    private record Zone(int x, int y, ItemStack pile, String recette) {
        boolean contient(double sx, double sy) {
            return sx >= this.x && sy >= this.y && sx < this.x + 20 && sy < this.y + 20;
        }
    }

    /** @param conseille recette à montrer d'abord ; null pour rouvrir la dernière consultée */
    GuideScreen(String conseille) {
        super(Component.translatable("guide.guetteur.titre"));
        if (conseille != null) {
            choix = conseille;
        }
    }

    @Override
    protected void init() {
        this.x = (this.width - LARGEUR) / 2;
        this.y = Math.max(4, (this.height - HAUTEUR - 24) / 2);
        this.recettes.clear();
        Map<String, CraftingRecipe> toutes = new java.util.TreeMap<>();
        for (RecipeHolder<CraftingRecipe> r : this.minecraft.level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (r.id().getNamespace().equals(Guetteur.MOD_ID)) {
                toutes.put(r.id().getPath(), r.value());
            }
        }
        HISTOIRE.stream().filter(toutes::containsKey).forEach(nom -> this.recettes.put(nom, toutes.remove(nom)));
        this.recettes.putAll(toutes);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(this.width / 2 - 60, this.y + HAUTEUR + 4, 120, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int sx, int sy, float delta) {
        super.renderBackground(g, sx, sy, delta);
        g.fill(this.x - 1, this.y - 1, this.x + LARGEUR + 1, this.y + HAUTEUR + 1, 0xFF7A2A22);
        g.fill(this.x, this.y, this.x + LARGEUR, this.y + HAUTEUR, 0xF0161214);
        g.fill(this.x + COLONNE_DROITE - 8, this.y + 22, this.x + COLONNE_DROITE - 7, this.y + HAUTEUR - 8, 0xFF4A2A28);
    }

    @Override
    public void render(GuiGraphics g, int sx, int sy, float delta) {
        super.render(g, sx, sy, delta);
        this.zones.clear();
        g.drawCenteredString(this.font, this.title, this.width / 2, this.y + 7, 0xFFFF6A5A);
        List<String> noms = new ArrayList<>(this.recettes.keySet());
        List<String> decorations = noms.stream().filter(nom -> !HISTOIRE.contains(nom)).toList();
        noms.removeAll(decorations);
        int bas = liste(g, "guide.guetteur.histoire", noms, this.y + 24);
        liste(g, "guide.guetteur.decorations", decorations, bas + 4);
        CraftingRecipe recette = this.recettes.get(choix);
        if (recette != null) {
            detail(g, recette);
        }
        for (Zone zone : this.zones) {
            if (zone.contient(sx, sy)) {
                g.renderTooltip(this.font, zone.pile, sx, sy);
            }
        }
    }

    private int liste(GuiGraphics g, String titre, List<String> noms, int haut) {
        g.drawString(this.font, Component.translatable(titre), this.x + 8, haut, 0xFFF0D080);
        haut += 11;
        for (int i = 0; i < noms.size(); i++) {
            String nom = noms.get(i);
            emplacement(g, this.x + 8 + i % COLONNES * CASE, haut + i / COLONNES * CASE, resultat(this.recettes.get(nom)), nom, nom.equals(choix));
        }
        return haut + (noms.size() + COLONNES - 1) / COLONNES * CASE;
    }

    private void detail(GuiGraphics g, CraftingRecipe recette) {
        int gauche = this.x + COLONNE_DROITE;
        int haut = this.y + 24;
        ItemStack resultat = resultat(recette);
        g.drawString(this.font, resultat.getHoverName().copy().withStyle(ChatFormatting.BOLD), gauche, haut, 0xFFFFFFFF);
        haut += 14;

        List<Ingredient> ingredients = recette.getIngredients();
        int largeur = recette instanceof ShapedRecipe forme ? forme.getWidth() : 3;
        Map<String, Integer> compte = new LinkedHashMap<>();
        for (int c = 0; c < 9; c++) {
            int i = c / 3 * largeur + c % 3;
            ItemStack pile = c % 3 < largeur && i < ingredients.size() ? montrer(ingredients.get(i)) : ItemStack.EMPTY;
            emplacement(g, gauche + c % 3 * CASE, haut + c / 3 * CASE, pile, nomRecette(pile), false);
            if (!pile.isEmpty()) {
                compte.merge(pile.getHoverName().getString(), 1, Integer::sum);
            }
        }
        g.drawString(this.font, "→", gauche + 3 * CASE + 6, haut + CASE + 6, 0xFFFFFFFF);
        emplacement(g, gauche + 3 * CASE + 20, haut + CASE, resultat, null, true);

        int ligne = haut + 3 * CASE + 4;
        for (Map.Entry<String, Integer> e : compte.entrySet()) {
            ligne = texte(g, Component.literal(e.getValue() + " × " + e.getKey()), gauche, ligne, 0xFFF0D080);
        }
        texte(g, Component.translatable("guide.guetteur." + choix), gauche, ligne + 4, 0xFFD8D0C0);
    }

    private int texte(GuiGraphics g, Component contenu, int gauche, int haut, int couleur) {
        for (FormattedCharSequence ligne : this.font.split(contenu, LARGEUR - COLONNE_DROITE - 8)) {
            g.drawString(this.font, ligne, gauche, haut, couleur);
            haut += 10;
        }
        return haut;
    }

    private void emplacement(GuiGraphics g, int gauche, int haut, ItemStack pile, String recette, boolean actif) {
        g.fill(gauche, haut, gauche + 20, haut + 20, actif ? 0xFFD8A840 : 0xFF4A3A38);
        g.fill(gauche + 1, haut + 1, gauche + 19, haut + 19, 0xFF2A2224);
        if (!pile.isEmpty()) {
            g.renderItem(pile, gauche + 2, haut + 2);
            g.renderItemDecorations(this.font, pile, gauche + 2, haut + 2);
            this.zones.add(new Zone(gauche, haut, pile, recette));
        }
    }

    private ItemStack resultat(CraftingRecipe recette) {
        return recette.getResultItem(this.minecraft.level.registryAccess());
    }

    /** Quand plusieurs objets conviennent, ils défilent. */
    private static ItemStack montrer(Ingredient ingredient) {
        ItemStack[] piles = ingredient.getItems();
        return piles.length == 0 ? ItemStack.EMPTY : piles[(int) (System.currentTimeMillis() / 1500 % piles.length)];
    }

    /** Recette du guide qui fabrique cet objet ; null s'il vient d'ailleurs. */
    private String nomRecette(ItemStack pile) {
        var id = BuiltInRegistries.ITEM.getKey(pile.getItem());
        return id.getNamespace().equals(Guetteur.MOD_ID) && this.recettes.containsKey(id.getPath()) ? id.getPath() : null;
    }

    @Override
    public boolean mouseClicked(double sx, double sy, int bouton) {
        for (Zone zone : this.zones) {
            if (zone.recette != null && zone.contient(sx, sy)) {
                choix = zone.recette;
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1F));
                return true;
            }
        }
        return super.mouseClicked(sx, sy, bouton);
    }

    @Override
    public boolean keyPressed(int touche, int code, int modificateurs) {
        if (GuetteurClient.GUIDE.matches(touche, code) || this.minecraft.options.keyInventory.matches(touche, code)) {
            onClose();
            return true;
        }
        return super.keyPressed(touche, code, modificateurs);
    }
}
