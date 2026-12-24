package fr.guetteur;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record PeurPayload(int peur, boolean brume) implements CustomPacketPayload {
    public static final Type<PeurPayload> TYPE = new Type<>(Guetteur.id("peur"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PeurPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, PeurPayload::peur,
                    ByteBufCodecs.BOOL, PeurPayload::brume, PeurPayload::new);

    @Override
    public Type<PeurPayload> type() {
        return TYPE;
    }
}
