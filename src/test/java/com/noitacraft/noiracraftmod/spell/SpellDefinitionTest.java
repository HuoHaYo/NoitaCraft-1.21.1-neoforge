package com.noitacraft.noiracraftmod.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.noitacraft.noiracraftmod.spell.other.TriggerType;

class SpellDefinitionTest {
    @Test
    void completeSpellFileIsValidAndHasUniqueIds() throws Exception {
        try (InputStream input = getClass().getResourceAsStream(
                "/data/noitacraft/spells/noitacraft_spells.json")) {
            assertNotNull(input);
            List<SpellDefinition> definitions = SpellDefinition.loadFromJson(input);
            assertTrue(definitions.size() > 400);
            assertEquals(definitions.size(),
                definitions.stream().map(SpellDefinition::getId).distinct().count());

            Map<String, SpellDefinition> byId = definitions.stream().collect(
                Collectors.toMap(SpellDefinition::getId, Function.identity()));
            assertEquals(SpellType.TRIGGER_DEATH, byId.get("ADD_DEATH_TRIGGER").getType());
            assertEquals(SpellType.LAMBDA, byId.get("ALPHA").getType());
            assertEquals(0.5f, byId.get("HOMING_SHORT").getExecution().homingStrength());
            assertEquals(1.5f, byId.get("DAMAGE").getExecution().damageMultiplier());
            assertEquals(0.3f, byId.get("CRITICAL_HIT").getExecution().criticalChance());
            assertEquals(1.5f, byId.get("SPEED").getExecution().speedMultiplier());
            assertTrue(byId.get("LIGHT").getExecution().light());
            assertDivideBy(byId, "DIVIDE_2", 2);
            assertDivideBy(byId, "DIVIDE_3", 3);
            assertDivideBy(byId, "DIVIDE_4", 4);
            assertDivideBy(byId, "DIVIDE_10", 10);
            assertDivideBy(byId, "DIVIDE_BY_2", 2);
            assertDivideBy(byId, "DIVIDE_BY_3", 3);
            assertDivideBy(byId, "DIVIDE_BY_4", 4);
            assertDivideBy(byId, "DIVIDE_BY_10", 10);
        }
    }

    @Test
    void projectileCountAndTriggerCountAreIndependent() {
        SpellDefinition definition = parseDefinition("""
            {
              "id":"BUCKSHOT_TEST", "type":"PROJECTILE", "spell_count":3,
              "mana_cost":5, "max_uses":-1, "is_unlimited":true
            }
            """);

        assertEquals(3, definition.getExecution().projectileCount());
        assertFalse(definition.isTriggered());
        assertEquals(TriggerType.NONE, definition.getTriggerType());
        assertEquals(0, definition.getTriggerCount());
    }

    @Test
    void legacyTimerNameIsNormalizedAtDefinitionBoundary() {
        SpellDefinition definition = parseDefinition("""
            {
              "id":"BULLET_TIMER_TEST", "type":"PROJECTILE", "spell_count":1,
              "mana_cost":5, "max_uses":-1, "is_unlimited":true
            }
            """);

        assertEquals(TriggerType.TIMER, definition.getTriggerType());
        assertEquals(1, definition.getTriggerCount());
    }

    @Test
    void staticProjectileHasIndependentConfigurableLifetime() {
        SpellDefinition definition = parseDefinition("""
            {
              "id":"STATIC_TEST", "type":"STATIC_PROJECTILE", "spell_count":1,
              "mana_cost":5, "max_uses":-1, "is_unlimited":true,
              "speed":4.0, "lifetime_ticks":40
            }
            """);

        assertEquals(SpellType.STATIC_PROJECTILE, definition.getType());
        assertEquals(40, definition.getExecution().lifetimeTicks());
    }

    private static SpellDefinition parseDefinition(String json) {
        String document = "{\"spells\":[" + json + "]}";
        return SpellDefinition.loadFromJson(new ByteArrayInputStream(
            document.getBytes(StandardCharsets.UTF_8))).getFirst();
    }

    private static void assertDivideBy(Map<String, SpellDefinition> definitions,
                                       String id, int copies) {
        SpellDefinition definition = definitions.get(id);
        assertNotNull(definition);
        assertEquals(SpellType.DIVIDE_BY, definition.getType());
        assertEquals(copies, definition.getSpellCount());
    }
}
