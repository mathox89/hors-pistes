package fr.guetteur.client;

import fr.guetteur.Guetteur;
import fr.guetteur.ObjectifPayload;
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

/** Le livre du veilleur : le jour, la nuit, la peur, les quêtes et les crafts, un onglet chacun. */
class GuideScreen extends Screen {
    /** Objets utiles à l'histoire, dans l'ordre où elle les demande. Les autres recettes sont des décorations. */
    private static final List<String> HISTOIRE = List.of("lampe_torche", "livre_veilleur", "chocolat_chaud", "talisman", "lanterne", "sucre_orge", "boule_neige", "petit_sapin", "sapin_noel", "journal",
            "epee_noel_verte", "epee_noel", "epee_noel_bleue", "epee_noel_or");
    private static final int LARGEUR = 356;
    private static final int HAUTEUR = 204;
    private static final int CASE = 22;
    private static final int COLONNES = 6;
    private static final int COLONNE_DROITE = 190;

    private static final int DERNIER_CHAPITRE = 25;
    /** Largeur utile d'une page. */
    private static final int PAGE = 152;
    private static final int ENCRE = 0xFF3A2A1C;
    private static final int ENCRE_ROUGE = 0xFF9A1C18;
    private static final int ENCRE_PALE = 0xFF7A6248;

    private enum Onglet {
        JOUR("jour", "minecraft:clock"), NUIT("nuit", "guetteur:lanterne"), PEUR("peur", "guetteur:chocolat_chaud"), QUETES("quetes", "guetteur:journal"), CRAFTS("crafts", "minecraft:crafting_table");

        final String nom;
        final ItemStack icone;

        Onglet(String nom, String icone) {
            this.nom = nom;
            this.icone = pile(icone);
        }
    }

    /** Conseils des pages « jour » et « nuit » : l'image, le texte est dans les traductions. */
    private static final Map<Onglet, List<List<String>>> CONSEILS = Map.of(
            Onglet.JOUR, List.of(List.of("guetteur:journal", "minecraft:chest", "minecraft:iron_sword", "minecraft:bread", "minecraft:spyglass"),
                    List.of("minecraft:torch", "minecraft:oak_door", "guetteur:talisman", "guetteur:lampe_torche")),
            Onglet.NUIT, List.of(List.of("minecraft:lantern", "guetteur:journal", "guetteur:lampe_torche", "minecraft:red_bed", "minecraft:nether_star"),
                    List.of("minecraft:ender_eye", "minecraft:cookie", "minecraft:torch", "guetteur:sucre_orge")));

