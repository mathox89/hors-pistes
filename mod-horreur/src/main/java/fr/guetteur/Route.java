package fr.guetteur;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Après la fête, l'histoire continue sur la route qui descend du village : le facteur Baptiste est parti chercher de l'aide
 * la nuit où la lanterne s'est éteinte, et il sonne toujours la cloche de la vallée.
 * Dans un monde sans la montagne de Noël, les mêmes lieux apparaissent autour du joueur.
 */
final class Route {
    /** Hauteur d'un lieu prévu, mais pas encore bâti parce que ses environs n'ont jamais été chargés. */
    private static final int PREVU = -1000;
    /** Avancement des quatre haltes, puis du relais, sur la route : 0 au village, 1 dans la vallée. */
    private static final double[] HALTES = {0.05, 0.15, 0.26, 0.38};
    private static final double RELAIS = 0.5;
    private static final double CHAPELLE = 0.972;
    private static final double RAYON_FIN = 350;
    /** Distance au point d'arrivée à partir de laquelle on est rentré. */
    private static final double RETOUR = 45;
    private static final String FACTEUR = "Baptiste";

    private Route() {
    }

    static boolean estChapitre(int chapitre) {
        return chapitre >= Histoire.ROUTE && chapitre <= Histoire.CLOCHE;
    }

    // ------------------------------------------------------------ Déroulement

    static void chaqueSeconde(ServerLevel monde, ServerPlayer joueur) {
        int chapitre = Histoire.chapitre(joueur);
        if (chapitre == Histoire.RETOUR) {
            BlockPos arrivee = monde.getSharedSpawnPos();
            if (Math.hypot(joueur.getX() - arrivee.getX(), joueur.getZ() - arrivee.getZ()) < RETOUR) {
                feter(monde, joueur);
            }
            return;
        }
        if (!estChapitre(chapitre) || Assaut.enCours(joueur)) {
            return;
        }
        BlockPos lieu = Quetes.lieu(joueur);
        if (lieu == null) {
            lieu = prevoir(monde, joueur, chapitre);
            if (lieu == null) {
                return;
            }
            joueur.setAttached(Guetteur.LIEU, lieu);
        }
        if (!charge(monde, lieu, 18)) {
            return;
        }
        if (lieu.getY() == PREVU) {
            lieu = batir(monde, joueur, chapitre, lieu);
            joueur.setAttached(Guetteur.LIEU, lieu);
        } else if (!Quetes.intact(chapitre, monde.getBlockState(lieu))) {
            // Cassé par mégarde : l'histoire ne doit pas s'arrêter là.
            monde.setBlockAndUpdate(lieu, cle(chapitre));
        }
        monde.sendParticles(joueur, ParticleTypes.WAX_ON, true, lieu.getX() + 0.5, lieu.getY() + 1.1, lieu.getZ() + 0.5, 4, 0.3, 0.4, 0.3, 0.01);
    }

