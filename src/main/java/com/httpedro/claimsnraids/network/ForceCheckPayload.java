package com.httpedro.claimsnraids.network;

import com.httpedro.claimsnraids.ClaimsNRaids;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> server request to run a Chunk Cupboard's upkeep check immediately. */
public record ForceCheckPayload(BlockPos pos) implements CustomPacketPayload {
    public static final Type<ForceCheckPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ClaimsNRaids.MODID, "force_check"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ForceCheckPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, ForceCheckPayload::pos,
            ForceCheckPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
