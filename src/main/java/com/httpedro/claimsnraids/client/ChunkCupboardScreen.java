package com.httpedro.claimsnraids.client;

import com.httpedro.claimsnraids.menu.ChunkCupboardMenu;
import com.httpedro.claimsnraids.network.DisallowEveryonePayload;
import com.httpedro.claimsnraids.network.ForceCheckPayload;
import com.httpedro.claimsnraids.network.SetRadiusPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

public class ChunkCupboardScreen extends AbstractContainerScreen<ChunkCupboardMenu> {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final int CONTAINER_ROWS = 6;
    private static final int PANEL_CONTENT_W = 118;

    public ChunkCupboardScreen(ChunkCupboardMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 222;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    private int panelLeft() {
        return this.leftPos + this.imageWidth + 4;
    }

    @Override
    protected void init() {
        super.init();
        int contentX = panelLeft() + 6;

        addRenderableWidget(Button.builder(Component.literal("-"), b -> changeRadius(-1))
                .bounds(contentX, this.topPos + 40, 20, 20).build());
        addRenderableWidget(Button.builder(Component.literal("+"), b -> changeRadius(1))
                .bounds(contentX + PANEL_CONTENT_W - 20, this.topPos + 40, 20, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.claimsnraids.force_check"),
                        b -> PacketDistributor.sendToServer(new ForceCheckPayload(menu.getPos())))
                .bounds(contentX, this.topPos + this.imageHeight - 52, PANEL_CONTENT_W, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.claimsnraids.disallow_everyone"),
                        b -> PacketDistributor.sendToServer(new DisallowEveryonePayload(menu.getPos())))
                .bounds(contentX, this.topPos + this.imageHeight - 28, PANEL_CONTENT_W, 20).build());
    }

    private void changeRadius(int delta) {
        int requested = Mth.clamp(menu.getRadius() + delta, 0, menu.getMaxRadius());
        if (requested != menu.getRadius()) {
            PacketDistributor.sendToServer(new SetRadiusPayload(menu.getPos(), requested));
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, CONTAINER_ROWS * 18 + 17);
        graphics.blit(TEXTURE, x, y + CONTAINER_ROWS * 18 + 17, 0, 126, this.imageWidth, 96);

        // side panel background
        int px = panelLeft();
        graphics.fill(px, y, px + PANEL_CONTENT_W + 12, y + this.imageHeight, 0xFF8B8B8B);
        graphics.fill(px + 2, y + 2, px + PANEL_CONTENT_W + 10, y + this.imageHeight - 2, 0xFFC6C6C6);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderClaimInfo(graphics);
        renderTooltip(graphics, mouseX, mouseY);
    }

    private void renderClaimInfo(GuiGraphics graphics) {
        int px = panelLeft() + 8;
        int color = 0x404040;

        graphics.drawString(this.font, Component.translatable("gui.claimsnraids.claim_header"),
                px, this.topPos + 8, color, false);
        graphics.drawString(this.font, Component.translatable("gui.claimsnraids.owner", menu.getOwnerName()),
                px, this.topPos + 22, color, false);

        Component radius = Component.translatable("gui.claimsnraids.radius", menu.getRadius());
        int radiusX = panelLeft() + 6 + (PANEL_CONTENT_W - this.font.width(radius)) / 2;
        graphics.drawString(this.font, radius, radiusX, this.topPos + 46, color, false);

        int y = this.topPos + 70;
        graphics.drawString(this.font, Component.translatable("gui.claimsnraids.chunks", menu.getChunkCount()), px, y, color, false);
        y += 12;
        graphics.drawString(this.font, Component.translatable("gui.claimsnraids.cost", menu.getCostPerCycle()), px, y, color, false);
        y += 12;
        graphics.drawString(this.font, Component.translatable("gui.claimsnraids.allowed", menu.getAllowedCount()), px, y, color, false);
        y += 12;

        Component statusValue = menu.isClaimValid()
                ? Component.translatable("gui.claimsnraids.active").withStyle(ChatFormatting.DARK_GREEN)
                : Component.translatable("gui.claimsnraids.inactive").withStyle(ChatFormatting.DARK_RED);
        graphics.drawString(this.font, Component.translatable("gui.claimsnraids.status", statusValue), px, y, color, false);
        y += 12;
        graphics.drawString(this.font, Component.translatable("gui.claimsnraids.next_check", menu.getSecondsUntilCheck()), px, y, color, false);
    }
}
