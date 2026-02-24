package com.noitacraft.noiracraftmod.wand;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.noitacraft.noiracraftmod.NoitaCraft;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class WandGenerator {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Random RANDOM = new Random(42);
    
    private static final String[] WAND_NAMES = {
        "Spread", "Burst", "Eradication", "Blast", "Bolt", "Beam", "Sinister", "Explosion",
        "Deadly", "Rusty", "Old", "New", "Shiny", "Lethal", "Dangerous", "Large", "Enormous",
        "Tiny", "Small", "Big", "Pretty", "Terrifying", "Confusing", "Mystery", "Superior",
        "Inferior", "Destructive", "Chaotic", "Lawful", "Good", "Bad", "Neutral", "Worn",
        "Polished", "Waxen", "Strong", "Weak", "Complex", "Tactical", "Horrifying", "Scary",
        "Scratched", "Untested", "Prototype", "Type A", "Type B", "Type X", "Secret", "Special",
        "Unique", "Mega", "Super", "Giga", "Turbo", "Hyper", "Alpha", "Omega", "Extreme",
        "Vanilla", "Flavourful", "Sturdy", "Solid", "Used", "Unused", "Grey", "Gray",
        "Sepia", "Secretly", "Actual", "Genuine", "Powerful", "Double", "Triple", "Stereo",
        "Ancient", "Antique", "Rustic", "Artisan", "Slick", "Slim", "Bulky", "Heavy",
        "Efficient", "Fast", "Quick", "Rapid", "Slow", "Veteran", "Agile"
    };
    
    private static final String[] WAND_TYPES = {"Staff", "Wand", "Stick"};
    
    public static List<WandDefinition> generateAllWands(int count) {
        List<WandDefinition> definitions = new ArrayList<>();
        
        for (int i = 0; i < count; i++) {
            WandDefinition def = generateWand(i);
            definitions.add(def);
        }
        
        return definitions;
    }
    
    public static WandDefinition generateWand(int index) {
        String id = String.format("%04d", index);
        String texture = "wand_" + id;
        
        String name = generateName(index);
        WandDefinition.WandType type = determineType(name);
        WandDefinition.WandTier tier = determineTier(index);
        
        boolean shuffle = RANDOM.nextDouble() < 0.3;
        int castDelay = generateCastDelay(tier, shuffle);
        int rechargeTime = generateRechargeTime(tier);
        int manaMax = generateManaMax(tier);
        int manaChargeSpeed = generateManaChargeSpeed(tier);
        int capacity = generateCapacity(tier, shuffle);
        float spread = generateSpread(tier);
        int spellsPerCast = generateSpellsPerCast(capacity, tier);
        
        int gripX = 1 + RANDOM.nextInt(3);
        int gripY = 3 + RANDOM.nextInt(5);
        int tipX = 7 + RANDOM.nextInt(15);
        int tipY = gripY;
        
        return new WandDefinition(
                id, name, texture, index,
                shuffle, castDelay, rechargeTime,
                manaMax, manaChargeSpeed, capacity,
                spread, spellsPerCast,
                gripX, gripY, tipX, tipY,
                tier, type
        );
    }
    
    private static String generateName(int index) {
        String prefix = WAND_NAMES[index % WAND_NAMES.length];
        String type = WAND_TYPES[index % WAND_TYPES.length];
        return prefix + " " + type;
    }
    
    private static WandDefinition.WandType determineType(String name) {
        if (name.contains("Staff")) return WandDefinition.WandType.STAFF;
        if (name.contains("Stick")) return WandDefinition.WandType.STICK;
        return WandDefinition.WandType.WAND;
    }
    
    private static WandDefinition.WandTier determineTier(int index) {
        int tier = index % 8;
        return switch (tier) {
            case 0 -> WandDefinition.WandTier.LEVEL_1;
            case 1 -> WandDefinition.WandTier.LEVEL_2;
            case 2 -> WandDefinition.WandTier.LEVEL_3;
            case 3 -> WandDefinition.WandTier.LEVEL_4;
            case 4 -> WandDefinition.WandTier.LEVEL_5;
            case 5 -> WandDefinition.WandTier.LEVEL_6;
            case 6 -> WandDefinition.WandTier.LEVEL_10;
            default -> WandDefinition.WandTier.SPECIAL;
        };
    }
    
    private static int generateCastDelay(WandDefinition.WandTier tier, boolean shuffle) {
        int base = switch (tier) {
            case LEVEL_1 -> 15;
            case LEVEL_2 -> 12;
            case LEVEL_3 -> 8;
            case LEVEL_4 -> 5;
            case LEVEL_5 -> 3;
            case LEVEL_6 -> 1;
            case LEVEL_10 -> 0;
            case SPECIAL -> 2;
        };
        
        int variation = RANDOM.nextInt(6) - 3;
        return Math.max(0, base + variation);
    }
    
    private static int generateRechargeTime(WandDefinition.WandTier tier) {
        int base = switch (tier) {
            case LEVEL_1 -> 30;
            case LEVEL_2 -> 25;
            case LEVEL_3 -> 20;
            case LEVEL_4 -> 15;
            case LEVEL_5 -> 10;
            case LEVEL_6 -> 5;
            case LEVEL_10 -> 2;
            case SPECIAL -> 8;
        };
        
        int variation = RANDOM.nextInt(11) - 5;
        return Math.max(1, base + variation);
    }
    
    private static int generateManaMax(WandDefinition.WandTier tier) {
        int base = switch (tier) {
            case LEVEL_1 -> 100;
            case LEVEL_2 -> 150;
            case LEVEL_3 -> 200;
            case LEVEL_4 -> 280;
            case LEVEL_5 -> 380;
            case LEVEL_6 -> 500;
            case LEVEL_10 -> 750;
            case SPECIAL -> 300;
        };
        
        int variation = RANDOM.nextInt(base / 5) - (base / 10);
        return Math.max(50, base + variation);
    }
    
    private static int generateManaChargeSpeed(WandDefinition.WandTier tier) {
        int base = switch (tier) {
            case LEVEL_1 -> 5;
            case LEVEL_2 -> 10;
            case LEVEL_3 -> 20;
            case LEVEL_4 -> 35;
            case LEVEL_5 -> 50;
            case LEVEL_6 -> 80;
            case LEVEL_10 -> 150;
            case SPECIAL -> 30;
        };
        
        int variation = RANDOM.nextInt(base / 4) - (base / 8);
        return Math.max(1, base + variation);
    }
    
    private static int generateCapacity(WandDefinition.WandTier tier, boolean shuffle) {
        int base = switch (tier) {
            case LEVEL_1 -> 3;
            case LEVEL_2 -> 4;
            case LEVEL_3 -> 5;
            case LEVEL_4 -> 7;
            case LEVEL_5 -> 9;
            case LEVEL_6 -> 12;
            case LEVEL_10 -> 20;
            case SPECIAL -> 8;
        };
        
        if (shuffle) {
            base += 2;
        }
        
        int variation = RANDOM.nextInt(3);
        return Math.min(26, Math.max(2, base + variation));
    }
    
    private static float generateSpread(WandDefinition.WandTier tier) {
        float base = switch (tier) {
            case LEVEL_1 -> 5.0f;
            case LEVEL_2 -> 4.0f;
            case LEVEL_3 -> 3.0f;
            case LEVEL_4 -> 2.0f;
            case LEVEL_5 -> 1.0f;
            case LEVEL_6 -> 0.5f;
            case LEVEL_10 -> 0.0f;
            case SPECIAL -> 2.0f;
        };
        
        float variation = (RANDOM.nextFloat() * 4.0f) - 2.0f;
        return Math.max(-10.0f, Math.min(20.0f, base + variation));
    }
    
    private static int generateSpellsPerCast(int capacity, WandDefinition.WandTier tier) {
        if (tier == WandDefinition.WandTier.SPECIAL || tier == WandDefinition.WandTier.LEVEL_10) {
            return 1 + RANDOM.nextInt(Math.min(3, capacity));
        }
        
        if (RANDOM.nextDouble() < 0.1) {
            return Math.min(capacity, 2 + RANDOM.nextInt(2));
        }
        
        return 1;
    }
    
    public static void generateWandDataFile(List<WandDefinition> definitions, Path outputPath) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("version", "1.0");
        root.addProperty("description", "NoitaCraft Wand Definitions - Auto-generated");
        root.addProperty("total_wands", definitions.size());
        
        JsonArray wandsArray = new JsonArray();
        for (WandDefinition def : definitions) {
            wandsArray.add(def.toJson());
        }
        root.add("wands", wandsArray);
        
        Files.createDirectories(outputPath.getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(outputPath)) {
            GSON.toJson(root, writer);
        }
        
        NoitaCraft.LOGGER.info("Generated wand data file at: {}", outputPath);
    }
    
    public static void generateModelFiles(List<WandDefinition> definitions, Path modelsDir) throws IOException {
        Files.createDirectories(modelsDir);
        
        for (WandDefinition def : definitions) {
            JsonObject model = new JsonObject();
            model.addProperty("parent", "item/handheld");
            
            JsonObject textures = new JsonObject();
            textures.addProperty("layer0", "noitacraft:item/" + def.getTexture());
            model.add("textures", textures);
            
            Path modelPath = modelsDir.resolve(def.getRegistryName() + ".json");
            try (BufferedWriter writer = Files.newBufferedWriter(modelPath)) {
                GSON.toJson(model, writer);
            }
        }
        
        NoitaCraft.LOGGER.info("Generated {} model files in: {}", definitions.size(), modelsDir);
    }
    
    public static Map<String, String> generateLangEntries(List<WandDefinition> definitions) {
        Map<String, String> entries = new HashMap<>();
        
        for (WandDefinition def : definitions) {
            String key = "item.noitacraft." + def.getRegistryName();
            entries.put(key, def.getName());
        }
        
        return entries;
    }
}
