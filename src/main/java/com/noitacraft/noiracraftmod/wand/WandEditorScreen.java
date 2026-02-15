package com.noitacraft.noiracraftmod.wand;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class WandEditorScreen extends AbstractContainerScreen<WandEditorMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(NoitaCraft.MODID, "textures/gui/wand_editor.png");

    public WandEditorScreen(WandEditorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelY = 72;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        
        graphics.blit(BACKGROUND, x, y, 0, 0, this.imageWidth, this.imageHeight);

        WandData data = menu.getWandData();
        if (data != null) {
            int manaBarX = x + 8;
            int manaBarY = y + 18;
            int manaBarWidth = 160;
            int manaBarHeight = 8;

            graphics.fill(manaBarX, manaBarY, manaBarX + manaBarWidth, manaBarY + manaBarHeight, 0xFF222222);
            int manaFill = (int) ((float) data.currentMana() / data.manaMax() * manaBarWidth);
            graphics.fill(manaBarX, manaBarY, manaBarX + manaFill, manaBarY + manaBarHeight, 0xFF3366FF);

            String manaText = data.currentMana() + "/" + data.manaMax();
            graphics.drawCenteredString(this.font, manaText, manaBarX + manaBarWidth / 2, manaBarY, 0xFFFFFFFF);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0x404040, false);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            this.onClose();
            return true;
        }
        if (this.minecraft.options.keyInventory.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        menu.saveSpellsToWand();
        super.onClose();
    }
}
