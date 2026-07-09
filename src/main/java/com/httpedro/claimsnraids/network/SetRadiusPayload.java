package com.httpedro.claimsnraids.network;

import com.httpedro.claimsnraids.ClaimsNRaids;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client -> server request to change a Chunk Cupboard's claim radius. */
public record SetRadiusPayload(BlockPos pos, int radius) implements CustomPacketPayload {
    public static final Type<SetRadiusPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ClaimsNRaids.MODID, "set_radius"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetRadiusPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, SetRadiusPayload::pos,
            ByteBufCodecs.VAR_INT, SetRadiusPayload::radius,
            SetRadiusPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
