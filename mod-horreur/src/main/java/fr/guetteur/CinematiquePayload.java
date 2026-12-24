package fr.guetteur;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Demande au client de jouer la cinématique d'introduction. */
public record CinematiquePayload() implements CustomPacketPayload {
    public static final Type<CinematiquePayload> TYPE = new Type<>(Guetteur.id("cinematique"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CinematiquePayload> CODEC = StreamCodec.unit(new CinematiquePayload());

    @Override
    public Type<CinematiquePayload> type() {
        return TYPE;
    }
}
