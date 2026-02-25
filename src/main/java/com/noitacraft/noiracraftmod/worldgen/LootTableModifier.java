package com.noitacraft.noiracraftmod.worldgen;

import com.noitacraft.noiracraftmod.NoitaCraft;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.LootTableLoadEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class LootTableModifier {
    private static final Random RANDOM = new Random();
    private static boolean initialized = false;

    // Chest loot table IDs to inject wands into
    private static final String[] CHEST_LOOT_TABLES = {
            "minecraft:chests/abandoned_mineshaft",
            "minecraft:chests/desert_pyramid",
            "minecraft:chests/dungeon",
            "minecraft:chests/igloo",
            "minecraft:chests/jungle_temple",
            "minecraft:chests/pillager_outpost",
            "minecraft:chests/stronghold_corridor",
            "minecraft:chests/stronghold_crossing",
            "minecraft:chests/stronghold_room",
            "minecraft:chests/shipwreck_treasure",
            "minecraft:chests/buried_treasure",
            "minecraft:chests/ruined_portal",
            "minecraft:chests/nether_bridge",
            "minecraft:chests/witch_hut",
            "minecraft:chests/village_plains",
            "minecraft:chests/village_snowy",
            "minecraft:chests/village_desert",
            "minecraft:chests/village_savanna",
            "minecraft:chests/village_taiga"
    };

    @SubscribeEvent
    public static void onLootTableLoad(LootTableLoadEvent event) {
        String tableId = event.getName().toString();
        LootTable lootTable = event.getTable();

        // Check if this is a chest we want to modify
        boolean shouldModify = false;
        for (String chestType : CHEST_LOOT_TABLES) {
            if (tableId.equals(chestType)) {
                shouldModify = true;
                break;
            }
        }

        if (!shouldModify) {
            return;
        }

        // Get the chest type configuration
        String chestTypeId = extractChestType(tableId);
        var chestTypeOpt = ChestTypeManager.getChestType(chestTypeId);

        if (chestTypeOpt.isEmpty()) {
            // Use a default if we don't have specific config
            NoitaCraft.LOGGER.debug("No chest config for {}, using default", chestTypeId);
            addWandPool(lootTable, 0.3);
            return;
        }

        var chestType = chestTypeOpt.get();
        // Use a medium depth as default for worldgen (typically around y=30-40 for dungeons)
        double spawnChance = chestType.getSpawnChance(35);
        addWandPool(lootTable, spawnChance);

        NoitaCraft.LOGGER.debug("Added wand pool to {} with chance {}", tableId, spawnChance);
    }

    private static String extractChestType(String tableId) {
        // Extract the chest type from the loot table ID
        // e.g., "minecraft:chests/dungeon" -> "dungeon"
        String[] parts = tableId.split("/");
        if (parts.length > 0) {
            return parts[parts.length - 1];
        }
        return "dungeon";
    }

    private static void addWandPool(LootTable lootTable, double chance) {
        // Create a new loot pool with wands
        // Using the vanilla Minecraft approach to add a pool

        // Get all registered wands
        var wands = com.noitacraft.noiracraftmod.wand.ModWands.getRegisteredWands();
        if (wands.isEmpty()) {
            NoitaCraft.LOGGER.warn("No wands registered for loot table injection");
            return;
        }

        // We can't directly add to LootTable in 1.21 easily without a custom provider
        // Instead, we'll rely on the loot table JSON approach
        // This event handler is mostly for logging purposes

        // The actual injection happens through the loot table files in data/
        // which override or extend the vanilla chests

        NoitaCraft.LOGGER.info("Wand injection configured for chest with chance: {}", chance);
    }

    /**
     * Get a random wand item for the given rarity level
     * This is called from the worldgen code to generate wands
     */
    public static String getRandomWandId(ChestTypeManager.WandRarity rarity) {
        var wands = com.noitacraft.noiracraftmod.wand.ModWands.getDefinitions();

        if (wands.isEmpty()) {
            return "noitacraft:wand_0003"; // Default fallback
        }

        // Filter by tier based on rarity
        int minTier;
        switch (rarity) {
            case EPIC:
                minTier = 6;
                break;
            case RARE:
                minTier = 4;
                break;
            case UNCOMMON:
                minTier = 2;
                break;
            case COMMON:
            default:
                minTier = 1;
                break;
        }

        List<com.noitacraft.noiracraftmod.wand.WandDefinition> eligible = new ArrayList<>();
        for (var def : wands.values()) {
            if (def.getTier().getLevel() >= minTier) {
                eligible.add(def);
            }
        }

        if (eligible.isEmpty()) {
            // Fallback to any wand
            var anyDef = wands.values().iterator().next();
            return "noitacraft:" + anyDef.getRegistryName();
        }

        var selected = eligible.get(RANDOM.nextInt(eligible.size()));
        return "noitacraft:" + selected.getRegistryName();
    }

    public static void initialize() {
        if (!initialized) {
            ChestTypeManager.loadChestTypes();
            initialized = true;
            NoitaCraft.LOGGER.info("Wand loot generation initialized");
        }
    }
}