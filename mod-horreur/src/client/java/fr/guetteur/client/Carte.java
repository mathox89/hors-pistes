package fr.guetteur.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Axis;
import fr.guetteur.Guetteur;
import fr.guetteur.HabitantEntity;
import fr.guetteur.ObjectifPayload;
import fr.guetteur.Quetes;
import fr.guetteur.RenneEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/** Petite carte en haut à gauche : le terrain autour du joueur, l'objectif de l'histoire et quoi faire. */
final class Carte {
    private static final ResourceLocation TEXTURE = Guetteur.id("carte");
    private static final ResourceLocation FLECHE = ResourceLocation.withDefaultNamespace("textures/map/decorations/player.png");
    /** Côté de la zone dessinée, en blocs, et de la zone gardée en mémoire, qui déborde pour défiler sans trou. */
    private static final int VUE = 96;
    private static final int TAILLE = 128;
    /** Colonnes de terrain relues par tick : beaucoup quand la carte vient de défiler, très peu ensuite. */
    private static final int COLONNES_NOUVELLES = 8;
    private static final int COLONNES_ENTRETIEN = 1;
    private static final int RYTHME_PRESENTS = 10;
    private static final int COTE = 76;
    private static final int MARGE = 6;
    private static final int LARGEUR_TEXTE = 112;

    /** Habitants et rennes présents autour du joueur, relevés à chaque tick. */
    private static List<Entity> presents = List.of();
    private static DynamicTexture texture;
    private static ObjectifPayload objectif;
    private static boolean visible = true;
    /** Coin nord-ouest de la zone en mémoire, et prochaine colonne à relire. */
    private static int origineX;
    private static int origineZ;
    private static int colonne;
    /** Colonnes encore à relire vite depuis le dernier défilement. */
    private static int retard;

    private Carte() {
    }

    static void recevoir(ObjectifPayload nouveau) {
        objectif = nouveau;
    }

    /** Clic droit réservé à l'histoire : l'objet tenu en main ne doit pas servir en même temps. */
    static boolean reserve(Level monde, BlockPos pos) {
        return objectif != null && Quetes.concerne(objectif.chapitre(), objectif.cible().orElse(null), monde, pos);
    }

    /** Recette que le chapitre en cours demande ; null s'il n'y a rien à fabriquer. */
    static String recetteUtile() {
        return objectif == null ? null : switch (objectif.chapitre()) {
            case 3 -> "talisman";
            case 11 -> "sucre_orge";
            case 12 -> "boule_neige";
            case 14 -> "sapin_noel";
            default -> null;
        };
    }

    /** L'objectif en cours, pour le livre ; null si l'histoire est désactivée. */
    static fr.guetteur.ObjectifPayload objectif() {
        return objectif == null || objectif.chapitre() < 0 ? null : objectif;
    }

    static boolean rituel() {
        return objectif != null && objectif.rituel();
    }

    static void basculer() {
        visible = !visible;
    }

