package com.httpedro.claimsnraids.claim;

import net.minecraft.core.BlockPos;

import java.util.Set;
import java.util.UUID;

/**
 * Immutable snapshot of a single claim, stored in {@link ClaimSavedData} so protection checks can
 * be answered without loading the owning Chunk Cupboard's block entity (its chunk may be unloaded).
 */
public final class ClaimInfo {
    private final BlockPos cupboardPos;
    private final UUID owner;
    private final String ownerName;
    private final Set<UUID> allowed;
    private final int radius;
    private final boolean valid;
    private final Set<Long> chunks;

    public ClaimInfo(BlockPos cupboardPos, UUID owner, String ownerName, Set<UUID> allowed,
                     int radius, boolean valid, Set<Long> chunks) {
        this.cupboardPos = cupboardPos;
        this.owner = owner;
        this.ownerName = ownerName;
        this.allowed = allowed;
        this.radius = radius;
        this.valid = valid;
        this.chunks = chunks;
    }

    public BlockPos cupboardPos() {
        return cupboardPos;
    }

    public UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    public Set<UUID> allowed() {
        return allowed;
    }

    public int radius() {
        return radius;
    }

    public boolean valid() {
        return valid;
    }

    Set<Long> chunks() {
        return chunks;
    }

    /** Whether the given player is the owner of, or explicitly allowed by, this claim. */
    public boolean hasAccess(UUID uuid) {
        return (owner != null && owner.equals(uuid)) || allowed.contains(uuid);
    }
}
