package fr.guetteur;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record JumpscarePayload() implements CustomPacketPayload {
    public static final Type<JumpscarePayload> TYPE = new Type<>(Guetteur.id("jumpscare"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JumpscarePayload> CODEC = StreamCodec.unit(new JumpscarePayload());

    @Override
    public Type<JumpscarePayload> type() {
        return TYPE;
    }
}
