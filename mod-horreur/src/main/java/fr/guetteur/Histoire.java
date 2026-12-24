package fr.guetteur;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * L'histoire d'Élias, le veilleur qui a laissé s'éteindre la lanterne du village.
 * Chaque joueur avance à son rythme ; les chapitres sont conservés à la mort.
 */
public final class Histoire {
    static final int DEBUT = 0;
    static final int CAMPEMENT = 1;
    static final int RENCONTRE = 2;
    static final int TALISMAN = 3;
    static final int ANSELME = 4;
    static final int KRAMPUS = 5;
    static final int LANTERNE = 6;
    static final int FIN_PARDON = 7;
    static final int FIN_OMBRE = 8;

    /** Secondes de survie avant que le journal n'apparaisse. */
    private static final int DELAI_DEBUT = 60;

    private Histoire() {
    }

    static int chapitre(ServerPlayer joueur) {
        return joueur.getAttachedOrElse(Guetteur.CHAPITRE, DEBUT);
    }

    private static boolean active(ServerPlayer joueur) {
        return joueur.serverLevel().getGameRules().getBoolean(Guetteur.HISTOIRE);
    }

    /** Une passe par seconde, en survie seulement. */
    static void chaqueSeconde(ServerLevel monde, ServerPlayer joueur) {
        if (!active(joueur)) {
            return;
        }
        switch (chapitre(joueur)) {
            case DEBUT -> {
                if (joueur.getAttachedOrElse(Guetteur.TENSION, 0) >= DELAI_DEBUT) {
                    donner(joueur, new ItemStack(Guetteur.JOURNAL));
                    atteindre(joueur, CAMPEMENT);
                }
            }
            case CAMPEMENT -> {
                if (!prendrePage(joueur, RENCONTRE)) {
                    guiderVersCampement(monde, joueur);
                }
            }
            case RENCONTRE -> prendrePage(joueur, TALISMAN);
            case TALISMAN -> {
                if (joueur.getInventory().contains(pile -> pile.is(Guetteur.TALISMAN))) {
                    atteindre(joueur, ANSELME);
                }
            }
            case ANSELME -> prendrePage(joueur, KRAMPUS);
            case KRAMPUS -> {
                if (joueur.getInventory().contains(pile -> pile.is(Guetteur.LANTERNE))) {
                    atteindre(joueur, LANTERNE);
                }
            }
            default -> {
            }
        }
    }

