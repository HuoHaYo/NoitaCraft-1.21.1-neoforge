package com.noitacraft.noiracraftmod.wand;

import com.noitacraft.noiracraftmod.spell.SpellItem;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class WandEditorMenu extends AbstractContainerMenu {
    private final ItemStack wandStack;
    private final int capacity;
    private final ItemStackHandler spellInventory;

    public WandEditorMenu(int containerId, Inventory playerInventory, ItemStack wandStack) {
        super(ModMenuTypes.WAND_EDITOR.get(), containerId);
        this.wandStack = wandStack;
        
        WandData data = getWandDataInternal(wandStack);
        this.capacity = data != null ? data.capacity() : 5;
        
        this.spellInventory = new ItemStackHandler(capacity) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.getItem() instanceof SpellItem;
            }
        };

        loadSpellsFromWand();

        int startX = 44;
        int startY = 36;
        int slotSize = 18;

        for (int i = 0; i < capacity; i++) {
            int row = i / 5;
            int col = i % 5;
            int x = startX + col * slotSize;
            int y = startY + row * slotSize;
            this.addSlot(new SlotItemHandler(spellInventory, i, x, y));
        }

        int playerInvX = 8;
        int playerInvY = 84;

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9,
                        playerInvX + col * 18, playerInvY + row * 18));
            }
        }

        int hotbarY = playerInvY + 58;
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, playerInvX + col * 18, hotbarY));
        }
    }

    @SuppressWarnings("unchecked")
    private void loadSpellsFromWand() {
        DataComponentType<WandSpellInventory> type = 
            (DataComponentType<WandSpellInventory>) ModDataComponents.WAND_SPELLS.get();
        WandSpellInventory spells = wandStack.get(type);
        if (spells != null) {
            for (int i = 0; i < Math.min(spells.size(), capacity); i++) {
                ItemStack stack = spells.getStack(i);
                if (!stack.isEmpty()) {
                    spellInventory.setStackInSlot(i, stack.copy());
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    public void saveSpellsToWand() {
        DataComponentType<WandSpellInventory> type = 
            (DataComponentType<WandSpellInventory>) ModDataComponents.WAND_SPELLS.get();
        WandSpellInventory spells = new WandSpellInventory(capacity);
        for (int i = 0; i < capacity; i++) {
            ItemStack stack = spellInventory.getStackInSlot(i);
            spells.setStack(i, stack);
        }
        wandStack.set(type, spells);
    }

    @SuppressWarnings("unchecked")
    private WandData getWandDataInternal(ItemStack stack) {
        if (stack.getItem() instanceof WandItem wandItem) {
            return wandItem.getWandData(stack);
        }
        return null;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack slotStack = slot.getItem();
        ItemStack copyStack = slotStack.copy();

        int wandSlots = capacity;
        int playerInvStart = wandSlots;
        int playerInvEnd = playerInvStart + 36;

        if (index < wandSlots) {
            if (!this.moveItemStackTo(slotStack, playerInvStart, playerInvEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (slotStack.getItem() instanceof SpellItem) {
                if (!this.moveItemStackTo(slotStack, 0, wandSlots, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
        }

        if (slotStack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        return copyStack;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void removed(Player player) {
        saveSpellsToWand();
        super.removed(player);
    }

    public ItemStack getWandStack() {
        return wandStack;
    }

    public WandData getWandData() {
        return getWandDataInternal(wandStack);
    }

    public int getCapacity() {
        return capacity;
    }
}
