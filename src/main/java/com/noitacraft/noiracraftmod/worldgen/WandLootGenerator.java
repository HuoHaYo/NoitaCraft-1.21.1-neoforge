package com.noitacraft.noiracraftmod.worldgen;

import com.noitacraft.noiracraftmod.NoitaCraft;
import com.noitacraft.noiracraftmod.wand.WandDefinition;
import com.noitacraft.noiracraftmod.wand.WandProperties;
import com.noitacraft.noiracraftmod.wand.ModWands;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class WandLootGenerator {
    private static final Random RANDOM = new Random();

    /**
     * Generate a random wand with properties based on the chest type and y-level
     */
    public static WandProperties generateWandProperties(ChestTypeManager.ChestType chestType, int yLevel) {
        // Determine rarity based on depth
        ChestTypeManager.WandRarity rarity = chestType.getRarity(yLevel);

        // Generate base properties
        return generateWandWithRarity(rarity, chestType, yLevel);
    }

    /**
     * Generate wand properties with specific rarity
     */
    private static WandProperties generateWandWithRarity(ChestTypeManager.WandRarity rarity,
                                                          ChestTypeManager.ChestType chestType,
                                                          int yLevel) {
        Random random = new Random();

        // Base values based on rarity
        int baseManaMax;
        int baseManaChargeSpeed;
        int baseCapacity;
        int baseCastDelay;
        int baseRechargeTime;
        float baseSpread;

        switch (rarity) {
            case EPIC:
                baseManaMax = 300 + random.nextInt(250);
                baseManaChargeSpeed = 40 + random.nextInt(60);
                baseCapacity = 6 + random.nextInt(8);
                baseCastDelay = 1 + random.nextInt(5);
                baseRechargeTime = 2 + random.nextInt(8);
                baseSpread = random.nextFloat() * 3.0f;
                break;
            case RARE:
                baseManaMax = 200 + random.nextInt(150);
                baseManaChargeSpeed = 25 + random.nextInt(35);
                baseCapacity = 4 + random.nextInt(5);
                baseCastDelay = 3 + random.nextInt(8);
                baseRechargeTime = 5 + random.nextInt(12);
                baseSpread = random.nextFloat() * 5.0f;
                break;
            case UNCOMMON:
                baseManaMax = 150 + random.nextInt(100);
                baseManaChargeSpeed = 15 + random.nextInt(25);
                baseCapacity = 3 + random.nextInt(4);
                baseCastDelay = 5 + random.nextInt(10);
                baseRechargeTime = 10 + random.nextInt(15);
                baseSpread = random.nextFloat() * 8.0f;
                break;
            case COMMON:
            default:
                baseManaMax = 80 + random.nextInt(70);
                baseManaChargeSpeed = 8 + random.nextInt(15);
                baseCapacity = 2 + random.nextInt(3);
                baseCastDelay = 8 + random.nextInt(12);
                baseRechargeTime = 15 + random.nextInt(20);
                baseSpread = 5.0f + random.nextFloat() * 10.0f;
                break;
        }

        // Apply random variation (±10%)
        float variationMultiplier = 0.9f + random.nextFloat() * 0.2f;
        baseManaMax = (int) (baseManaMax * variationMultiplier);
        baseManaChargeSpeed = (int) (baseManaChargeSpeed * variationMultiplier);
        baseCastDelay = (int) (baseCastDelay * variationMultiplier);
        baseRechargeTime = (int) (baseRechargeTime * variationMultiplier);

        // Small chance for mega randomizer (+100%~300%)
        if (random.nextDouble() < 0.1) {
            float megaMultiplier = 1.0f + random.nextFloat() * 2.0f; // 1.0~3.0
            baseManaMax = (int) (baseManaMax * megaMultiplier);
            baseManaChargeSpeed = (int) (baseManaChargeSpeed * megaMultiplier);
            NoitaCraft.LOGGER.info("Mega wand generated! Multiplier: {}", megaMultiplier);
        }

        // Add some randomness to capacity based on tier
        baseCapacity = Math.max(1, baseCapacity + random.nextInt(3) - 1);

        // Shuffle chance based on capacity
        boolean shuffle = random.nextDouble() < 0.3;

        // Spells per cast
        int spellsPerCast = random.nextDouble() < 0.15 ? Math.min(baseCapacity, 1 + random.nextInt(3)) : 1;

        // Adjust for shuffle wand
        if (shuffle) {
            baseCapacity += 2;
            baseCastDelay = Math.max(1, baseCastDelay - 2);
        }

        // Ensure values are within reasonable bounds
        baseManaMax = Math.max(50, Math.min(1000, baseManaMax));
        baseManaChargeSpeed = Math.max(1, Math.min(200, baseManaChargeSpeed));
        baseCapacity = Math.max(1, Math.min(26, baseCapacity));
        baseCastDelay = Math.max(0, Math.min(30, baseCastDelay));
        baseRechargeTime = Math.max(1, Math.min(60, baseRechargeTime));
        baseSpread = Math.max(-10.0f, Math.min(20.0f, baseSpread));

        return new WandProperties(
                shuffle,
                baseCastDelay,
                baseRechargeTime,
                baseManaMax,
                baseManaChargeSpeed,
                baseCapacity,
                baseSpread,
                spellsPerCast
        );
    }

    /**
     * Check if a wand should spawn based on position and chest type
     */
    public static boolean shouldSpawnWand(ChestTypeManager.ChestType chestType, int yLevel) {
        double spawnChance = chestType.getSpawnChance(yLevel);
        return RANDOM.nextDouble() < spawnChance;
    }

    /**
     * Check if the wand should have an always-cast spell
     */
    public static boolean shouldHaveAlwaysCast(ChestTypeManager.ChestType chestType) {
        return RANDOM.nextDouble() < chestType.getAlwaysCastChance();
    }

    /**
     * Get a random preferred spell from the chest type
     */
    public static String getPreferredSpell(ChestTypeManager.ChestType chestType) {
        List<String> spells = chestType.getPreferredSpells();
        if (spells.isEmpty()) {
            return "spark_bolt";
        }
        return spells.get(RANDOM.nextInt(spells.size()));
    }

    /**
     * Get all available wands sorted by tier
     */
    public static List<WandDefinition> getWandsByTier(WandDefinition.WandTier tier) {
        Map<String, WandDefinition> definitions = ModWands.getDefinitions();
        List<WandDefinition> result = new ArrayList<>();

        for (WandDefinition def : definitions.values()) {
            if (def.getTier() == tier) {
                result.add(def);
            }
        }

        return result;
    }

    /**
     * Get a random wand from the pool, weighted by tier
     */
    public static WandDefinition getRandomWand(ChestTypeManager.WandRarity rarity) {
        Map<String, WandDefinition> definitions = ModWands.getDefinitions();

        if (definitions.isEmpty()) {
            NoitaCraft.LOGGER.warn("No wand definitions loaded, returning default");
            return null;
        }

        // Filter wands by rarity/tier
        List<WandDefinition> eligibleWands = new ArrayList<>();
        WandDefinition.WandTier minTier;

        switch (rarity) {
            case EPIC:
                minTier = WandDefinition.WandTier.LEVEL_6;
                break;
            case RARE:
                minTier = WandDefinition.WandTier.LEVEL_4;
                break;
            case UNCOMMON:
                minTier = WandDefinition.WandTier.LEVEL_2;
                break;
            case COMMON:
            default:
                minTier = WandDefinition.WandTier.LEVEL_1;
                break;
        }

        for (WandDefinition def : definitions.values()) {
            if (def.getTier().getLevel() >= minTier.getLevel()) {
                eligibleWands.add(def);
            }
        }

        if (eligibleWands.isEmpty()) {
            // If no wands match, use any available wand
            eligibleWands.addAll(definitions.values());
        }

        return eligibleWands.get(RANDOM.nextInt(eligibleWands.size()));
    }
}