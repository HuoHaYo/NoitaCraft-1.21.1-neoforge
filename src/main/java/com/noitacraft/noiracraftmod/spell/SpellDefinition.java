package com.noitacraft.noiracraftmod.spell;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class SpellDefinition {
    private final String id;
    private final String name;
    private final String description;
    private final String texture;
    private final SpellType type;
    private final int manaCost;
    private final int castDelay;
    private final int rechargeTime;
    private final int maxUses;
    private final float spread;
    private final int spellCount;
    private final boolean isUnlimited;
    private final int price;
    private final List<String> spawnLevels;
    private final List<Float> spawnProbabilities;
    private final boolean neverUnlimited;
    private final String spawnRequiresFlag;

    public SpellDefinition(String id, String name, String description, String texture,
                          SpellType type, int manaCost, int castDelay, int rechargeTime,
                          int maxUses, float spread, int spellCount, boolean isUnlimited,
                          int price, List<String> spawnLevels, List<Float> spawnProbabilities,
                          boolean neverUnlimited, String spawnRequiresFlag) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.texture = texture;
        this.type = type;
        this.manaCost = manaCost;
        this.castDelay = castDelay;
        this.rechargeTime = rechargeTime;
        this.maxUses = maxUses;
        this.spread = spread;
        this.spellCount = spellCount;
        this.isUnlimited = isUnlimited;
        this.price = price;
        this.spawnLevels = spawnLevels;
        this.spawnProbabilities = spawnProbabilities;
        this.neverUnlimited = neverUnlimited;
        this.spawnRequiresFlag = spawnRequiresFlag;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getTexture() { return texture; }
    public SpellType getType() { return type; }
    public int getManaCost() { return manaCost; }
    public int getCastDelay() { return castDelay; }
    public int getRechargeTime() { return rechargeTime; }
    public int getMaxUses() { return maxUses; }
    public float getSpread() { return spread; }
    public int getSpellCount() { return spellCount; }
    public boolean isUnlimited() { return isUnlimited; }
    public int getPrice() { return price; }
    public List<String> getSpawnLevels() { return spawnLevels; }
    public List<Float> getSpawnProbabilities() { return spawnProbabilities; }
    public boolean isNeverUnlimited() { return neverUnlimited; }
    public String getSpawnRequiresFlag() { return spawnRequiresFlag; }

    public SpellData createSpellData() {
        SpellData.Builder builder = SpellData.builder(id.toLowerCase(), type)
                .manaCost(manaCost)
                .castDelay(castDelay)
                .rechargeTime(rechargeTime)
                .spread(spread)
                .spellCount(spellCount);

        if (isUnlimited && !neverUnlimited) {
            builder.unlimited();
        } else {
            builder.uses(maxUses);
        }

        return builder.build();
    }

    public static SpellDefinition fromJson(JsonObject json) {
        String id = json.get("id").getAsString();
        String name = json.has("name") ? json.get("name").getAsString() : id;
        String description = json.has("description") ? json.get("description").getAsString() : "";
        String texture = json.has("texture") ? json.get("texture").getAsString() : id.toLowerCase();

        SpellType type = SpellType.PROJECTILE;
        if (json.has("type")) {
            String typeStr = json.get("type").getAsString().toUpperCase();
            type = SpellType.valueOf(typeStr);
        }

        int manaCost = json.has("mana_cost") ? json.get("mana_cost").getAsInt() : 10;
        int castDelay = json.has("cast_delay") ? json.get("cast_delay").getAsInt() : 0;
        int rechargeTime = json.has("recharge_time") ? json.get("recharge_time").getAsInt() : 0;
        int maxUses = json.has("max_uses") ? json.get("max_uses").getAsInt() : -1;
        float spread = json.has("spread") ? json.get("spread").getAsFloat() : 0.0f;
        int spellCount = json.has("spell_count") ? json.get("spell_count").getAsInt() : 1;
        boolean isUnlimited = json.has("is_unlimited") ? json.get("is_unlimited").getAsBoolean() : (maxUses <= 0);
        int price = json.has("price") ? json.get("price").getAsInt() : 100;

        List<String> spawnLevels = new ArrayList<>();
        if (json.has("spawn_levels")) {
            JsonArray levelsArray = json.getAsJsonArray("spawn_levels");
            for (JsonElement elem : levelsArray) {
                spawnLevels.add(elem.getAsString());
            }
        }

        List<Float> spawnProbabilities = new ArrayList<>();
        if (json.has("spawn_probabilities")) {
            JsonArray probsArray = json.getAsJsonArray("spawn_probabilities");
            for (JsonElement elem : probsArray) {
                spawnProbabilities.add(elem.getAsFloat());
            }
        }

        boolean neverUnlimited = json.has("never_unlimited") && json.get("never_unlimited").getAsBoolean();
        String spawnRequiresFlag = json.has("spawn_requires_flag") ? json.get("spawn_requires_flag").getAsString() : null;

        return new SpellDefinition(id, name, description, texture, type, manaCost, castDelay,
                rechargeTime, maxUses, spread, spellCount, isUnlimited, price,
                spawnLevels, spawnProbabilities, neverUnlimited, spawnRequiresFlag);
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("name", name);
        json.addProperty("description", description);
        json.addProperty("texture", texture);
        json.addProperty("type", type.name());
        json.addProperty("mana_cost", manaCost);
        json.addProperty("cast_delay", castDelay);
        json.addProperty("recharge_time", rechargeTime);
        json.addProperty("max_uses", maxUses);
        json.addProperty("spread", spread);
        json.addProperty("spell_count", spellCount);
        json.addProperty("is_unlimited", isUnlimited);
        json.addProperty("price", price);
        json.addProperty("never_unlimited", neverUnlimited);
        if (spawnRequiresFlag != null) {
            json.addProperty("spawn_requires_flag", spawnRequiresFlag);
        }

        JsonArray levelsArray = new JsonArray();
        for (String level : spawnLevels) {
            levelsArray.add(level);
        }
        json.add("spawn_levels", levelsArray);

        JsonArray probsArray = new JsonArray();
        for (Float prob : spawnProbabilities) {
            probsArray.add(prob);
        }
        json.add("spawn_probabilities", probsArray);

        return json;
    }

    public static List<SpellDefinition> loadFromJson(InputStream inputStream) {
        List<SpellDefinition> definitions = new ArrayList<>();
        try {
            JsonParser parser = new JsonParser();
            JsonObject root = parser.parse(new InputStreamReader(inputStream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray spells = root.getAsJsonArray("spells");

            for (JsonElement elem : spells) {
                JsonObject spellJson = elem.getAsJsonObject();
                definitions.add(SpellDefinition.fromJson(spellJson));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return definitions;
    }
}
