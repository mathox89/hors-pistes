package fr.guetteur;

import java.util.List;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Le géant vaincu, le village revit : des familles s'installent dans le quartier haut, l'école rouvre et les monstres n'y viennent plus. */
final class Renouveau {
    /** Marque les villageois du quartier haut. */
    private static final String HABITANT = "guetteur_quartier";
    /** Les enfants et leur maîtresse. */
    private static final String ELEVE = "guetteur_eleve";
    private static final BlockPos CLASSE = new BlockPos(34, 219, -112);
    private static final int PHRASES = 6;
    /** Le village, ses deux quartiers et le cimetière. */
    private static final double RAYON_PAISIBLE = 135;
    private static final BlockPos PLACE = new BlockPos(34, 219, -93);
    private static final AABB QUARTIER = new AABB(4, 216, -126, 64, 240, -64);
    /** L'école, murs compris. */
    private static final BlockPos ECOLE_BAS = new BlockPos(26, 218, -120);
    private static final BlockPos ECOLE_HAUT = new BlockPos(42, 226, -105);
    /** Secondes entre deux airs de fête. */
    private static final int AIR = 34;

    /** @param x, z où il apparaît ; @param metier null pour un enfant */
    private record Habitant(String nom, int x, int z, VillagerProfession metier) {
    }

    private static final List<Habitant> HABITANTS = List.of(
            new Habitant("Jeanne", 33, -115, VillagerProfession.LIBRARIAN),
            new Habitant("Paul", 34, -108, null),
            new Habitant("Rose", 34, -110, null),
            new Habitant("Émile", 34, -112, null),
            new Habitant("Colette", 34, -109, null),
            new Habitant("Gustave", 30, -90, VillagerProfession.BUTCHER),
            new Habitant("Lucie", 38, -90, VillagerProfession.FARMER),
            new Habitant("Henri", 38, -96, VillagerProfession.TOOLSMITH),
            new Habitant("Odette", 30, -96, VillagerProfession.SHEPHERD));

    private Renouveau() {
    }

    static void initialiser() {
        UseEntityCallback.EVENT.register((joueur, monde, main, entite, impact) -> {
            if (!monde.isClientSide && main == InteractionHand.MAIN_HAND && !joueur.isSpectator() && impact == null
                    && entite instanceof Villager v && v.getTags().contains(HABITANT)) {
                String cle = "renouveau.guetteur." + (v.isBaby() ? "enfant." : "adulte.") + v.getRandom().nextInt(PHRASES);
                joueur.displayClientMessage(Component.empty().append(v.getDisplayName().copy().withStyle(ChatFormatting.GOLD))
                        .append(" : ").append(Component.translatable(cle, joueur.getName())), false);
            }
            return InteractionResult.PASS;
        });
    }

    private static boolean libre(ServerLevel monde) {
        return monde.getAttachedOrElse(Guetteur.VILLAGE_LIBRE, false);
    }

    /** Ici, plus rien ne peut arriver à ce joueur : il a vaincu le géant et il est chez lui. */
    static boolean paisible(ServerPlayer joueur) {
        ServerLevel monde = joueur.serverLevel();
        return monde.dimension() == Level.OVERWORLD && joueur.getAttachedOrElse(Guetteur.SOMMET_FINI, false) && libre(monde)
                && Math.hypot(joueur.getX(), joueur.getZ()) < RAYON_PAISIBLE && joueur.getY() > 190 && Histoire.attendue(joueur) == null;
    }

    static void chaqueSeconde(ServerLevel monde, ServerPlayer joueur) {
        if (monde.dimension() != Level.OVERWORLD || !joueur.blockPosition().closerThan(PLACE, 60)) {
            return;
        }
        if (!libre(monde)) {
            // Partie terminée avant que le village sache revivre.
            if (joueur.getAttachedOrElse(Guetteur.SOMMET_FINI, false)) {
                eveiller(monde);
            }
            return;
        }
        // Une seule fois par seconde de jeu, même à plusieurs sur la place.
        if (monde.players().stream().filter(j -> j.isAlive() && j.blockPosition().closerThan(PLACE, 60)).findFirst().orElse(null) != joueur) {
            return;
        }
        // Les zombies et autres monstres du jeu ne passent plus les barrières du quartier.
        for (Monster m : monde.getEntitiesOfClass(Monster.class, QUARTIER, m -> !(m instanceof RodeurEntity) && !m.hasCustomName())) {
            monde.sendParticles(ParticleTypes.SNOWFLAKE, m.getX(), m.getY() + 1, m.getZ(), 30, 0.3, 0.7, 0.3, 0.03);
            m.discard();
        }
        long heure = monde.getDayTime() % 24000;
        for (Villager v : monde.getEntitiesOfClass(Villager.class, new AABB(PLACE).inflate(60), v -> v.isAlive() && v.getTags().contains(HABITANT))) {
            guider(v, heure);
        }
        if (heure < 15000 && monde.getGameTime() / 20 % AIR == 0) {
            monde.playSound(null, PLACE, Sons.FETE, SoundSource.RECORDS, 2F, 1F);
        }
        // Le soir, un feu d'artifice.
        if (heure > 12600 && heure < 13800 && monde.getRandom().nextInt(3) == 0) {
            // Assez haut pour ne blesser personne, assez près pour percer la brume.
            Finale.feuArtifice(monde, new Vec3(34, 227, -84));
        }
    }

