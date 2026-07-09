package com.httpedro.claimsnraids.event;

import com.httpedro.claimsnraids.ClaimsNRaids;
import com.httpedro.claimsnraids.Config;
import com.httpedro.claimsnraids.claim.ClaimProtection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;

import java.util.UUID;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Enforces claim protection: cancels block breaking, placing and interaction inside a valid claim
 * for players who are not the owner or on the allowed list. Each rule is individually configurable.
 */
@EventBusSubscriber(modid = ClaimsNRaids.MODID)
public final class ClaimEvents {
    private ClaimEvents() {
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!Config.disallowBlockBreak) return;
        if (isProtectedFrom(event.getLevel(), event.getPos(), event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!Config.disallowBlockPlace) return;
        if (event.getEntity() instanceof Player player
                && isProtectedFrom(event.getLevel(), event.getPos(), player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!Config.disallowBlockInteract) return;
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        // Interacting with a Chunk Cupboard is always allowed: that is how new players earn trust
        // and how everyone reaches its inventory and controls.
        if (level.getBlockState(pos).is(ClaimsNRaids.CHUNK_CUPBOARD.get())) {
            return;
        }
        if (isProtectedFrom(level, pos, event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /**
     * @return true if the given player is blocked from acting on the given position by a valid
     * claim they are not part of.
     */
    private static boolean isProtectedFrom(LevelAccessor levelAccessor, BlockPos pos, @Nullable Player player) {
        if (!(levelAccessor instanceof ServerLevel serverLevel)) {
            return false;
        }
        UUID id = player == null ? null : player.getUUID();
        return ClaimProtection.isProtected(serverLevel, pos, id);
    }
}
