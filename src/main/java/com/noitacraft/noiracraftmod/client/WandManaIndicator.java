package com.noitacraft.noiracraftmod.client;

import com.noitacraft.noiracraftmod.wand.WandData;
import com.noitacraft.noiracraftmod.wand.WandItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.List;

@EventBusSubscriber(value = Dist.CLIENT)
public class WandManaIndicator {

    @SubscribeEvent
    static void onRenderHotbar(RenderGuiLayerEvent.Post event) {
        if (!event.getName().equals(VanillaGuiLayers.HOTBAR)) return;
        
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;
        
        GuiGraphics graphics = event.getGuiGraphics();
        
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        
        int hotbarLeft = screenWidth / 2 - 91;
        int hotbarTop = screenHeight - 22 - 3;
        
        List<ItemStack> inventory = player.getInventory().items;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inventory.get(i);
            if (stack.getItem() instanceof WandItem wandItem) {
                WandData wandData = wandItem.getWandData(stack);
                renderManaBar(graphics, hotbarLeft + i * 20 + 17, hotbarTop + 6, wandData);
            }
        }
        
        ItemStack offhand = player.getInventory().offhand.get(0);
        if (offhand.getItem() instanceof WandItem wandItem) {
            WandData wandData = wandItem.getWandData(offhand);
            renderManaBar(graphics, hotbarLeft - 23, hotbarTop + 6, wandData);
        }
    }

    private static void renderManaBar(GuiGraphics graphics, int x, int y, WandData wandData) {
        int currentMana = wandData.currentMana();
        int maxMana = wandData.manaMax();
        
        int barHeight = 16;
        int barWidth = 1;
        
        int filledHeight = maxMana > 0 ? (int) ((currentMana / (float) maxMana) * barHeight) : 0;
        
        graphics.fill(x, y, x + barWidth, y + barHeight, 0xFF000000);
        
        if (filledHeight > 0) {
            int manaColor = 0xFF00AAFF;
            graphics.fill(x, y + barHeight - filledHeight, x + barWidth, y + barHeight, manaColor);
        }
    }
}
