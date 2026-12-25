package fr.guetteur;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * La fin de l'histoire, dans la montagne derrière le village : le cœur d'Anna sous le lac, sa tombe, la mine des enfants
 * punis, puis la tanière du géant. Tous ces lieux sont bâtis par le mod Montagne de Noël : sans lui, l'histoire s'arrête avant.
 */
final class Sommet {
    /** Secondes entre la dernière lettre et la suite. */
    private static final int DELAI = 60;
    // Lieux connus du mod de la montagne.
    private static final BlockPos CREVASSE = new BlockPos(68, 133, -203);
    private static final BlockPos NID = new BlockPos(132, 95, -241);
    private static final BlockPos TOMBE = new BlockPos(-33, 214, -104);
    private static final BlockPos PORTE_CIMETIERE = new BlockPos(-42, 214, -89);
    private static final BlockPos SORTIE_VILLAGE = new BlockPos(-29, 212, -48);
    private static final BlockPos ENTREE_MINE = new BlockPos(-27, 214, -115);
    /** Hauteur à partir de laquelle chercher chaque pupitre, vers le bas. */
    private static final BlockPos[] REGISTRES = {new BlockPos(-21, 217, -120), new BlockPos(9, 210, -135), new BlockPos(-22, 226, -131)};
    static final BlockPos TANIERE = new BlockPos(-6, 234, -129);
    private static final BlockPos CLOCHE = new BlockPos(-42, 230, -112);
    private static final BlockPos BRECHE = new BlockPos(10, 234, -125);

    private static final Set<UUID> CEREMONIES = new HashSet<>();
    private static final Map<UUID, Integer> VISITES = new HashMap<>();

    private Sommet() {
    }

    static boolean estChapitre(int chapitre) {
        return chapitre >= Histoire.SOUS_LE_LAC && chapitre <= Histoire.TANIERE;
    }

    /** Anna hante encore sa grotte tant que ce joueur ne lui a pas rendu son cœur. */
    static boolean annaPerdue(ServerPlayer joueur) {
        return Histoire.chapitre(joueur) <= Histoire.TOMBE && !joueur.getAttachedOrElse(Guetteur.SOMMET_FINI, false);
    }

    /** Vrai si ce monde a été créé avec la mine et le cimetière. */
    static boolean bati(ServerLevel monde) {
        if (!Route.montagne(monde)) {
            return false;
        }
        monde.getChunk(TOMBE);
        return monde.getBlockState(TOMBE).is(Blocks.CHISELED_STONE_BRICKS);
    }

    static void chaqueSeconde(ServerLevel monde, ServerPlayer joueur) {
        if (monde.dimension() != Level.OVERWORLD) {
            return;
        }
        sonnerSeule(monde, joueur);
        int chapitre = Histoire.chapitre(joueur);
        switch (chapitre) {
            case Histoire.DERNIERE_LETTRE -> attendre(monde, joueur);
            case Histoire.SOUS_LE_LAC -> chercherCoeur(monde, joueur);
            case Histoire.TOMBE, Histoire.MINE -> {
                BlockPos lieu = lieu(monde, joueur);
                joueur.setAttached(Guetteur.LIEU, lieu);
                if (monde.isLoaded(lieu) && joueur.blockPosition().closerThan(lieu, 40) && !Assaut.enCours(joueur)) {
                    monde.sendParticles(joueur, chapitre == Histoire.TOMBE ? ParticleTypes.SNOWFLAKE : ParticleTypes.WAX_ON, true,
                            lieu.getX() + 0.5, lieu.getY() + 1.3, lieu.getZ() + 0.5, 5, 0.3, 0.4, 0.3, 0.01);
                }
            }
            case Histoire.TANIERE -> {
                if (!Geant.enCours(joueur) && joueur.position().distanceTo(TANIERE.getBottomCenter()) < 10 && joueur.getY() > 232) {
                    Geant.commencer(joueur);
                }
            }
            default -> {
            }
        }
        if (chapitre == Histoire.MINE && !Assaut.enCours(joueur) && dansLaMine(joueur) && joueur.getRandom().nextInt(14) == 0) {
            // Des coups de pioche, quelque part dans la roche.
            Vec3 loin = joueur.position().add(Vec3.directionFromRotation(0, joueur.getRandom().nextFloat() * 360).scale(11));
            for (int i = 0; i < 4; i++) {
                Evenements.apres(1 + i * 13, () -> GestionPeur.son(joueur, SoundEvents.DEEPSLATE_HIT, loin, 1.6F, 0.6F));
            }
        }
    }

    private static boolean dansLaMine(ServerPlayer joueur) {
        return joueur.getX() > -30 && joueur.getX() < 20 && joueur.getZ() < -112 && joueur.getZ() > -154 && joueur.getY() < 234
                && !joueur.serverLevel().canSeeSky(joueur.blockPosition());
    }

