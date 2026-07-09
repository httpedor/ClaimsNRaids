package com.httpedro.claimsnraids.compat.sable;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Sable integration. Sable stores every sub-level inside a shared "plot" grid within one level, so
 * a plain square claim could reach into neighbouring sub-levels. This clamps a claim to the chunks
 * that belong to the same sub-level as the cupboard.
 *
 * <p>This class references Sable types directly and must therefore only be loaded when the Sable mod
 * is present (callers guard with {@code ModList.get().isLoaded("sable")}).</p>
 */
public final class SableCompat {
    private SableCompat() {
    }

    /**
     * If {@code cupboardPos} is inside a Sable sub-level, returns only the chunks from {@code chunks}
     * that belong to that same sub-level; otherwise returns {@code chunks} unchanged.
     */
    public static Set<Long> clampToSubLevel(ServerLevel level, BlockPos cupboardPos, Set<Long> chunks) {
        SubLevel owning = Sable.HELPER.getContaining(level, new ChunkPos(cupboardPos));
        if (owning == null) {
            return chunks; // cupboard is not inside a sub-level; nothing to clamp
        }
        UUID owningId = owning.getUniqueId();
        Set<Long> clamped = new HashSet<>();
        for (long key : chunks) {
            SubLevel containing = Sable.HELPER.getContaining(level, new ChunkPos(key));
            if (containing != null && owningId.equals(containing.getUniqueId())) {
                clamped.add(key);
            }
        }
        return clamped;
    }
}
