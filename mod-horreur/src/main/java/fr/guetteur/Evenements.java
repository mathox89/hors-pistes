package fr.guetteur;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Les manifestations : tout ce qui arrive autour du joueur sans que le Guetteur l'attaque. */
public enum Evenements {
    SILHOUETTE(0) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            return silhouette(monde, joueur);
        }
    },
    PAS(0) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            Vec3 arriere = Vec3.directionFromRotation(0, joueur.getYRot()).scale(-1);
            // Les pas se rapprochent, puis s'arrêtent juste derrière.
            for (int i = 0; i < 7; i++) {
                double distance = 9 - i * 1.2;
                apres(i * 7, () -> GestionPeur.son(joueur, SoundEvents.STONE_STEP,
                        joueur.position().add(arriere.scale(distance)), 1.2F, 0.7F));
            }
            return true;
        }
    },
    MINAGE(0) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            if (monde.canSeeSky(joueur.blockPosition())) {
                return false;
            }
            double angle = joueur.getRandom().nextDouble() * Math.PI * 2;
            Vec3 source = joueur.position().add(Math.cos(angle) * 10, 1, Math.sin(angle) * 10);
            for (int i = 0; i < 16; i++) {
                apres(i * 5, () -> GestionPeur.son(joueur, SoundEvents.STONE_HIT, source, 1F, 0.6F));
            }
            apres(82, () -> GestionPeur.son(joueur, SoundEvents.STONE_BREAK, source, 1.3F, 0.8F));
            return true;
        }
    },
    CORTEGE(1) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            return Montagne.cortege(monde, joueur);
        }
    },
    MESSAGE(1) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            // Un faux joueur qui se connecte, visible de sa seule victime.
            joueur.sendSystemMessage(Component.translatable("multiplayer.player.joined", "Guetteur").withStyle(ChatFormatting.YELLOW));
            int phrase = joueur.getRandom().nextInt(5);
            apres(160, () -> joueur.sendSystemMessage(Component.literal("<Guetteur> ")
                    .append(Component.translatable("message.guetteur." + phrase, joueur.getGameProfile().getName()))));
            apres(240, () -> joueur.sendSystemMessage(
                    Component.translatable("multiplayer.player.left", "Guetteur").withStyle(ChatFormatting.YELLOW)));
            return true;
        }
    },
    PORTE(1) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            List<BlockPos> portes = chercher(monde, joueur, 12, e -> e.is(BlockTags.WOODEN_DOORS) && !e.getValue(DoorBlock.OPEN));
            if (portes.isEmpty() || !peutModifier(monde)) {
                return false;
            }
            BlockPos pos = portes.getFirst();
            BlockState etat = monde.getBlockState(pos);
            ((DoorBlock) etat.getBlock()).setOpen(null, monde, etat, pos, true);
            return true;
        }
    },
    COUPS(1) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            List<BlockPos> portes = chercher(monde, joueur, 16, e -> e.is(BlockTags.WOODEN_DOORS));
            if (portes.isEmpty()) {
                return false;
            }
            Vec3 porte = Vec3.atCenterOf(portes.getFirst());
            for (int i = 0; i < 3; i++) {
                apres(i * 14, () -> GestionPeur.son(joueur, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, porte, 0.8F, 0.6F));
            }
            return true;
        }
    },
    TORCHES(2) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            List<BlockPos> torches = chercher(monde, joueur, 14, GestionPeur::estTorche);
            if (torches.isEmpty() || !peutModifier(monde)) {
                return false;
            }
            // De la plus lointaine à la plus proche : l'obscurité avance vers le joueur.
            List<BlockPos> choisies = torches.subList(0, Math.min(6, torches.size())).reversed();
            for (int i = 0; i < choisies.size(); i++) {
                BlockPos torche = choisies.get(i);
                apres(i * 12, () -> GestionPeur.eteindre(monde, torche));
            }
            return true;
        }
    },
    PANNEAU(2) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            BlockPos pos = solNaturel(monde, joueur, 4, 9);
            if (pos == null || !peutModifier(monde)) {
                return false;
            }
            int rotation = versJoueur(joueur, pos);
            monde.setBlockAndUpdate(pos, Blocks.DARK_OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation));
            if (monde.getBlockEntity(pos) instanceof SignBlockEntity panneau) {
                Component texte = Component.translatable("panneau.guetteur." + joueur.getRandom().nextInt(5));
                panneau.setText(new SignText().setMessage(1, texte), true);
            }
            return true;
        }
    },
    TOTEM(3) {
        @Override
        boolean lancer(ServerLevel monde, ServerPlayer joueur) {
            BlockPos pos = solNaturel(monde, joueur, 10, 22);
            if (pos == null || !peutModifier(monde) || !monde.isEmptyBlock(pos.above()) || !monde.isEmptyBlock(pos.above(2))) {
                return false;
            }
            monde.setBlockAndUpdate(pos, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
            monde.setBlockAndUpdate(pos.above(), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState());
            monde.setBlockAndUpdate(pos.above(2), Blocks.SKELETON_SKULL.defaultBlockState()
                    .setValue(SkullBlock.ROTATION, (versJoueur(joueur, pos) + 8) % 16));
            return true;
        }
    };

    private record Tache(long quand, Runnable action) {
    }

    private static final List<Tache> TACHES = new ArrayList<>();
    private static long horloge;

    private final int phaseMin;

    Evenements(int phaseMin) {
        this.phaseMin = phaseMin;
    }

    /** Renvoie false si les conditions ne sont pas réunies (pas de porte, pas de torche...). */
    abstract boolean lancer(ServerLevel monde, ServerPlayer joueur);

    static void initialiser() {
        ServerTickEvents.END_SERVER_TICK.register(serveur -> {
            horloge++;
            List<Tache> pretes = TACHES.stream().filter(t -> t.quand <= horloge).toList();
            TACHES.removeAll(pretes);
            pretes.forEach(t -> t.action.run());
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(serveur -> TACHES.clear());
    }

    /** Lance une manifestation permise par la phase, en essayant dans un ordre aléatoire. */
    static void auHasard(ServerLevel monde, ServerPlayer joueur, int phase) {
        List<Evenements> possibles = new ArrayList<>(List.of(values()));
        possibles.removeIf(e -> e.phaseMin > phase);
        while (!possibles.isEmpty()) {
            if (possibles.remove(joueur.getRandom().nextInt(possibles.size())).lancer(monde, joueur)) {
                return;
            }
        }
    }

    static void apres(int ticks, Runnable action) {
        TACHES.add(new Tache(horloge + ticks, action));
    }

    static boolean peutModifier(ServerLevel monde) {
        return monde.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    /** Blocs correspondants autour du joueur, du plus proche au plus lointain. */
    static List<BlockPos> chercher(ServerLevel monde, ServerPlayer joueur, int rayon, Predicate<BlockState> filtre) {
        BlockPos centre = joueur.blockPosition();
        List<BlockPos> trouves = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-rayon, -4, -rayon), centre.offset(rayon, 5, rayon))) {
            if (monde.isLoaded(pos) && filtre.test(monde.getBlockState(pos))) {
                trouves.add(pos.immutable());
            }
        }
        trouves.sort(Comparator.comparingDouble(p -> p.distSqr(centre)));
        return trouves;
    }

    /** Case vide posée sur un sol naturel, dans le dos du joueur. Jamais sur une construction. */
    private static BlockPos solNaturel(ServerLevel monde, ServerPlayer joueur, int min, int max) {
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 30; essai++) {
            float lacet = joueur.getYRot() + 180 + hasard.nextInt(120) - 60;
            Vec3 cible = joueur.position().add(Vec3.directionFromRotation(0, lacet).scale(Mth.nextInt(hasard, min, max)));
            for (int dy = 4; dy > -5; dy--) {
                BlockPos pos = BlockPos.containing(cible.x, joueur.getY() + dy, cible.z);
                if (!monde.isLoaded(pos) || !monde.isEmptyBlock(pos)) {
                    continue;
                }
                BlockState sol = monde.getBlockState(pos.below());
                if ((sol.is(BlockTags.DIRT) || sol.is(BlockTags.SAND) || sol.is(BlockTags.BASE_STONE_OVERWORLD))
                        && sol.isFaceSturdy(monde, pos.below(), Direction.UP)) {
                    return pos;
                }
            }
        }
        return null;
    }

    private static int versJoueur(ServerPlayer joueur, BlockPos pos) {
        double angle = Math.toDegrees(Math.atan2(joueur.getZ() - pos.getZ() - 0.5, joueur.getX() - pos.getX() - 0.5)) - 90;
        return Mth.floor(angle * 16 / 360 + 0.5) & 15;
    }

    private static boolean silhouette(ServerLevel monde, ServerPlayer joueur) {
        if (!monde.canSeeSky(joueur.blockPosition()) || GestionPeur.dejaPresent(joueur)) {
            return false;
        }
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 40; essai++) {
            // Dans la brume, assez près pour rester visible.
            int distance = switch (GestionPeur.brume(joueur)) {
                case GestionPeur.BRUME_EPAISSE -> Mth.nextInt(hasard, 18, 26);
                case GestionPeur.BRUME_LEGERE -> Mth.nextInt(hasard, 24, 40);
                default -> Mth.nextInt(hasard, 28, 50);
            };
            // Sur les côtés ou devant, pour qu'on l'aperçoive du coin de l'œil.
            float lacet = joueur.getYRot() + hasard.nextInt(140) - 70;
            Vec3 cible = joueur.position().add(Vec3.directionFromRotation(0, lacet).scale(distance));
            BlockPos colonne = BlockPos.containing(cible);
            if (!monde.isLoaded(colonne)) {
                continue;
            }
            BlockPos pos = monde.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, colonne);
            if (Math.abs(pos.getY() - joueur.getY()) > 14 || !GestionPeur.placeLibre(monde, pos)) {
                continue;
            }
            GuetteurEntity guetteur = GestionPeur.creer(new GuetteurEntity(Guetteur.ENTITE, monde), joueur, pos, 0);
            guetteur.rendreLointain();
            if (joueur.hasLineOfSight(guetteur) && monde.addFreshEntity(guetteur)) {
                return true;
            }
        }
        return false;
    }

    static boolean cassable(BlockState etat) {
        return etat.is(BlockTags.WOODEN_DOORS) || etat.is(BlockTags.WOODEN_TRAPDOORS) || etat.is(BlockTags.FENCE_GATES)
                || etat.is(BlockTags.LEAVES) || etat.is(BlockTags.IMPERMEABLE) || estVitre(etat.getBlock());
    }

    private static boolean estVitre(Block bloc) {
        return bloc instanceof net.minecraft.world.level.block.StainedGlassPaneBlock || bloc == Blocks.GLASS_PANE;
    }

    static void souffler(ServerPlayer joueur, BlockPos pos) {
        joueur.serverLevel().playSound(null, pos, SoundEvents.WARDEN_SNIFF, SoundSource.HOSTILE, 1F, 0.7F);
    }
}
