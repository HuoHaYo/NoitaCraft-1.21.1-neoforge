package com.noitacraft.noiracraftmod.spell;

import com.noitacraft.noiracraftmod.NoitaCraft;
import com.noitacraft.noiracraftmod.spell.material.MaterialSpellItem;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ModSpells {
    public static final DeferredRegister.Items SPELLS = DeferredRegister.createItems(NoitaCraft.MODID);

    private static final Map<String, DeferredItem<SpellItem>> SPELLS_BY_ID = new HashMap<>();
    private static final Map<SpellType, List<DeferredItem<SpellItem>>> SPELLS_BY_TYPE = new HashMap<>();

    static {
        loadSpellsFromJson();
    }

    private static void loadSpellsFromJson() {
        try (InputStream is = ModSpells.class.getResourceAsStream("/data/noitacraft/spells/noitacraft_spells.json")) {
            if (is == null) {
                NoitaCraft.LOGGER.warn("Could not find noitacraft_spells.json");
                return;
            }

            InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8);
            com.google.gson.JsonParser parser = new com.google.gson.JsonParser();
            com.google.gson.JsonObject root = parser.parse(reader).getAsJsonObject();
            com.google.gson.JsonArray spells = root.getAsJsonArray("spells");

            for (com.google.gson.JsonElement elem : spells) {
                com.google.gson.JsonObject spellJson = elem.getAsJsonObject();
                SpellDefinition definition = SpellDefinition.fromJson(spellJson);
                registerSpell(definition);
            }

            NoitaCraft.LOGGER.info("Loaded {} spells from JSON", SPELLS_BY_ID.size());
        } catch (Exception e) {
            NoitaCraft.LOGGER.error("Failed to load spells from JSON", e);
        }
    }

    private static void registerSpell(SpellDefinition definition) {
        String id = definition.getId().toLowerCase();

        if (SPELLS_BY_ID.containsKey(id)) {
            return;
        }

        DeferredItem<SpellItem> spellItem;
        if (definition.getType() == SpellType.MATERIAL) {
            spellItem = castMaterial(SPELLS.register("spell_" + id,
                () -> new MaterialSpellItem(new Item.Properties(), definition::createSpellData,
                    definition.getBlockId(), definition.isFluid(), definition.getTintColor())));
        } else {
            spellItem = SPELLS.register("spell_" + id,
                () -> new SpellItem(new Item.Properties(), definition::createSpellData));
        }

        SPELLS_BY_ID.put(id, spellItem);
        SPELLS_BY_TYPE.computeIfAbsent(definition.getType(), k -> new ArrayList<>()).add(spellItem);
    }

    @SuppressWarnings("unchecked")
    private static DeferredItem<SpellItem> castMaterial(DeferredItem<?> item) {
        return (DeferredItem<SpellItem>) item;
    }

    public static DeferredItem<SpellItem> getSpell(String id) {
        return SPELLS_BY_ID.get(id.toLowerCase());
    }

    public static List<DeferredItem<SpellItem>> getSpellsByType(SpellType type) {
        return SPELLS_BY_TYPE.getOrDefault(type, new ArrayList<>());
    }

    public static List<DeferredItem<SpellItem>> getSortedSpellList() {
        List<DeferredItem<SpellItem>> sorted = new ArrayList<>(SPELLS_BY_ID.values());
        sorted.sort(Comparator.comparing(item -> item.getId().toString()));
        return sorted;
    }

    public static Map<String, DeferredItem<SpellItem>> getAllSpells() {
        return SPELLS_BY_ID;
    }

    /**
     * Get the first spell of a specific type, used for creative tab icon
     */
    public static DeferredItem<SpellItem> getFirstSpellOfType(SpellType type) {
        List<DeferredItem<SpellItem>> spells = SPELLS_BY_TYPE.get(type);
        if (spells != null && !spells.isEmpty()) {
            return spells.get(0);
        }
        // Fallback to first spell in the map
        if (!SPELLS_BY_ID.isEmpty()) {
            return SPELLS_BY_ID.values().iterator().next();
        }
        return null;
    }

    /**
     * Get all spell types that have registered spells
     */
    public static SpellType[] getActiveSpellTypes() {
        return SPELLS_BY_TYPE.keySet().toArray(new SpellType[0]);
    }
}
