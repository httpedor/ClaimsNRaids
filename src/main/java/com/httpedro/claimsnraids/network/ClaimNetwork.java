package com.httpedro.claimsnraids.network;

import com.httpedro.claimsnraids.ClaimsNRaids;
import com.httpedro.claimsnraids.block.entity.ChunkCupboardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = ClaimsNRaids.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class ClaimNetwork {
    /** Maximum distance (squared) a player may be from a cupboard to control it. */
    private static final double MAX_REACH_SQR = 64.0;

    private ClaimNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(SetRadiusPayload.TYPE, SetRadiusPayload.STREAM_CODEC, ClaimNetwork::onSetRadius);
        registrar.playToServer(DisallowEveryonePayload.TYPE, DisallowEveryonePayload.STREAM_CODEC, ClaimNetwork::onDisallowEveryone);
        registrar.playToServer(ForceCheckPayload.TYPE, ForceCheckPayload.STREAM_CODEC, ClaimNetwork::onForceCheck);
    }

    private static void onSetRadius(SetRadiusPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> withCupboard(context.player(), payload.pos(),
                cupboard -> cupboard.setRadius(payload.radius())));
    }

    private static void onDisallowEveryone(DisallowEveryonePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> withCupboard(context.player(), payload.pos(),
                ChunkCupboardBlockEntity::disallowEveryone));
    }

    private static void onForceCheck(ForceCheckPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> withCupboard(context.player(), payload.pos(),
                ChunkCupboardBlockEntity::forceUpkeepCheck));
    }

    private static void withCupboard(Player player, BlockPos pos, java.util.function.Consumer<ChunkCupboardBlockEntity> action) {
        if (player == null) return;
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > MAX_REACH_SQR) return;
        if (player.level().getBlockEntity(pos) instanceof ChunkCupboardBlockEntity cupboard && cupboard.hasAccess(player)) {
            action.accept(cupboard);
        }
    }
}