    private static Onglet onglet = Onglet.JOUR;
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
            onglet = Onglet.CRAFTS;
            choix = conseille;
        }
    }

    @Override
    protected void init() {
        this.x = (this.width - LARGEUR) / 2;
        this.y = Math.max(25, (this.height - HAUTEUR - 4) / 2);
        this.recettes.clear();
        Map<String, CraftingRecipe> toutes = new java.util.TreeMap<>();
        for (RecipeHolder<CraftingRecipe> r : this.minecraft.level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (r.id().getNamespace().equals(Guetteur.MOD_ID)) {
                toutes.put(r.id().getPath(), r.value());
            }
        }
        HISTOIRE.stream().filter(toutes::containsKey).forEach(nom -> this.recettes.put(nom, toutes.remove(nom)));
        this.recettes.putAll(toutes);
        addRenderableWidget(Button.builder(Component.literal("✕"), b -> onClose())
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(CommonComponents.GUI_DONE))
                .bounds(this.x + LARGEUR - 22, this.y - 21, 22, 18).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int sx, int sy, float delta) {
        super.renderBackground(g, sx, sy, delta);
        // Couverture, tranche et deux pages
        g.fill(this.x - 5, this.y - 1, this.x + LARGEUR + 5, this.y + HAUTEUR + 5, 0xFF2A0E0C);
        g.fill(this.x - 4, this.y, this.x + LARGEUR + 4, this.y + HAUTEUR + 4, 0xFF6E1F1A);
        g.fill(this.x - 1, this.y + 3, this.x + LARGEUR + 1, this.y + HAUTEUR + 1, 0xFFB8A47C);
        g.fill(this.x, this.y + 2, this.x + LARGEUR, this.y + HAUTEUR, 0xFFEBDDBB);
        int milieu = this.x + LARGEUR / 2;
        g.fillGradient(this.x, this.y + HAUTEUR - 40, this.x + LARGEUR, this.y + HAUTEUR, 0x00A88850, 0x50A88850);
        for (int i = 0; i < 12; i++) {
            int ombre = (int) (0x70 * (1 - i / 12F)) << 24 | 0x4A3018;
            g.fill(milieu - i - 1, this.y + 2, milieu - i, this.y + HAUTEUR, ombre);
            g.fill(milieu + i, this.y + 2, milieu + i + 1, this.y + HAUTEUR, ombre);
        }
        for (Onglet o : Onglet.values()) {
            int gauche = gaucheOnglet(o);
            boolean actif = o == onglet;
            int haut = this.y - (actif ? 21 : 18);
            g.fill(gauche - 1, haut - 1, gauche + ONGLET + 1, this.y + (actif ? 2 : 0), 0xFF2A0E0C);
            g.fill(gauche, haut, gauche + ONGLET, this.y + (actif ? 2 : 0), actif ? 0xFFEBDDBB : 0xFFB09A74);
            if (o == Onglet.PEUR) {
                g.pose().pushPose();
                g.pose().translate(gauche + 2, haut + 2, 0);
                g.pose().scale(0.72F, 0.72F, 1);
                Jauge.coeur(g, 0, 0, 100);
                g.pose().popPose();
            } else {
                g.renderItem(o.icone, gauche + 2, haut + 1);
            }
            g.drawString(this.font, Component.translatable("guide.guetteur.onglet." + o.nom), gauche + 20, haut + 6, actif ? ENCRE_ROUGE : ENCRE, false);
        }
    }

    private static final int ONGLET = 62;

    private int gaucheOnglet(Onglet o) {
        return this.x + 2 + o.ordinal() * (ONGLET + 3);
    }

    private static ItemStack pile(String id) {
        return new ItemStack(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(id)));
    }

    @Override
    public void render(GuiGraphics g, int sx, int sy, float delta) {
        super.render(g, sx, sy, delta);
        this.zones.clear();
        switch (onglet) {
            case JOUR, NUIT -> conseils(g);
            case PEUR -> peur(g);
            case QUETES -> quetes(g);
            case CRAFTS -> crafts(g);
        }
        for (Zone zone : this.zones) {
            if (zone.contient(sx, sy)) {
                g.renderTooltip(this.font, zone.pile, sx, sy);
            }
        }
    }

    private int titre(GuiGraphics g, String cle, int gauche) {
        g.drawString(this.font, Component.translatable("guide.guetteur." + cle).withStyle(ChatFormatting.BOLD), gauche, this.y + 11, ENCRE_ROUGE, false);
        g.fill(gauche, this.y + 21, gauche + PAGE, this.y + 22, 0x80A05040);
        return this.y + 27;
    }

    private void conseils(GuiGraphics g) {
        List<List<String>> pages = CONSEILS.get(onglet);
        int numero = 1;
        for (int p = 0; p < 2; p++) {
            int gauche = p == 0 ? this.x + 10 : this.x + COLONNE_DROITE;
            int haut = titre(g, onglet.nom + ".titre" + (p + 1), gauche);
            for (String icone : pages.get(p)) {
                g.renderItem(pile(icone), gauche - 1, haut);
                int bas = paragraphe(g, Component.translatable("guide.guetteur." + onglet.nom + "." + numero++), gauche + 19, haut, PAGE - 17, ENCRE);
                haut = Math.max(haut + 18, bas) + 4;
            }
        }
    }

    /** Les paliers de la jauge, à gauche ; la crise et de quoi se calmer, à droite. */
    private void peur(GuiGraphics g) {
        int gauche = this.x + 10;
        int haut = titre(g, "peur.titre1", gauche);
        haut = paragraphe(g, Component.translatable("guide.guetteur.peur.jauge"), gauche, haut, PAGE, ENCRE) + 4;
        for (int palier : new int[] {15, 30, 50, 60, 80}) {
            Jauge.coeur(g, gauche, haut, palier);
            paragraphe(g, Component.translatable("guide.guetteur.peur.palier" + palier), gauche + 28, haut + 1, PAGE - 26, ENCRE);
            haut += Jauge.HAUTEUR + 2;
        }
        gauche = this.x + COLONNE_DROITE;
        haut = titre(g, "peur.titre2", gauche);
        Jauge.coeur(g, gauche, haut + 6, 100);
        haut = paragraphe(g, Component.translatable("guide.guetteur.peur.crise"), gauche + 28, haut, PAGE - 26, ENCRE) + 5;
        g.drawString(this.font, Component.translatable("guide.guetteur.peur.titre3").withStyle(ChatFormatting.BOLD), gauche, haut, ENCRE_ROUGE, false);
        haut += 12;
        int numero = 1;
        for (String icone : List.of("guetteur:chocolat_chaud", "minecraft:campfire", "minecraft:torch", "guetteur:lampe_torche")) {
            g.renderItem(pile(icone), gauche - 1, haut);
            int bas = paragraphe(g, Component.translatable("guide.guetteur.peur.calme" + numero++), gauche + 19, haut, PAGE - 17, ENCRE);
            haut = Math.max(haut + 16, bas) + 2;
        }
    }

    private void quetes(GuiGraphics g) {
        int gauche = this.x + 10;
        int haut = titre(g, "quetes.titre1", gauche);
        for (int i = 1; i <= 4; i++) {
            haut = paragraphe(g, Component.translatable("guide.guetteur.quetes." + i, GuetteurClient.touche.getTranslatedKeyMessage()), gauche, haut, PAGE, i == 1 ? ENCRE_ROUGE : ENCRE) + 5;
        }
        gauche = this.x + COLONNE_DROITE;
        haut = titre(g, "quetes.titre2", gauche);
        ObjectifPayload objectif = Carte.objectif();
        if (objectif == null) {
            paragraphe(g, Component.translatable("guide.guetteur.quetes.aucune"), gauche, haut, PAGE, ENCRE_PALE);
            return;
        }
        haut = paragraphe(g, Component.translatable("histoire.guetteur.titre." + objectif.chapitre()), gauche, haut, PAGE, ENCRE_ROUGE) + 5;
        haut = paragraphe(g, objectif.objectif().copy().withStyle(ChatFormatting.BOLD), gauche, haut, PAGE, ENCRE) + 5;
        haut = paragraphe(g, objectif.conseil(), gauche, haut, PAGE, ENCRE) + 9;
        int total = DERNIER_CHAPITRE;
        int fait = Math.min(total, objectif.chapitre());
        g.fill(gauche, haut, gauche + PAGE, haut + 7, ENCRE);
        g.fill(gauche + 1, haut + 1, gauche + PAGE - 1, haut + 6, 0xFFCDBB94);
        g.fill(gauche + 1, haut + 1, gauche + 1 + (PAGE - 2) * fait / total, haut + 6, ENCRE_ROUGE);
        paragraphe(g, Component.translatable("guide.guetteur.quetes.avancee", fait, total), gauche, haut + 11, PAGE, ENCRE_PALE);
    }

    private void crafts(GuiGraphics g) {
        List<String> noms = new ArrayList<>(this.recettes.keySet());
        List<String> decorations = noms.stream().filter(nom -> !HISTOIRE.contains(nom)).toList();
        noms.removeAll(decorations);
        int bas = liste(g, "guide.guetteur.histoire", noms, this.y + 10);
        bas = liste(g, "guide.guetteur.decorations", decorations, bas + 4);
        paragraphe(g, Component.translatable("guide.guetteur.cliquer"), this.x + 10, bas + 3, PAGE, ENCRE_PALE);
        CraftingRecipe recette = this.recettes.get(choix);
        if (recette != null) {
            detail(g, recette);
        }
    }

    private int paragraphe(GuiGraphics g, Component contenu, int gauche, int haut, int largeur, int couleur) {
        for (FormattedCharSequence ligne : this.font.split(contenu, largeur)) {
            g.drawString(this.font, ligne, gauche, haut, couleur, false);
            haut += 10;
        }
        return haut;
    }

    private int liste(GuiGraphics g, String titre, List<String> noms, int haut) {
        g.drawString(this.font, Component.translatable(titre).withStyle(ChatFormatting.BOLD), this.x + 10, haut, ENCRE_ROUGE, false);
        haut += 11;
        for (int i = 0; i < noms.size(); i++) {
            String nom = noms.get(i);
            emplacement(g, this.x + 10 + i % COLONNES * CASE, haut + i / COLONNES * CASE, resultat(this.recettes.get(nom)), nom, nom.equals(choix));
        }
        return haut + (noms.size() + COLONNES - 1) / COLONNES * CASE;
    }

    private void detail(GuiGraphics g, CraftingRecipe recette) {
        int gauche = this.x + COLONNE_DROITE;
        int haut = this.y + 10;
        ItemStack resultat = resultat(recette);
        g.drawString(this.font, resultat.getHoverName().copy().withStyle(ChatFormatting.BOLD), gauche, haut, ENCRE_ROUGE, false);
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
        g.drawString(this.font, "→", gauche + 3 * CASE + 6, haut + CASE + 6, ENCRE, false);
        emplacement(g, gauche + 3 * CASE + 20, haut + CASE, resultat, null, true);

        int ligne = haut + 3 * CASE + 4;
        for (Map.Entry<String, Integer> e : compte.entrySet()) {
            ligne = texte(g, Component.literal(e.getValue() + " × " + e.getKey()), gauche, ligne, ENCRE);
        }
        texte(g, Component.translatable("guide.guetteur." + choix), gauche, ligne + 4, ENCRE_PALE);
    }

    private int texte(GuiGraphics g, Component contenu, int gauche, int haut, int couleur) {
        return paragraphe(g, contenu, gauche, haut, PAGE, couleur);
    }

    private void emplacement(GuiGraphics g, int gauche, int haut, ItemStack pile, String recette, boolean actif) {
        g.fill(gauche, haut, gauche + 20, haut + 20, actif ? 0xFFC02820 : 0xFF8A7250);
        g.fill(gauche + 1, haut + 1, gauche + 19, haut + 19, 0xFFD6C49C);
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
        for (Onglet o : Onglet.values()) {
            if (sx >= gaucheOnglet(o) && sx < gaucheOnglet(o) + ONGLET && sy >= this.y - 21 && sy < this.y) {
                onglet = o;
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1F));
                return true;
            }
        }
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
