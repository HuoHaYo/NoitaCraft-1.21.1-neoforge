package com.noitacraft.noiracraftmod.wand;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.annotations.SerializedName;
import net.minecraft.resources.ResourceLocation;

public class WandDefinition {
    private final String id;
    private final String name;
    private final String texture;
    private final int textureIndex;
    
    private final boolean shuffle;
    private final int castDelay;
    private final int rechargeTime;
    private final int manaMax;
    private final int manaChargeSpeed;
    private final int capacity;
    private final float spread;
    private final int spellsPerCast;
    
    private final int gripX;
    private final int gripY;
    private final int tipX;
    private final int tipY;
    
    private final WandTier tier;
    private final WandType type;
    
    public enum WandTier {
        LEVEL_1(1, 30),
        LEVEL_2(2, 40),
        LEVEL_3(3, 60),
        LEVEL_4(4, 80),
        LEVEL_5(5, 100),
        LEVEL_6(6, 120),
        LEVEL_10(10, 200),
        SPECIAL(0, 0);
        
        private final int level;
        private final int baseCost;
        
        WandTier(int level, int baseCost) {
            this.level = level;
            this.baseCost = baseCost;
        }
        
        public int getLevel() { return level; }
        public int getBaseCost() { return baseCost; }
    }
    
    public enum WandType {
        STAFF("staff"),
        WAND("wand"),
        STICK("stick"),
        SPECIAL("special");
        
        private final String name;
        
        WandType(String name) {
            this.name = name;
        }
        
        public String getName() { return name; }
    }
    
    public WandDefinition(String id, String name, String texture, int textureIndex,
                          boolean shuffle, int castDelay, int rechargeTime,
                          int manaMax, int manaChargeSpeed, int capacity,
                          float spread, int spellsPerCast,
                          int gripX, int gripY, int tipX, int tipY,
                          WandTier tier, WandType type) {
        this.id = id;
        this.name = name;
        this.texture = texture;
        this.textureIndex = textureIndex;
        this.shuffle = shuffle;
        this.castDelay = castDelay;
        this.rechargeTime = rechargeTime;
        this.manaMax = manaMax;
        this.manaChargeSpeed = manaChargeSpeed;
        this.capacity = capacity;
        this.spread = spread;
        this.spellsPerCast = spellsPerCast;
        this.gripX = gripX;
        this.gripY = gripY;
        this.tipX = tipX;
        this.tipY = tipY;
        this.tier = tier;
        this.type = type;
    }
    
    public static WandDefinition fromJson(JsonObject json) {
        String id = json.get("id").getAsString();
        String name = json.get("name").getAsString();
        String texture = json.get("texture").getAsString();
        int textureIndex = json.get("texture_index").getAsInt();
        
        JsonObject stats = json.getAsJsonObject("stats");
        boolean shuffle = stats.get("shuffle").getAsBoolean();
        int castDelay = stats.get("cast_delay").getAsInt();
        int rechargeTime = stats.get("recharge_time").getAsInt();
        int manaMax = stats.get("mana_max").getAsInt();
        int manaChargeSpeed = stats.get("mana_charge_speed").getAsInt();
        int capacity = stats.get("capacity").getAsInt();
        float spread = stats.get("spread").getAsFloat();
        int spellsPerCast = stats.get("spells_per_cast").getAsInt();
        
        JsonObject sprite = json.getAsJsonObject("sprite");
        int gripX = sprite.get("grip_x").getAsInt();
        int gripY = sprite.get("grip_y").getAsInt();
        int tipX = sprite.get("tip_x").getAsInt();
        int tipY = sprite.get("tip_y").getAsInt();
        
        WandTier tier = WandTier.valueOf(json.get("tier").getAsString().toUpperCase());
        WandType type = WandType.valueOf(json.get("type").getAsString().toUpperCase());
        
        return new WandDefinition(id, name, texture, textureIndex,
                shuffle, castDelay, rechargeTime,
                manaMax, manaChargeSpeed, capacity,
                spread, spellsPerCast,
                gripX, gripY, tipX, tipY,
                tier, type);
    }
    
    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("id", id);
        json.addProperty("name", name);
        json.addProperty("texture", texture);
        json.addProperty("texture_index", textureIndex);
        
        JsonObject stats = new JsonObject();
        stats.addProperty("shuffle", shuffle);
        stats.addProperty("cast_delay", castDelay);
        stats.addProperty("recharge_time", rechargeTime);
        stats.addProperty("mana_max", manaMax);
        stats.addProperty("mana_charge_speed", manaChargeSpeed);
        stats.addProperty("capacity", capacity);
        stats.addProperty("spread", spread);
        stats.addProperty("spells_per_cast", spellsPerCast);
        json.add("stats", stats);
        
        JsonObject sprite = new JsonObject();
        sprite.addProperty("grip_x", gripX);
        sprite.addProperty("grip_y", gripY);
        sprite.addProperty("tip_x", tipX);
        sprite.addProperty("tip_y", tipY);
        json.add("sprite", sprite);
        
        json.addProperty("tier", tier.name().toLowerCase());
        json.addProperty("type", type.name().toLowerCase());
        
        return json;
    }
    
    public WandProperties createProperties() {
        return new WandProperties(shuffle, castDelay, rechargeTime,
                manaMax, manaChargeSpeed, capacity, spread, spellsPerCast);
    }
    
    public String getRegistryName() {
        return "wand_" + id;
    }
    
    public ResourceLocation getTextureLocation() {
        return ResourceLocation.parse("noitacraft:item/" + texture);
    }
    
    public String getId() { return id; }
    public String getName() { return name; }
    public String getTexture() { return texture; }
    public int getTextureIndex() { return textureIndex; }
    public boolean isShuffle() { return shuffle; }
    public int getCastDelay() { return castDelay; }
    public int getRechargeTime() { return rechargeTime; }
    public int getManaMax() { return manaMax; }
    public int getManaChargeSpeed() { return manaChargeSpeed; }
    public int getCapacity() { return capacity; }
    public float getSpread() { return spread; }
    public int getSpellsPerCast() { return spellsPerCast; }
    public int getGripX() { return gripX; }
    public int getGripY() { return gripY; }
    public int getTipX() { return tipX; }
    public int getTipY() { return tipY; }
    public WandTier getTier() { return tier; }
    public WandType getType() { return type; }
}
