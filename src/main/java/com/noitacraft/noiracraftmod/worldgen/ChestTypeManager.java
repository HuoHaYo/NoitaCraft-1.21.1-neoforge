package com.noitacraft.noiracraftmod.worldgen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.noitacraft.noiracraftmod.NoitaCraft;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public class ChestTypeManager {
    private static final Gson GSON = new Gson();
    private static final List<ChestType> CHEST_TYPES = new ArrayList<>();

    public static class ChestType {
        private final String id;
        private final int baseWeight;
        private final int minHeight;
        private final int maxHeight;
        private final List<String> preferredSpells;
        private final double alwaysCastChance;

        public ChestType(String id, int baseWeight, int minHeight, int maxHeight,
                        List<String> preferredSpells, double alwaysCastChance) {
            this.id = id;
            this.baseWeight = baseWeight;
            this.minHeight = minHeight;
            this.maxHeight = maxHeight;
            this.preferredSpells = preferredSpells;
            this.alwaysCastChance = alwaysCastChance;
        }

        public String getId() { return id; }
        public int getBaseWeight() { return baseWeight; }
        public int getMinHeight() { return minHeight; }
        public int getMaxHeight() { return maxHeight; }
        public List<String> getPreferredSpells() { return preferredSpells; }
        public double getAlwaysCastChance() { return alwaysCastChance; }

        public double getSpawnChance(int yLevel) {
            // Lower y-level = higher chance
            double heightFactor = 1.0 - ((double) yLevel / 128.0);
            // Clamp to ensure it's between 0 and 1
            heightFactor = Math.max(0.0, Math.min(1.0, heightFactor));
            // The lower the chest (y-level), the higher the chance
            return (baseWeight / 100.0) * (0.3 + 0.7 * heightFactor);
        }

        public WandRarity getRarity(int yLevel) {
            // Deeper = rarer but better wands
            double depthFactor = (double) yLevel / 128.0;
            double roll = Math.random();

            if (depthFactor < 0.2) {
                // Very deep - high chance of rare/epic
                if (roll < 0.05) return WandRarity.EPIC;
                if (roll < 0.20) return WandRarity.RARE;
                if (roll < 0.50) return WandRarity.UNCOMMON;
                return WandRarity.COMMON;
            } else if (depthFactor < 0.4) {
                // Deep
                if (roll < 0.02) return WandRarity.EPIC;
                if (roll < 0.12) return WandRarity.RARE;
                if (roll < 0.40) return WandRarity.UNCOMMON;
                return WandRarity.COMMON;
            } else if (depthFactor < 0.6) {
                // Medium depth
                if (roll < 0.01) return WandRarity.RARE;
                if (roll < 0.25) return WandRarity.UNCOMMON;
                return WandRarity.COMMON;
            } else {
                // Near surface - mostly common
                if (roll < 0.05) return WandRarity.UNCOMMON;
                return WandRarity.COMMON;
            }
        }
    }

    public enum WandRarity {
        COMMON(1.0),
        UNCOMMON(1.5),
        RARE(2.5),
        EPIC(4.0);

        private final double multiplier;

        WandRarity(double multiplier) {
            this.multiplier = multiplier;
        }

        public double getMultiplier() { return multiplier; }
    }

    public static void loadChestTypes() {
        try (InputStream is = ChestTypeManager.class.getResourceAsStream("/data/noitacraft/worldgen/chest_types.json")) {
            if (is != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    JsonArray chestTypesArray = root.getAsJsonArray("chest_types");

                    for (JsonElement element : chestTypesArray) {
                        try {
                            JsonObject obj = element.getAsJsonObject();
                            String id = obj.get("id").getAsString();
                            int baseWeight = obj.get("base_weight").getAsInt();
                            int minHeight = obj.get("min_height").getAsInt();
                            int maxHeight = obj.get("max_height").getAsInt();
                            double alwaysCastChance = obj.get("always_cast_chance").getAsDouble();

                            List<String> preferredSpells = new ArrayList<>();
                            JsonArray spellsArray = obj.getAsJsonArray("preferred_spells");
                            for (JsonElement spellElement : spellsArray) {
                                preferredSpells.add(spellElement.getAsString());
                            }

                            CHEST_TYPES.add(new ChestType(id, baseWeight, minHeight, maxHeight, preferredSpells, alwaysCastChance));
                        } catch (Exception e) {
                            NoitaCraft.LOGGER.warn("Failed to parse chest type: {}", element, e);
                        }
                    }

                    NoitaCraft.LOGGER.info("Loaded {} chest types from configuration", CHEST_TYPES.size());
                }
            } else {
                NoitaCraft.LOGGER.warn("Could not find chest_types.json, using defaults");
                loadDefaultChestTypes();
            }
        } catch (IOException e) {
            NoitaCraft.LOGGER.error("Failed to load chest types", e);
            loadDefaultChestTypes();
        }
    }

    private static void loadDefaultChestTypes() {
        CHEST_TYPES.clear();
        CHEST_TYPES.add(new ChestType("dungeon", 30, 0, 40, List.of("spark_bolt", "light_bullet"), 0.05));
        CHEST_TYPES.add(new ChestType("desert_pyramid", 25, 0, 60, List.of("bomb", "explosion"), 0.08));
        CHEST_TYPES.add(new ChestType("jungle_temple", 25, 0, 60, List.of("spark_bolt", "homing"), 0.08));
        CHEST_TYPES.add(new ChestType("nether_bridge", 40, 31, 40, List.of("fireball", "explosion"), 0.15));
        CHEST_TYPES.add(new ChestType("stronghold", 50, 0, 30, List.of("magic_missile", "fireball"), 0.20));
    }

    public static List<ChestType> getChestTypes() {
        return Collections.unmodifiableList(CHEST_TYPES);
    }

    public static Optional<ChestType> getChestType(String id) {
        return CHEST_TYPES.stream()
                .filter(ct -> ct.getId().equals(id))
                .findFirst();
    }
}