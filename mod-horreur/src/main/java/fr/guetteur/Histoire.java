package fr.guetteur;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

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
    // La suite, commune aux deux fins : voir Quetes et Finale.
    static final int VEILLEUSES = 9;
    static final int JOUETS = 10;
    static final int LUTINS = 11;
    static final int MERE_NOEL = 12;
    static final int REPAIRE = 13;
    static final int DERNIER_NOEL = 14;
    static final int JOYEUX_NOEL = 15;
    // La route de la vallée : voir Route.
    static final int ROUTE = 16;
    static final int RELAIS = 17;
    static final int CLOCHE = 18;
    static final int RETOUR = 19;
    static final int DERNIERE_LETTRE = 20;
    // La montagne derrière le village : voir Sommet et Geant.
    static final int SOUS_LE_LAC = 21;
    static final int TOMBE = 22;
    static final int MINE = 23;
    static final int TANIERE = 24;
    static final int VRAI_NOEL = 25;

    /** Secondes de survie avant que le journal n'apparaisse. */
    private static final int DELAI_DEBUT = 5;
    /** Au-delà, l'indice tombe aux pieds du joueur plutôt que sous la créature. */
    private static final double PORTEE_INDICE = 12;

    /** Dernier objectif envoyé à chaque joueur, pour n'envoyer que les changements. */
    private static final Map<UUID, ObjectifPayload> ENVOYES = new HashMap<>();
    /** Dernière nuit où le sommeil a été troublé : une seule fois par nuit. */
    private static final Map<UUID, Long> NUITS_TROUBLEES = new HashMap<>();

    private Histoire() {
    }

    static int chapitre(ServerPlayer joueur) {
        return joueur.getAttachedOrElse(Guetteur.CHAPITRE, DEBUT);
    }

    static boolean active(ServerPlayer joueur) {
        return joueur.serverLevel().getGameRules().getBoolean(Guetteur.HISTOIRE);
    }

    /** Une passe par seconde, en survie seulement. */
    static void chaqueSeconde(ServerLevel monde, ServerPlayer joueur) {
        if (!active(joueur)) {
            return;
        }
        switch (chapitre(joueur)) {
            case DEBUT -> {
                if (Montagne.chercheVillage(joueur)) {
                    Montagne.chercher(monde, joueur);
                    return;
                }
                Montagne.arriver(joueur);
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
            default -> Quetes.chaqueSeconde(monde, joueur);
        }
    }

    /** Une épreuve chronométrée est en cours : elle a sa propre mise en scène. */
    static boolean epreuve(ServerPlayer joueur) {
        return Rituel.enCours(joueur) || Finale.enCours(joueur) || Assaut.enCours(joueur) || Geant.enCours(joueur);
    }

    static void atteindre(ServerPlayer joueur, int chapitre) {
        // Sans les créatures de Noël, leurs chapitres seraient impossibles à terminer.
        if ((chapitre == ANSELME || chapitre == KRAMPUS) && !joueur.serverLevel().getGameRules().getBoolean(Guetteur.NOEL)) {
            donner(joueur, new ItemStack(Guetteur.LANTERNE));
            chapitre = LANTERNE;
        }
        if (chapitre >= LUTINS && chapitre <= REPAIRE && !joueur.serverLevel().getGameRules().getBoolean(Guetteur.NOEL)) {
            chapitre = DERNIER_NOEL;
        }
        joueur.setAttached(Guetteur.CHAPITRE, chapitre);
        joueur.removeAttached(Guetteur.LIEU);
        joueur.removeAttached(Guetteur.PROGRES);
        if (chapitre <= CAMPEMENT) {
            // Histoire recommencée : l'ancien campement est déjà vidé.
            joueur.removeAttached(Guetteur.CAMP);
            joueur.removeAttached(Guetteur.PARDON);
        }
        if (chapitre == DEBUT) {
            return;
        }
        // En petit : le grand titre recouvrirait la carte, qui dit déjà quoi faire.
        titre(joueur, Component.empty(), Component.translatable("histoire.guetteur.titre." + chapitre).withStyle(ChatFormatting.RED));
        joueur.sendSystemMessage(Component.translatable("histoire.guetteur.recit." + chapitre).withStyle(ChatFormatting.GOLD));
        GestionPeur.son(joueur, SoundEvents.BOOK_PAGE_TURN, joueur.position(), 1.5F, 0.6F);
        GestionPeur.son(joueur, SoundEvents.AMBIENT_CAVE.value(), joueur.position(), 1F, 0.7F);
    }

    /** Redit dans le chat quoi faire maintenant. */
    static void rappeler(ServerPlayer joueur) {
        int chapitre = chapitre(joueur);
        if (chapitre == DEBUT || !active(joueur)) {
            return;
        }
        joueur.sendSystemMessage(Component.translatable("histoire.guetteur.rappel",
                Component.translatable("histoire.guetteur.objectif." + chapitre).withStyle(ChatFormatting.WHITE),
                Component.translatable("histoire.guetteur.conseil." + chapitre).withStyle(ChatFormatting.GRAY)).withStyle(ChatFormatting.RED));
    }

    // ------------------------------------------------------------ Carte

    static void oublier(ServerPlayer joueur) {
        ENVOYES.remove(joueur.getUUID());
        Montagne.oublier(joueur);
        NUITS_TROUBLEES.remove(joueur.getUUID());
    }

    /** Tient à jour la carte du joueur. */
    static void montrerObjectif(ServerPlayer joueur) {
        if (!ServerPlayNetworking.canSend(joueur, ObjectifPayload.TYPE)) {
            return;
        }
        ObjectifPayload objectif = objectif(joueur);
        if (!objectif.equals(ENVOYES.put(joueur.getUUID(), objectif))) {
            ServerPlayNetworking.send(joueur, objectif);
        }
    }

    private static ObjectifPayload objectif(ServerPlayer joueur) {
        ServerLevel monde = joueur.serverLevel();
        if (!active(joueur)) {
            return new ObjectifPayload(-1, Component.empty(), Component.empty(), Optional.empty(), false);
        }
        int chapitre = chapitre(joueur);
        String conseil = "conseil." + chapitre;
        Object[] details = {};
        BlockPos cible = null;
        ItemEntity indice = indice(joueur);
        if (monde.getDifficulty() == Difficulty.PEACEFUL) {
            conseil = "pause.paisible";
        } else if (joueur.isCreative() || joueur.isSpectator()) {
            conseil = "pause.creatif";
        } else if (monde.dimension() != Level.OVERWORLD && chapitre != TALISMAN && chapitre != JOYEUX_NOEL && chapitre != DERNIERE_LETTRE && chapitre != VRAI_NOEL) {
            conseil = "pause.dimension";
        } else if (indice != null) {
            conseil = indice.getItem().is(Guetteur.LANTERNE) ? "ramasse.lanterne" : indice.getItem().is(Guetteur.CLE) ? "ramasse.cle" : "ramasse.page";
            cible = indice.blockPosition();
        } else if (Montagne.chercheVillage(joueur)) {
            return new ObjectifPayload(chapitre, Component.translatable("histoire.guetteur.arrivee.objectif"),
                    Component.translatable("histoire.guetteur.arrivee.conseil"), Optional.of(Montagne.versVillage(joueur)), false);
        } else if (Finale.enCours(joueur)) {
            conseil = "finale.conseil";
        } else if (Assaut.enCours(joueur)) {
            conseil = "assaut.conseil";
            cible = Quetes.lieu(joueur);
        } else if (Geant.enCours(joueur)) {
            conseil = "geant.conseil";
        } else if (Sommet.estChapitre(chapitre)) {
            cible = Sommet.cible(joueur);
        } else if (chapitre == RETOUR) {
            cible = monde.getSharedSpawnPos();
        } else if (Quetes.aUnLieu(chapitre)) {
            cible = Route.estChapitre(chapitre) ? Route.guide(joueur, Quetes.lieu(joueur)) : Quetes.lieu(joueur);
            if (cible == null) {
                conseil = "lieu_absent";
            } else if (chapitre == REPAIRE && Quetes.possede(joueur, Guetteur.CLE)) {
                conseil = "ouvre_cage";
            }
        } else if (chapitre == LUTINS && !Quetes.possede(joueur, Quetes.objet("sucre_orge"))) {
            conseil = "sucre_absent";
        } else if (chapitre == MERE_NOEL && !Quetes.possede(joueur, Quetes.objet("boule_neige"))) {
            conseil = "boule_absente";
        } else if (Rituel.enCours(joueur)) {
            conseil = Rituel.eliasPresent(joueur) ? "choix" : "tiens_bon";
        } else if (chapitre == CAMPEMENT) {
            cible = joueur.getAttached(Guetteur.CAMP);
            if (cible == null) {
                conseil = "camp_absent";
            }
        } else if (chapitre == TALISMAN) {
            details = new Object[] {Math.min(4, joueur.getInventory().countItem(Items.GOLD_INGOT)),
                    Math.min(1, joueur.getInventory().countItem(Items.AMETHYST_SHARD) + joueur.getInventory().countItem(Guetteur.ECLAT))};
            conseil = "ingredients";
        } else if (chapitre == LANTERNE && !joueur.getInventory().contains(pile -> pile.is(Guetteur.LANTERNE))) {
            conseil = "lanterne_perdue";
        } else if ((attendue(joueur) != null || chapitre == LANTERNE) && !monde.isNight()) {
            conseil = "attends_nuit";
            details = new Object[] {Guetteur.minutesAvantNuit(monde)};
        }
        MutableComponent objectif = Component.translatable("histoire.guetteur.objectif." + chapitre);
        if (Quetes.total(chapitre) > 0) {
            objectif.append(" " + Quetes.progres(joueur) + "/" + Quetes.total(chapitre));
        }
        return new ObjectifPayload(chapitre, objectif,
                Component.translatable("histoire.guetteur." + conseil, details), Optional.ofNullable(cible), epreuve(joueur));
    }

    /** L'objet laissé par une créature et pas encore ramassé, ou null. */
    static ItemEntity indice(ServerPlayer joueur) {
        Item attendu = switch (chapitre(joueur)) {
            case RENCONTRE, ANSELME -> Guetteur.PAGE;
            case KRAMPUS -> Guetteur.LANTERNE;
            case REPAIRE -> Guetteur.CLE;
            default -> null;
        };
        if (attendu == null) {
            return null;
        }
        return joueur.serverLevel().getEntitiesOfClass(ItemEntity.class, joueur.getBoundingBox().inflate(80), o -> o.getItem().is(attendu))
                .stream().min(java.util.Comparator.comparingDouble(o -> o.distanceToSqr(joueur))).orElse(null);
    }

    /**
     * Dormir ferait sauter la nuit, et la rencontre avec elle : une fois par nuit, la créature attendue vient au chevet.
     * Renvoie true si le joueur est empêché de dormir.
     */
    static boolean troublerSommeil(ServerPlayer joueur) {
        Creature creature = attendue(joueur);
        ServerLevel monde = joueur.serverLevel();
        if (creature == null || joueur.isCreative() || !monde.isNight() || monde.getDifficulty() == Difficulty.PEACEFUL || indice(joueur) != null) {
            return false;
        }
        long nuit = monde.getDayTime() / 24000;
        if (Long.valueOf(nuit).equals(NUITS_TROUBLEES.get(joueur.getUUID())) || !GestionPeur.envoyerAttendue(joueur, creature)) {
            return false;
        }
        NUITS_TROUBLEES.put(joueur.getUUID(), nuit);
        joueur.sendSystemMessage(Component.translatable("histoire.guetteur.sommeil").withStyle(ChatFormatting.RED));
        return true;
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
        Item indice = chapitre == KRAMPUS ? Guetteur.LANTERNE : chapitre == REPAIRE ? Guetteur.CLE : Guetteur.PAGE;
        Vec3 lieu = source.distanceTo(joueur) > PORTEE_INDICE ? joueur.position() : source.position();
        ItemEntity objet = new ItemEntity(source.level(), lieu.x, lieu.y + 0.5, lieu.z, new ItemStack(indice), 0, 0.1, 0);
        objet.setGlowingTag(true);
        objet.setUnlimitedLifetime();
        objet.setInvulnerable(true);
        // Le temps de voir de quoi il s'agit avant qu'il ne rejoigne l'inventaire.
        objet.setPickUpDelay(40);
        source.level().addFreshEntity(objet);
        if (chapitre == RENCONTRE) {
            donner(joueur, new ItemStack(Guetteur.ECLAT, 2));
        }
        joueur.sendSystemMessage(Component.translatable("histoire.guetteur.indice." + chapitre).withStyle(ChatFormatting.GOLD));
        GestionPeur.son(joueur, SoundEvents.BOOK_PAGE_TURN, joueur.position(), 1.5F, 0.6F);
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
            case LUTINS -> Creature.LUTIN;
            case MERE_NOEL -> Creature.MERE_NOEL;
            default -> null;
        };
    }

    // ------------------------------------------------------------ Journal

    static void ecrireJournal(ServerPlayer joueur, ItemStack journal) {
        int chapitre = Math.max(CAMPEMENT, chapitre(joueur));
        List<Filterable<Component>> pages = new ArrayList<>();
        for (String resume : new String[] {"passe", "present"}) {
            pages.add(Filterable.passThrough(Component.empty()
                    .append(Component.translatable("histoire.guetteur.resume." + resume + ".titre").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD))
                    .append("\n\n").append(Component.translatable("histoire.guetteur.resume." + resume))));
        }
        for (int i = CAMPEMENT; i <= chapitre; i++) {
            boolean pardon = chapitre == FIN_PARDON || chapitre > FIN_OMBRE && joueur.getAttachedOrElse(Guetteur.PARDON, true);
            if (i == (pardon ? FIN_OMBRE : FIN_PARDON)) {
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
        if (monde.isLoaded(camp)) {
            monde.sendParticles(joueur, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, camp.getX() + 1.5, camp.getY() + 0.6, camp.getZ() + 0.5, 2, 0.1, 0.2, 0.1, 0.01);
        }
    }

    /** Feu mort, bûche et tonneau, sur un sol naturel et plat à quelques dizaines de blocs. */
    private static BlockPos dresserCampement(ServerLevel monde, ServerPlayer joueur) {
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 120; essai++) {
            double angle = hasard.nextDouble() * Math.PI * 2;
            double distance = 35 + hasard.nextDouble() * 35;
            BlockPos colonne = BlockPos.containing(joueur.getX() + Math.cos(angle) * distance, 0, joueur.getZ() + Math.sin(angle) * distance);
            if (!monde.isLoaded(colonne)) {
                continue;
            }
            BlockPos tonneau = surface(monde, colonne);
            BlockPos feu = tonneau.east();
            BlockPos buche = feu.east();
            // D'abord à la même hauteur que le joueur : au sommet, pas au pied de la falaise.
            if (essai < 90 && Math.abs(tonneau.getY() - joueur.getY()) > 10) {
                continue;
            }
            if (!constructible(monde, tonneau) || !constructible(monde, feu) || !constructible(monde, buche)) {
                continue;
            }
            monde.setBlockAndUpdate(tonneau, Blocks.BARREL.defaultBlockState());
            monde.setBlockAndUpdate(feu, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
            monde.setBlockAndUpdate(buche, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState());
            if (monde.getBlockEntity(tonneau) instanceof BarrelBlockEntity contenu) {
                contenu.setItem(13, new ItemStack(Guetteur.PAGE));
                contenu.setItem(11, new ItemStack(Items.COOKIE, 4));
                contenu.setItem(15, new ItemStack(Items.TORCH, 8));
                contenu.setItem(4, new ItemStack(Items.GOLD_INGOT, 2));
            }
            return tonneau;
        }
        return null;
    }

    /** Case naturelle, plane et libre sur trois blocs, de préférence à la hauteur du joueur ; null si rien ne convient. */
    static BlockPos solNaturel(ServerLevel monde, ServerPlayer joueur, int min, int max) {
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 120; essai++) {
            double angle = hasard.nextDouble() * Math.PI * 2;
            double distance = min + hasard.nextDouble() * (max - min);
            BlockPos colonne = BlockPos.containing(joueur.getX() + Math.cos(angle) * distance, 0, joueur.getZ() + Math.sin(angle) * distance);
            if (!monde.isLoaded(colonne)) {
                continue;
            }
            BlockPos sol = surface(monde, colonne);
            if ((essai >= 90 || Math.abs(sol.getY() - joueur.getY()) <= 12) && constructible(monde, sol) && monde.isEmptyBlock(sol.above(2))) {
                return sol;
            }
        }
        return null;
    }

    static BlockPos surface(ServerLevel monde, BlockPos colonne) {
        BlockPos pos = monde.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, colonne);
        // Les couches de neige sont remplacées, pas recouvertes.
        return monde.getBlockState(pos.below()).is(Blocks.SNOW) ? pos.below() : pos;
    }

    private static boolean constructible(ServerLevel monde, BlockPos pos) {
        return surface(monde, pos).equals(pos) && monde.isEmptyBlock(pos.above()) && naturel(monde, pos);
    }

    /** Terrain à découvert : ni eau, ni arbre, ni construction. */
    static boolean naturel(ServerLevel monde, BlockPos pos) {
        BlockState sol = monde.getBlockState(pos.below());
        return monde.getBlockState(pos).canBeReplaced() && monde.getFluidState(pos).isEmpty()
                && (sol.is(BlockTags.DIRT) || sol.is(BlockTags.SAND) || sol.is(BlockTags.BASE_STONE_OVERWORLD) || sol.is(Blocks.SNOW_BLOCK));
    }
}
