package com.noitacraft.noiracraftmod.wand;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public class WandEditorMenuProvider implements MenuProvider {
    private final ItemStack wandStack;
    private final InteractionHand hand;

    public WandEditorMenuProvider(ItemStack wandStack, InteractionHand hand) {
        this.wandStack = wandStack;
        this.hand = hand;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.noitacraft.wand_editor");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new WandEditorMenu(containerId, playerInventory, wandStack);
    }

    public static WandEditorMenu createMenu(int containerId, Inventory playerInventory, FriendlyByteBuf buffer) {
        ItemStack wandStack = playerInventory.player.getMainHandItem();
        return new WandEditorMenu(containerId, playerInventory, wandStack);
    }
}