    static void atteindre(ServerPlayer joueur, int chapitre) {
        // Sans les créatures de Noël, leurs chapitres seraient impossibles à terminer.
        if ((chapitre == ANSELME || chapitre == KRAMPUS) && !joueur.serverLevel().getGameRules().getBoolean(Guetteur.NOEL)) {
            donner(joueur, new ItemStack(Guetteur.LANTERNE));
            chapitre = LANTERNE;
        }
        joueur.setAttached(Guetteur.CHAPITRE, chapitre);
        if (chapitre == DEBUT) {
            return;
        }
        titre(joueur, Component.translatable("histoire.guetteur.titre." + chapitre).withStyle(ChatFormatting.DARK_RED),
                Component.translatable("histoire.guetteur.objectif." + chapitre).withStyle(ChatFormatting.GRAY));
        joueur.sendSystemMessage(Component.translatable("histoire.guetteur.page_ajoutee").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        GestionPeur.son(joueur, SoundEvents.BOOK_PAGE_TURN, joueur.position(), 1.5F, 0.6F);
        GestionPeur.son(joueur, SoundEvents.AMBIENT_CAVE.value(), joueur.position(), 1F, 0.7F);
    }

    static void titre(ServerPlayer joueur, Component titre, Component sousTitre) {
        joueur.connection.send(new ClientboundSetTitlesAnimationPacket(15, 90, 25));
        joueur.connection.send(new ClientboundSetSubtitleTextPacket(sousTitre));
        joueur.connection.send(new ClientboundSetTitleTextPacket(titre));
    }

    static void donner(ServerPlayer joueur, ItemStack pile) {
        if (!joueur.getInventory().add(pile)) {
            joueur.drop(pile, false);
        }
    }

    private static boolean prendrePage(ServerPlayer joueur, int suivant) {
        if (joueur.getInventory().clearOrCountMatchingItems(pile -> pile.is(Guetteur.PAGE), 1, joueur.inventoryMenu.getCraftSlots()) == 0) {
            return false;
        }
        atteindre(joueur, suivant);
        return true;
    }

    /** Laisse tomber l'objet attendu par l'histoire, si le joueur en est à ce chapitre. */
    static void laisserIndice(RodeurEntity source, ServerPlayer joueur, int chapitre) {
        if (chapitre(joueur) != chapitre || !active(joueur) || source.indiceLaisse) {
            return;
        }
        source.indiceLaisse = true;
        Item indice = chapitre == KRAMPUS ? Guetteur.LANTERNE : Guetteur.PAGE;
        ItemEntity objet = new ItemEntity(source.level(), source.getX(), source.getY() + 0.5, source.getZ(), new ItemStack(indice));
        objet.setGlowingTag(true);
        objet.setUnlimitedLifetime();
        source.level().addFreshEntity(objet);
        if (chapitre == RENCONTRE) {
            source.spawnAtLocation(new ItemStack(Guetteur.ECLAT, 2));
        }
        joueur.displayClientMessage(Component.translatable("histoire.guetteur.indice"), true);
    }

    /** La créature que l'histoire attend, ou null. */
    static Creature attendue(ServerPlayer joueur) {
        if (!active(joueur)) {
            return null;
        }
        return switch (chapitre(joueur)) {
            case RENCONTRE -> Creature.GUETTEUR;
            case ANSELME -> Creature.PERE_NOEL;
            case KRAMPUS -> Creature.KRAMPUS;
            default -> null;
        };
    }

    // ------------------------------------------------------------ Journal

    static void ecrireJournal(ServerPlayer joueur, ItemStack journal) {
        int chapitre = Math.max(CAMPEMENT, chapitre(joueur));
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int i = CAMPEMENT; i <= chapitre; i++) {
            if (i == FIN_PARDON && chapitre == FIN_OMBRE) {
                continue;
            }
            MutableComponent page = Component.empty()
                    .append(Component.translatable("histoire.guetteur.titre." + i).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                    .append("\n\n");
            pages.add(Filterable.passThrough(page.append(Component.translatable("histoire.guetteur.page." + i))));
        }
        pages.add(Filterable.passThrough(Component.empty()
                .append(Component.translatable("histoire.guetteur.a_faire").withStyle(ChatFormatting.DARK_BLUE, ChatFormatting.BOLD))
                .append("\n\n")
                .append(Component.translatable("histoire.guetteur.objectif." + chapitre))
                .append("\n\n")
                .append(Component.translatable("histoire.guetteur.conseil." + chapitre).withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC))));
        journal.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough("Journal"), "Élias", 0, pages, true));
    }

    // ------------------------------------------------------------ Campement

    private static void guiderVersCampement(ServerLevel monde, ServerPlayer joueur) {
        if (monde.dimension() != Level.OVERWORLD) {
            return;
        }
        BlockPos camp = joueur.getAttached(Guetteur.CAMP);
        if (camp != null && monde.isLoaded(camp) && !monde.getBlockState(camp).is(Blocks.BARREL)) {
            camp = null;
            joueur.removeAttached(Guetteur.CAMP);
        }
        if (camp == null) {
            camp = dresserCampement(monde, joueur);
            if (camp == null) {
                return;
            }
            joueur.setAttached(Guetteur.CAMP, camp);
        }
        double dx = camp.getX() + 0.5 - joueur.getX();
        double dz = camp.getZ() + 0.5 - joueur.getZ();
        int distance = (int) Math.sqrt(dx * dx + dz * dz);
        if (monde.isLoaded(camp)) {
            monde.sendParticles(joueur, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, camp.getX() + 1.5, camp.getY() + 0.6, camp.getZ() + 0.5, 2, 0.1, 0.2, 0.1, 0.01);
        }
        if (distance > 6 && monde.getGameTime() % 200 < 20) {
            // 0 = sud, puis sens horaire vu du ciel, comme les angles du jeu.
            int secteur = Mth.floor(Math.toDegrees(Math.atan2(-dx, dz)) / 45 + 0.5) & 7;
            joueur.displayClientMessage(Component.translatable("histoire.guetteur.fumee",
                    Component.translatable("histoire.guetteur.direction." + secteur), distance).withStyle(ChatFormatting.GRAY), true);
        }
    }

    /** Feu mort, bûche et tonneau, sur un sol naturel et plat à quelques dizaines de blocs. */
    private static BlockPos dresserCampement(ServerLevel monde, ServerPlayer joueur) {
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 40; essai++) {
            double angle = hasard.nextDouble() * Math.PI * 2;
            double distance = 35 + hasard.nextDouble() * 35;
            BlockPos colonne = BlockPos.containing(joueur.getX() + Math.cos(angle) * distance, 0, joueur.getZ() + Math.sin(angle) * distance);
            if (!monde.isLoaded(colonne)) {
                continue;
            }
            BlockPos tonneau = surface(monde, colonne);
            BlockPos feu = tonneau.east();
            BlockPos buche = feu.east();
            if (!constructible(monde, tonneau) || !constructible(monde, feu) || !constructible(monde, buche)) {
                continue;
            }
            monde.setBlockAndUpdate(tonneau, Blocks.BARREL.defaultBlockState());
            monde.setBlockAndUpdate(feu, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
            monde.setBlockAndUpdate(buche, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            if (monde.getBlockEntity(tonneau) instanceof BarrelBlockEntity contenu) {
                contenu.setItem(13, new ItemStack(Guetteur.PAGE));
                contenu.setItem(11, new ItemStack(net.minecraft.world.item.Items.COOKIE, 4));
                contenu.setItem(15, new ItemStack(net.minecraft.world.item.Items.TORCH, 8));
            }
            return tonneau;
        }
        return null;
    }

    private static BlockPos surface(ServerLevel monde, BlockPos colonne) {
        BlockPos pos = monde.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, colonne);
        // Les couches de neige sont remplacées, pas recouvertes.
        return monde.getBlockState(pos.below()).is(Blocks.SNOW) ? pos.below() : pos;
    }

    private static boolean constructible(ServerLevel monde, BlockPos pos) {
        BlockState sol = monde.getBlockState(pos.below());
        return surface(monde, pos).equals(pos) && monde.getBlockState(pos).canBeReplaced() && monde.getFluidState(pos).isEmpty()
                && monde.isEmptyBlock(pos.above())
                && (sol.is(BlockTags.DIRT) || sol.is(BlockTags.SAND) || sol.is(BlockTags.BASE_STONE_OVERWORLD) || sol.is(Blocks.SNOW_BLOCK));
    }
}
