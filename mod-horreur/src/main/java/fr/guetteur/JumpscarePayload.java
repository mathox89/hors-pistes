package fr.guetteur;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** @param visage 0 : Guetteur, 1 : père Noël, 2 : Krampus, 3 : lutin, 4 : mère Noël, 5 : la Noyée
 * @param bref une simple apparition, quand un monstre arrive : elle ne cache pas l'écran */
public record JumpscarePayload(int visage, boolean bref) implements CustomPacketPayload {
    public static final Type<JumpscarePayload> TYPE = new Type<>(Guetteur.id("jumpscare"));
    public static final StreamCodec<RegistryFriendlyByteBuf, JumpscarePayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, JumpscarePayload::visage,
                    ByteBufCodecs.BOOL, JumpscarePayload::bref, JumpscarePayload::new);

    @Override
    public Type<JumpscarePayload> type() {
        return TYPE;
    }
}
