package com.noitacraft.noiracraftmod.wand;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class WandEditorScreen extends AbstractContainerScreen<WandEditorMenu> {
    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(NoitaCraft.MODID, "textures/gui/wand_editor.png");
    private static final ResourceLocation SPELL_SLOT = ResourceLocation.fromNamespaceAndPath(NoitaCraft.MODID, "textures/gui/noita_inventory.png");

    private static final int SLOTS_PER_ROW = 9;
    private static final int SLOT_SIZE = 16;
    private static final int SLOT_GAP = 2;  // 2px gap like vanilla inventory
    private static final int CELL_SIZE = SLOT_SIZE + SLOT_GAP;  // 18px per cell (16 + 2 gap)
    private static final int SPELL_GRID_START_X = 7;
    private static final int SPELL_GRID_START_Y = 20;

    public WandEditorScreen(WandEditorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 198;
        this.titleLabelX = 8;
        this.titleLabelY = 6;
        this.inventoryLabelY = 104;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;

        // Draw background
        graphics.blit(BACKGROUND, x, y, 0, 0, this.imageWidth, this.imageHeight);

        // Draw spell slot grid (9x3 slots)
        int capacity = menu.getCapacity();
        int totalSlots = SLOTS_PER_ROW * 3;

        for (int i = 0; i < totalSlots; i++) {
            int row = i / SLOTS_PER_ROW;
            int col = i % SLOTS_PER_ROW;
            int slotX = x + SPELL_GRID_START_X + col * CELL_SIZE;
            int slotY = y + SPELL_GRID_START_Y + row * CELL_SIZE;

            // Draw spell slot texture
            graphics.blit(SPELL_SLOT, slotX, slotY, 0, 0, SLOT_SIZE, SLOT_SIZE, 16, 16);

            // Dim disabled slots (beyond capacity)
            if (i >= capacity) {
                graphics.fill(slotX, slotY, slotX + SLOT_SIZE, slotY + SLOT_SIZE, 0x80000000);
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // Draw wand ID as title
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