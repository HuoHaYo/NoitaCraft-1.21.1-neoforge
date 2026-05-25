package com.noitacraft.noiracraftmod.wand;

import com.noitacraft.noiracraftmod.spell.SpellItem;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

public class WandEditorMenu extends AbstractContainerMenu {
    private final ItemStack wandStack;
    private final int capacity;
    private final ItemStackHandler spellInventory;

    // Fixed 9x3 grid = 27 max slots
    private static final int SLOTS_PER_ROW = 9;
    private static final int MAX_ROWS = 3;
    private static final int MAX_SPELL_SLOTS = SLOTS_PER_ROW * MAX_ROWS; // 27

    // Slot dimensions - like vanilla inventory
    private static final int SLOT_SIZE = 16;
    private static final int SLOT_GAP = 2;  // 2px gap like vanilla
    private static final int CELL_SIZE = SLOT_SIZE + SLOT_GAP;  // 18px per cell

    public WandEditorMenu(int containerId, Inventory playerInventory, ItemStack wandStack) {
        super(ModMenuTypes.WAND_EDITOR.get(), containerId);
        this.wandStack = wandStack;

        WandData data = getWandDataInternal(wandStack);
        this.capacity = data != null ? Math.min(data.capacity(), MAX_SPELL_SLOTS) : 5;

        this.spellInventory = new ItemStackHandler(MAX_SPELL_SLOTS) {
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

        // Spell slots: 9 columns x 3 rows, with 2px gaps (18px cells)
        int startX = 7;
        int startY = 20;

        for (int i = 0; i < MAX_SPELL_SLOTS; i++) {
            int row = i / SLOTS_PER_ROW;
            int col = i % SLOTS_PER_ROW;
            int x = startX + col * CELL_SIZE;
            int y = startY + row * CELL_SIZE;

            // Create slot with enabled state based on capacity
            boolean isEnabled = i < capacity;
            this.addSlot(new SpellSlot(spellInventory, i, x, y, isEnabled));
        }

        // Player inventory: 3 rows of 9 slots, with 2px gaps
        int playerInvX = 7;
        int playerInvY = 80;  // Below spell grid (20 + 3*18 + 6 = 80)

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9,
                        playerInvX + col * CELL_SIZE, playerInvY + row * CELL_SIZE));
            }
        }

        // Hotbar with 2px gaps
        int hotbarY = playerInvY + 3 * CELL_SIZE + 4;  // 3 rows + 4px gap
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, playerInvX + col * CELL_SIZE, hotbarY));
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

        // Invalidate persistent casting state — spell references are stale
        DataComponentType<CastingState> stateType =
            (DataComponentType<CastingState>) ModDataComponents.WAND_CASTING_STATE.get();
        wandStack.set(stateType, CastingState.EMPTY);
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

        int wandSlots = MAX_SPELL_SLOTS;
        int playerInvStart = wandSlots;
        int playerInvEnd = playerInvStart + 36;

        if (index < wandSlots) {
            // Moving from spell slot to player inventory
            if (!slot.isActive()) {
                return ItemStack.EMPTY;
            }
            if (!this.moveItemStackTo(slotStack, playerInvStart, playerInvEnd, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // Moving from player inventory to spell slots
            if (slotStack.getItem() instanceof SpellItem) {
                if (!this.moveItemStackTo(slotStack, 0, capacity, false)) {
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

    public boolean isSlotEnabled(int slotIndex) {
        return slotIndex < capacity;
    }
}