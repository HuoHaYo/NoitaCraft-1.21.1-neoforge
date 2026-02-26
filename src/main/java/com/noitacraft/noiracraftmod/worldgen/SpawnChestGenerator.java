package com.noitacraft.noiracraftmod.worldgen;

import com.noitacraft.noiracraftmod.NoitaCraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates a starter chest near the player when they first join the world.
 * The chest contains wands and spells for new players.
 */
public class SpawnChestGenerator {

    private static final ResourceKey<LootTable> SPAWN_CHEST_LOOT_TABLE = ResourceKey.create(
            Registries.LOOT_TABLE,
            ResourceLocation.parse("noitacraft:chests/spawn_chest")
    );
    private static final int MIN_RADIUS = 5;
    private static final int MAX_RADIUS = 15;

    // Track players who have already received a chest (per world)
    private static final ConcurrentHashMap<UUID, Boolean> playersWithChest = new ConcurrentHashMap<>();

    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            ServerLevel level = player.serverLevel();

            // Only process overworld
            if (level.dimension() != Level.OVERWORLD) {
                return;
            }

            // Check if player already has a chest
            UUID playerId = player.getUUID();
            if (playersWithChest.containsKey(playerId)) {
                return;
            }

            // Mark player as having received a chest
            playersWithChest.put(playerId, Boolean.TRUE);

            // Generate chest near the player
            generateSpawnChest(level, player);
        }
    }

    @SubscribeEvent
    public static void onWorldTick(LevelTickEvent.Post event) {
        // Clean up the map when world unloads (optional optimization)
        if (event.getLevel().isClientSide()) {
            return;
        }
    }

    private static void generateSpawnChest(ServerLevel level, ServerPlayer player) {
        BlockPos playerPos = player.blockPosition();
        Random random = new Random(level.getSeed() ^ player.getUUID().hashCode());

        // Find a suitable position for the chest near the player
        BlockPos chestPos = findSuitablePosition(level, playerPos, random);

        if (chestPos == null) {
            NoitaCraft.LOGGER.warn("Could not find suitable position for spawn chest near player {}", player.getName().getString());
            return;
        }

        // Place the chest
        BlockState chestState = Blocks.CHEST.defaultBlockState();
        level.setBlockAndUpdate(chestPos, chestState);

        // Fill the chest with loot
        if (level.getBlockEntity(chestPos) instanceof ChestBlockEntity chestEntity) {
            fillChestWithLoot(level, chestEntity, random);
        }

        NoitaCraft.LOGGER.info("Spawn chest placed at {} for player {}", chestPos, player.getName().getString());
    }

    private static BlockPos findSuitablePosition(ServerLevel level, BlockPos playerPos, Random random) {
        // Try to find a position at increasing radii from player
        for (int radius = MIN_RADIUS; radius <= MAX_RADIUS; radius++) {
            // Try multiple angles at this radius
            for (int attempt = 0; attempt < 16; attempt++) {
                int angle = random.nextInt(360);
                double radians = Math.toRadians(angle);

                int x = playerPos.getX() + (int) (radius * Math.cos(radians));
                int z = playerPos.getZ() + (int) (radius * Math.sin(radians));

                // Find a suitable Y level (walkable surface)
                BlockPos testPos = findSurfacePos(level, x, z);

                if (testPos != null && isPositionSafe(level, testPos)) {
                    return testPos;
                }
            }
        }

        // Fallback: try positions directly adjacent to player
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos testPos = playerPos.relative(direction, MIN_RADIUS);
            BlockPos surfacePos = findSurfacePos(level, testPos.getX(), testPos.getZ());
            if (surfacePos != null && isPositionSafe(level, surfacePos)) {
                return surfacePos;
            }
        }

        // Last resort: just place it right next to the player
        // Try to find any safe position near the player
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    BlockPos testPos = playerPos.offset(dx, dy, dz);
                    if (isPositionSafe(level, testPos)) {
                        return testPos;
                    }
                }
            }
        }

        // Absolute last resort: player position (force it)
        return playerPos;
    }

    private static BlockPos findSurfacePos(ServerLevel level, int x, int z) {
        // Start from the top and go down to find a surface
        int topY = Math.min(level.getMaxBuildHeight() - 1, level.getHeight() + 10);
        BlockPos.MutableBlockPos mutablePos = new BlockPos.MutableBlockPos(x, topY, z);

        // Go down until we find a solid block with air above
        while (mutablePos.getY() > level.getMinBuildHeight()) {
            BlockState state = level.getBlockState(mutablePos);
            if (!state.isAir() && state.isSolid()) {
                // Found a solid block, check if there's air above
                BlockPos above = mutablePos.above();
                if (level.getBlockState(above).isAir()) {
                    return above;
                }
            }
            mutablePos.move(Direction.DOWN);
        }

        return null;
    }

    private static boolean isPositionSafe(ServerLevel level, BlockPos pos) {
        // Check if the position and position above are air
        BlockState state = level.getBlockState(pos);
        BlockState stateAbove = level.getBlockState(pos.above());

        if (!state.isAir() || !stateAbove.isAir()) {
            return false;
        }

        // Check if the block below is solid
        BlockState stateBelow = level.getBlockState(pos.below());
        return stateBelow.isSolid();
    }

    private static void fillChestWithLoot(ServerLevel level, ChestBlockEntity chest, Random random) {
        // Directly add items to the chest instead of using loot table
        // Get wand items from the registry
        var wands = com.noitacraft.noiracraftmod.wand.ModWands.getWandList();
        var spells = com.noitacraft.noiracraftmod.spell.ModSpells.getAllSpells();

        if (wands.isEmpty()) {
            NoitaCraft.LOGGER.warn("No wands registered for spawn chest");
            return;
        }

        // Add one wand
        int wandIndex = random.nextInt(wands.size());
        var wandItem = wands.get(wandIndex);
        chest.setItem(0, new net.minecraft.world.item.ItemStack(wandItem.get()));

        // Add 1-2 spells
        int numSpells = 1 + random.nextInt(2);
        int slotIndex = 1;
        for (int i = 0; i < numSpells && !spells.isEmpty(); i++) {
            var spellList = new java.util.ArrayList<>(spells.values());
            int spellIndex = random.nextInt(spellList.size());
            var spellItem = spellList.get(spellIndex);
            chest.setItem(slotIndex, new net.minecraft.world.item.ItemStack(spellItem.get()));
            slotIndex++;
        }

        NoitaCraft.LOGGER.info("Spawn chest filled with {} and {} spells", wandItem.getId(), numSpells);
    }
}