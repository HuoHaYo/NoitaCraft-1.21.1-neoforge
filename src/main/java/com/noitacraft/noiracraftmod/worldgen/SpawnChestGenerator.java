package com.noitacraft.noiracraftmod.worldgen;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Gives a starter gift pack to players when they first join the world.
 */
public class SpawnChestGenerator {

    // Track players who have already received a gift pack (per world)
    private static final ConcurrentHashMap<UUID, Boolean> playersWithGiftPack = new ConcurrentHashMap<>();

    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Only process overworld
            if (player.serverLevel().dimension() != Level.OVERWORLD) {
                return;
            }

            // Check if player already has received a gift pack
            UUID playerId = player.getUUID();
            if (playersWithGiftPack.containsKey(playerId)) {
                return;
            }

            // Mark player as having received a gift pack
            playersWithGiftPack.put(playerId, Boolean.TRUE);

            // Give starter gift pack
            ItemStack giftPack = new ItemStack(NoitaCraft.STARTER_GIFT_PACK.get());
            player.getInventory().add(giftPack);
            NoitaCraft.LOGGER.info("Gave starter gift pack to player {}", player.getName().getString());
        }
    }
}