package com.noitacraft.noiracraftmod.wand;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

import javax.annotation.Nonnull;

/**
 * A 16x16 spell slot for the wand editor GUI.
 */
public class SpellSlot extends SlotItemHandler {
    private final int slotIndex;
    private final boolean enabled;

    public SpellSlot(IItemHandler itemHandler, int index, int xPosition, int yPosition, boolean enabled) {
        super(itemHandler, index, xPosition, yPosition);
        this.slotIndex = index;
        this.enabled = enabled;
    }

    @Override
    public boolean isActive() {
        return enabled;
    }

    @Override
    public boolean mayPlace(@Nonnull ItemStack stack) {
        return enabled && super.mayPlace(stack);
    }

    @Override
    public boolean mayPickup(@Nonnull Player player) {
        return enabled && super.mayPickup(player);
    }
}