package com.httpedro.claimsnraids;

import com.httpedro.claimsnraids.block.ChunkCupboardBlock;
import com.httpedro.claimsnraids.block.entity.ChunkCupboardBlockEntity;
import com.httpedro.claimsnraids.client.ChunkCupboardScreen;
import com.httpedro.claimsnraids.menu.ChunkCupboardMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(ClaimsNRaids.MODID)
public class ClaimsNRaids {
    public static final String MODID = "claimsnraids";

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(Registries.MENU, MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredBlock<ChunkCupboardBlock> CHUNK_CUPBOARD = BLOCKS.registerBlock(
            "chunk_cupboard",
            ChunkCupboardBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5F)
                    .sound(SoundType.WOOD)
                    .pushReaction(PushReaction.BLOCK)
                    .noOcclusion());

    public static final DeferredItem<BlockItem> CHUNK_CUPBOARD_ITEM =
            ITEMS.registerSimpleBlockItem("chunk_cupboard", CHUNK_CUPBOARD);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChunkCupboardBlockEntity>> CHUNK_CUPBOARD_BE =
            BLOCK_ENTITY_TYPES.register("chunk_cupboard",
                    () -> BlockEntityType.Builder.of(ChunkCupboardBlockEntity::new, CHUNK_CUPBOARD.get()).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<ChunkCupboardMenu>> CHUNK_CUPBOARD_MENU =
            MENU_TYPES.register("chunk_cupboard", () -> IMenuTypeExtension.create(ChunkCupboardMenu::new));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_MODE_TABS.register(
            "claimsnraids",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.claimsnraids"))
                    .icon(() -> CHUNK_CUPBOARD_ITEM.get().getDefaultInstance())
                    .displayItems((parameters, output) -> output.accept(CHUNK_CUPBOARD_ITEM.get()))
                    .build());

    public ClaimsNRaids(IEventBus modEventBus, ModContainer modContainer) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        MENU_TYPES.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(this::registerCapabilities);
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        // Expose the inventory on BOTH halves so hoppers, Create funnels, pipes, etc. work no matter
        // which half they touch. Only the lower half has the block entity; the upper half delegates.
        event.registerBlock(
                Capabilities.ItemHandler.BLOCK,
                (level, pos, state, blockEntity, side) -> {
                    BlockPos lowerPos = state.getValue(ChunkCupboardBlock.HALF) == DoubleBlockHalf.UPPER
                            ? pos.below() : pos;
                    BlockEntity be = lowerPos.equals(pos) ? blockEntity : level.getBlockEntity(lowerPos);
                    return be instanceof ChunkCupboardBlockEntity cupboard ? cupboard.getInventory() : null;
                },
                CHUNK_CUPBOARD.get());
    }

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void onRegisterScreens(RegisterMenuScreensEvent event) {
            event.register(CHUNK_CUPBOARD_MENU.get(), ChunkCupboardScreen::new);
        }
    }
}
