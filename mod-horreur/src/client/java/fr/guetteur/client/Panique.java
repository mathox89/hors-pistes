package fr.guetteur.client;

import fr.guetteur.Guetteur;
import fr.guetteur.PaniquePayload;
import fr.guetteur.RodeurEntity;
import fr.guetteur.Sons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;

/** La crise de panique vue par le joueur : l'image tremble, le souffle s'emballe et de faux monstres le cernent. */
public final class Panique {
    private static final int ENTRE_DEUX = 28;
    private static final int DUREE_VISION = 75;
    private static final double TROP_PRES = 4.5;
    /** Hors des numéros que le serveur distribue : ces êtres n'existent que chez ce joueur. */
    private static final int PREMIER_ID = -77_000;

    private static final List<RodeurEntity> VISIONS = new ArrayList<>();
    private static int duree;
    private static int reste;
    private static int numero;
    private static boolean noel;
    private static SoundInstance souffle;

    private Panique() {
    }

    static void recevoir(PaniquePayload payload) {
        arreter();
        if (payload.duree() > 0) {
            duree = payload.duree();
            reste = duree;
            noel = payload.noel();
            souffle = new SimpleSoundInstance(Sons.PANIQUE.getLocation(), SoundSource.PLAYERS, 1, 1, SoundInstance.createUnseededRandom(),
                    false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true);
            Minecraft.getInstance().getSoundManager().play(souffle);
        }
    }

    static void arreter() {
        reste = 0;
        VISIONS.forEach(Panique::dissiper);
        VISIONS.clear();
        if (souffle != null) {
            Minecraft.getInstance().getSoundManager().stop(souffle);
            souffle = null;
        }
    }

    /** Un faux monstre se voit même dans le noir. */
    static boolean vision(net.minecraft.world.entity.Entity entite) {
        return entite.getId() <= PREMIER_ID;
    }

    static boolean active() {
        return reste > 0;
    }

    static void tick(Minecraft client) {
        if (reste <= 0) {
            return;
        }
        if (client.level == null || client.player == null || !client.player.isAlive() || --reste <= 0) {
            arreter();
            return;
        }
        VISIONS.removeIf(v -> {
            boolean finie = v.isRemoved() || v.tickCount > DUREE_VISION || v.distanceTo(client.player) < TROP_PRES;
            if (finie) {
                dissiper(v);
            } else {
                regarder(v, client);
            }
            return finie;
        });
        if ((duree - reste) % ENTRE_DEUX == 10) {
            apparaitre(client);
        }
    }

    private static void regarder(RodeurEntity v, Minecraft client) {
        float cap = (float) Math.toDegrees(Math.atan2(client.player.getZ() - v.getZ(), client.player.getX() - v.getX())) - 90;
        v.setYRot(cap);
        v.yRotO = cap;
        v.yBodyRot = cap;
        v.yBodyRotO = cap;
        v.yHeadRot = cap;
        v.yHeadRotO = cap;
    }