    private static void attendre(ServerLevel monde, ServerPlayer joueur) {
        int secondes = Quetes.progres(joueur) + 1;
        joueur.setAttached(Guetteur.PROGRES, secondes);
        if (secondes != DELAI || !Route.montagne(monde)) {
            return;
        }
        if (bati(monde) && monde.getGameRules().getBoolean(Guetteur.NOEL)) {
            GestionPeur.son(joueur, Sons.NOYEE, joueur.position().add(0, -4, 0), 2F, 1F);
            Histoire.atteindre(joueur, Histoire.SOUS_LE_LAC);
        } else {
            joueur.sendSystemMessage(Component.translatable("histoire.guetteur.sommet.ancien_monde").withStyle(ChatFormatting.GOLD));
        }
    }

    private static void chercherCoeur(ServerLevel monde, ServerPlayer joueur) {
        if (Quetes.possede(joueur, Guetteur.COEUR_GLACE)) {
            Histoire.atteindre(joueur, Histoire.TOMBE);
            return;
        }
        if (!joueur.blockPosition().closerThan(NID, 5)) {
            return;
        }
        // Le coffre a déjà été vidé, et le cœur perdu : il est retourné là où il a gelé.
        for (BlockPos pos : BlockPos.betweenClosed(NID.offset(-3, -3, -3), NID.offset(3, 4, 3))) {
            if (monde.getBlockEntity(pos) instanceof ChestBlockEntity coffre) {
                if (!coffre.hasAnyMatching(pile -> pile.is(Guetteur.COEUR_GLACE))) {
                    coffre.setItem(13, new ItemStack(Guetteur.COEUR_GLACE));
                }
                return;
            }
        }
        Histoire.donner(joueur, new ItemStack(Guetteur.COEUR_GLACE));
    }

    /** Le bloc à utiliser pour ce chapitre. */
    private static BlockPos lieu(ServerLevel monde, ServerPlayer joueur) {
        if (Histoire.chapitre(joueur) == Histoire.TOMBE) {
            return TOMBE;
        }
        BlockPos haut = REGISTRES[Math.min(Quetes.progres(joueur), REGISTRES.length - 1)];
        for (int dy = 0; dy < 9 && monde.isLoaded(haut); dy++) {
            if (monde.getBlockState(haut.below(dy)).is(Blocks.LECTERN)) {
                return haut.below(dy);
            }
        }
        // Détruit : on en remet un, l'histoire ne doit pas s'arrêter là.
        if (joueur.blockPosition().closerThan(haut, 12)) {
            for (int dy = 0; dy < 9; dy++) {
                BlockPos pos = haut.below(dy);
                if (GestionPeur.placeLibre(monde, pos)) {
                    monde.setBlockAndUpdate(pos, Blocks.LECTERN.defaultBlockState());
                    return pos;
                }
            }
        }
        return haut;
    }

    /** Où pointer la carte : la prochaine étape à pied tant que le but est loin ou sous terre. */
    static BlockPos cible(ServerPlayer joueur) {
        int chapitre = Histoire.chapitre(joueur);
        if (chapitre == Histoire.SOUS_LE_LAC) {
            return Grotte.dedans(joueur) ? NID : Route.guide(joueur, CREVASSE);
        }
        BlockPos but = chapitre == Histoire.TANIERE ? TANIERE : Quetes.lieu(joueur);
        if (but == null || but.closerThan(joueur.blockPosition(), 9) || chapitre != Histoire.TOMBE && (dansLaMine(joueur) || joueur.getY() > 232)) {
            return but;
        }
        double x = joueur.getX();
        double z = joueur.getZ();
        if (z > -48 || Math.hypot(x, z) > 170) {
            return SORTIE_VILLAGE;
        }
        if (Math.hypot(x + 42, z + 106) > 19) {
            return PORTE_CIMETIERE;
        }
        return chapitre == Histoire.TOMBE ? but : ENTREE_MINE;
    }

    static void utiliser(ServerPlayer joueur, BlockPos lieu) {
        if (Assaut.enCours(joueur)) {
            joueur.displayClientMessage(Component.translatable("histoire.guetteur.assaut.conseil"), true);
        } else if (Histoire.chapitre(joueur) == Histoire.TOMBE) {
            rendreCoeur(joueur, lieu);
        } else {
            lireRegistre(joueur, lieu);
        }
    }

    // ------------------------------------------------------------ La tombe d'Anna

