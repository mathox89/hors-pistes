package fr.guetteur;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Crise de panique : sa durée en ticks, 0 pour l'arrêter. {@code noel} : les créatures de Noël peuvent hanter le joueur. */
public record PaniquePayload(int duree, boolean noel) implements CustomPacketPayload {
    public static final Type<PaniquePayload> TYPE = new Type<>(Guetteur.id("panique"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PaniquePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PaniquePayload::duree,
            ByteBufCodecs.BOOL, PaniquePayload::noel, PaniquePayload::new);

    @Override
    public Type<PaniquePayload> type() {
        return TYPE;
    }
}
