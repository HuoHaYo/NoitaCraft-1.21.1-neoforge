package com.noitacraft.noiracraftmod.spell;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * SpellModifierData represents a modifier's effect on subsequent spells.
 * Modifiers can be consumed by the next projectile spell or extended by multicast spells.
 */
public class SpellModifierData {
    private final String id;
    private final float manaCostModifier;      // Additive mana cost modification
    private final float spreadModifier;        // Additive spread modification
    private final int castDelayModifier;       // Additive cast delay modification
    private final int rechargeTimeModifier;    // Additive recharge time modification
    private final float damageModifier;        // Multiplicative damage modifier
    private final float speedModifier;         // Multiplicative speed modifier
    private final float projectileCountModifier; // Multiplier for projectile count
    private final boolean isLight;
    private final boolean isHoming;
    private final float homingStrength;
    private final boolean isCritical;
    private final float criticalChance;
    private final float explosionRadius;
    private final int remainingApplications;   // How many more spells this can modify
    private final boolean isAlwaysCast;        // Always cast modifiers are applied every cast
    // Extended data-driven effects (trail / bounce / path / color / piercing / hit-effect / ...)
    private final SpellModifierExtras extras;

    public SpellModifierData(String id, float manaCostModifier, float spreadModifier,
                             int castDelayModifier, int rechargeTimeModifier,
                             float damageModifier, float speedModifier,
                             float projectileCountModifier, boolean isLight,
                             boolean isHoming, float homingStrength,
                             boolean isCritical, float criticalChance,
                             float explosionRadius, int remainingApplications, boolean isAlwaysCast) {
        this(id, manaCostModifier, spreadModifier, castDelayModifier, rechargeTimeModifier,
            damageModifier, speedModifier, projectileCountModifier, isLight,
            isHoming, homingStrength, isCritical, criticalChance, explosionRadius,
            remainingApplications, isAlwaysCast, SpellModifierExtras.DEFAULT);
    }

    public SpellModifierData(String id, float manaCostModifier, float spreadModifier,
                             int castDelayModifier, int rechargeTimeModifier,
                             float damageModifier, float speedModifier,
                             float projectileCountModifier, boolean isLight,
                             boolean isHoming, float homingStrength,
                             boolean isCritical, float criticalChance,
                             float explosionRadius, int remainingApplications,
                             boolean isAlwaysCast, SpellModifierExtras extras) {
        this.id = id;
        this.manaCostModifier = manaCostModifier;
        this.spreadModifier = spreadModifier;
        this.castDelayModifier = castDelayModifier;
        this.rechargeTimeModifier = rechargeTimeModifier;
        this.damageModifier = damageModifier;
        this.speedModifier = speedModifier;
        this.projectileCountModifier = projectileCountModifier;
        this.isLight = isLight;
        this.isHoming = isHoming;
        this.homingStrength = homingStrength;
        this.isCritical = isCritical;
        this.criticalChance = criticalChance;
        this.explosionRadius = explosionRadius;
        this.remainingApplications = remainingApplications;
        this.isAlwaysCast = isAlwaysCast;
        this.extras = extras == null ? SpellModifierExtras.DEFAULT : extras;
    }

    // Getters
    public String getId() { return id; }
    public float getManaCostModifier() { return manaCostModifier; }
    public float getSpreadModifier() { return spreadModifier; }
    public int getCastDelayModifier() { return castDelayModifier; }
    public int getRechargeTimeModifier() { return rechargeTimeModifier; }
    public float getDamageModifier() { return damageModifier; }
    public float getSpeedModifier() { return speedModifier; }
    public float getProjectileCountModifier() { return projectileCountModifier; }
    public boolean isLight() { return isLight; }
    public boolean isHoming() { return isHoming; }
    public float getHomingStrength() { return homingStrength; }
    public boolean isCritical() { return isCritical; }
    public float getCriticalChance() { return criticalChance; }
    public float getExplosionRadius() { return explosionRadius; }
    public int getRemainingApplications() { return remainingApplications; }
    public boolean isAlwaysCast() { return isAlwaysCast; }
    public SpellModifierExtras getExtras() { return extras; }

    /**
     * Create a copy with one less remaining application
     */
    public SpellModifierData consume() {
        if (isAlwaysCast) {
            return this;
        }
        if (remainingApplications <= 1) {
            return null; // Modifier is fully consumed
        }
        return new SpellModifierData(id, manaCostModifier, spreadModifier,
                castDelayModifier, rechargeTimeModifier, damageModifier, speedModifier,
                projectileCountModifier, isLight, isHoming, homingStrength,
                isCritical, criticalChance, explosionRadius, remainingApplications - 1,
                isAlwaysCast, extras);
    }

    /**
     * Create a copy with extended applications (used by multicast)
     */
    public SpellModifierData extendApplications(int extraApplications) {
        return new SpellModifierData(id, manaCostModifier, spreadModifier,
                castDelayModifier, rechargeTimeModifier, damageModifier, speedModifier,
                projectileCountModifier, isLight, isHoming, homingStrength,
                isCritical, criticalChance, explosionRadius, remainingApplications + extraApplications,
                isAlwaysCast, extras);
    }

    /**
     * Builder for creating modifier data
     */
    public static class Builder {
        private String id;
        private float manaCostModifier = 0;
        private float spreadModifier = 0;
        private int castDelayModifier = 0;
        private int rechargeTimeModifier = 0;
        private float damageModifier = 1.0f;
        private float speedModifier = 1.0f;
        private float projectileCountModifier = 1.0f;
        private boolean isLight = false;
        private boolean isHoming = false;
        private float homingStrength = 0;
        private boolean isCritical = false;
        private float criticalChance = 0;
        private float explosionRadius = 0;
        private int remainingApplications = 1;
        private boolean isAlwaysCast = false;
        private SpellModifierExtras extras = SpellModifierExtras.DEFAULT;

        public Builder(String id) {
            this.id = id;
        }

        public Builder manaCostModifier(float val) { this.manaCostModifier = val; return this; }
        public Builder spreadModifier(float val) { this.spreadModifier = val; return this; }
        public Builder castDelayModifier(int val) { this.castDelayModifier = val; return this; }
        public Builder rechargeTimeModifier(int val) { this.rechargeTimeModifier = val; return this; }
        public Builder damageModifier(float val) { this.damageModifier = val; return this; }
        public Builder speedModifier(float val) { this.speedModifier = val; return this; }
        public Builder projectileCountModifier(float val) { this.projectileCountModifier = val; return this; }
        public Builder light(boolean val) { this.isLight = val; return this; }
        public Builder homing(boolean val, float strength) { this.isHoming = val; this.homingStrength = strength; return this; }
        public Builder critical(boolean val, float chance) { this.isCritical = val; this.criticalChance = chance; return this; }
        public Builder explosion(float radius) { this.explosionRadius = radius; return this; }
        public Builder remainingApplications(int val) { this.remainingApplications = val; return this; }
        public Builder alwaysCast(boolean val) { this.isAlwaysCast = val; return this; }
        public Builder extras(SpellModifierExtras val) {
            this.extras = val == null ? SpellModifierExtras.DEFAULT : val;
            return this;
        }

        public SpellModifierData build() {
            return new SpellModifierData(id, manaCostModifier, spreadModifier,
                    castDelayModifier, rechargeTimeModifier, damageModifier, speedModifier,
                    projectileCountModifier, isLight, isHoming, homingStrength,
                    isCritical, criticalChance, explosionRadius,
                    Math.max(1, remainingApplications), isAlwaysCast, extras);
        }
    }
}
