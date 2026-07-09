package com.httpedro.claimsnraids.network;

import com.httpedro.claimsnraids.ClaimsNRaids;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> server request to clear a Chunk Cupboard's allowed-player list. */
public record DisallowEveryonePayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<DisallowEveryonePayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ClaimsNRaids.MODID, "disallow_everyone"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DisallowEveryonePayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, DisallowEveryonePayload::pos,
            DisallowEveryonePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
