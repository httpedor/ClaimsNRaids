package com.httpedro.claimsnraids.claim;

import com.httpedro.claimsnraids.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Central place for "is this position protected against this player" so that the vanilla event
 * handlers and the HexCasting integration share identical rules (claim validity, the configurable
 * vertical range, and the allowed-player check).
 */
public final class ClaimProtection {
    private ClaimProtection() {
    }

    /**
     * @return the claim that blocks {@code playerId} from modifying {@code pos}, or {@code null} if
     * the action is allowed. A {@code null} playerId (e.g. an automated caster with no owner) is
     * treated as having no access.
     */
    @Nullable
    public static ClaimInfo getBlockingClaim(Level level, BlockPos pos, @Nullable UUID playerId) {
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) {
            return null;
        }
        ClaimInfo claim = ClaimSavedData.get(serverLevel).getClaim(new ChunkPos(pos).toLong());
        if (claim == null || !claim.valid()) {
            return null;
        }
        if (!withinVerticalRange(claim, pos)) {
            return null;
        }
        if (playerId != null && claim.hasAccess(playerId)) {
            return null;
        }
        return claim;
    }

    public static boolean isProtected(Level level, BlockPos pos, @Nullable UUID playerId) {
        return getBlockingClaim(level, pos, playerId) != null;
    }

    private static boolean withinVerticalRange(ClaimInfo claim, BlockPos pos) {
        int verticalRadius = Config.claimVerticalRadius;
        if (verticalRadius < 0) {
            return true; // whole chunk column
        }
        return Math.abs(pos.getY() - claim.cupboardPos().getY()) <= verticalRadius;
    }
}
