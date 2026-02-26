package com.noitacraft.noiracraftmod.wand;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

public class WandProperties {
    private boolean shuffle;
    private int castDelay;
    private int rechargeTime;
    private int manaMax;
    private int manaChargeSpeed;
    private int capacity;
    private float spread;
    private int spellsPerCast;
    private float speedMultiplier;

    private int currentMana;
    private int currentRechargeTime;
    private int currentCastDelay;

    public WandProperties(boolean shuffle, int castDelay, int rechargeTime,
                          int manaMax, int manaChargeSpeed, int capacity,
                          float spread, int spellsPerCast, float speedMultiplier) {
        this.shuffle = shuffle;
        this.castDelay = castDelay;
        this.rechargeTime = rechargeTime;
        this.manaMax = manaMax;
        this.manaChargeSpeed = manaChargeSpeed;
        this.capacity = capacity;
        this.spread = spread;
        this.spellsPerCast = spellsPerCast;
        this.speedMultiplier = speedMultiplier;

        this.currentMana = manaMax;
        this.currentRechargeTime = 0;
        this.currentCastDelay = 0;
    }

    // Backward compatible constructor
    public WandProperties(boolean shuffle, int castDelay, int rechargeTime,
                          int manaMax, int manaChargeSpeed, int capacity,
                          float spread, int spellsPerCast) {
        this(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed, capacity,
             spread, spellsPerCast, 1.0f);
    }

    public static WandProperties createDefault() {
        return new WandProperties(false, 0, 20, 100, 5, 5, 0.0f, 1, 1.0f);
    }

    public static WandProperties createBombWand() {
        return new WandProperties(false, 30, 60, 150, 3, 2, 5.0f, 1, 1.0f);
    }

    public static WandProperties createRapidFireWand() {
        return new WandProperties(false, 5, 10, 80, 10, 3, 10.0f, 1, 1.0f);
    }

    public static WandProperties createShuffleWand() {
        return new WandProperties(true, 10, 30, 120, 6, 6, 15.0f, 2, 1.0f);
    }

    public static WandProperties createMagicMissileWand() {
        return new WandProperties(false, 15, 25, 200, 8, 4, 3.0f, 1, 1.0f);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("shuffle", shuffle);
        tag.putInt("castDelay", castDelay);
        tag.putInt("rechargeTime", rechargeTime);
        tag.putInt("manaMax", manaMax);
        tag.putInt("manaChargeSpeed", manaChargeSpeed);
        tag.putInt("capacity", capacity);
        tag.putFloat("spread", spread);
        tag.putInt("spellsPerCast", spellsPerCast);
        tag.putFloat("speedMultiplier", speedMultiplier);
        tag.putInt("currentMana", currentMana);
        tag.putInt("currentRechargeTime", currentRechargeTime);
        tag.putInt("currentCastDelay", currentCastDelay);
        return tag;
    }

    public static WandProperties load(CompoundTag tag) {
        WandProperties props = new WandProperties(
            tag.getBoolean("shuffle"),
            tag.getInt("castDelay"),
            tag.getInt("rechargeTime"),
            tag.getInt("manaMax"),
            tag.getInt("manaChargeSpeed"),
            tag.getInt("capacity"),
            tag.getFloat("spread"),
            tag.getInt("spellsPerCast"),
            tag.contains("speedMultiplier") ? tag.getFloat("speedMultiplier") : 1.0f
        );
        props.currentMana = tag.getInt("currentMana");
        props.currentRechargeTime = tag.getInt("currentRechargeTime");
        props.currentCastDelay = tag.getInt("currentCastDelay");
        return props;
    }

    public void tick() {
        if (currentCastDelay > 0) {
            currentCastDelay--;
        } else if (currentRechargeTime > 0) {
            currentRechargeTime--;
        } else if (currentMana < manaMax) {
            currentMana = Math.min(manaMax, currentMana + manaChargeSpeed);
        }
    }

    public boolean canCast(int manaCost) {
        return currentMana >= manaCost && currentCastDelay <= 0 && currentRechargeTime <= 0;
    }

    public void consumeMana(int cost) {
        currentMana -= cost;
        currentCastDelay = castDelay;
        if (currentMana < manaMax) {
            currentRechargeTime = rechargeTime;
        }
    }

    public boolean isShuffle() { return shuffle; }
    public int getCastDelay() { return castDelay; }
    public int getRechargeTime() { return rechargeTime; }
    public int getManaMax() { return manaMax; }
    public int getManaChargeSpeed() { return manaChargeSpeed; }
    public int getCapacity() { return capacity; }
    public float getSpread() { return spread; }
    public int getSpellsPerCast() { return spellsPerCast; }
    public float getSpeedMultiplier() { return speedMultiplier; }
    public int getCurrentMana() { return currentMana; }
    public int getCurrentRechargeTime() { return currentRechargeTime; }
    public int getCurrentCastDelay() { return currentCastDelay; }

    public void setShuffle(boolean shuffle) { this.shuffle = shuffle; }
    public void setCastDelay(int castDelay) { this.castDelay = castDelay; }
    public void setRechargeTime(int rechargeTime) { this.rechargeTime = rechargeTime; }
    public void setManaMax(int manaMax) { this.manaMax = manaMax; }
    public void setManaChargeSpeed(int manaChargeSpeed) { this.manaChargeSpeed = manaChargeSpeed; }
    public void setCapacity(int capacity) { this.capacity = capacity; }
    public void setSpread(float spread) { this.spread = spread; }
    public void setSpellsPerCast(int spellsPerCast) { this.spellsPerCast = spellsPerCast; }
    public void setSpeedMultiplier(float speedMultiplier) { this.speedMultiplier = speedMultiplier; }
    public void setCurrentMana(int currentMana) { this.currentMana = currentMana; }
    public void setCurrentRechargeTime(int currentRechargeTime) { this.currentRechargeTime = currentRechargeTime; }
    public void setCurrentCastDelay(int currentCastDelay) { this.currentCastDelay = currentCastDelay; }
}