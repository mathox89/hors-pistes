package fr.guetteur;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Ce que la carte affiche : le chapitre (-1 : histoire désactivée), quoi faire, comment, et l'endroit où aller s'il y en a un. {@code rituel} : la dernière nuit est en cours. */
public record ObjectifPayload(int chapitre, Component objectif, Component conseil, Optional<BlockPos> cible,
        boolean rituel) implements CustomPacketPayload {
    public static final Type<ObjectifPayload> TYPE = new Type<>(Guetteur.id("objectif"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ObjectifPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.INT, ObjectifPayload::chapitre,
            ComponentSerialization.TRUSTED_STREAM_CODEC, ObjectifPayload::objectif,
            ComponentSerialization.TRUSTED_STREAM_CODEC, ObjectifPayload::conseil,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), ObjectifPayload::cible,
            ByteBufCodecs.BOOL, ObjectifPayload::rituel, ObjectifPayload::new);

    @Override
    public Type<ObjectifPayload> type() {
        return TYPE;
    }
}
