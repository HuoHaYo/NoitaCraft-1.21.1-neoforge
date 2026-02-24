package com.noitacraft.noiracraftmod.wand;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.noitacraft.noiracraftmod.NoitaCraft;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

public class WandRegistry extends SimplePreparableReloadListener<List<WandDefinition>> {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String WAND_DATA_PATH = "noitacraft_wands.json";
    
    private static final WandRegistry INSTANCE = new WandRegistry();
    
    private final Map<String, WandDefinition> definitionsById = new HashMap<>();
    private final Map<String, WandDefinition> definitionsByRegistryName = new HashMap<>();
    private final List<WandDefinition> allDefinitions = new ArrayList<>();
    private final Map<WandDefinition.WandTier, List<WandDefinition>> definitionsByTier = new HashMap<>();
    private final Map<WandDefinition.WandType, List<WandDefinition>> definitionsByType = new HashMap<>();
    
    private boolean loaded = false;
    
    public static WandRegistry getInstance() {
        return INSTANCE;
    }
    
    @Override
    protected List<WandDefinition> prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        List<WandDefinition> definitions = new ArrayList<>();
        
        try {
            Optional<Resource> resource = resourceManager.getResource(
                    net.minecraft.resources.ResourceLocation.parse("noitacraft:data/wands/" + WAND_DATA_PATH)
            );
            
            if (resource.isPresent()) {
                try (InputStream inputStream = resource.get().open();
                     Reader reader = new InputStreamReader(inputStream, StandardCharsets.UTF_8)) {
                    JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
                    JsonArray wandsArray = json.getAsJsonArray("wands");
                    
                    for (JsonElement element : wandsArray) {
                        try {
                            WandDefinition definition = WandDefinition.fromJson(element.getAsJsonObject());
                            definitions.add(definition);
                        } catch (Exception e) {
                            NoitaCraft.LOGGER.warn("Failed to parse wand definition: {}", element, e);
                        }
                    }
                }
            } else {
                NoitaCraft.LOGGER.info("No wand data file found, using built-in definitions");
                definitions.addAll(createBuiltInDefinitions());
            }
        } catch (IOException e) {
            NoitaCraft.LOGGER.error("Failed to load wand definitions", e);
            definitions.addAll(createBuiltInDefinitions());
        }
        
        return definitions;
    }
    
    @Override
    protected void apply(List<WandDefinition> definitions, ResourceManager resourceManager, ProfilerFiller profiler) {
        definitionsById.clear();
        definitionsByRegistryName.clear();
        allDefinitions.clear();
        definitionsByTier.clear();
        definitionsByType.clear();
        
        for (WandDefinition definition : definitions) {
            definitionsById.put(definition.getId(), definition);
            definitionsByRegistryName.put(definition.getRegistryName(), definition);
            allDefinitions.add(definition);
            
            definitionsByTier.computeIfAbsent(definition.getTier(), k -> new ArrayList<>()).add(definition);
            definitionsByType.computeIfAbsent(definition.getType(), k -> new ArrayList<>()).add(definition);
        }
        
        allDefinitions.sort(Comparator.comparing(WandDefinition::getId));
        
        loaded = true;
        NoitaCraft.LOGGER.info("Loaded {} wand definitions", allDefinitions.size());
    }
    
    private List<WandDefinition> createBuiltInDefinitions() {
        List<WandDefinition> definitions = new ArrayList<>();
        
        definitions.add(new WandDefinition(
                "0000", "Spread Staff", "wand_0000", 0,
                false, 4, 1, 100, 5, 5, 1.0f, 1,
                2, 5, 21, 5,
                WandDefinition.WandTier.LEVEL_1, WandDefinition.WandType.STAFF
        ));
        
        definitions.add(new WandDefinition(
                "0001", "Burst Staff", "wand_0001", 1,
                true, 3, 1, 100, 5, 6, 0.0f, 1,
                2, 5, 19, 5,
                WandDefinition.WandTier.LEVEL_1, WandDefinition.WandType.STAFF
        ));
        
        definitions.add(new WandDefinition(
                "0002", "Eradication Staff", "wand_0002", 2,
                true, 3, 0, 100, 5, 7, 0.0f, 1,
                1, 6, 21, 6,
                WandDefinition.WandTier.LEVEL_2, WandDefinition.WandType.STAFF
        ));
        
        definitions.add(new WandDefinition(
                "0003", "Burst Wand", "wand_0003", 3,
                false, 3, 1, 80, 8, 2, 0.0f, 2,
                2, 4, 13, 4,
                WandDefinition.WandTier.LEVEL_1, WandDefinition.WandType.WAND
        ));
        
        definitions.add(new WandDefinition(
                "0004", "Eradication Staff", "wand_0004", 4,
                true, 3, 1, 120, 6, 6, 0.0f, 2,
                3, 4, 21, 4,
                WandDefinition.WandTier.LEVEL_2, WandDefinition.WandType.STAFF
        ));
        
        return definitions;
    }
    
    public Optional<WandDefinition> getDefinition(String id) {
        return Optional.ofNullable(definitionsById.get(id));
    }
    
    public Optional<WandDefinition> getDefinitionByRegistryName(String registryName) {
        return Optional.ofNullable(definitionsByRegistryName.get(registryName));
    }
    
    public List<WandDefinition> getAllDefinitions() {
        return Collections.unmodifiableList(allDefinitions);
    }
    
    public List<WandDefinition> getDefinitionsByTier(WandDefinition.WandTier tier) {
        return Collections.unmodifiableList(definitionsByTier.getOrDefault(tier, Collections.emptyList()));
    }
    
    public List<WandDefinition> getDefinitionsByType(WandDefinition.WandType type) {
        return Collections.unmodifiableList(definitionsByType.getOrDefault(type, Collections.emptyList()));
    }
    
    public List<WandDefinition> getShuffleWands() {
        return allDefinitions.stream()
                .filter(WandDefinition::isShuffle)
                .collect(Collectors.toList());
    }
    
    public List<WandDefinition> getNonShuffleWands() {
        return allDefinitions.stream()
                .filter(d -> !d.isShuffle())
                .collect(Collectors.toList());
    }
    
    public boolean isLoaded() {
        return loaded;
    }
    
    public int getWandCount() {
        return allDefinitions.size();
    }
    
    public static String generateWandDataJson(List<WandDefinition> definitions) {
        JsonObject root = new JsonObject();
        JsonArray wandsArray = new JsonArray();
        
        for (WandDefinition definition : definitions) {
            wandsArray.add(definition.toJson());
        }
        
        root.add("wands", wandsArray);
        return GSON.toJson(root);
    }
}
