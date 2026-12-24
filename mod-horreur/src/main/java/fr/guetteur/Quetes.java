package fr.guetteur;

import java.util.List;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/**
 * La suite de l'histoire, une fois la lanterne rallumée : veilleuses à rallumer, cadeaux à retrouver, habitants à guérir
 * et enfants à délivrer. Chaque lieu est dressé près du joueur, quel que soit le monde.
 */
public final class Quetes {
    /** Secondes de répit entre la première fin et la suite. */
    private static final int DELAI_SUITE = 25;
    /** Secondes de feux d'artifice avant la cinématique de fin. Le compte est gardé : elle ne se joue qu'une fois. */
    private static final int DELAI_FIN = 9;
    /** Secondes de fête avant que la cloche de la vallée ne se fasse entendre ; plus long sur un serveur, où la cinématique n'arrête pas le jeu. */
    private static final int DELAI_ROUTE = 40;
    private static final int DELAI_ROUTE_SERVEUR = 100;
    private static final int RAYON_REPAIRE = 4;
    private static final String[] ENFANTS = {"Lila", "Tom", "Nino"};

    private Quetes() {
    }

    static void initialiser() {
        UseBlockCallback.EVENT.register((joueur, monde, main, impact) -> {
            if (main == InteractionHand.MAIN_HAND && joueur instanceof ServerPlayer sp && !sp.isSpectator() && utiliser(sp, impact.getBlockPos())) {
                // Le client a pu croire qu'il posait ce qu'il tenait.
                sp.inventoryMenu.sendAllDataToRemote();
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
        // Un cadeau qu'on casse est un cadeau qu'on ouvre.
        PlayerBlockBreakEvents.AFTER.register((monde, joueur, pos, etat, bloc) -> {
            if (joueur instanceof ServerPlayer sp && Histoire.chapitre(sp) == Histoire.JOUETS && pos.equals(lieu(sp)) && etat.is(cadeau())) {
                ouvrirCadeau(sp, pos);
            }
        });
    }

    /** Ce clic concerne-t-il l'histoire ? Vérifié aussi côté client, pour ne pas utiliser en plus l'objet tenu en main. */
    public static boolean concerne(int chapitre, BlockPos lieu, Level monde, BlockPos pos) {
        if (chapitre == Histoire.DERNIER_NOEL) {
            return monde.getBlockState(pos).is(Decorations.BLOCS.get("sapin_noel"));
        }
        if (chapitre == Histoire.RETOUR) {
            return monde.getBlockState(pos).is(Blocks.BELL);
        }
        if (lieu == null || !aUnLieu(chapitre) || !intact(chapitre, monde.getBlockState(lieu)) || pos.getX() != lieu.getX()
                || pos.getZ() != lieu.getZ() && !(chapitre == Histoire.TOMBE && pos.getZ() == lieu.getZ() + 1)) {
            return false; // Le panneau d'Anna, devant la pierre, compte aussi.
        }
        int dy = pos.getY() - lieu.getY();
        return chapitre == Histoire.VEILLEUSES ? dy >= -2 && dy <= 0 : chapitre == Histoire.TOMBE ? dy >= 0 && dy <= 2 : chapitre == Histoire.REPAIRE ? dy == 0 || dy == 1 : dy == 0;
    }

    static BlockPos lieu(ServerPlayer joueur) {
        return joueur.getAttached(Guetteur.LIEU);
    }

    static int progres(ServerPlayer joueur) {
        return joueur.getAttachedOrElse(Guetteur.PROGRES, 0);
    }

    /** Combien de fois l'action du chapitre doit être faite ; 0 si elle n'est pas répétée. */
    static int total(int chapitre) {
        return switch (chapitre) {
            case Histoire.VEILLEUSES, Histoire.ROUTE -> 4;
            case Histoire.JOUETS -> 5;
            case Histoire.LUTINS, Histoire.CLOCHE, Histoire.MINE -> 3;
            default -> 0;
        };
    }

    private static Block cadeau() {
        return Decorations.BLOCS.get("cadeau_rouge");
    }

    static Item objet(String decoration) {
        return Decorations.BLOCS.get(decoration).asItem();
    }

    static boolean possede(ServerPlayer joueur, Item objet) {
        return joueur.getInventory().contains(pile -> pile.is(objet));
    }

    static void chaqueSeconde(ServerLevel monde, ServerPlayer joueur) {
        int chapitre = Histoire.chapitre(joueur);
        if (chapitre == Histoire.FIN_PARDON || chapitre == Histoire.FIN_OMBRE) {
            joueur.setAttached(Guetteur.PROGRES, progres(joueur) + 1);
            if (progres(joueur) >= DELAI_SUITE) {
                joueur.setAttached(Guetteur.PARDON, chapitre == Histoire.FIN_PARDON);
                Histoire.atteindre(joueur, Histoire.VEILLEUSES);
            }
            return;
        }
        if (chapitre == Histoire.JOYEUX_NOEL) {
            joueur.setAttached(Guetteur.PROGRES, progres(joueur) + 1);
            if (progres(joueur) == DELAI_FIN) {
                Guetteur.jouerFin(joueur);
            } else if (progres(joueur) >= (monde.getServer().isSingleplayer() ? DELAI_ROUTE : DELAI_ROUTE_SERVEUR)) {
                if (joueur.getAttachedOrElse(Guetteur.SOMMET_FINI, false)) {
                    Histoire.atteindre(joueur, Histoire.VRAI_NOEL);
                } else if (joueur.getAttachedOrElse(Guetteur.ROUTE_FINIE, false)) {
                    Histoire.atteindre(joueur, Histoire.DERNIERE_LETTRE);
                } else {
                    GestionPeur.son(joueur, SoundEvents.BELL_BLOCK, joueur.position(), 2F, 0.5F);
                    Histoire.atteindre(joueur, Histoire.ROUTE);
                }
            }
            return;
        }
        if (monde.dimension() != Level.OVERWORLD) {
            return;
        }
        if (chapitre >= Histoire.DERNIERE_LETTRE) {
            Sommet.chaqueSeconde(monde, joueur);
            return;
        }
        if (chapitre >= Histoire.ROUTE) {
            Route.chaqueSeconde(monde, joueur);
            return;
        }
        if (!aUnLieu(chapitre)) {
            return;
        }
        BlockPos lieu = lieu(joueur);
        if (lieu != null && monde.isLoaded(lieu) && !intact(chapitre, monde.getBlockState(lieu))) {
            if (chapitre == Histoire.REPAIRE) {
                delivrer(joueur, lieu);
                return;
            }
            lieu = null;
            joueur.removeAttached(Guetteur.LIEU);
        }
        if (lieu == null) {
            lieu = dresser(monde, joueur, chapitre);
            if (lieu == null) {
                return;
            }
            joueur.setAttached(Guetteur.LIEU, lieu);
        }
        if (!monde.isLoaded(lieu)) {
            return;
        }
        if (chapitre == Histoire.REPAIRE) {
            garder(monde, joueur, lieu);
        } else {
            monde.sendParticles(joueur, chapitre == Histoire.JOUETS ? ParticleTypes.WAX_ON : ParticleTypes.SOUL, true,
                    lieu.getX() + 0.5, lieu.getY() + 0.9, lieu.getZ() + 0.5, 4, 0.3, 0.4, 0.3, 0.01);
        }
    }

    static boolean aUnLieu(int chapitre) {
        return chapitre == Histoire.VEILLEUSES || chapitre == Histoire.JOUETS || chapitre == Histoire.REPAIRE
                || chapitre >= Histoire.ROUTE && chapitre <= Histoire.CLOCHE
                || chapitre == Histoire.TOMBE || chapitre == Histoire.MINE;
    }

    static boolean intact(int chapitre, BlockState etat) {
        return switch (chapitre) {
            case Histoire.VEILLEUSES -> etat.is(Blocks.SOUL_LANTERN);
            case Histoire.JOUETS -> etat.is(cadeau());
            case Histoire.ROUTE -> etat.is(Blocks.BARREL);
            case Histoire.RELAIS -> etat.is(Blocks.CAMPFIRE);
            case Histoire.CLOCHE -> etat.is(Blocks.BELL);
            case Histoire.TOMBE -> etat.is(Blocks.CHISELED_STONE_BRICKS);
            case Histoire.MINE -> etat.is(Blocks.LECTERN);
            default -> etat.is(Blocks.IRON_DOOR);
        };
    }

    private static BlockPos dresser(ServerLevel monde, ServerPlayer joueur, int chapitre) {
        if (chapitre == Histoire.REPAIRE) {
            return dresserRepaire(monde, joueur);
        }
        BlockPos sol = Histoire.solNaturel(monde, joueur, 35, 80);
        if (sol == null) {
            return null;
        }
        if (chapitre == Histoire.JOUETS) {
            monde.setBlockAndUpdate(sol, cadeau().defaultBlockState());
            return sol;
        }
        monde.setBlockAndUpdate(sol, Blocks.COBBLESTONE_WALL.defaultBlockState());
        monde.setBlockAndUpdate(sol.above(), Blocks.SPRUCE_FENCE.defaultBlockState());
        monde.setBlockAndUpdate(sol.above(2), Blocks.SOUL_LANTERN.defaultBlockState());
        return sol.above(2);
    }

    /** Clic droit sur un bloc. Renvoie true si l'histoire s'en est servie. */
    private static boolean utiliser(ServerPlayer joueur, BlockPos pos) {
        ServerLevel monde = joueur.serverLevel();
        int chapitre = Histoire.chapitre(joueur);
        if (!Histoire.active(joueur)) {
            return false;
        }
        if (!Finale.enCours(joueur)) {
            conseillerSapin(joueur, chapitre, monde.getBlockState(pos));
        }
        if (joueur.isCreative() && chapitre != Histoire.DERNIER_NOEL) {
            return false;
        }
        BlockPos lieu = lieu(joueur);
        if (!concerne(chapitre, lieu, monde, pos)) {
            return false;
        }
        if (chapitre == Histoire.DERNIER_NOEL) {
            Finale.commencer(joueur, pos);
            return true;
        }
        if (chapitre >= Histoire.DERNIERE_LETTRE) {
            Sommet.utiliser(joueur, lieu);
            return true;
        }
        if (chapitre >= Histoire.ROUTE) {
            Route.utiliser(joueur, pos);
            return true;
        }
        if (chapitre == Histoire.VEILLEUSES) {
            rallumer(joueur, lieu);
        } else if (chapitre == Histoire.JOUETS) {
            monde.removeBlock(pos, false);
            ouvrirCadeau(joueur, pos);
        } else if (joueur.getInventory().clearOrCountMatchingItems(pile -> pile.is(Guetteur.CLE), 1, joueur.inventoryMenu.getCraftSlots()) == 0) {
            joueur.displayClientMessage(Component.translatable("histoire.guetteur.cage_fermee"), true);
            monde.playSound(null, lieu, SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 1F, 0.7F);
        } else {
            delivrer(joueur, lieu);
        }
        return true;
    }

    /** Un clic sur le mauvais sapin, ou au mauvais moment, dit quoi faire au lieu de ne rien faire. */
    private static void conseillerSapin(ServerPlayer joueur, int chapitre, BlockState etat) {
        boolean grand = etat.is(Decorations.BLOCS.get("sapin_noel"));
        if (chapitre == Histoire.DERNIER_NOEL && (etat.is(Decorations.BLOCS.get("petit_sapin")) || etat.is(Blocks.SPRUCE_LEAVES))) {
            Finale.prevenir(joueur, "mauvais_sapin");
        } else if (grand && chapitre > Histoire.DEBUT && chapitre < Histoire.DERNIER_NOEL) {
            Finale.prevenir(joueur, "trop_tot");
        } else if (grand && chapitre >= Histoire.JOYEUX_NOEL) {
            Finale.prevenir(joueur, "deja");
        }
    }

    private static void rallumer(ServerPlayer joueur, BlockPos lieu) {
        ServerLevel monde = joueur.serverLevel();
        monde.setBlockAndUpdate(lieu, Blocks.LANTERN.defaultBlockState());
        monde.sendParticles(ParticleTypes.FLAME, lieu.getX() + 0.5, lieu.getY() + 0.4, lieu.getZ() + 0.5, 40, 0.2, 0.2, 0.2, 0.04);
        monde.playSound(null, lieu, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1F, 0.8F);
        monde.playSound(null, lieu, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 2F, 0.7F);
        int n = progres(joueur);
        avancer(joueur, "histoire.guetteur.veilleuse." + n);
        if (n == 1) {
            Evenements.apres(40, () -> Evenements.PAS.lancer(monde, joueur));
        } else if (n == 2) {
            Evenements.apres(60, () -> Evenements.SILHOUETTE.lancer(monde, joueur));
        }
    }

    private static void ouvrirCadeau(ServerPlayer joueur, BlockPos pos) {
        ServerLevel monde = joueur.serverLevel();
        monde.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 25, 0.4, 0.4, 0.4, 0.1);
        monde.playSound(null, pos, SoundEvents.UI_LOOM_TAKE_RESULT, SoundSource.BLOCKS, 1F, 0.8F);
        int n = progres(joueur);
        Item sucre = objet("sucre_orge");
        List<ItemStack> contenu = switch (n) {
            case 0 -> List.of(new ItemStack(Items.COOKIE, 6), new ItemStack(Items.TORCH, 8));
            case 1 -> List.of(new ItemStack(sucre, 2));
            case 2 -> List.of(new ItemStack(sucre));
            case 3 -> List.of(new ItemStack(sucre), new ItemStack(Items.GOLD_INGOT, 2));
            default -> List.of(new ItemStack(sucre), new ItemStack(Items.GLASS_PANE, 5), new ItemStack(Items.SPRUCE_SAPLING, 2));
        };
        contenu.forEach(pile -> Histoire.donner(joueur, pile));
        if (n == 2) {
            pieger(monde, joueur, pos);
        }
        avancer(joueur, "histoire.guetteur.cadeau." + n);
    }

    static void effrayer(ServerPlayer joueur, int visage) {
        if (joueur.serverLevel().getGameRules().getBoolean(Guetteur.JUMPSCARES) && ServerPlayNetworking.canSend(joueur, JumpscarePayload.TYPE)) {
            ServerPlayNetworking.send(joueur, new JumpscarePayload(visage, false));
        }
    }

    /** Un des cadeaux n'était pas vide. */
    private static void pieger(ServerLevel monde, ServerPlayer joueur, BlockPos pos) {
        effrayer(joueur, 3);
        monde.playSound(null, pos, Sons.RIRE_LUTIN, SoundSource.HOSTILE, 2F, 1F);
        GestionPeur.definir(joueur, GestionPeur.lire(joueur) + 25);
        if (monde.isNight() && monde.getGameRules().getBoolean(Guetteur.NOEL)) {
            monde.addFreshEntity(GestionPeur.creer(new LutinHorreurEntity(Guetteur.LUTIN_HORREUR, monde), joueur, pos, 1));
        }
    }

    /** Une étape de plus dans le chapitre ; passe au suivant quand le compte y est. */
    static void avancer(ServerPlayer joueur, String message) {
        joueur.sendSystemMessage(Component.translatable(message).withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
        int chapitre = Histoire.chapitre(joueur);
        int fait = progres(joueur) + 1;
        joueur.setAttached(Guetteur.PROGRES, fait);
        joueur.removeAttached(Guetteur.LIEU);
        if (fait >= total(chapitre)) {
            Histoire.atteindre(joueur, chapitre + 1);
        }
    }

    // ------------------------------------------------------------ Guérisons

    /** Le joueur a offert à une créature ce qui lui rend la mémoire. Compte même s'il ne l'attendait pas encore. */
    static void guerir(ServerPlayer joueur, RodeurEntity creature) {
        int chapitre = Histoire.chapitre(joueur);
        boolean lutin = creature instanceof LutinHorreurEntity;
        creature.liberer();
        if (chapitre == Histoire.LUTINS && lutin) {
            avancer(joueur, "histoire.guetteur.lutin." + progres(joueur));
        } else if (chapitre == Histoire.MERE_NOEL && !lutin) {
            Histoire.donner(joueur, new ItemStack(Items.COOKIE, 6));
            Histoire.atteindre(joueur, Histoire.REPAIRE);
        }
    }

    // ------------------------------------------------------------ Repaire de Krampus

    /** Krampus garde la cage tant que la clé n'a pas été prise. */
    private static void garder(ServerLevel monde, ServerPlayer joueur, BlockPos porte) {
        if (joueur.blockPosition().distSqr(porte) > 14 * 14 || possede(joueur, Guetteur.CLE) || Histoire.indice(joueur) != null
                || !monde.getEntitiesOfClass(KrampusEntity.class, new AABB(porte).inflate(40)).isEmpty() || monde.getGameTime() % 100 >= 20) {
            return;
        }
        // La porte regarde vers la salle : il attend entre elle et l'entrée.
        BlockPos place = porte.relative(monde.getBlockState(porte).getValue(DoorBlock.FACING).getOpposite(), 2);
        monde.addFreshEntity(GestionPeur.creer(new KrampusEntity(Guetteur.KRAMPUS, monde), joueur, place, 1));
        GestionPeur.son(joueur, Sons.CHAINES, porte.getCenter(), 2F, 0.6F);
    }

    private static void delivrer(ServerPlayer joueur, BlockPos lieu) {
        ServerLevel monde = joueur.serverLevel();
        BlockState porte = monde.getBlockState(lieu);
        if (porte.getBlock() instanceof DoorBlock bloc) {
            bloc.setOpen(null, monde, porte, lieu, true);
        }
        for (Villager enfant : monde.getEntitiesOfClass(Villager.class, new AABB(lieu).inflate(6))) {
            monde.sendParticles(ParticleTypes.HEART, enfant.getX(), enfant.getY() + 1, enfant.getZ(), 6, 0.3, 0.3, 0.3, 0);
        }
        monde.getEntitiesOfClass(KrampusEntity.class, new AABB(lieu).inflate(40)).forEach(RodeurEntity::disparaitre);
        monde.playSound(null, lieu, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1F, 0.8F);
        Histoire.atteindre(joueur, Histoire.DERNIER_NOEL);
    }

    /** Cabane de pierre sans fenêtre : une salle, un coffre, et une cage au fond. Renvoie la porte de la cage. */
    private static BlockPos dresserRepaire(ServerLevel monde, ServerPlayer joueur) {
        BlockPos centre = null;
        Rotation rotation = Rotation.NONE;
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 60 && centre == null; essai++) {
            double angle = hasard.nextDouble() * Math.PI * 2;
            double distance = 45 + hasard.nextDouble() * 55;
            BlockPos colonne = BlockPos.containing(joueur.getX() + Math.cos(angle) * distance, 0, joueur.getZ() + Math.sin(angle) * distance);
            centre = plateforme(monde, colonne, essai < 40 ? 4 : 7);
        }
        if (centre == null) {
            return null;
        }
        // L'entrée s'ouvre du côté où le terrain est le plus bas.
        int bas = Integer.MAX_VALUE;
        for (Rotation r : Rotation.values()) {
            int y = Histoire.surface(monde, centre.offset(new BlockPos(0, 0, -RAYON_REPAIRE - 2).rotate(r))).getY();
            if (y < bas) {
                bas = y;
                rotation = r;
            }
        }
        RandomSource pierres = RandomSource.create(centre.asLong());
        int n = RAYON_REPAIRE;
        for (int x = -n; x <= n; x++) {
            for (int z = -n; z <= n; z++) {
                for (int y = -4; y <= 4; y++) {
                    boolean mur = Math.abs(x) == n || Math.abs(z) == n;
                    if (y < -1 && !monde.getBlockState(centre.offset(new BlockPos(x, y, z).rotate(rotation))).canBeReplaced()) {
                        continue; // Fondations : seulement là où le sol manque.
                    }
                    BlockState bloc = y == 4 || y < 0 || mur ? pierre(pierres) : Blocks.AIR.defaultBlockState();
                    poser(monde, centre, rotation, x, y, z, bloc);
                }
                poser(monde, centre, rotation, x, 5, z, Blocks.SNOW.defaultBlockState());
            }
        }
        decorerDehors(monde, centre, rotation, pierres);
        // Entrée, dégagée sur deux blocs dehors.
        for (int z = -n - 2; z <= -n; z++) {
            for (int y = 0; y < 3; y++) {
                poser(monde, centre, rotation, 0, y, z, Blocks.AIR.defaultBlockState());
            }
        }
        for (int y = 0; y < 4; y++) {
            for (int x = -n + 1; x < n; x++) {
                poser(monde, centre, rotation, x, y, 1, Blocks.IRON_BARS.defaultBlockState());
            }
        }
        for (int[] c : new int[][] {{-2, -2}, {2, -1}, {-3, 0}, {2, 3}}) {
            poser(monde, centre, rotation, c[0], 3, c[1], Blocks.CHAIN.defaultBlockState());
        }
        poser(monde, centre, rotation, 3, 0, -3, Blocks.BONE_BLOCK.defaultBlockState());
        poser(monde, centre, rotation, 3, 1, -3, Blocks.SKELETON_SKULL.defaultBlockState());
        poser(monde, centre, rotation, -3, 0, -3, Blocks.COBWEB.defaultBlockState());
        poser(monde, centre, rotation, 3, 0, 0, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
        for (int x = -3; x <= 3; x += 2) {
            poser(monde, centre, rotation, x, 0, 3, Blocks.HAY_BLOCK.defaultBlockState());
        }
        BlockState porte = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        poser(monde, centre, rotation, 0, 0, 1, porte);
        poser(monde, centre, rotation, 0, 1, 1, porte.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        // Les barreaux se relient à leurs voisins une fois tout en place.
        for (int y = 0; y < 4; y++) {
            for (int x = -n + 1; x < n; x++) {
                BlockPos pos = centre.offset(new BlockPos(x, y, 1).rotate(rotation));
                monde.setBlock(pos, Block.updateFromNeighbourShapes(monde.getBlockState(pos), monde, pos), Block.UPDATE_CLIENTS);
            }
        }
        if (monde.getBlockEntity(centre.offset(new BlockPos(3, 0, 0).rotate(rotation))) instanceof ChestBlockEntity coffre) {
            coffre.setItem(11, new ItemStack(objet("petit_sapin")));
            coffre.setItem(12, new ItemStack(Items.GOLD_INGOT, 2));
            coffre.setItem(13, new ItemStack(Items.SPRUCE_LEAVES, 6));
            coffre.setItem(14, new ItemStack(Items.TORCH, 16));
            coffre.setItem(15, new ItemStack(Items.GOLDEN_APPLE, 2));
        }
        for (int i = 0; i < ENFANTS.length; i++) {
            Villager enfant = EntityType.VILLAGER.create(monde);
            if (enfant != null) {
                BlockPos pos = centre.offset(new BlockPos(i * 2 - 2, 0, 2).rotate(rotation));
                enfant.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
                enfant.setAge(-10_000_000);
                enfant.setCustomName(Component.literal(ENFANTS[i]));
                enfant.setPersistenceRequired();
                monde.addFreshEntity(enfant);
            }
        }
        return centre.offset(new BlockPos(0, 0, 1).rotate(rotation));
    }

    /** Créneaux, piliers d'angle, feux bleus et marches jusqu'au sol devant l'entrée. */
    private static void decorerDehors(ServerLevel monde, BlockPos centre, Rotation rotation, RandomSource pierres) {
        int n = RAYON_REPAIRE;
        for (int i = -n; i <= n; i++) {
            if (Math.abs(i) == n || i % 2 == 0) {
                for (int cote : new int[] {-n, n}) {
                    poser(monde, centre, rotation, i, 5, cote, pierre(pierres));
                    poser(monde, centre, rotation, cote, 5, i, pierre(pierres));
                }
            }
        }
        for (int x : new int[] {-n, n}) {
            for (int z : new int[] {-n, n}) {
                poser(monde, centre, rotation, x, 6, z, Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState());
                poser(monde, centre, rotation, x, 7, z, Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }
        for (int x : new int[] {-2, 2}) {
            for (int y = -4; y < 3; y++) {
                if (y >= 0 || monde.getBlockState(centre.offset(new BlockPos(x, y, -n - 1).rotate(rotation))).canBeReplaced()) {
                    poser(monde, centre, rotation, x, y, -n - 1, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                }
            }
            poser(monde, centre, rotation, x, 3, -n - 1, Blocks.SKELETON_SKULL.defaultBlockState());
        }
        // Une marche de moins par bloc, jusqu'à toucher la neige.
        for (int pas = 0; pas < 9; pas++) {
            boolean vide = false;
            for (int x = -1; x <= 1; x++) {
                for (int y = -1 - pas; y >= -10; y--) {
                    if (!monde.getBlockState(centre.offset(new BlockPos(x, y, -n - 1 - pas).rotate(rotation))).canBeReplaced()) {
                        break;
                    }
                    vide = true;
                    poser(monde, centre, rotation, x, y, -n - 1 - pas, pierre(pierres));
                }
            }
            if (!vide) {
                break;
            }
        }
    }

    private static BlockState pierre(RandomSource hasard) {
        return switch (hasard.nextInt(5)) {
            case 0 -> Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
            case 1, 2 -> Blocks.COBBLED_DEEPSLATE.defaultBlockState();
            default -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
        };
    }

    static void poser(ServerLevel monde, BlockPos centre, Rotation rotation, int x, int y, int z, BlockState etat) {
        monde.setBlock(centre.offset(new BlockPos(x, y, z).rotate(rotation)), etat.rotate(rotation), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Terrain naturel assez plat pour la cabane, à hauteur moyenne ; null sinon. */
    static BlockPos plateforme(ServerLevel monde, BlockPos colonne, int denivele) {
        int n = RAYON_REPAIRE + 1;
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int x = -n; x <= n; x++) {
            for (int z = -n; z <= n; z++) {
                BlockPos c = colonne.offset(x, 0, z);
                if (!monde.isLoaded(c)) {
                    return null;
                }
                BlockPos sol = Histoire.surface(monde, c);
                if (!Histoire.naturel(monde, sol)) {
                    return null;
                }
                min = Math.min(min, sol.getY());
                max = Math.max(max, sol.getY());
                if (max - min > denivele) {
                    return null;
                }
            }
        }
        return colonne.atY((min + max) / 2);
    }
}