    static void vider() {
        objectif = null;
        presents = List.of();
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(TEXTURE);
            texture = null;
        }
    }

    private static boolean affichee(Minecraft client) {
        return visible && objectif != null && objectif.chapitre() >= 0;
    }

    /** Relit quelques colonnes de terrain par tick : une carte entière en moins d'une seconde. */
    static void tick(Minecraft client) {
        if (client.level == null || client.player == null || !affichee(client)) {
            return;
        }
        if (client.player.tickCount % RYTHME_PRESENTS == 0) {
            reperer(client);
        }
        if (texture == null) {
            texture = new DynamicTexture(TAILLE, TAILLE, true);
            client.getTextureManager().register(TEXTURE, texture);
            origineX = Integer.MIN_VALUE;
        }
        int x = client.player.getBlockX() - TAILLE / 2;
        int z = client.player.getBlockZ() - TAILLE / 2;
        if (origineX == Integer.MIN_VALUE || Math.abs(x - origineX) > 8 || Math.abs(z - origineZ) > 8) {
            boolean neuf = origineX == Integer.MIN_VALUE;
            int versX = neuf ? 0 : x - origineX;
            boolean bandeSeule = !neuf && Math.abs(versX) < TAILLE / 2 && z == origineZ;
            decaler(x, z);
            // Vers l'est ou l'ouest, seule la bande découverte manque ; sinon il manque un bout à chaque colonne.
            colonne = bandeSeule && versX > 0 ? TAILLE - versX : 0;
            retard = bandeSeule ? Math.abs(versX) : TAILLE;
        }
        int nombre = retard > 0 ? COLONNES_NOUVELLES : COLONNES_ENTRETIEN;
        retard = Math.max(0, retard - nombre);
        for (int i = 0; i < nombre; i++) {
            lireColonne(client.level, colonne);
            colonne = (colonne + 1) % TAILLE;
        }
        texture.upload();
    }

    /** Relève qui est là. Les monstres n'y sont pas : à chacun de les voir venir. */
    private static void reperer(Minecraft client) {
        List<Entity> vus = new ArrayList<>();
        for (Entity e : client.level.entitiesForRendering()) {
            if (e.isAlive() && !e.isInvisible() && (e instanceof HabitantEntity || e instanceof RenneEntity)) {
                vus.add(e);
            }
        }
        presents = vus;
    }

    /** Un point vert pour les lutins et la mère Noël, brun pour les rennes. */
    private static void dessinerPresents(GuiGraphics g, double x, double z, float echelle, float delta) {
        for (Entity e : presents) {
            double dx = (Mth.lerp(delta, e.xo, e.getX()) - x) * echelle;
            double dz = (Mth.lerp(delta, e.zo, e.getZ()) - z) * echelle;
            if (Math.max(Math.abs(dx), Math.abs(dz)) > COTE / 2.0 - 2) {
                continue;
            }
            g.pose().pushPose();
            g.pose().translate(MARGE + COTE / 2.0 + dx, MARGE + COTE / 2.0 + dz, 5);
            g.pose().scale(0.5F, 0.5F, 1);
            g.fill(-3, -3, 3, 3, 0xFF000000);
            g.fill(-2, -2, 2, 2, e instanceof RenneEntity ? 0xFFB9793F : 0xFF3FD45A);
            g.pose().popPose();
        }
    }

    /** Déplace la zone en gardant ce qui est déjà connu. */
    private static void decaler(int x, int z) {
        NativeImage image = texture.getPixels();
        int[] avant = image.getPixelsRGBA();
        int dx = x - origineX;
        int dz = z - origineZ;
        boolean neuf = origineX == Integer.MIN_VALUE;
        for (int i = 0; i < TAILLE; i++) {
            for (int k = 0; k < TAILLE; k++) {
                long i2 = (long) i + dx;
                long k2 = (long) k + dz;
                boolean connu = !neuf && i2 >= 0 && i2 < TAILLE && k2 >= 0 && k2 < TAILLE;
                image.setPixelRGBA(i, k, connu ? avant[(int) (i2 + k2 * TAILLE)] : 0xFF141210);
            }
        }
        origineX = x;
        origineZ = z;
    }

    private static void lireColonne(ClientLevel monde, int i) {
        NativeImage image = texture.getPixels();
        int x = origineX + i;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int nord = Integer.MIN_VALUE;
        for (int k = -1; k < TAILLE; k++) {
            int z = origineZ + k;
            if (!monde.hasChunk(x >> 4, z >> 4)) {
                nord = Integer.MIN_VALUE;
                continue;
            }
            int y = monde.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
            if (k >= 0) {
                image.setPixelRGBA(i, k, couleur(monde, pos.set(x, y, z), nord == Integer.MIN_VALUE ? 0 : y - nord));
            }
            nord = y;
        }
    }

    /** Couleur de carte du bloc, éclaircie si le terrain monte vers le sud, assombrie s'il descend. */
    private static int couleur(ClientLevel monde, BlockPos.MutableBlockPos pos, int pente) {
        BlockState etat = monde.getBlockState(pos);
        // Sous la neige, on veut reconnaître les sapins et les toits.
        boolean enneige = etat.is(Blocks.SNOW);
        if (enneige) {
            BlockState dessous = monde.getBlockState(pos.below());
            enneige = dessous.is(BlockTags.LEAVES) || dessous.is(BlockTags.STAIRS) || dessous.is(BlockTags.SLABS) || dessous.is(BlockTags.PLANKS);
            etat = enneige ? dessous : etat;
        }
        MapColor carte = etat.getMapColor(monde, pos);
        int rvb = carte == MapColor.NONE ? 0x202020 : carte.col;
        float r = rvb >> 16 & 255;
        float v = rvb >> 8 & 255;
        float b = rvb & 255;
        if (enneige) {
            r = Mth.lerp(0.3F, r, 235);
            v = Mth.lerp(0.3F, v, 240);
            b = Mth.lerp(0.3F, b, 245);
        }
        float lumiere = 0.8F + Mth.clamp(pente, -3, 3) * 0.06F;
        // NativeImage range les octets en ABGR.
        return 0xFF000000 | (int) (b * lumiere) << 16 | (int) (v * lumiere) << 8 | (int) (r * lumiere);
    }

    static void dessiner(GuiGraphics g, float delta) {
        Minecraft client = Minecraft.getInstance();
        if (client.options.hideGui || client.getDebugOverlay().showDebugScreen() || client.player == null || texture == null || !affichee(client)) {
            return;
        }
        Font police = client.font;
        double x = Mth.lerp(delta, client.player.xo, client.player.getX());
        double z = Mth.lerp(delta, client.player.zo, client.player.getZ());
        float echelle = COTE / (float) VUE;

        g.fill(MARGE - 2, MARGE - 2, MARGE + COTE + 2, MARGE + COTE + 2, 0xFF2A1A10);
        g.fill(MARGE - 1, MARGE - 1, MARGE + COTE + 1, MARGE + COTE + 1, 0xFFB08A4A);
        g.fill(MARGE, MARGE, MARGE + COTE, MARGE + COTE, 0xFF101214);
        g.enableScissor(MARGE, MARGE, MARGE + COTE, MARGE + COTE);
        g.pose().pushPose();
        g.pose().translate(MARGE + COTE / 2F, MARGE + COTE / 2F, 0);
        g.pose().scale(echelle, echelle, 1);
        g.pose().translate((float) (origineX - x), (float) (origineZ - z), 0);
        g.blit(TEXTURE, 0, 0, 0, 0, TAILLE, TAILLE, TAILLE, TAILLE);
        g.pose().popPose();
        g.disableScissor();

        g.pose().pushPose();
        g.pose().translate(MARGE + COTE / 2F, MARGE + COTE / 2F, 10);
        g.pose().mulPose(Axis.ZP.rotationDegrees(client.player.getViewYRot(delta) + 180));
        g.blit(FLECHE, -4, -4, 0, 0, 8, 8, 8, 8);
        g.pose().popPose();
        texte(g, police, Component.literal("N").getVisualOrderText(), MARGE + COTE / 2F - 2, MARGE + 1, 0.75F, 0xFFFFFFFF);

        dessinerPresents(g, x, z, echelle, delta);

        String distance = null;
        if (objectif.cible().isPresent()) {
            double dx = objectif.cible().get().getX() + 0.5 - x;
            double dz = objectif.cible().get().getZ() + 0.5 - z;
            // Hors de la carte, le repère reste sur le bord, dans la bonne direction.
            double bord = COTE / 2.0 - 5;
            double plus = Math.max(Math.abs(dx), Math.abs(dz)) * echelle;
            double serre = plus > bord ? bord / plus : 1;
            float px = (float) (MARGE + COTE / 2.0 + dx * echelle * serre);
            float py = (float) (MARGE + COTE / 2.0 + dz * echelle * serre);
            float battement = 0.62F + 0.1F * Mth.sin(client.level.getGameTime() % 20 / 20F * Mth.TWO_PI);
            g.pose().pushPose();
            g.pose().translate(px, py, 20);
            g.pose().scale(battement, battement, 1);
            g.fill(-9, -9, 9, 9, 0xFFC01818);
            g.fill(-8, -8, 8, 8, 0xFFFFE9A8);
            g.renderItem(new ItemStack(Items.LANTERN), -8, -8);
            g.pose().popPose();
            distance = (int) Math.sqrt(dx * dx + dz * dz) + "\u00A0m";
        }

        float y = MARGE + COTE + 5;
        y = bloc(g, police, Component.translatable("histoire.guetteur.titre." + objectif.chapitre()), y, 1, 0xFFFF6A5A);
        y = bloc(g, police, distance == null ? objectif.objectif() : objectif.objectif().copy().append(" (" + distance + ")"), y, 0.85F, 0xFFFFFFFF);
        y = bloc(g, police, objectif.conseil(), y, 0.75F, 0xFFD8D0C0);
        bloc(g, police, Component.translatable("guide.guetteur.touche", GuetteurClient.GUIDE.getTranslatedKeyMessage()), y, 0.75F, 0xFFF0D080);
    }

    /** Paragraphe sur fond sombre ; renvoie la hauteur où écrire la suite. */
    private static float bloc(GuiGraphics g, Font police, Component contenu, float y, float taille, int couleur) {
        List<FormattedCharSequence> lignes = police.split(contenu, (int) (LARGEUR_TEXTE / taille));
        float pas = 10 * taille;
        g.fill(MARGE - 2, (int) y - 2, MARGE + LARGEUR_TEXTE + 2, (int) Math.ceil(y + lignes.size() * pas), 0x70000000);
        for (FormattedCharSequence ligne : lignes) {
            texte(g, police, ligne, MARGE, y, taille, couleur);
            y += pas;
        }
        return y + 2;
    }

    private static void texte(GuiGraphics g, Font police, FormattedCharSequence ligne, float x, float y, float taille, int couleur) {
        g.pose().pushPose();
        g.pose().translate(x, y, 30);
        g.pose().scale(taille, taille, 1);
        g.drawString(police, ligne, 0, 0, couleur, true);
        g.pose().popPose();
    }
}
