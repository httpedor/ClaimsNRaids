package com.httpedro.claimsnraids.block.entity;

import com.httpedro.claimsnraids.ClaimsNRaids;
import com.httpedro.claimsnraids.Config;
import com.httpedro.claimsnraids.claim.ClaimSavedData;
import com.httpedro.claimsnraids.menu.ChunkCupboardMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Block entity backing the lower half of a Chunk Cupboard. Holds the two-barrel inventory, the
 * owner / allowed players, the claim radius and the upkeep bookkeeping, and mirrors the parts
 * relevant to protection into the per-dimension {@link ClaimSavedData}.
 */
public class ChunkCupboardBlockEntity extends BlockEntity implements MenuProvider {
    public static final int CONTAINER_SIZE = 54; // two barrels

    // ContainerData indices synced to the open menu/screen
    public static final int DATA_RADIUS = 0;
    public static final int DATA_CHUNKS = 1;
    public static final int DATA_COST = 2;
    public static final int DATA_VALID = 3;
    public static final int DATA_SECONDS = 4;
    public static final int DATA_ALLOWED = 5;
    public static final int DATA_MAX_RADIUS = 6;
    public static final int DATA_COUNT = 7;

    private final ItemStackHandler inventory = new ItemStackHandler(CONTAINER_SIZE) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            updateComparators();
        }
    };

    @Nullable
    private UUID owner;
    private String ownerName = "";
    private final Set<UUID> allowed = new LinkedHashSet<>();
    private int radius = 1;
    private boolean valid = false;
    private int tickCounter = 0;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_RADIUS -> radius;
                case DATA_CHUNKS -> chunkCount();
                case DATA_COST -> (int) Math.ceil(Config.costForChunks(chunkCount()));
                case DATA_VALID -> valid ? 1 : 0;
                case DATA_SECONDS -> Math.max(0, (Config.checkIntervalTicks() - tickCounter) / 20);
                case DATA_ALLOWED -> allowed.size();
                case DATA_MAX_RADIUS -> Config.maxClaimRadius;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // values are driven by the server; nothing to set client-side
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public ChunkCupboardBlockEntity(BlockPos pos, BlockState state) {
        super(ClaimsNRaids.CHUNK_CUPBOARD_BE.get(), pos, state);
    }

    // --- accessors ----------------------------------------------------------

    public ItemStackHandler getInventory() {
        return inventory;
    }

    public ContainerData getDataAccess() {
        return dataAccess;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public int getRadius() {
        return radius;
    }

    public boolean isValid() {
        return valid;
    }

    public int chunkCount() {
        int side = 2 * radius + 1;
        return side * side;
    }

    /**
     * Comparator output (0-15) scaled by how much of one upkeep cycle's cost is currently covered by
     * the consumable items in the inventory. 0 = nothing, 15 = a full cycle (or more) is covered.
     */
    public int getComparatorOutput() {
        double required = Config.costForChunks(chunkCount());
        if (required <= 0) {
            return 15;
        }
        double available = totalConsumableValue();
        double ratio = Math.min(1.0, available / required);
        return (int) Math.round(ratio * 15.0);
    }

    public boolean hasAccess(Player player) {
        UUID id = player.getUUID();
        return (owner != null && owner.equals(id)) || allowed.contains(id);
    }

    // --- claim lifecycle ----------------------------------------------------
    public void initClaim(@Nullable LivingEntity placer) {
        if (placer instanceof Player p) {
            this.owner = p.getUUID();
            this.ownerName = p.getGameProfile().getName();
        }
        this.radius = Config.defaultClaimRadius;
        this.valid = false;
        this.tickCounter = 0;
        syncClaim();
        setChanged();
    }

    /** Trust-on-first-touch: any player who interacts is added to the allowed list. */
    public void trust(Player player) {
        UUID id = player.getUUID();
        if (owner != null && owner.equals(id)) return;
        if (allowed.add(id)) {
            syncClaim();
            setChanged();
        }
    }

    /** Clears the allowed list. The owner keeps access. */
    public void disallowEveryone() {
        if (!allowed.isEmpty()) {
            allowed.clear();
            syncClaim();
            setChanged();
        }
    }

    /**
     * Sets the claim radius, clamped to the configured maximum and shrunk as needed so it never
     * overlaps another cupboard's claim.
     */
    public void setRadius(int requested) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        int r = Mth.clamp(requested, 0, Config.maxClaimRadius);
        ClaimSavedData data = ClaimSavedData.get(serverLevel);
        while (r > 0 && data.isClaimedByOther(ClaimSavedData.effectiveChunks(serverLevel, worldPosition, r), worldPosition)) {
            r--;
        }
        if (r != radius) {
            radius = r;
            syncClaim();
            setChanged();
            updateComparators();
        }
    }

    /** Notifies neighbours (both halves) so an adjacent comparator re-reads the output signal. */
    private void updateComparators() {
        if (level == null || level.isClientSide) {
            return;
        }
        Block block = getBlockState().getBlock();
        level.updateNeighbourForOutputSignal(worldPosition, block);
        level.updateNeighbourForOutputSignal(worldPosition.above(), block);
    }

    /** Pushes protection-relevant state into the per-dimension claim registry. */
    private void syncClaim() {
        if (level instanceof ServerLevel serverLevel) {
            Set<Long> chunks = ClaimSavedData.effectiveChunks(serverLevel, worldPosition, radius);
            ClaimSavedData.get(serverLevel).putClaim(worldPosition, owner, ownerName, allowed, radius, valid, chunks);
        }
    }

    // --- upkeep -------------------------------------------------------------

    public static void serverTick(Level level, BlockPos pos, BlockState state, ChunkCupboardBlockEntity be) {
        if (level.isClientSide) return;
        be.tickCounter++;
        if (be.tickCounter >= Config.checkIntervalTicks()) {
            be.tickCounter = 0;
            be.runUpkeepCheck();
        }
    }

    /** Resets the countdown and runs the upkeep check immediately, as requested from the GUI. */
    public void forceUpkeepCheck() {
        tickCounter = 0;
        runUpkeepCheck();
    }

    /**
     * Consumes items from the inventory to cover this cycle's upkeep. Items are only consumed if the
     * full cost can be met; otherwise the claim becomes invalid. Consumption happens in whole-item
     * increments, so any value beyond what's required is simply lost.
     */
    private void runUpkeepCheck() {
        double required = Config.costForChunks(chunkCount());
        boolean nowValid = totalConsumableValue() >= required;
        if (nowValid) {
            consumeValue(required);
        }
        valid = nowValid;
        syncClaim();
        setChanged();
        updateComparators();
    }

    private double totalConsumableValue() {
        double total = 0;
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            double per = Config.costOf(stack.getItem());
            if (per > 0) {
                total += per * stack.getCount();
            }
        }
        return total;
    }

    /** Removes items worth at least {@code needed}; any overshoot on the last item is lost. */
    private void consumeValue(double needed) {
        double gathered = 0;
        for (int i = 0; i < inventory.getSlots() && gathered < needed; i++) {
            double per = Config.costOf(inventory.getStackInSlot(i).getItem());
            if (per <= 0) continue;
            while (gathered < needed && !inventory.getStackInSlot(i).isEmpty()) {
                inventory.extractItem(i, 1, false);
                gathered += per;
            }
        }
    }

    /** Drops the whole inventory into the world (used when the cupboard is broken). */
    public void dropContents() {
        if (level == null) return;
        for (int i = 0; i < inventory.getSlots(); i++) {
            ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
    }

    // --- lifecycle hooks ----------------------------------------------------

    @Override
    public void onLoad() {
        super.onLoad();
        // Re-assert an already-owned claim on load; skip freshly placed (unowned) block entities so
        // placement's overlap check runs against the real neighbours first.
        if (owner != null && level instanceof ServerLevel) {
            syncClaim();
        }
    }

    // --- persistence --------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        if (owner != null) {
            tag.putUUID("owner", owner);
        }
        tag.putString("ownerName", ownerName);
        ListTag allowedList = new ListTag();
        for (UUID u : allowed) {
            allowedList.add(NbtUtils.createUUID(u));
        }
        tag.put("allowed", allowedList);
        tag.putInt("radius", radius);
        tag.putBoolean("valid", valid);
        tag.putInt("tickCounter", tickCounter);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("inventory")) {
            inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        }
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        allowed.clear();
        for (Tag t : tag.getList("allowed", Tag.TAG_INT_ARRAY)) {
            allowed.add(NbtUtils.loadUUID(t));
        }
        radius = tag.getInt("radius");
        valid = tag.getBoolean("valid");
        tickCounter = tag.getInt("tickCounter");
    }

    // --- MenuProvider -------------------------------------------------------

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.claimsnraids.chunk_cupboard");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ChunkCupboardMenu(containerId, playerInventory, this);
    }
}