    /** Clic droit sur le bloc du chapitre. */
    static void utiliser(ServerPlayer joueur, BlockPos pos) {
        ServerLevel monde = joueur.serverLevel();
        int chapitre = Histoire.chapitre(joueur);
        if (chapitre == Histoire.RETOUR) {
            sonner(monde, pos);
            rentrer(monde, joueur);
        } else if (Assaut.enCours(joueur)) {
            joueur.displayClientMessage(Component.translatable("histoire.guetteur.assaut.conseil"), true);
        } else if (chapitre == Histoire.ROUTE) {
            lireLettre(monde, joueur, pos);
        } else if (chapitre == Histoire.RELAIS) {
            Assaut.commencer(joueur, pos, 60, Assaut.RELAIS, j -> tenirRelais(monde, j, pos));
            if (Assaut.enCours(joueur)) {
                monde.setBlockAndUpdate(pos, cle(chapitre).setValue(CampfireBlock.LIT, true));
                monde.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1F, 0.8F);
            }
        } else {
            int coup = Quetes.progres(joueur);
            Assaut.commencer(joueur, pos, 25 + coup * 8, Assaut.CLOCHE[Math.min(coup, 2)], j -> fendreGlace(monde, j, pos));
            if (Assaut.enCours(joueur)) {
                sonner(monde, pos);
            }
        }
    }

    private static void sonner(ServerLevel monde, BlockPos pos) {
        if (monde.getBlockState(pos).getBlock() instanceof BellBlock cloche) {
            cloche.attemptToRing(monde, pos, null);
        }
    }

    private static void lireLettre(ServerLevel monde, ServerPlayer joueur, BlockPos pos) {
        int n = Quetes.progres(joueur);
        monde.playSound(null, pos, SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 1F, 0.8F);
        List<ItemStack> contenu = switch (n) {
            case 0 -> List.of(new ItemStack(Items.COOKIE, 8), new ItemStack(Items.TORCH, 16));
            case 1 -> List.of(new ItemStack(Items.BREAD, 6), new ItemStack(Items.ARROW, 16));
            case 2 -> List.of(new ItemStack(Items.COOKED_BEEF, 6));
            default -> List.of(new ItemStack(Items.GOLDEN_APPLE, 2), new ItemStack(Items.IRON_INGOT, 6));
        };
        contenu.forEach(pile -> Histoire.donner(joueur, pile));
        Quetes.avancer(joueur, "histoire.guetteur.lettre." + n);
        if (n == 1) {
            Evenements.apres(50, () -> Evenements.PAS.lancer(monde, joueur));
        } else if (n == 2) {
            Evenements.apres(70, () -> Quetes.effrayer(joueur, 2));
        } else if (n == 3) {
            Evenements.apres(60, () -> Evenements.SILHOUETTE.lancer(monde, joueur));
        }
    }

    private static void tenirRelais(ServerLevel monde, ServerPlayer joueur, BlockPos feu) {
        aube(monde);
        monde.playSound(null, feu, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1F, 0.8F);
        Histoire.donner(joueur, new ItemStack(Items.DIAMOND, 3));
        Histoire.donner(joueur, new ItemStack(Items.GOLDEN_APPLE, 2));
        Histoire.atteindre(joueur, Histoire.CLOCHE);
    }

    /** Chaque coup de cloche fend la glace qui retient le facteur ; le troisième le délivre. */
    private static void fendreGlace(ServerLevel monde, ServerPlayer joueur, BlockPos cloche) {
        int coup = Quetes.progres(joueur);
        for (BlockPos pos : BlockPos.betweenClosed(cloche.offset(-5, -2, -5), cloche.offset(5, 4, 5))) {
            if (monde.getBlockState(pos).is(couche(coup))) {
                monde.destroyBlock(pos, false);
            }
        }
        monde.playSound(null, cloche, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2F, 0.5F);
        if (coup >= 2) {
            aube(monde);
            for (Villager facteur : facteurs(monde, cloche)) {
                facteur.setNoAi(false);
                facteur.setInvulnerable(false);
                monde.sendParticles(ParticleTypes.HEART, facteur.getX(), facteur.getY() + 1.5, facteur.getZ(), 10, 0.4, 0.4, 0.4, 0);
            }
            monde.playSound(null, cloche, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1F, 0.8F);
        }
        Quetes.avancer(joueur, "histoire.guetteur.glace." + coup);
    }

    private static List<Villager> facteurs(ServerLevel monde, BlockPos pos) {
        return monde.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(24), v -> v.hasCustomName() && FACTEUR.equals(v.getCustomName().getString()));
    }

    /** La cloche ramène au village celui qui l'a fait sonner, et le facteur avec lui. */
    private static void rentrer(ServerLevel monde, ServerPlayer joueur) {
        facteurs(monde, joueur.blockPosition()).forEach(Villager::discard);
        joueur.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false));
        BlockPos place = devant(monde, monde.getSharedSpawnPos());
        joueur.teleportTo(monde, place.getX() + 0.5, place.getY() + GestionPeur.neige(monde, place), place.getZ() + 0.5, 0, 0);
        joueur.resetFallDistance();
        GestionPeur.son(joueur, Sons.GRELOTS, joueur.position(), 1.5F, 1F);
    }

    private static BlockPos devant(ServerLevel monde, BlockPos pos) {
        monde.getChunk(pos);
        return Histoire.surface(monde, pos);
    }

    /** Tout le village fête le retour du facteur. */
    private static void feter(ServerLevel monde, ServerPlayer joueur) {
        BlockPos place = devant(monde, monde.getSharedSpawnPos()).immutable();
        if (facteurs(monde, place).isEmpty()) {
            BlockPos cote = devant(monde, place.offset(2, 0, 3));
            Villager facteur = facteur(monde, cote);
            if (facteur != null) {
                monde.addFreshEntity(facteur);
            }
        }
        aube(monde);
        for (int i = 0; i < 12; i++) {
            Evenements.apres(20 + i * 14, () -> Finale.feuArtifice(monde, joueur.position()));
        }
        ItemStack lettre = new ItemStack(Items.WRITTEN_BOOK);
        lettre.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("La dernière lettre"), "Lila, Tom et Nino", 0,
                List.of(Filterable.passThrough(Component.translatable("histoire.guetteur.derniere_lettre.0", joueur.getName())),
                        Filterable.passThrough(Component.translatable("histoire.guetteur.derniere_lettre.1"))), true));
        for (ItemStack cadeau : List.of(lettre, new ItemStack(Items.DIAMOND, 8), new ItemStack(Items.TOTEM_OF_UNDYING), new ItemStack(Items.CAKE))) {
            Histoire.donner(joueur, cadeau);
        }
        joueur.setAttached(Guetteur.ROUTE_FINIE, true);
        Histoire.atteindre(joueur, Histoire.DERNIERE_LETTRE);
    }

    private static void aube(ServerLevel monde) {
        if (!monde.isDay()) {
            monde.setDayTime((monde.getDayTime() / 24000 + 1) * 24000 + 200);
        }
    }

    // ------------------------------------------------------------ Tracé de la route (le même que dans Montagne de Noël)

    static boolean montagne(ServerLevel monde) {
        return monde.getChunkSource().getGenerator().getClass().getName().equals("fr.montagnenoel.GenerateurMontagne");
    }

    private static double rampe(double bas, double haut, double v) {
        double t = Mth.clamp((v - bas) / (haut - bas), 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Colonne à l'avancement t, décalée de quelques blocs vers l'extérieur. */
    private static BlockPos point(double t, double decalage) {
        double a = t * Math.PI * 2;
        double r = 66 + (RAYON_FIN - 66) * t + (Math.sin(a * 7) * 9 + Math.sin(a * 13 + 1) * 4) * rampe(0.03, 0.15, t) + decalage;
        return new BlockPos(Mth.floor(Math.sin(a) * r), PREVU, Mth.floor(Math.cos(a) * r));
    }

    private static double avancement(double x, double z) {
        double t = Math.atan2(x, z) / (Math.PI * 2);
        t = t < 0 ? t + 1 : t;
        double r = Math.hypot(x, z);
        // Au village, ou juste devant sa porte, tout commence.
        return r < 62 || r < 180 && t > 0.8 ? 0 : t;
    }

    /** Où pointer la carte : la route tourne autour de la montagne, on montre donc son prochain virage plutôt que le but lointain. */
    static BlockPos guide(ServerPlayer joueur, BlockPos lieu) {
        if (lieu == null || !montagne(joueur.serverLevel()) || Math.hypot(joueur.getX() - lieu.getX(), joueur.getZ() - lieu.getZ()) < 60) {
            return lieu;
        }
        double but = avancement(lieu.getX(), lieu.getZ());
        double ici = avancement(joueur.getX(), joueur.getZ());
        double ecart = but - ici;
        if (Math.abs(ecart) < 0.07 && (ici > 0 || Math.hypot(joueur.getX(), joueur.getZ() - 62) < 25)) {
            return lieu;
        }
        // Arrondi : la carte n'est renvoyée que lorsque le repère avance.
        double suivant = ici == 0 ? 0.005 : Math.floor((ici + Math.signum(ecart) * 0.05) * 50) / 50;
        return point(Mth.clamp(suivant, 0.005, 1), 0).atY(joueur.getBlockY());
    }

    // ------------------------------------------------------------ Lieux

    private static boolean charge(ServerLevel monde, BlockPos lieu, int marge) {
        return monde.hasChunksAt(lieu.getX() - marge, lieu.getZ() - marge, lieu.getX() + marge, lieu.getZ() + marge);
    }

    private static BlockPos prevoir(ServerLevel monde, ServerPlayer joueur, int chapitre) {
        if (montagne(monde)) {
            return switch (chapitre) {
                case Histoire.ROUTE -> point(HALTES[Math.min(Quetes.progres(joueur), HALTES.length - 1)], -6);
                case Histoire.RELAIS -> point(RELAIS, 10);
                default -> point(CHAPELLE, 13);
            };
        }
        if (chapitre == Histoire.ROUTE) {
            BlockPos sol = Histoire.solNaturel(monde, joueur, 35, 80);
            return sol == null ? null : sol.atY(PREVU);
        }
        RandomSource hasard = joueur.getRandom();
        for (int essai = 0; essai < 40; essai++) {
            double angle = hasard.nextDouble() * Math.PI * 2;
            double distance = 50 + hasard.nextDouble() * 50;
            BlockPos plat = Quetes.plateforme(monde, BlockPos.containing(joueur.getX() + Math.cos(angle) * distance, 0, joueur.getZ() + Math.sin(angle) * distance), 8);
            if (plat != null) {
                return plat.atY(PREVU);
            }
        }
        return null;
    }

    private static BlockState cle(int chapitre) {
        return switch (chapitre) {
            case Histoire.ROUTE -> Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP);
            case Histoire.RELAIS -> Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false);
            default -> Blocks.BELL.defaultBlockState();
        };
    }

    /** Bâtit le lieu, ou retrouve celui qu'un autre joueur a déjà fait apparaître. Renvoie le bloc à utiliser. */
    private static BlockPos batir(ServerLevel monde, ServerPlayer joueur, int chapitre, BlockPos prevu) {
        boolean montagne = montagne(monde);
        if (chapitre == Histoire.ROUTE) {
            int halte = Quetes.progres(joueur);
            BlockPos sol = montagne ? accotement(monde, HALTES[Math.min(halte, HALTES.length - 1)]) : Histoire.surface(monde, prevu);
            if (monde.getBlockState(sol.below()).is(Blocks.BARREL)) {
                return sol.below();
            }
            dresserHalte(monde, sol, halte);
            return sol;
        }
        boolean relais = chapitre == Histoire.RELAIS;
        // Le seuil est à la hauteur de la route, et la porte tournée vers elle.
        BlockPos route = relais ? point(RELAIS, 0) : point(CHAPELLE, 0);
        BlockPos centre = prevu.atY(Histoire.surface(monde, montagne ? route : prevu).getY());
        Rotation rotation = montagne && relais ? Rotation.CLOCKWISE_180 : Rotation.NONE;
        BlockPos lieu = centre.offset((relais ? new BlockPos(0, 0, 0) : new BlockPos(0, 1, 2)).rotate(rotation));
        for (int dy = -14; dy <= 14; dy++) {
            if (Quetes.intact(chapitre, monde.getBlockState(lieu.above(dy)))) {
                lieu = lieu.above(dy);
                if (!relais && Quetes.progres(joueur) == 0) {
                    glacer(monde, centre.above(dy), rotation);
                }
                return lieu;
            }
        }
        if (relais) {
            dresserRelais(monde, centre, rotation);
        } else {
            dresserChapelle(monde, centre, rotation);
            glacer(monde, centre, rotation);
        }
        return lieu;
    }

    /** Sol naturel au bord de la route, sans arbre. */
    private static BlockPos accotement(ServerLevel monde, double t) {
        BlockPos premier = null;
        for (int essai = 0; essai < 24; essai++) {
            double ecart = essai / 3 * (essai % 2 == 0 ? 0.0012 : -0.0012);
            BlockPos sol = Histoire.surface(monde, point(t + ecart, essai % 3 == 2 ? 6 : -5 - essai % 3));
            if (premier == null) {
                premier = sol;
            }
            if (monde.getBlockState(sol.below()).is(Blocks.BARREL) || Histoire.naturel(monde, sol)) {
                return sol;
            }
        }
        return premier;
    }

    /** Pose un bloc sur le sol de cette colonne, si rien ne la gêne. */
    private static void auSol(ServerLevel monde, BlockPos centre, int x, int z, BlockState... pile) {
        BlockPos sol = Histoire.surface(monde, centre.offset(x, 0, z));
        if (Math.abs(sol.getY() - centre.getY()) > 4 || !Histoire.naturel(monde, sol)) {
            return;
        }
        for (int i = 0; i < pile.length; i++) {
            monde.setBlockAndUpdate(sol.above(i), pile[i]);
        }
    }

    private static BlockState decor(String nom) {
        return Decorations.BLOCS.get(nom).defaultBlockState();
    }

    private static void dresserHalte(ServerLevel monde, BlockPos c, int halte) {
        BlockState barriere = Blocks.SPRUCE_FENCE.defaultBlockState();
        BlockState lanterne = Blocks.SOUL_LANTERN.defaultBlockState();
        BlockState rondin = Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState();
        monde.setBlockAndUpdate(c, cle(Histoire.ROUTE));
        switch (halte) {
            case 0 -> { // La luge renversée
                for (int x = 1; x <= 3; x++) {
                    auSol(monde, c, x, 0, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
                    auSol(monde, c, x, 1, rondin.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                }
                auSol(monde, c, -2, 1, decor("cadeau_vert"));
                auSol(monde, c, 0, 2, decor("cadeau_bleu"));
                auSol(monde, c, 2, -2, decor("cadeau_or"));
                auSol(monde, c, -1, -1, barriere, lanterne);
            }
            case 1 -> { // La borne postale
                auSol(monde, c, 1, 0, Blocks.COBBLESTONE_WALL.defaultBlockState(), Blocks.RED_WOOL.defaultBlockState(), Blocks.SPRUCE_SLAB.defaultBlockState());
                auSol(monde, c, -1, 0, barriere, lanterne);
                auSol(monde, c, 0, 2, rondin.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                auSol(monde, c, 1, 2, rondin.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
            }
            case 2 -> { // Le bivouac abandonné
                auSol(monde, c, 2, 0, cle(Histoire.RELAIS));
                auSol(monde, c, 2, 2, rondin.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                auSol(monde, c, 3, 2, rondin.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X));
                auSol(monde, c, 0, 2, Blocks.SKELETON_SKULL.defaultBlockState());
                auSol(monde, c, 0, -2, Blocks.COBWEB.defaultBlockState());
                auSol(monde, c, 4, 0, barriere, lanterne);
            }
            default -> { // Ceux qui n'ont pas atteint le relais
                for (int x : new int[] {-3, 2}) {
                    auSol(monde, c, x, 0, barriere, barriere, Blocks.SKELETON_SKULL.defaultBlockState());
                    auSol(monde, c, x, 1, Blocks.PODZOL.defaultBlockState());
                }
                auSol(monde, c, 0, 2, decor("bonhomme_neige"));
                auSol(monde, c, -1, -1, barriere, lanterne);
            }
        }
    }

    /** Dégage la place d'un bâtiment et comble le vide sous lui. */
    private static void terrasser(ServerLevel monde, BlockPos centre, Rotation rotation, int demiX, int demiZ, int hauteur, RandomSource hasard) {
        for (int x = -demiX - 1; x <= demiX + 1; x++) {
            for (int z = -demiZ - 3; z <= demiZ + 1; z++) {
                for (int y = hauteur; y >= 0; y--) {
                    Quetes.poser(monde, centre, rotation, x, y, z, Blocks.AIR.defaultBlockState());
                }
                if (Math.abs(x) > demiX || Math.abs(z) > demiZ) {
                    if (!monde.getBlockState(centre.offset(new BlockPos(x, -1, z).rotate(rotation))).canBeReplaced()) {
                        Quetes.poser(monde, centre, rotation, x, 0, z, Blocks.SNOW.defaultBlockState());
                    }
                    continue;
                }
                for (int y = -1; y >= -16; y--) {
                    BlockPos pos = centre.offset(new BlockPos(x, y, z).rotate(rotation));
                    if (y < -1 && !monde.getBlockState(pos).canBeReplaced()) {
                        break;
                    }
                    Quetes.poser(monde, centre, rotation, x, y, z, brique(hasard));
                }
            }
        }
    }

    private static BlockState brique(RandomSource hasard) {
        return switch (hasard.nextInt(6)) {
            case 0 -> Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
            case 1 -> Blocks.COBBLESTONE.defaultBlockState();
            case 2 -> Blocks.ANDESITE.defaultBlockState();
            default -> Blocks.STONE_BRICKS.defaultBlockState();
        };
    }

    /** Toit à deux pans, faîtage dans la longueur, avec des trous si {@code ruine}. */
    private static void toit(ServerLevel monde, BlockPos c, Rotation r, int demiX, int demiZ, int bas, Block tuile, Block faite, Block pignon, float ruine, RandomSource hasard) {
        for (int z = -demiZ - 1; z <= demiZ + 1; z++) {
            for (int i = 0; i <= demiX; i++) {
                for (int cote : new int[] {-1, 1}) {
                    if (hasard.nextFloat() >= ruine) {
                        Quetes.poser(monde, c, r, cote * (demiX + 1 - i), bas + i, z, tuile.defaultBlockState()
                                .setValue(StairBlock.FACING, cote < 0 ? Direction.EAST : Direction.WEST));
                    }
                }
                if (Math.abs(z) == demiZ) {
                    for (int x = -demiX + i; x <= demiX - i; x++) {
                        Quetes.poser(monde, c, r, x, bas + i, z, pignon.defaultBlockState());
                    }
                }
            }
            Quetes.poser(monde, c, r, 0, bas + demiX + 1, z, faite.defaultBlockState());
        }
    }

    private static void porte(ServerLevel monde, BlockPos c, Rotation r, Block bloc, int z) {
        BlockState porte = bloc.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        Quetes.poser(monde, c, r, 0, 0, z, porte);
        Quetes.poser(monde, c, r, 0, 1, z, porte.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    /** Les vitres et barrières se relient à leurs voisines une fois tout en place. */
    private static void relier(ServerLevel monde, BlockPos c, int rayon, int hauteur) {
        for (BlockPos pos : BlockPos.betweenClosed(c.offset(-rayon, 0, -rayon), c.offset(rayon, hauteur, rayon))) {
            BlockState etat = monde.getBlockState(pos);
            if (etat.is(Blocks.GLASS_PANE) || etat.is(Blocks.IRON_BARS)) {
                monde.setBlock(pos, Block.updateFromNeighbourShapes(etat, monde, pos), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static final BlockState SUSPENDUE = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);

    /** Refuge en rondins à mi-route : un foyer éteint au centre, quatre fenêtres, une porte. */
    private static void dresserRelais(ServerLevel monde, BlockPos c, Rotation r) {
        RandomSource hasard = RandomSource.create(c.asLong());
        int n = 4;
        terrasser(monde, c, r, n, n, 12, hasard);
        for (int x = -n; x <= n; x++) {
            for (int z = -n; z <= n; z++) {
                boolean mur = Math.abs(x) == n || Math.abs(z) == n;
                boolean angle = Math.abs(x) == n && Math.abs(z) == n;
                Quetes.poser(monde, c, r, x, -1, z, mur || Math.abs(x) + Math.abs(z) <= 1 ? brique(hasard) : Blocks.SPRUCE_PLANKS.defaultBlockState());
                for (int y = 0; mur && y < 4; y++) {
                    boolean fenetre = !angle && y == 1 && (Math.abs(x) == 2 || Math.abs(z) == 2) && z != n;
                    BlockState rondin = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,
                            angle ? Direction.Axis.Y : Math.abs(z) == n ? Direction.Axis.X : Direction.Axis.Z);
                    Quetes.poser(monde, c, r, x, y, z, fenetre ? Blocks.GLASS_PANE.defaultBlockState() : rondin);
                }
            }
        }
        toit(monde, c, r, n, n, 4, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_PLANKS, 0, hasard);
        // La fumée s'échappe par le faîtage.
        Quetes.poser(monde, c, r, 0, 4 + n + 1, 0, Blocks.AIR.defaultBlockState());
        porte(monde, c, r, Blocks.SPRUCE_DOOR, -n);
        Quetes.poser(monde, c, r, 0, 0, 0, cle(Histoire.RELAIS));
        BlockState lit = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
        Quetes.poser(monde, c, r, -3, 0, 2, lit);
        Quetes.poser(monde, c, r, -3, 0, 3, lit.setValue(BedBlock.PART, BedPart.HEAD));
        Quetes.poser(monde, c, r, 3, 0, 3, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        Quetes.poser(monde, c, r, 3, 0, 1, Blocks.CRAFTING_TABLE.defaultBlockState());
        Quetes.poser(monde, c, r, 3, 0, 0, Blocks.FURNACE.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST));
        Quetes.poser(monde, c, r, 1, 0, 3, Blocks.BOOKSHELF.defaultBlockState());
        Quetes.poser(monde, c, r, 0, 0, 3, decor("petit_sapin"));
        Quetes.poser(monde, c, r, -3, 0, -3, Blocks.COBWEB.defaultBlockState());
        for (int x : new int[] {-2, 2}) {
            for (int z = -n; z <= n; z++) {
                Quetes.poser(monde, c, r, x, 4, z, Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
            }
            Quetes.poser(monde, c, r, x, 3, 2, SUSPENDUE);
            Quetes.poser(monde, c, r, x, 0, -n - 1, Blocks.SPRUCE_FENCE.defaultBlockState());
            Quetes.poser(monde, c, r, x, 1, -n - 1, Blocks.LANTERN.defaultBlockState());
        }
        relier(monde, c, n, 4);
        if (monde.getBlockEntity(c.offset(new BlockPos(3, 0, 3).rotate(r))) instanceof ChestBlockEntity coffre) {
            coffre.setItem(10, new ItemStack(Items.COOKED_BEEF, 8));
            coffre.setItem(11, new ItemStack(Items.TORCH, 24));
            coffre.setItem(12, new ItemStack(Items.COOKIE, 8));
            coffre.setItem(14, new ItemStack(Items.SHIELD));
            coffre.setItem(15, new ItemStack(Items.IRON_INGOT, 8));
            coffre.setItem(16, new ItemStack(Items.GOLDEN_APPLE, 2));
        }
    }

    /** Chapelle en ruine au bout de la route : la cloche devant l'autel, et derrière elle le facteur pris dans la glace. */
    private static void dresserChapelle(ServerLevel monde, BlockPos c, Rotation r) {
        RandomSource hasard = RandomSource.create(c.asLong());
        int n = 5;
        int m = 7;
        terrasser(monde, c, r, n, m, 18, hasard);
        for (int x = -n; x <= n; x++) {
            for (int z = -m; z <= m; z++) {
                boolean mur = Math.abs(x) == n || Math.abs(z) == m;
                for (int y = 0; mur && y < 6; y++) {
                    boolean fenetre = Math.abs(x) == n && Math.floorMod(z, 3) == 1 && y >= 1 && y <= 3;
                    boolean breche = y == 5 && hasard.nextInt(5) == 0;
                    if (!breche) {
                        Quetes.poser(monde, c, r, x, y, z, fenetre ? (hasard.nextInt(3) == 0 ? Blocks.AIR : Blocks.IRON_BARS).defaultBlockState() : brique(hasard));
                    }
                }
                if (!mur && hasard.nextInt(4) == 0) {
                    Quetes.poser(monde, c, r, x, 0, z, Blocks.SNOW.defaultBlockState());
                }
            }
        }
        toit(monde, c, r, n, m, 6, Blocks.DARK_OAK_STAIRS, Blocks.DARK_OAK_SLAB, Blocks.STONE_BRICKS, 0.14F, hasard);
        // Portail ouvert, encadré de feux bleus.
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y < (x == 0 ? 4 : 3); y++) {
                Quetes.poser(monde, c, r, x, y, -m, Blocks.AIR.defaultBlockState());
            }
            for (int z = -5; z <= 5; z++) {
                Quetes.poser(monde, c, r, x, 0, z, x == 0 ? Blocks.RED_CARPET.defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        }
        for (int x : new int[] {-2, 2}) {
            Quetes.poser(monde, c, r, x, 0, -m - 1, Blocks.STONE_BRICK_WALL.defaultBlockState());
            Quetes.poser(monde, c, r, x, 1, -m - 1, Blocks.SOUL_LANTERN.defaultBlockState());
        }
        for (int z = -4; z <= 0; z += 2) {
            for (int x : new int[] {-3, -2, 2, 3}) {
                if (hasard.nextInt(5) > 0) {
                    Quetes.poser(monde, c, r, x, 0, z, Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH));
                }
            }
        }
        for (int[] l : new int[][] {{-3, -3}, {3, -3}, {-3, 3}, {3, 3}}) {
            for (int y = 7; y >= 5; y--) {
                Quetes.poser(monde, c, r, l[0], y, l[1], Blocks.CHAIN.defaultBlockState());
            }
            Quetes.poser(monde, c, r, l[0], 4, l[1], Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
        }
        // Clocheton au-dessus du portail.
        for (int y = 12; y <= 15; y++) {
            for (int x = -1; x <= 1; x++) {
                for (int z = -m; z <= -m + 2; z++) {
                    boolean angle = x != 0 && z != -m + 1;
                    if (y == 12 || angle) {
                        Quetes.poser(monde, c, r, x, y, z, brique(hasard));
                    }
                    if (y == 15) {
                        Quetes.poser(monde, c, r, x, 16, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
                    }
                }
            }
        }
        Quetes.poser(monde, c, r, 0, 17, -m + 1, Blocks.STONE_BRICK_WALL.defaultBlockState());
        Quetes.poser(monde, c, r, 0, 18, -m + 1, Blocks.LIGHTNING_ROD.defaultBlockState());
        Quetes.poser(monde, c, r, 0, 0, 2, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        Quetes.poser(monde, c, r, 0, 1, 2, cle(Histoire.CLOCHE));
        relier(monde, c, m, 5);
    }

    private static Block couche(int coup) {
        return switch (coup) {
            case 0 -> Blocks.WHITE_STAINED_GLASS;
            case 1 -> Blocks.CYAN_STAINED_GLASS;
            default -> Blocks.LIGHT_BLUE_STAINED_GLASS;
        };
    }

    /** Le verre teinté tient lieu de glace : il ne fond pas à la lumière des torches. */
    private static void glacer(ServerLevel monde, BlockPos c, Rotation r) {
        int z = 5;
        for (int y = 0; y < 4; y++) {
            Quetes.poser(monde, c, r, 0, y, z, y < 3 ? couche(2).defaultBlockState() : couche(0).defaultBlockState());
            for (int[] d : new int[][] {{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
                if (y < 3) {
                    Quetes.poser(monde, c, r, d[0], y, z + d[1], couche(y == 0 || y == 1 && d[0] != 0 ? 1 : 0).defaultBlockState());
                }
            }
        }
        for (int[] d : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            Quetes.poser(monde, c, r, d[0], 0, z + d[1], couche(0).defaultBlockState());
        }
        BlockPos place = c.offset(new BlockPos(0, 0, z).rotate(r));
        facteurs(monde, place).forEach(Villager::discard);
        Villager facteur = facteur(monde, place);
        if (facteur != null) {
            float lacet = r.rotate(Direction.NORTH).toYRot();
            facteur.moveTo(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, lacet, 0);
            facteur.setYHeadRot(lacet);
            facteur.setYBodyRot(lacet);
            facteur.setNoAi(true);
            facteur.setInvulnerable(true);
            monde.addFreshEntity(facteur);
        }
    }

    private static Villager facteur(ServerLevel monde, BlockPos pos) {
        Villager facteur = EntityType.VILLAGER.create(monde);
        if (facteur != null) {
            facteur.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 180, 0);
            facteur.setVillagerData(new VillagerData(VillagerType.SNOW, VillagerProfession.CARTOGRAPHER, 5));
            facteur.setVillagerXp(250);
            facteur.setCustomName(Component.literal(FACTEUR));
            facteur.setPersistenceRequired();
        }
        return facteur;
    }
}