    /** Un monstre se dresse au bord du champ de vision. */
    private static void apparaitre(Minecraft client) {
        RandomSource hasard = client.level.random;
        List<EntityType<? extends RodeurEntity>> types = noel
                ? List.of(Guetteur.ENTITE, Guetteur.KRAMPUS, Guetteur.LUTIN_HORREUR, Guetteur.MERE_NOEL_HORREUR) : List.of(Guetteur.ENTITE);
        for (int essai = 0; essai < 40; essai++) {
            double angle = Math.toRadians(client.player.getYRot() + 90 + (hasard.nextDouble() - 0.5) * 66);
            double distance = 7 + hasard.nextDouble() * 4;
            BlockPos colonne = BlockPos.containing(client.player.getX() + Math.cos(angle) * distance, client.player.getY() + 3, client.player.getZ() + Math.sin(angle) * distance);
            for (int dy = 0; dy < 7; dy++) {
                BlockPos pos = colonne.below(dy);
                BlockPos sol = pos.below();
                if (!client.level.getBlockState(sol).isFaceSturdy(client.level, sol, Direction.UP)) {
                    continue;
                }
                RodeurEntity vision = types.get(numero % types.size()).create(client.level);
                if (vision == null) {
                    return;
                }
                double neige = Math.max(0, client.level.getBlockState(pos).getCollisionShape(client.level, pos).max(Direction.Axis.Y));
                vision.moveTo(pos.getX() + 0.5, pos.getY() + (neige < 1 ? neige : 0), pos.getZ() + 0.5, 0, 0);
                if (!client.level.noCollision(vision) || !client.player.hasLineOfSight(vision)) {
                    continue;
                }
                regarder(vision, client);
                vision.setId(PREMIER_ID - numero++);
                vision.setSilent(true);
                client.level.addEntity(vision);
                VISIONS.add(vision);
                client.level.playLocalSound(vision.getX(), vision.getY(), vision.getZ(), SoundEvents.WARDEN_NEARBY_CLOSEST, SoundSource.HOSTILE, 1, 0.7F, false);
                return;
            }
        }
    }

    private static void dissiper(RodeurEntity v) {
        if (v.isRemoved() || !v.level().isClientSide) {
            return;
        }
        RandomSource hasard = v.getRandom();
        for (int i = 0; i < 30; i++) {
            v.level().addParticle(ParticleTypes.LARGE_SMOKE, v.getRandomX(0.8), v.getY() + hasard.nextDouble() * v.getBbHeight(), v.getRandomZ(0.8), 0, 0.03, 0);
        }
        v.discard();
    }

    /** Montée en une seconde, retombée en une seconde. */
    private static float force(float delta) {
        float passe = duree - reste + delta;
        return reste <= 0 ? 0 : Mth.clamp(Math.min(passe / 20, (reste - delta) / 20), 0, 1);
    }

    /** Écart de la caméra, en degrés. */
    public static float tangage(float delta) {
        float t = duree - reste + delta;
        return force(delta) * (Mth.sin(t * 0.9F) * 0.9F + Mth.sin(t * 2.3F) * 0.45F);
    }

    public static float lacet(float delta) {
        float t = duree - reste + delta;
        return force(delta) * (Mth.sin(t * 0.7F + 1) * 1.1F + Mth.sin(t * 2.9F) * 0.4F);
    }

    static void dessiner(GuiGraphics g, float delta) {
        float force = force(delta);
        if (force <= 0) {
            return;
        }
        float t = duree - reste + delta;
        int largeur = g.guiWidth();
        int hauteur = g.guiHeight();
        // Un voile rouge bat au rythme du cœur, plus dense sur les bords.
        float battement = 0.55F + 0.45F * Mth.sin(t * 0.63F);
        int bord = (int) (force * battement * 80) << 24 | 0x8A0808;
        g.fillGradient(0, 0, largeur, hauteur / 3, bord, 0x008A0808);
        g.fillGradient(0, hauteur * 2 / 3, largeur, hauteur, 0x008A0808, bord);
        g.fill(0, 0, largeur, hauteur, (int) (force * battement * 14) << 24 | 0x8A0808);
        float texte = Mth.clamp(Math.min(t / 6, (70 - t) / 15), 0, 1);
        if (texte > 0.05F) {
            var police = Minecraft.getInstance().font;
            int alpha = (int) (texte * 255) << 24;
            g.pose().pushPose();
            g.pose().translate(largeur / 2F + Mth.sin(t * 2.7F) * 1.2F, hauteur * 0.2F, 0);
            g.pose().scale(2.5F, 2.5F, 1);
            g.drawCenteredString(police, Component.translatable("panique.guetteur.titre"), 0, 0, alpha | 0xE02018);
            g.pose().popPose();
            g.drawCenteredString(police, Component.translatable("panique.guetteur.conseil"), largeur / 2, (int) (hauteur * 0.2F) + 28, alpha | 0xF4E6D0);
        }
    }
}
