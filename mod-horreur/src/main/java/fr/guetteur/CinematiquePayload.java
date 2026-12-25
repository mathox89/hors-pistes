package fr.guetteur;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Demande au client de jouer une cinématique : {@link #DEBUT}, ou la fin selon le sort d'Élias. */
public record CinematiquePayload(int film) implements CustomPacketPayload {
    public static final int DEBUT = 0;
    public static final int FIN_PARDON = 1;
    public static final int FIN_OMBRE = 2;
    /** La mort du géant, filmée dans le monde : voir {@link Epilogue}. */
    public static final int FIN_GEANT = 3;
    public static final Type<CinematiquePayload> TYPE = new Type<>(Guetteur.id("cinematique"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CinematiquePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CinematiquePayload::film, CinematiquePayload::new);

    @Override
    public Type<CinematiquePayload> type() {
        return TYPE;
    }
}