    /** Pour la caméra : la maîtresse au tableau et les enfants devant elle, immobiles le temps du plan. */
    static void poserEnClasse(ServerLevel monde, boolean pose) {
        double[][] places = {{32.7, -112.5}, {35.4, -111.8}, {33.6, -114}, {36.2, -113.6}};
        int n = 0;
        for (Villager v : monde.getEntitiesOfClass(Villager.class, new AABB(PLACE).inflate(60), v -> v.isAlive() && v.getTags().contains(ELEVE))) {
            v.setNoAi(pose);
            if (pose) {
                double[] place = v.isBaby() ? places[n++ % places.length] : new double[] {33.2, -116.4};
                float lacet = v.isBaby() ? 180 : -20;
                v.moveTo(place[0], PLACE.getY(), place[1], lacet, 0);
                v.setYHeadRot(lacet);
                v.setYBodyRot(lacet);
            }
        }
    }

    /** Le matin à l'école, puis sur la place : personne ne s'éloigne. */
    private static void guider(Villager v, long heure) {
        if (Epilogue.enScene()) {
            return;
        }
        // Au cas où la partie se serait arrêtée pendant la scène.
        v.setNoAi(false);
        boolean classe = v.getTags().contains(ELEVE) && heure < 6000;
        // Chacun a son coin de la place, autour de la fontaine.
        double angle = v.getUUID().getLeastSignificantBits() % 360 * Math.PI / 180;
        BlockPos centre = classe ? CLASSE : PLACE.offset((int) Math.round(Math.cos(angle) * 6), 0, (int) Math.round(Math.sin(angle) * 6));
        double loin = Math.sqrt(v.blockPosition().distSqr(centre));
        // Un enfant coincé derrière l'école y rentre quand personne ne regarde.
        if (loin > 24 || classe && loin > 8.5 && !v.level().hasNearbyAlivePlayer(v.getX(), v.getY(), v.getZ(), 10)) {
            v.teleportTo(centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5);
        } else if (loin > (classe ? 6 : 8)) {
            v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(centre, 0.6F, 2));
        }
    }

    static void eveiller(ServerLevel monde) {
        if (libre(monde) || !Sommet.bati(monde)) {
            return;
        }
        monde.setAttached(Guetteur.VILLAGE_LIBRE, true);
        rouvrirEcole(monde);
        decorerPlace(monde);
        for (Habitant h : HABITANTS) {
            installer(monde, h);
        }
    }

    private static void rouvrirEcole(ServerLevel monde) {
        for (BlockPos pos : BlockPos.betweenClosed(ECOLE_BAS, ECOLE_HAUT)) {
            BlockState etat = monde.getBlockState(pos);
            boolean dedans = pos.getX() > 27 && pos.getX() < 41 && pos.getZ() < -106 && pos.getZ() > -119;
            if (etat.is(Blocks.COBWEB) || dedans && etat.is(Blocks.SNOW)) {
                monde.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            } else if (etat.is(Blocks.SOUL_LANTERN)) {
                monde.setBlock(pos, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, etat.getValue(LanternBlock.HANGING)), Block.UPDATE_ALL);
            } else if (etat.is(Blocks.CANDLE)) {
                monde.setBlock(pos, etat.setValue(BlockStateProperties.LIT, true), Block.UPDATE_ALL);
            } else if (etat.is(Blocks.SKELETON_SKULL)) {
                monde.setBlock(pos, Quetes.cadeau().defaultBlockState(), Block.UPDATE_ALL);
            } else if (monde.getBlockEntity(pos) instanceof SignBlockEntity panneau) {
                recrire(panneau);
            }
        }
        for (int z : new int[] {-109, -113, -117}) {
            suspendre(monde, new BlockPos(31, 222, z));
            suspendre(monde, new BlockPos(37, 222, z));
        }
        // Celles du dehors, sous le toit et de part et d'autre de la porte
        suspendre(monde, new BlockPos(33, 220, -105));
        suspendre(monde, new BlockPos(35, 220, -105));
        for (int z = -107; z > -119; z -= 3) {
            suspendre(monde, new BlockPos(26, 222, z));
            suspendre(monde, new BlockPos(42, 222, z));
        }
        for (BlockPos vitre : new BlockPos[] {new BlockPos(27, 221, -112), new BlockPos(41, 221, -112), new BlockPos(31, 220, -106), new BlockPos(37, 220, -106)}) {
            if (monde.isEmptyBlock(vitre)) {
                monde.setBlock(vitre, Block.updateFromNeighbourShapes(Blocks.GLASS_PANE.defaultBlockState(), monde, vitre), Block.UPDATE_ALL);
            }
        }
    }

    private static void suspendre(ServerLevel monde, BlockPos pos) {
        BlockState lampe = Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        if (monde.isEmptyBlock(pos) && lampe.canSurvive(monde, pos)) {
            monde.setBlock(pos, lampe, Block.UPDATE_ALL);
        }
    }

    /** Le tableau et les dessins ne racontent plus la même chose. */
    private static void recrire(SignBlockEntity panneau) {
        if (!(panneau.getFrontText().getMessage(0, false).getContents() instanceof TranslatableContents t) || !t.getKey().startsWith("panneau.montagne_noel.")) {
            return;
        }
        String cle = t.getKey().replace("panneau.montagne_noel.", "panneau.guetteur.");
        cle = cle.substring(0, cle.lastIndexOf('.') + 1);
        if (cle.contains(".ecole.")) {
            return;
        }
        SignText texte = panneau.getFrontText();
        for (int i = 0; i < 4; i++) {
            texte = texte.setMessage(i, Component.translatable(cle + i));
        }
        panneau.setText(texte, true);
    }

    /** Un grand feu, des bancs, des cadeaux, et une cloche qui rassemble tout le monde. */
    private static void decorerPlace(ServerLevel monde) {
        // À l'écart du chemin : personne ne doit marcher dedans en arrivant.
        BlockPos feu = PLACE.offset(-6, 0, 0);
        poser(monde, feu, Blocks.CAMPFIRE.defaultBlockState());
        for (int cote = -1; cote <= 1; cote += 2) {
            for (int dx = -1; dx <= 1; dx++) {
                poser(monde, feu.offset(dx, 0, 3 * cote), Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
            }
            poser(monde, PLACE.offset(4 * cote, 0, 6), Decorations.BLOCS.get("pile_cadeaux").defaultBlockState());
            poser(monde, PLACE.offset(4 * cote, 0, -6), Decorations.BLOCS.get("petit_sapin").defaultBlockState());
        }
        poser(monde, PLACE.offset(4, 0, -1), Blocks.BELL.defaultBlockState());
    }

    private static void poser(ServerLevel monde, BlockPos pos, BlockState etat) {
        if (monde.getBlockState(pos).canBeReplaced()) {
            monde.setBlock(pos, etat, Block.UPDATE_ALL);
        }
    }

    private static void installer(ServerLevel monde, Habitant h) {
        Villager v = EntityType.VILLAGER.create(monde);
        if (v == null) {
            return;
        }
        v.moveTo(h.x + 0.5, PLACE.getY(), h.z + 0.5, 180, 0);
        v.setVillagerData(new VillagerData(VillagerType.SNOW, h.metier == null ? VillagerProfession.NONE : h.metier, h.metier == null ? 1 : 3));
        if (h.metier == null) {
            v.setAge(-10_000_000);
        } else {
            // De l'expérience, pour qu'il garde son métier sans son établi.
            v.setVillagerXp(70);
        }
        v.setCustomName(Component.literal(h.nom));
        v.setPersistenceRequired();
        v.setInvulnerable(true);
        v.addTag(HABITANT);
        if (ECOLE_BAS.getZ() < h.z && h.z < ECOLE_HAUT.getZ()) {
            v.addTag(ELEVE);
        }
        monde.addFreshEntity(v);
    }
}
