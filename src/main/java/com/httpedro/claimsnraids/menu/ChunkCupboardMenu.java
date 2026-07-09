package com.httpedro.claimsnraids.menu;

import com.httpedro.claimsnraids.ClaimsNRaids;
import com.httpedro.claimsnraids.block.entity.ChunkCupboardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.items.SlotItemHandler;

public class ChunkCupboardMenu extends AbstractContainerMenu {
    private static final int CONTAINER_ROWS = 6;
    private static final int CONTAINER_COLS = 9;
    private static final int CONTAINER_SLOTS = CONTAINER_ROWS * CONTAINER_COLS; // 54

    private final ChunkCupboardBlockEntity blockEntity;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    private final String ownerName;

    /** Client-side constructor: reconstructs from the buffer written when the menu was opened. */
    public ChunkCupboardMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        this(containerId, playerInventory,
                resolve(playerInventory, buf.readBlockPos()),
                new SimpleContainerData(ChunkCupboardBlockEntity.DATA_COUNT),
                buf.readUtf());
    }

    /** Server-side constructor. */
    public ChunkCupboardMenu(int containerId, Inventory playerInventory, ChunkCupboardBlockEntity blockEntity) {
        this(containerId, playerInventory, blockEntity, blockEntity.getDataAccess(), blockEntity.getOwnerName());
    }

    private ChunkCupboardMenu(int containerId, Inventory playerInventory, ChunkCupboardBlockEntity blockEntity,
                              ContainerData data, String ownerName) {
        super(ClaimsNRaids.CHUNK_CUPBOARD_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.data = data;
        this.ownerName = ownerName;
        this.access = ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos());

        // Cupboard inventory (two barrels, 6x9).
        for (int row = 0; row < CONTAINER_ROWS; row++) {
            for (int col = 0; col < CONTAINER_COLS; col++) {
                addSlot(new SlotItemHandler(blockEntity.getInventory(),
                        col + row * CONTAINER_COLS, 8 + col * 18, 18 + row * 18));
            }
        }

        // Player inventory.
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 139 + row * 18));
            }
        }
        // Player hotbar.
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 197));
        }

        addDataSlots(data);
    }

    private static ChunkCupboardBlockEntity resolve(Inventory playerInventory, BlockPos pos) {
        BlockEntity be = playerInventory.player.level().getBlockEntity(pos);
        if (be instanceof ChunkCupboardBlockEntity cupboard) {
            return cupboard;
        }
        throw new IllegalStateException("No Chunk Cupboard block entity at " + pos);
    }

    // --- data getters used by the screen ------------------------------------

    public BlockPos getPos() {
        return blockEntity.getBlockPos();
    }

    public String getOwnerName() {
        return ownerName;
    }

    public int getRadius() {
        return data.get(ChunkCupboardBlockEntity.DATA_RADIUS);
    }

    public int getChunkCount() {
        return data.get(ChunkCupboardBlockEntity.DATA_CHUNKS);
    }

    public int getCostPerCycle() {
        return data.get(ChunkCupboardBlockEntity.DATA_COST);
    }

    public int getStoredValue() {
        return data.get(ChunkCupboardBlockEntity.DATA_STORED);
    }

    public boolean isClaimValid() {
        return data.get(ChunkCupboardBlockEntity.DATA_VALID) != 0;
    }

    public int getSecondsUntilCheck() {
        return data.get(ChunkCupboardBlockEntity.DATA_SECONDS);
    }

    public int getAllowedCount() {
        return data.get(ChunkCupboardBlockEntity.DATA_ALLOWED);
    }

    public int getMaxRadius() {
        return data.get(ChunkCupboardBlockEntity.DATA_MAX_RADIUS);
    }

    // --- menu behaviour -----------------------------------------------------

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < CONTAINER_SLOTS) {
                if (!moveItemStackTo(stack, CONTAINER_SLOTS, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, 0, CONTAINER_SLOTS, false)) {
                return ItemStack.EMPTY;
            }

            if (stack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ClaimsNRaids.CHUNK_CUPBOARD.get());
    }
}
