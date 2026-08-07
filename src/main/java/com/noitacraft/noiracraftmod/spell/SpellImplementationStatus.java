package com.noitacraft.noiracraftmod.spell;

import com.noitacraft.noiracraftmod.spell.staticprojectile.StaticProjectileBehaviors;

/**
 * Determines whether a spell currently has a gameplay effect, so the item tooltip
 * can flag unfinished spells ("尚未实现") instead of silently doing nothing.
 */
public final class SpellImplementationStatus {
    private SpellImplementationStatus() {}

    public static boolean isImplemented(SpellData data) {
        if (data == null) return false;
        return switch (data.type()) {
            case PROJECTILE, MATERIAL, MULTICAST, LAMBDA, DIVIDE_BY,
                 TRIGGER_HIT, TRIGGER_TIMER, TRIGGER_DEATH, PASSIVE -> true;
            case STATIC_PROJECTILE ->
                StaticProjectileBehaviors.hasBehavior(data.id())
                    || "delayed_spell".equals(data.id());
            case MODIFIER -> hasModifierEffect(data);
            case UTILITY, OTHER -> isKnownAction(data.id());
        };
    }

    private static boolean hasModifierEffect(SpellData data) {
        SpellExecutionData e = data.execution();
        return e.extras().hasAny()
            || e.damageMultiplier() != 1.0f
            || e.speedMultiplier() != 1.0f
            || e.projectileCountMultiplier() != 1.0f
            || e.light()
            || e.homingStrength() > 0.0f
            || e.criticalChance() > 0.0f
            || e.explosionRadius() > 0.0f;
    }

    private static boolean isKnownAction(String id) {
        String upper = id == null ? "" : id.toUpperCase();
        if (upper.startsWith("OCARINA_") || upper.startsWith("KANTELE_")) return true;
        return switch (upper) {
            case "TELEPORT_CAST", "SUPER_TELEPORT_CAST", "LONG_DISTANCE_CAST",
                 "TEMPORARY_PLATFORM", "TEMPORARY_WALL", "X_RAY", "BLOOD_MAGIC",
                 "BLOOD_TO_POWER", "MONEY_MAGIC", "CESSATION", "TELEPATHY",
                 "ALL_SPELLS", "ALL_NUKES", "ALL_DISCS", "ALL_ROCKETS",
                 "ALL_DEATHCROSSES", "ALL_BLACKHOLES", "ALL_ACID",
                 "RANDOM_SPELL", "DRAW_RANDOM", "DRAW_3_RANDOM", "DRAW_RANDOM_X3",
                 "GENERATE_RANDOM_DECK_5", "IF_ENEMY", "IF_PROJECTILE", "IF_HP",
                 "IF_HALF", "IF_ELSE", "IF_END" -> true;
            default -> false;
        };
    }
}
