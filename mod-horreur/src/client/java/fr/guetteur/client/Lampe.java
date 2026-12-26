package fr.guetteur.client;

import com.mojang.blaze3d.systems.RenderSystem;
import fr.guetteur.Guetteur;
import fr.guetteur.LampeItem;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Faisceau des lampes torches. La lumière vient de blocs lumineux invisibles posés le long du regard, seulement chez le client :
 * le serveur les ignore, rien n'est jamais enregistré dans le monde.
 */
final class Lampe {
    private static final ResourceLocation HALO = Guetteur.id("textures/gui/halo.png");
    private static final double PORTEE = 26;
    private static final double PAS = 5;

    private static final Map<BlockPos, Integer> POSEES = new HashMap<>();
    private static ClientLevel monde;
    /** Intensité de la lampe du joueur, de 0 à 1. */
    private static float force;
    private static float forceAvant;

    private Lampe() {
    }

    static float force() {
        return force;
    }

    static void tick(Minecraft client) {
        if (client.level != monde) {
            // Les anciens blocs ont disparu avec l'ancien monde.
            POSEES.clear();
            monde = client.level;
            force = 0;
        }
        forceAvant = force;
        if (monde == null || client.player == null) {
            return;
        }
        force = Mth.approach(force, LampeItem.eclaire(client.player) ? 1 : 0, 0.34F);
        if (client.player.tickCount % 2 != 0) {
            return;
        }
        Map<BlockPos, Integer> voulues = new HashMap<>();
        for (Player joueur : monde.players()) {
            if (joueur.isAlive() && joueur.distanceToSqr(client.player) < 48 * 48 && LampeItem.eclaire(joueur)) {
                eclairer(joueur, voulues);
            }
        }
        for (Iterator<BlockPos> i = POSEES.keySet().iterator(); i.hasNext(); ) {
            BlockPos pos = i.next();
            if (!voulues.containsKey(pos)) {
                if (monde.getBlockState(pos).is(Blocks.LIGHT)) {
                    monde.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
                i.remove();
            }
        }
        voulues.forEach((pos, niveau) -> {
            boolean notre = POSEES.containsKey(pos) && monde.getBlockState(pos).is(Blocks.LIGHT);
            if (notre ? !niveau.equals(POSEES.get(pos)) : monde.getBlockState(pos).isAir()) {
                monde.setBlock(pos, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, niveau), Block.UPDATE_CLIENTS);
                POSEES.put(pos, niveau);
            }
        });
    }

    private static void eclairer(Player joueur, Map<BlockPos, Integer> voulues) {
        Vec3 oeil = joueur.getEyePosition();
        Vec3 regard = joueur.getViewVector(1F);
        HitResult impact = monde.clip(new ClipContext(oeil, oeil.add(regard.scale(PORTEE)), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, joueur));
        double fin = Math.max(0, impact.getLocation().distanceTo(oeil) - 0.4);
        for (double d = Math.min(3, fin); d < fin; d += PAS) {
            poser(voulues, oeil.add(regard.scale(d)), 11);
        }
        poser(voulues, oeil.add(regard.scale(fin)), impact.getType() == HitResult.Type.MISS ? 11 : 15);
    }

    private static void poser(Map<BlockPos, Integer> voulues, Vec3 lieu, int niveau) {
        BlockPos pos = BlockPos.containing(lieu);
        // Un point enfoui dans la neige éclaire depuis la case du dessus.
        if (!monde.getBlockState(pos).isAir() && !POSEES.containsKey(pos)) {
            pos = pos.above();
        }
        if (monde.getBlockState(pos).isAir() || POSEES.containsKey(pos)) {
            voulues.merge(pos, niveau, Math::max);
        }
    }

    /** Le cercle de lumière au milieu de l'écran. */
    static void dessiner(GuiGraphics g, float delta) {
        float f = Mth.lerp(delta, forceAvant, force);
        if (f <= 0 || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            return;
        }
        int cote = (int) (g.guiHeight() * 1.15F);
        RenderSystem.enableBlend();
        g.setColor(1, 1, 1, f * (1 - Brouillard.force()));
        g.blit(HALO, (g.guiWidth() - cote) / 2, (g.guiHeight() - cote) / 2, cote, cote, 0, 0, 256, 256, 256, 256);
        g.setColor(1, 1, 1, 1);
    }
}
