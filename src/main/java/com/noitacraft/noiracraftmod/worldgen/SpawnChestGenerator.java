package com.noitacraft.noiracraftmod.worldgen;

import com.noitacraft.noiracraftmod.NoitaCraft;
import com.noitacraft.noiracraftmod.data.ModAttachments;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Gives a starter gift pack to players when they first join the world.
 * Uses Data Attachments to persist the "received" flag across game restarts.
 * Each player receives exactly one gift pack per world save.
 */
public class SpawnChestGenerator {

    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Only process overworld
            if (player.serverLevel().dimension() != Level.OVERWORLD) {
                return;
            }

            // Check if player already received gift using persistent attachment
            if (player.getData(ModAttachments.RECEIVED_STARTER_GIFT)) {
                NoitaCraft.LOGGER.debug("Player {} already received starter gift", player.getName().getString());
                return;
            }

            // Mark player as having received the gift pack (persisted to world save)
            player.setData(ModAttachments.RECEIVED_STARTER_GIFT, true);

            // Give starter gift pack
            ItemStack giftPack = new ItemStack(NoitaCraft.STARTER_GIFT_PACK.get());
            player.getInventory().add(giftPack);
            NoitaCraft.LOGGER.info("Gave starter gift pack to player {}", player.getName().getString());
        }
    }
}