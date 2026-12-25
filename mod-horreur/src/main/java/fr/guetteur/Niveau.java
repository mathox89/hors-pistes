package fr.guetteur;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

/** Difficulté du mod, choisie au début de la partie. Celle du jeu n'y change rien. */
public enum Niveau {
    FACILE(0.6F, 1.5F, 1.8F, 2, 0.6F),
    NORMAL(1, 1, 1, 1, 1),
    CAUCHEMAR(1.5F, 0.75F, 0.55F, 0.6F, 1.5F);

    /** Multiplie les coups des monstres. */
    final float force;
    /** Multiplie les coups qu'ils reçoivent. */
    final float fragilite;
    /** Multiplie l'attente entre deux apparitions. */
    final float rarete;
    /** Multiplie l'attente entre deux jumpscares d'un même monstre. */
    final float repit;
    /** Points de peur gagnés par seconde dans le noir. */
    final float peur;

    Niveau(float force, float fragilite, float rarete, float repit, float peur) {
        this.force = force;
        this.fragilite = fragilite;
        this.rarete = rarete;
        this.repit = repit;
        this.peur = peur;
    }

    public static Niveau numero(int n) {
        return values()[Mth.clamp(n, 0, values().length - 1)];
    }

    static Niveau de(Level monde) {
        return numero(monde.getGameRules().getInt(Guetteur.NIVEAU));
    }

    public String cle() {
        return "niveau.guetteur." + ordinal();
    }

    /** L'hôte de la partie, ou un opérateur sur un serveur. */
    static boolean peutChoisir(ServerPlayer joueur) {
        return joueur.hasPermissions(2) || joueur.server.isSingleplayerOwner(joueur.getGameProfile());
    }

    static void choisir(ServerPlayer joueur, Niveau niveau) {
        joueur.serverLevel().getGameRules().getRule(Guetteur.NIVEAU).set(niveau.ordinal(), joueur.server);
        joueur.server.overworld().setAttached(Guetteur.NIVEAU_CHOISI, true);
    }

    /** Vers le client : ouvre l'écran du choix. Vers le serveur : le choix fait. */
    public record Choix(int niveau) implements CustomPacketPayload {
        public static final Type<Choix> TYPE = new Type<>(Guetteur.id("niveau"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Choix> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Choix::niveau, Choix::new);

        @Override
        public Type<Choix> type() {
            return TYPE;
        }
    }
}
