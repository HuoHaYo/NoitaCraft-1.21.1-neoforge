package com.noitacraft.noiracraftmod.spell;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
    private final boolean isExhaustive;
    private final float damage;
    private final float speed;
    private final boolean isAlwaysCast;
    private final SpellExecutionData execution;
    // Material spell fields
    private final String blockId;
    private final boolean isFluid;
    private final int tintColor;

    public SpellDefinition(String id, String name, String description, String texture,
                          SpellType type, int manaCost, int castDelay, int rechargeTime,
                          int maxUses, float spread, int spellCount, boolean isUnlimited,
                          int price, List<String> spawnLevels, List<Float> spawnProbabilities,
                          boolean neverUnlimited, String spawnRequiresFlag,
                          boolean isExhaustive, float damage, float speed,
                          boolean isAlwaysCast, SpellExecutionData execution,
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
        this.isExhaustive = isExhaustive;
        this.damage = damage;
        this.speed = speed;
        this.isAlwaysCast = isAlwaysCast;
        this.execution = execution == null ? SpellExecutionData.DEFAULT : execution;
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
             neverUnlimited, spawnRequiresFlag, false,
             0.0f, 1.0f, false, SpellExecutionData.DEFAULT,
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
    public ShapeType getShapeType() { return execution.shape(); }
    public boolean isExhaustive() { return isExhaustive; }
    public boolean isTriggered() { return execution.hasTrigger(); }
    public int getTriggerCount() { return execution.triggerCount(); }
    public TriggerType getTriggerType() { return execution.triggerType(); }
    public float getDamage() { return damage; }
    public float getSpeed() { return speed; }
    public float getExplosionRadius() { return execution.explosionRadius(); }
    public boolean isAlwaysCast() { return isAlwaysCast; }
    public float getManaCostModifier() { return execution.manaCostModifier(); }
    public float getDamageMultiplier() { return execution.damageMultiplier(); }
    public float getSpeedMultiplier() { return execution.speedMultiplier(); }
    public int getModifierApplications() { return execution.modifierApplications(); }
    public SpellExecutionData getExecution() { return execution; }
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
                .damage(damage)
                .speed(speed)
                .alwaysCast(isAlwaysCast)
                .execution(execution)
                .description(description);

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

        // Explicit trigger fields. Legacy definitions are inferred by ID once at load
        // time, so the casting engine itself never needs to guess from spellCount.
        boolean isTriggered = json.has("is_triggered") && json.get("is_triggered").getAsBoolean();
        int triggerCount = json.has("trigger_count") ? json.get("trigger_count").getAsInt() : 0;
        TriggerType triggerType = TriggerType.NONE;
        if (json.has("trigger_type")) {
            triggerType = TriggerType.valueOf(json.get("trigger_type").getAsString().toUpperCase());
        } else if (isTriggered) {
            triggerType = TriggerType.HIT;
        } else if (type == SpellType.PROJECTILE || type == SpellType.STATIC_PROJECTILE
                || type == SpellType.MATERIAL) {
            String upperId = id.toUpperCase();
            if (upperId.contains("DEATH_TRIGGER")) {
                triggerType = TriggerType.DEATH;
            } else if (upperId.contains("TIMER")) {
                triggerType = TriggerType.TIMER;
            } else if (upperId.contains("TRIGGER")) {
                triggerType = TriggerType.HIT;
            }
        }
        if (triggerType != TriggerType.NONE && triggerCount <= 0) {
            triggerCount = 1;
        }

        int projectileCount = json.has("projectile_count")
            ? json.get("projectile_count").getAsInt()
            : ((type == SpellType.PROJECTILE || type == SpellType.STATIC_PROJECTILE
                || type == SpellType.MATERIAL) ? Math.max(1, spellCount) : 1);
        float damage = json.has("damage") ? json.get("damage").getAsFloat() : 0.0f;
        float speed = json.has("speed") ? json.get("speed").getAsFloat() : 1.0f;
        float explosionRadius = json.has("explosion_radius") ? json.get("explosion_radius").getAsFloat() : 0.0f;
        boolean isAlwaysCast = json.has("always_cast") && json.get("always_cast").getAsBoolean();

        // Modifier fields
        float manaCostModifier = json.has("mana_cost_modifier") ? json.get("mana_cost_modifier").getAsFloat() : 0.0f;
        float damageMultiplier = json.has("damage_multiplier") ? json.get("damage_multiplier").getAsFloat() : 1.0f;
        float speedMultiplier = json.has("speed_multiplier") ? json.get("speed_multiplier").getAsFloat() : 1.0f;
        float projectileCountMultiplier = json.has("projectile_count_multiplier")
            ? json.get("projectile_count_multiplier").getAsFloat() : 1.0f;
        int modifierApplications = json.has("modifier_applications") ? json.get("modifier_applications").getAsInt() : 1;
        boolean light = json.has("light") && json.get("light").getAsBoolean();
        float homingStrength = json.has("homing_strength") ? json.get("homing_strength").getAsFloat() : 0.0f;
        if (json.has("homing") && json.get("homing").getAsBoolean() && homingStrength <= 0.0f) {
            homingStrength = 0.5f;
        }
        float criticalChance = json.has("critical_chance") ? json.get("critical_chance").getAsFloat() : 0.0f;
        int timerDelayTicks = json.has("timer_delay_ticks") ? json.get("timer_delay_ticks").getAsInt() : 60;
        int lifetimeTicks = json.has("lifetime_ticks") ? json.get("lifetime_ticks").getAsInt() : 100;

        // Extended modifier effects (trail / bounce / path / color / piercing / hit-effect / ...).
        String trail = json.has("trail") ? json.get("trail").getAsString() : "";
        int bounceCount = json.has("bounce_count") ? json.get("bounce_count").getAsInt() : 0;
        String pathType = json.has("path_type") ? json.get("path_type").getAsString() : "";
        int color = json.has("color") ? json.get("color").getAsInt() : 0xFFFFFFFF;
        boolean piercing = json.has("piercing") && json.get("piercing").getAsBoolean();
        boolean penetrating = json.has("penetrating") && json.get("penetrating").getAsBoolean();
        String hitEffect = json.has("hit_effect") ? json.get("hit_effect").getAsString() : "";
        int lifetimeDelta = json.has("lifetime_delta") ? json.get("lifetime_delta").getAsInt() : 0;
        float gravityModifier = json.has("gravity_modifier") ? json.get("gravity_modifier").getAsFloat() : 1.0f;
        float knockback = json.has("knockback") ? json.get("knockback").getAsFloat() : 0.0f;
        String homingType = json.has("homing_type") ? json.get("homing_type").getAsString() : "";
        SpellModifierExtras modifierExtras = new SpellModifierExtras(
            trail, bounceCount, pathType, color, piercing, penetrating, hitEffect,
            lifetimeDelta, gravityModifier, knockback, homingType);

        SpellExecutionData execution = new SpellExecutionData(
            shapeType, triggerType, triggerCount, projectileCount,
            manaCostModifier, damageMultiplier, speedMultiplier, projectileCountMultiplier,
            modifierApplications, explosionRadius, light, homingStrength, criticalChance,
            timerDelayTicks, lifetimeTicks, modifierExtras
        );

        // Material spell fields
        String blockId = json.has("block_id") ? json.get("block_id").getAsString() : "";
        boolean isFluid = json.has("is_fluid") && json.get("is_fluid").getAsBoolean();
        int tintColor = json.has("tint_color") ? json.get("tint_color").getAsInt() : 0xFFFFFFFF;

        return new SpellDefinition(id, name, description, texture, type, manaCost, castDelay,
                rechargeTime, maxUses, spread, spellCount, isUnlimited, price,
                spawnLevels, spawnProbabilities, neverUnlimited, spawnRequiresFlag,
                isExhaustive, damage, speed, isAlwaysCast, execution,
                blockId, isFluid, tintColor);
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
        if (execution.shape() != ShapeType.NONE) {
            json.addProperty("shape_type", execution.shape().name());
        }
        if (isExhaustive) {
            json.addProperty("is_exhaustive", true);
        }
        if (execution.hasTrigger()) {
            json.addProperty("is_triggered", true);
            json.addProperty("trigger_type", execution.triggerType().name());
        }
        if (execution.triggerCount() > 0) {
            json.addProperty("trigger_count", execution.triggerCount());
        }
        if (execution.projectileCount() != 1) {
            json.addProperty("projectile_count", execution.projectileCount());
        }
        if (damage != 0.0f) {
            json.addProperty("damage", damage);
        }
        if (speed != 1.0f) {
            json.addProperty("speed", speed);
        }
        if (execution.explosionRadius() != 0.0f) {
            json.addProperty("explosion_radius", execution.explosionRadius());
        }
        if (isAlwaysCast) {
            json.addProperty("always_cast", true);
        }
        if (execution.manaCostModifier() != 0.0f) {
            json.addProperty("mana_cost_modifier", execution.manaCostModifier());
        }
        if (execution.damageMultiplier() != 1.0f) {
            json.addProperty("damage_multiplier", execution.damageMultiplier());
        }
        if (execution.speedMultiplier() != 1.0f) {
            json.addProperty("speed_multiplier", execution.speedMultiplier());
        }
        if (execution.projectileCountMultiplier() != 1.0f) {
            json.addProperty("projectile_count_multiplier", execution.projectileCountMultiplier());
        }
        if (execution.modifierApplications() != 1) {
            json.addProperty("modifier_applications", execution.modifierApplications());
        }
        if (execution.light()) {
            json.addProperty("light", true);
        }
        if (execution.homingStrength() != 0.0f) {
            json.addProperty("homing_strength", execution.homingStrength());
        }
        if (execution.criticalChance() != 0.0f) {
            json.addProperty("critical_chance", execution.criticalChance());
        }
        if (execution.timerDelayTicks() != 60) {
            json.addProperty("timer_delay_ticks", execution.timerDelayTicks());
        }
        if (execution.lifetimeTicks() != 100) {
            json.addProperty("lifetime_ticks", execution.lifetimeTicks());
        }
        SpellModifierExtras extras = execution.extras();
        if (extras != null && extras.hasAny()) {
            if (!extras.trail().isEmpty()) json.addProperty("trail", extras.trail());
            if (extras.bounceCount() > 0) json.addProperty("bounce_count", extras.bounceCount());
            if (!extras.pathType().isEmpty()) json.addProperty("path_type", extras.pathType());
            if (extras.color() != 0xFFFFFFFF) json.addProperty("color", extras.color());
            if (extras.piercing()) json.addProperty("piercing", true);
            if (extras.penetrating()) json.addProperty("penetrating", true);
            if (!extras.hitEffect().isEmpty()) json.addProperty("hit_effect", extras.hitEffect());
            if (extras.lifetimeDelta() != 0) json.addProperty("lifetime_delta", extras.lifetimeDelta());
            if (extras.gravityModifier() != 1.0f) json.addProperty("gravity_modifier", extras.gravityModifier());
            if (extras.knockback() != 0.0f) json.addProperty("knockback", extras.knockback());
            if (!extras.homingType().isEmpty()) json.addProperty("homing_type", extras.homingType());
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

    /** Fail fast with the spell id in the error instead of failing during a cast. */
    public void validate() {
        String prefix = "Spell '" + id + "': ";
        if (id == null || id.isBlank() || !id.matches("[A-Z0-9_]+")) {
            throw new IllegalArgumentException(prefix + "id must match [A-Z0-9_]+");
        }
        if (spellCount < 1) {
            throw new IllegalArgumentException(prefix + "spell_count must be >= 1");
        }
        if (type == SpellType.MULTICAST && !isExhaustive && spellCount < 2) {
            throw new IllegalArgumentException(prefix + "MULTICAST requires spell_count >= 2");
        }
        if (type == SpellType.DIVIDE_BY && spellCount < 2) {
            throw new IllegalArgumentException(prefix + "DIVIDE_BY requires spell_count >= 2");
        }
        if (execution.hasTrigger() && type != SpellType.PROJECTILE
                && type != SpellType.STATIC_PROJECTILE && type != SpellType.MATERIAL) {
            throw new IllegalArgumentException(prefix + "built-in trigger is only valid on projectile-like spells");
        }
        if (type == SpellType.LAMBDA && !Set.of(
                "ALPHA", "GAMMA", "TAU", "OMEGA", "MU", "PHI", "SIGMA", "ZETA")
                .contains(id.toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException(prefix + "has no registered Lambda behavior");
        }
        if (isAlwaysCast && type != SpellType.MODIFIER && type != SpellType.PROJECTILE
                && type != SpellType.STATIC_PROJECTILE && type != SpellType.MATERIAL) {
            throw new IllegalArgumentException(prefix + "always_cast currently supports modifiers and projectile-like spells");
        }
        if (spawnLevels.size() != spawnProbabilities.size()) {
            throw new IllegalArgumentException(prefix + "spawn_levels and spawn_probabilities must have equal length");
        }
    }

    public static List<SpellDefinition> loadFromJson(InputStream inputStream) {
        List<SpellDefinition> definitions = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        try {
            JsonParser parser = new JsonParser();
            JsonObject root = parser.parse(new InputStreamReader(inputStream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray spells = root.getAsJsonArray("spells");

            for (JsonElement elem : spells) {
                JsonObject spellJson = elem.getAsJsonObject();
                SpellDefinition definition = SpellDefinition.fromJson(spellJson);
                definition.validate();
                String normalizedId = definition.getId().toLowerCase(Locale.ROOT);
                if (!ids.add(normalizedId)) {
                    throw new IllegalArgumentException("Duplicate spell id: " + definition.getId());
                }
                definitions.add(definition);
            }
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid NoitaCraft spell definition file", e);
        }
        return definitions;
    }
}
