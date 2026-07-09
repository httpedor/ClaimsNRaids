package com.httpedro.claimsnraids.claim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Per-dimension registry of all Chunk Cupboard claims. It maintains both a lookup keyed by cupboard
 * position (for updates/removals) and a reverse index keyed by chunk (for fast protection checks),
 * and is the authority for the "one cupboard per claimed chunk" rule.
 */
public class ClaimSavedData extends SavedData {
    private static final String NAME = "claimsnraids_claims";

    /** All claims, keyed by the owning cupboard's (lower half) position. */
    private final Map<BlockPos, ClaimInfo> claims = new HashMap<>();
    /** Reverse index: every claimed chunk points at the claim that owns it. */
    private final Map<Long, ClaimInfo> chunkIndex = new HashMap<>();

    public static ClaimSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(ClaimSavedData::new, ClaimSavedData::load, null), NAME);
    }

    /** The raw square of chunk longs a claim centered on {@code cupboardPos} with the given radius covers. */
    public static Set<Long> squareChunks(BlockPos cupboardPos, int radius) {
        ChunkPos center = new ChunkPos(cupboardPos);
        Set<Long> set = new HashSet<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                set.add(ChunkPos.asLong(center.x + dx, center.z + dz));
            }
        }
        return set;
    }

    /**
     * The chunks a claim actually covers: the raw square, clamped to the cupboard's Sable sub-level
     * when the Sable mod is present so a claim inside a sub-level never spills into another one.
     */
    public static Set<Long> effectiveChunks(ServerLevel level, BlockPos cupboardPos, int radius) {
        Set<Long> chunks = squareChunks(cupboardPos, radius);
        if (net.neoforged.fml.ModList.get().isLoaded("sable")) {
            return com.httpedro.claimsnraids.compat.sable.SableCompat.clampToSubLevel(level, cupboardPos, chunks);
        }
        return chunks;
    }

    /** Look up the claim that owns the given chunk, or {@code null} if it is unclaimed. */
    @Nullable
    public ClaimInfo getClaim(long chunkKey) {
        return chunkIndex.get(chunkKey);
    }

    /**
     * @return true if any of the given chunks is already claimed by a cupboard other than the one
     * at {@code exceptPos}.
     */
    public boolean isClaimedByOther(Set<Long> chunks, BlockPos exceptPos) {
        for (long chunk : chunks) {
            ClaimInfo ci = chunkIndex.get(chunk);
            if (ci != null && !ci.cupboardPos().equals(exceptPos)) {
                return true;
            }
        }
        return false;
    }

    /** Create or overwrite the claim owned by the cupboard at {@code cupboardPos}. */
    public void putClaim(BlockPos cupboardPos, @Nullable UUID owner, String ownerName,
                         Set<UUID> allowed, int radius, boolean valid, Set<Long> chunks) {
        ClaimInfo old = claims.get(cupboardPos);
        if (old != null) {
            for (long chunk : old.chunks()) {
                chunkIndex.remove(chunk, old);
            }
        }
        ClaimInfo info = new ClaimInfo(cupboardPos, owner, ownerName,
                new LinkedHashSet<>(allowed), radius, valid, new HashSet<>(chunks));
        claims.put(cupboardPos, info);
        for (long chunk : info.chunks()) {
            chunkIndex.put(chunk, info);
        }
        setDirty();
    }

    /** Remove the claim owned by the cupboard at {@code cupboardPos}, if any. */
    public void removeClaim(BlockPos cupboardPos) {
        ClaimInfo removed = claims.remove(cupboardPos);
        if (removed != null) {
            for (long chunk : removed.chunks()) {
                chunkIndex.remove(chunk, removed);
            }
            setDirty();
        }
    }

    // --- persistence --------------------------------------------------------

    public static ClaimSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        ClaimSavedData data = new ClaimSavedData();
        ListTag list = tag.getList("claims", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag c = list.getCompound(i);
            BlockPos pos = new BlockPos(c.getInt("x"), c.getInt("y"), c.getInt("z"));
            UUID owner = c.hasUUID("owner") ? c.getUUID("owner") : null;
            String ownerName = c.getString("ownerName");
            int radius = c.getInt("radius");
            boolean valid = c.getBoolean("valid");
            Set<UUID> allowed = new LinkedHashSet<>();
            ListTag allowedList = c.getList("allowed", Tag.TAG_INT_ARRAY);
            for (Tag t : allowedList) {
                allowed.add(NbtUtils.loadUUID(t));
            }
            Set<Long> chunks = new HashSet<>();
            if (c.contains("chunks", Tag.TAG_LONG_ARRAY)) {
                for (long chunk : c.getLongArray("chunks")) {
                    chunks.add(chunk);
                }
            } else {
                chunks = squareChunks(pos, radius);
            }
            data.putClaim(pos, owner, ownerName, allowed, radius, valid, chunks);
        }
        return data;
    }

    private static long[] toLongArray(Set<Long> set) {
        long[] array = new long[set.size()];
        int i = 0;
        for (long value : set) {
            array[i++] = value;
        }
        return array;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (ClaimInfo info : claims.values()) {
            CompoundTag c = new CompoundTag();
            c.putInt("x", info.cupboardPos().getX());
            c.putInt("y", info.cupboardPos().getY());
            c.putInt("z", info.cupboardPos().getZ());
            if (info.owner() != null) {
                c.putUUID("owner", info.owner());
            }
            c.putString("ownerName", info.ownerName() == null ? "" : info.ownerName());
            c.putInt("radius", info.radius());
            c.putBoolean("valid", info.valid());
            ListTag allowedList = new ListTag();
            for (UUID u : info.allowed()) {
                allowedList.add(NbtUtils.createUUID(u));
            }
            c.put("allowed", allowedList);
            c.putLongArray("chunks", toLongArray(info.chunks()));
            list.add(c);
        }
        tag.put("claims", list);
        return tag;
    }
}
