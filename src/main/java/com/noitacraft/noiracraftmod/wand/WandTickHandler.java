package com.noitacraft.noiracraftmod.wand;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber
public class WandTickHandler {

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        
        if (player.level().isClientSide) return;
        
        for (ItemStack stack : player.getInventory().items) {
            if (stack.getItem() instanceof WandItem wandItem) {
                wandItem.tickWand(stack);
            }
        }
        
        for (ItemStack stack : player.getInventory().offhand) {
            if (stack.getItem() instanceof WandItem wandItem) {
                wandItem.tickWand(stack);
            }
        }
    }
}
