package com.noitacraft.noiracraftmod.wand;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.noitacraft.noiracraftmod.NoitaCraft;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ModWands {
    public static final DeferredRegister.Items WANDS = DeferredRegister.createItems(NoitaCraft.MODID);

    private static final Map<String, DeferredItem<WandItem>> REGISTERED_WANDS = new HashMap<>();
    private static final List<DeferredItem<WandItem>> WAND_LIST = new ArrayList<>();
    private static final Map<String, WandDefinition> DEFINITIONS = new HashMap<>();

    static {
        loadWandsFromJson();
    }
    
    private static void loadWandsFromJson() {
        try (InputStream is = ModWands.class.getResourceAsStream("/data/noitacraft/wands/noitacraft_wands.json")) {
            if (is != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    JsonArray wandsArray = root.getAsJsonArray("wands");
                    
                    for (JsonElement element : wandsArray) {
                        try {
                            JsonObject wandJson = element.getAsJsonObject();
                            WandDefinition definition = WandDefinition.fromJson(wandJson);
                            DEFINITIONS.put(definition.getId(), definition);
                            registerWandFromDefinition(definition);
                        } catch (Exception e) {
                            NoitaCraft.LOGGER.warn("Failed to parse wand definition: {}", element, e);
                        }
                    }
                    
                    NoitaCraft.LOGGER.info("Loaded {} wand definitions from JSON", DEFINITIONS.size());
                }
            } else {
                NoitaCraft.LOGGER.warn("Could not find noitacraft_wands.json");
            }
        } catch (IOException e) {
            NoitaCraft.LOGGER.error("Failed to load wand definitions", e);
        }
    }
    
    public static DeferredItem<WandItem> register(String name, java.util.function.Supplier<WandItem> supplier) {
        DeferredItem<WandItem> item = WANDS.register(name, supplier);
        REGISTERED_WANDS.put(name, item);
        WAND_LIST.add(item);
        return item;
    }
    
    public static DeferredItem<WandItem> registerWandFromDefinition(WandDefinition definition) {
        String registryName = definition.getRegistryName();
        
        if (REGISTERED_WANDS.containsKey(registryName)) {
            return REGISTERED_WANDS.get(registryName);
        }
        
        DeferredItem<WandItem> wandItem = WANDS.register(registryName,
                () -> new WandItem(new Item.Properties(), definition::createProperties));
        
        REGISTERED_WANDS.put(registryName, wandItem);
        WAND_LIST.add(wandItem);
        
        return wandItem;
    }
    
    public static Map<String, DeferredItem<WandItem>> getRegisteredWands() {
        return Collections.unmodifiableMap(REGISTERED_WANDS);
    }
    
    public static List<DeferredItem<WandItem>> getWandList() {
        return Collections.unmodifiableList(WAND_LIST);
    }
    
    public static List<DeferredItem<WandItem>> getSortedWandList() {
        List<DeferredItem<WandItem>> sorted = new ArrayList<>(WAND_LIST);
        sorted.sort(Comparator.comparing(w -> w.getId().getPath()));
        return sorted;
    }
    
    public static DeferredItem<WandItem> getWand(String registryName) {
        return REGISTERED_WANDS.get(registryName);
    }
    
    public static Optional<WandDefinition> getDefinition(String id) {
        return Optional.ofNullable(DEFINITIONS.get(id));
    }
    
    public static Map<String, WandDefinition> getDefinitions() {
        return Collections.unmodifiableMap(DEFINITIONS);
    }
    
    public static int getWandCount() {
        return REGISTERED_WANDS.size();
    }

    /**
     * Get wands by category (regular vs special).
     * @param regular true for regular wands (STAFF, WAND, STICK), false for special wands
     * @return list of wands in the category
     */
    public static List<DeferredItem<WandItem>> getWandsByCategory(boolean regular) {
        List<DeferredItem<WandItem>> result = new ArrayList<>();
        for (DeferredItem<WandItem> wand : WAND_LIST) {
            WandDefinition definition = DEFINITIONS.get(wand.getId().getPath().replace("wand_", ""));
            if (definition != null) {
                boolean isSpecial = definition.getType() == WandDefinition.WandType.SPECIAL ||
                        definition.getTier() == WandDefinition.WandTier.SPECIAL;
                if (regular != isSpecial) {
                    result.add(wand);
                }
            } else {
                // For hardcoded wands without definitions, include in regular
                if (regular) {
                    result.add(wand);
                }
            }
        }
        return result;
    }

    /**
     * Get the first wand of a category for creative tab icons.
     * @param regular true for regular wands, false for special wands
     * @return the first wand in the category, or first wand in list as fallback
     */
    public static DeferredItem<WandItem> getFirstWandOfCategory(boolean regular) {
        List<DeferredItem<WandItem>> wands = getWandsByCategory(regular);
        if (!wands.isEmpty()) {
            return wands.get(0);
        }
        // Fallback to first wand in the list
        if (!WAND_LIST.isEmpty()) {
            return WAND_LIST.get(0);
        }
        return null;
    }
}
