package com.noitacraft.noiracraftmod.spell;

import com.noitacraft.noiracraftmod.NoitaCraft;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.InputStream;
import java.util.*;

public class SpellRegistry extends SimplePreparableReloadListener<Map<String, SpellDefinition>> {
    private static final SpellRegistry INSTANCE = new SpellRegistry();
    private final Map<String, SpellDefinition> spellsById = new HashMap<>();
    private final Map<SpellType, List<SpellDefinition>> spellsByType = new EnumMap<>(SpellType.class);

    public static SpellRegistry getInstance() {
        return INSTANCE;
    }

    @Override
    protected Map<String, SpellDefinition> prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<String, SpellDefinition> spells = new HashMap<>();
        try {
            ResourceLocation location = ResourceLocation.parse("noitacraft:spells/noitacraft_spells.json");
            Optional<net.minecraft.server.packs.resources.Resource> resource = resourceManager.getResource(location);
            if (resource.isPresent()) {
                try (InputStream is = resource.get().open()) {
                    List<SpellDefinition> definitions = SpellDefinition.loadFromJson(is);
                    for (SpellDefinition def : definitions) {
                        spells.put(def.getId().toLowerCase(), def);
                    }
                }
            }
        } catch (Exception e) {
            NoitaCraft.LOGGER.error("Failed to load spells from JSON", e);
        }
        return spells;
    }

    @Override
    protected void apply(Map<String, SpellDefinition> spells, ResourceManager resourceManager, ProfilerFiller profiler) {
        spellsById.clear();
        spellsByType.clear();
        spellsById.putAll(spells);
        for (SpellDefinition def : spells.values()) {
            spellsByType.computeIfAbsent(def.getType(), k -> new ArrayList<>()).add(def);
        }
        NoitaCraft.LOGGER.info("Loaded {} spells from JSON", spells.size());
    }

    public SpellDefinition getSpell(String id) {
        return spellsById.get(id.toLowerCase());
    }

    public List<SpellDefinition> getSpellsByType(SpellType type) {
        return spellsByType.getOrDefault(type, Collections.emptyList());
    }

    public Collection<SpellDefinition> getAllSpells() {
        return spellsById.values();
    }

    public Collection<String> getAllSpellIds() {
        return spellsById.keySet();
    }

    public List<SpellDefinition> getSpellsSortedById() {
        List<SpellDefinition> sorted = new ArrayList<>(spellsById.values());
        sorted.sort(Comparator.comparing(SpellDefinition::getId));
        return sorted;
    }
}
