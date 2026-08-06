package com.noitacraft.noiracraftmod.spell.staticprojectile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.noitacraft.noiracraftmod.spell.SpellDefinition;
import com.noitacraft.noiracraftmod.spell.SpellType;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;

/**
 * Validates that every STATIC_PROJECTILE spell in the data file is backed by a
 * behaviour or a built-in trigger.
 *
 * <p>The {@link #SUPPORTED_BEHAVIOURS} set mirrors the keys registered in
 * {@code StaticProjectileBehaviors.buildBehaviors()}. The behaviour class itself
 * depends on the Minecraft runtime, which the plain-JVM unit-test classpath does
 * not include, so the mapping is asserted against this documented id set. Keep it
 * in sync when adding static-projectile behaviours.</p>
 */
class StaticProjectileBehaviorTest {

    private static final Set<String> SUPPORTED_BEHAVIOURS = Set.of(
        // Explosions
        "explosion", "explosion_light", "fire_blast", "poison_blast", "alcohol_blast",
        "thunder_blast", "purple_explosion_field",
        // Effect fields
        "berserk_field", "polymorph_field", "chaos_polymorph_field", "electrocution_field",
        "freeze_field", "regeneration_field", "teleportation_field", "levitation_field",
        "telepathy_field", "shield_field", "projectile_transmutation_field",
        "projectile_thunder_field", "projectile_gravity_field",
        // Vacuums
        "vacuum_powder", "vacuum_liquid", "vacuum_entities",
        // Clouds
        "cloud_water", "cloud_oil", "cloud_blood", "cloud_acid", "cloud_thunder",
        // Element circles
        "circle_fire", "circle_acid", "circle_oil", "circle_water",
        // Seas
        "sea_of_water", "sea_of_lava", "sea_of_oil", "sea_of_alcohol", "sea_of_acid",
        "sea_of_swamp", "sea_of_acid_gas", "sea_of_mimic",
        // Walls
        "wall_horizontal", "wall_vertical", "wall_square",
        // Black / white holes
        "black_hole_big", "white_hole_big", "black_hole_giga", "white_hole_giga",
        // Misc
        "bomb_detonator", "destruction", "mass_polymorph", "random_static_projectile",
        "meteor_rain", "worm_rain", "showtime",
        // Swarms
        "swarm_fly", "swarm_firebug", "swarm_wasp", "friend_fly");

    private static List<SpellDefinition> loadDefinitions() throws Exception {
        try (InputStream input = StaticProjectileBehaviorTest.class.getResourceAsStream(
                "/data/noitacraft/spells/noitacraft_spells.json")) {
            return SpellDefinition.loadFromJson(input);
        }
    }

    @Test
    void everyStaticProjectileSpellHasABehaviourOrBuiltInTrigger() throws Exception {
        StringBuilder uncovered = new StringBuilder();
        for (SpellDefinition definition : loadDefinitions()) {
            if (definition.getType() != SpellType.STATIC_PROJECTILE) continue;
            String id = definition.getId().toLowerCase(Locale.ROOT);
            // DELAYED_SPELL fires its payload through the built-in TIMER trigger
            // instead of a dedicated behaviour.
            if ("delayed_spell".equals(id)) continue;
            if (!SUPPORTED_BEHAVIOURS.contains(id)) {
                uncovered.append(id).append(' ');
            }
        }
        assertTrue(uncovered.length() == 0,
            "Static projectile spells missing behaviour: " + uncovered);
    }

    @Test
    void supportedBehaviourIdsMatchImplementedSpellIds() throws Exception {
        for (String id : SUPPORTED_BEHAVIOURS) {
            find(id.toUpperCase(Locale.ROOT));
        }
    }

    @Test
    void delayedSpellIsConfiguredAsTimerTriggeredStaticProjectile() throws Exception {
        SpellDefinition delayed = find("DELAYED_SPELL");
        assertEquals(SpellType.STATIC_PROJECTILE, delayed.getType());
        assertEquals(TriggerType.TIMER, delayed.getTriggerType());
        assertEquals(3, delayed.getTriggerCount());
        assertEquals(30, delayed.getExecution().timerDelayTicks());
    }

    @Test
    void swarmsCastExactlyOneStaticEntityAndDelegateMinionCountToBehaviour() throws Exception {
        for (String id : List.of("SWARM_FLY", "SWARM_FIREBUG", "SWARM_WASP", "FRIEND_FLY")) {
            SpellDefinition swarm = find(id);
            assertEquals(1, swarm.getExecution().projectileCount(),
                id + " must produce a single static entity (minion count is behavioural)");
        }
    }

    @Test
    void circleSeaAndShowtimeSpellsAreStaticProjectiles() throws Exception {
        for (String id : List.of("CIRCLE_FIRE", "CIRCLE_ACID", "CIRCLE_OIL", "CIRCLE_WATER",
                "SEA_OF_WATER", "SEA_OF_LAVA", "SEA_OF_OIL", "SEA_OF_ALCOHOL", "SEA_OF_ACID",
                "SEA_OF_SWAMP", "SEA_OF_ACID_GAS", "SEA_OF_MIMIC", "SHOWTIME")) {
            assertEquals(SpellType.STATIC_PROJECTILE, find(id).getType(), id);
        }
    }

    private static SpellDefinition find(String id) throws Exception {
        for (SpellDefinition definition : loadDefinitions()) {
            if (definition.getId().equals(id)) return definition;
        }
        throw new AssertionError("Spell not found: " + id);
    }
}