    private static void rendreCoeur(ServerPlayer joueur, BlockPos tombe) {
        if (CEREMONIES.contains(joueur.getUUID())) {
            return;
        }
        if (!Quetes.possede(joueur, Guetteur.COEUR_GLACE)) {
            joueur.sendSystemMessage(Component.translatable("histoire.guetteur.sommet.sans_coeur").withStyle(ChatFormatting.RED));
            Histoire.atteindre(joueur, Histoire.SOUS_LE_LAC);
            return;
        }
        CEREMONIES.add(joueur.getUUID());
        ServerLevel monde = joueur.serverLevel();
        Vec3 place = tombe.getBottomCenter().add(0, 0, 2.2);
        monde.playSound(null, tombe, SoundEvents.PLAYER_HURT_FREEZE, SoundSource.BLOCKS, 2F, 0.5F);
        monde.sendParticles(ParticleTypes.SNOWFLAKE, place.x, place.y + 1, place.z, 120, 0.6, 1, 0.6, 0.05);
        GestionPeur.disperser(joueur, null);
        NoyeeEntity anna = Guetteur.NOYEE.create(monde);
        if (anna != null) {
            anna.moveTo(place.x, place.y, place.z, 0, 0);
            anna.lookAt(joueur, 360, 360);
            anna.setYHeadRot(anna.getYRot());
            anna.setYBodyRot(anna.getYRot());
            anna.setNoAi(true);
            anna.setSilent(true);
            anna.setInvulnerable(true);
            monde.addFreshEntity(anna);
        }
        for (int i = 0; i < 4; i++) {
            int n = i;
            Evenements.apres(30 + i * 60, () -> {
                joueur.sendSystemMessage(Component.translatable("histoire.guetteur.anna." + n).withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
                monde.sendParticles(ParticleTypes.SNOWFLAKE, place.x, place.y + 1, place.z, 30, 0.4, 0.8, 0.4, 0.02);
                monde.playSound(null, tombe, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 2F, 0.6F + n * 0.15F);
            });
        }
        Evenements.apres(270, () -> {
            CEREMONIES.remove(joueur.getUUID());
            if (anna != null && !anna.isRemoved()) {
                monde.sendParticles(ParticleTypes.END_ROD, place.x, place.y + 1, place.z, 60, 0.3, 0.8, 0.3, 0.06);
                anna.discard();
            }
            monde.playSound(null, tombe, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3F, 0.8F);
            // Le joueur a pu mourir ou se reconnecter entre-temps.
            ServerPlayer actuel = monde.getServer().getPlayerList().getPlayer(joueur.getUUID());
            if (actuel != null && Histoire.chapitre(actuel) == Histoire.TOMBE) {
                Histoire.atteindre(actuel, Histoire.MINE);
            }
        });
    }

    // ------------------------------------------------------------ La mine

    private static void lireRegistre(ServerPlayer joueur, BlockPos pupitre) {
        ServerLevel monde = joueur.serverLevel();
        int n = Quetes.progres(joueur);
        monde.playSound(null, pupitre, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1.5F, 0.7F);
        if (n != 1) {
            Quetes.avancer(joueur, "histoire.guetteur.registre." + n);
            Evenements.apres(30, () -> GestionPeur.son(joueur, n == 0 ? Sons.RIRE_LUTIN : Sons.JOYEUX_NOEL_LOIN, joueur.position().add(0, n == 0 ? 0 : 8, -8), 3F, 0.9F));
            return;
        }
        // Dans la grande salle, tourner cette page réveille ceux qui y travaillaient.
        Assaut.commencer(joueur, pupitre, 35, Assaut.MINE, j -> Quetes.avancer(j, "histoire.guetteur.registre.1"));
    }

    /** Remet la glace, pour rejouer la scène. */
    static void reboucher(ServerLevel monde) {
        for (BlockPos pos : BlockPos.betweenClosed(9, 234, -128, 11, 238, -121)) {
            if (monde.isEmptyBlock(pos)) {
                monde.setBlock(pos, Blocks.BLUE_ICE.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /** La glace qui bouchait la sortie de la tanière éclate. */
    static void ouvrirBreche(ServerLevel monde) {
        for (BlockPos pos : BlockPos.betweenClosed(BRECHE.offset(-4, -2, -6), BRECHE.offset(4, 7, 6))) {
            if (monde.getBlockState(pos).is(Blocks.BLUE_ICE)) {
                monde.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        monde.sendParticles(ParticleTypes.EXPLOSION, BRECHE.getX(), BRECHE.getY() + 2, BRECHE.getZ(), 6, 1.5, 1.5, 1.5, 0);
        monde.playSound(null, BRECHE, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 4F, 0.5F);
        monde.playSound(null, BRECHE, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3F, 0.8F);
    }

    /** La cloche du cimetière sonne sans personne, quand on passe entre les tombes. */
    static void sonnerSeule(ServerLevel monde, ServerPlayer joueur) {
        if (!Route.montagne(monde) || Math.hypot(joueur.getX() + 42, joueur.getZ() + 106) > 26 || VISITES.merge(joueur.getUUID(), 1, Integer::sum) % 35 != 6) {
            return;
        }
        for (int dy = 0; dy < 14; dy++) {
            BlockPos pos = CLOCHE.below(dy);
            if (monde.getBlockState(pos).getBlock() instanceof BellBlock cloche) {
                cloche.attemptToRing(monde, pos, null);
                return;
            }
        }
    }

    static List<ItemStack> recompenses() {
        return List.of(new ItemStack(Items.DIAMOND, 12), new ItemStack(Items.NETHERITE_INGOT, 2), new ItemStack(Items.TOTEM_OF_UNDYING),
                new ItemStack(Guetteur.EPEE_OR), new ItemStack(Quetes.objet("pile_cadeaux"), 4));
    }
}
