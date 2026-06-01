package com.noitacraft.noiracraftmod.spell;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;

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
    private final ShapeType shapeType;
    private final boolean isExhaustive;
    // New fields for trigger support
    private final boolean isTriggered;
    private final int triggerCount;
    private final float damage;
    private final float speed;
    private final float explosionRadius;
    private final boolean isAlwaysCast;
    // Modifier fields
    private final float manaCostModifier;
    private final float damageMultiplier;
    private final float speedMultiplier;
    private final int modifierApplications;
    // Material spell fields
    private final String blockId;
    private final boolean isFluid;
    private final int tintColor;

    public SpellDefinition(String id, String name, String description, String texture,
                          SpellType type, int manaCost, int castDelay, int rechargeTime,
                          int maxUses, float spread, int spellCount, boolean isUnlimited,
                          int price, List<String> spawnLevels, List<Float> spawnProbabilities,
                          boolean neverUnlimited, String spawnRequiresFlag,
                          ShapeType shapeType, boolean isExhaustive,
                          boolean isTriggered, int triggerCount, float damage, float speed,
                          float explosionRadius, boolean isAlwaysCast,
                          float manaCostModifier, float damageMultiplier, float speedMultiplier,
                          int modifierApplications,
                          String blockId, boolean isFluid, int tintColor) {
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
        this.shapeType = shapeType;
        this.isExhaustive = isExhaustive;
        this.isTriggered = isTriggered;
        this.triggerCount = triggerCount;
        this.damage = damage;
        this.speed = speed;
        this.explosionRadius = explosionRadius;
        this.isAlwaysCast = isAlwaysCast;
        this.manaCostModifier = manaCostModifier;
        this.damageMultiplier = damageMultiplier;
        this.speedMultiplier = speedMultiplier;
        this.modifierApplications = modifierApplications;
        this.blockId = blockId;
        this.isFluid = isFluid;
        this.tintColor = tintColor;
    }

    // Backward compatible constructor
    public SpellDefinition(String id, String name, String description, String texture,
                          SpellType type, int manaCost, int castDelay, int rechargeTime,
                          int maxUses, float spread, int spellCount, boolean isUnlimited,
                          int price, List<String> spawnLevels, List<Float> spawnProbabilities,
                          boolean neverUnlimited, String spawnRequiresFlag) {
        this(id, name, description, texture, type, manaCost, castDelay, rechargeTime,
             maxUses, spread, spellCount, isUnlimited, price, spawnLevels, spawnProbabilities,
             neverUnlimited, spawnRequiresFlag, ShapeType.NONE, false,
             false, 0, 0.0f, 1.0f, 0.0f, false,
             0.0f, 1.0f, 1.0f, 1,
             "", false, 0xFFFFFFFF);
    }

    // Getters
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
    public ShapeType getShapeType() { return shapeType; }
    public boolean isExhaustive() { return isExhaustive; }
    public boolean isTriggered() { return isTriggered; }
    public int getTriggerCount() { return triggerCount; }
    public float getDamage() { return damage; }
    public float getSpeed() { return speed; }
    public float getExplosionRadius() { return explosionRadius; }
    public boolean isAlwaysCast() { return isAlwaysCast; }
    public float getManaCostModifier() { return manaCostModifier; }
    public float getDamageMultiplier() { return damageMultiplier; }
    public float getSpeedMultiplier() { return speedMultiplier; }
    public int getModifierApplications() { return modifierApplications; }
    public String getBlockId() { return blockId; }
    public boolean isFluid() { return isFluid; }
    public int getTintColor() { return tintColor; }

    public SpellData createSpellData() {
        SpellData.Builder builder = SpellData.builder(id.toLowerCase(), type)
                .manaCost(manaCost)
                .castDelay(castDelay)
                .rechargeTime(rechargeTime)
                .spread(spread)
                .spellCount(spellCount)
                .exhaustive(isExhaustive)
                .triggered(isTriggered)
                .triggerCount(triggerCount)
                .damage(damage)
                .speed(speed)
                .alwaysCast(isAlwaysCast)
                .description(description);

        // shapeType() overwrites triggerCount with ShapeType.ordinal() — only call for MULTICAST
        if (type == SpellType.MULTICAST) {
            builder.shapeType(shapeType);
        }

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

        // Parse shapeType for MULTICAST spells
        ShapeType shapeType = ShapeType.NONE;
        if (json.has("shape_type")) {
            String shapeStr = json.get("shape_type").getAsString().toUpperCase();
            try {
                shapeType = ShapeType.valueOf(shapeStr);
            } catch (IllegalArgumentException e) {
                // Invalid shape type, use NONE
            }
        } else if (type == SpellType.MULTICAST) {
            // Infer shape type from spell ID for backward compatibility
            String upperId = id.toUpperCase();
            if (upperId.contains("BURST_X")) {
                shapeType = ShapeType.BURST;
            } else if (upperId.contains("BURST")) {
                shapeType = ShapeType.BURST;
            } else if (upperId.contains("SCATTER")) {
                shapeType = ShapeType.SCATTER;
            } else if (upperId.contains("I_SHAPE")) {
                shapeType = ShapeType.I_SHAPE;
            } else if (upperId.contains("Y_SHAPE")) {
                shapeType = ShapeType.Y_SHAPE;
            } else if (upperId.contains("T_SHAPE")) {
                shapeType = ShapeType.T_SHAPE;
            } else if (upperId.contains("W_SHAPE")) {
                shapeType = ShapeType.W_SHAPE;
            } else if (upperId.contains("CIRCLE")) {
                shapeType = ShapeType.CIRCLE;
            } else if (upperId.contains("PENTAGRAM")) {
                shapeType = ShapeType.PENTAGRAM;
            }
        }

        boolean isExhaustive = json.has("is_exhaustive") && json.get("is_exhaustive").getAsBoolean();
        // BURST_X is always exhaustive
        if (id.toUpperCase().contains("BURST_X")) {
            isExhaustive = true;
        }

        // New trigger fields
        boolean isTriggered = json.has("is_triggered") && json.get("is_triggered").getAsBoolean();
        int triggerCount = json.has("trigger_count") ? json.get("trigger_count").getAsInt() : 0;
        float damage = json.has("damage") ? json.get("damage").getAsFloat() : 0.0f;
        float speed = json.has("speed") ? json.get("speed").getAsFloat() : 1.0f;
        float explosionRadius = json.has("explosion_radius") ? json.get("explosion_radius").getAsFloat() : 0.0f;
        boolean isAlwaysCast = json.has("always_cast") && json.get("always_cast").getAsBoolean();

        // Modifier fields
        float manaCostModifier = json.has("mana_cost_modifier") ? json.get("mana_cost_modifier").getAsFloat() : 0.0f;
        float damageMultiplier = json.has("damage_multiplier") ? json.get("damage_multiplier").getAsFloat() : 1.0f;
        float speedMultiplier = json.has("speed_multiplier") ? json.get("speed_multiplier").getAsFloat() : 1.0f;
        int modifierApplications = json.has("modifier_applications") ? json.get("modifier_applications").getAsInt() : 1;

        // Material spell fields
        String blockId = json.has("block_id") ? json.get("block_id").getAsString() : "";
        boolean isFluid = json.has("is_fluid") && json.get("is_fluid").getAsBoolean();
        int tintColor = json.has("tint_color") ? json.get("tint_color").getAsInt() : 0xFFFFFFFF;

        return new SpellDefinition(id, name, description, texture, type, manaCost, castDelay,
                rechargeTime, maxUses, spread, spellCount, isUnlimited, price,
                spawnLevels, spawnProbabilities, neverUnlimited, spawnRequiresFlag,
                shapeType, isExhaustive, isTriggered, triggerCount, damage, speed,
                explosionRadius, isAlwaysCast, manaCostModifier, damageMultiplier,
                speedMultiplier, modifierApplications, blockId, isFluid, tintColor);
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
        if (shapeType != ShapeType.NONE) {
            json.addProperty("shape_type", shapeType.name());
        }
        if (isExhaustive) {
            json.addProperty("is_exhaustive", true);
        }
        if (isTriggered) {
            json.addProperty("is_triggered", true);
        }
        if (triggerCount > 0) {
            json.addProperty("trigger_count", triggerCount);
        }
        if (damage != 0.0f) {
            json.addProperty("damage", damage);
        }
        if (speed != 1.0f) {
            json.addProperty("speed", speed);
        }
        if (explosionRadius != 0.0f) {
            json.addProperty("explosion_radius", explosionRadius);
        }
        if (isAlwaysCast) {
            json.addProperty("always_cast", true);
        }
        if (!blockId.isEmpty()) {
            json.addProperty("block_id", blockId);
        }
        if (isFluid) {
            json.addProperty("is_fluid", true);
        }
        if (tintColor != 0xFFFFFFFF) {
            json.addProperty("tint_color", tintColor);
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