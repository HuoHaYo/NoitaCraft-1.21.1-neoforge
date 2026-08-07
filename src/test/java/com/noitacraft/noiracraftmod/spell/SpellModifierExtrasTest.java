package com.noitacraft.noiracraftmod.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

class SpellModifierExtrasTest {

    private static Map<String, SpellDefinition> loadById() throws Exception {
        try (InputStream input = SpellModifierExtrasTest.class.getResourceAsStream(
                "/data/noitacraft/spells/noitacraft_spells.json")) {
            return SpellDefinition.loadFromJson(input).stream()
                .collect(Collectors.toMap(SpellDefinition::getId, Function.identity()));
        }
    }

    @Test
    void trailModifiersCarryMaterial() throws Exception {
        Map<String, SpellDefinition> byId = loadById();
        assertEquals("water", byId.get("WATER_TRAIL").getExecution().extras().trail());
        assertEquals("acid", byId.get("ACID_TRAIL").getExecution().extras().trail());
        assertEquals("fire", byId.get("FIRE_TRAIL").getExecution().extras().trail());
    }

    @Test
    void bounceModifiersCarryBounceCount() throws Exception {
        Map<String, SpellDefinition> byId = loadById();
        assertEquals(3, byId.get("BOUNCE").getExecution().extras().bounceCount());
        assertEquals(2, byId.get("BOUNCE_EXPLOSION").getExecution().extras().bounceCount());
        assertTrue(byId.get("BOUNCE_EXPLOSION").getExplosionRadius() > 0);
    }

    @Test
    void homingAndPathModifiersCarryTypes() throws Exception {
        Map<String, SpellDefinition> byId = loadById();
        assertEquals("full", byId.get("HOMING").getExecution().extras().homingType());
        assertEquals("sine", byId.get("SINEWAVE").getExecution().extras().pathType());
        assertEquals("orbit", byId.get("ORBIT_SHOT").getExecution().extras().pathType());
        assertEquals("pingpong", byId.get("PINGPONG_PATH").getExecution().extras().pathType());
    }

    @Test
    void piercingHitEffectColorAndLifetimeModifiers() throws Exception {
        Map<String, SpellDefinition> byId = loadById();
        assertTrue(byId.get("PIERCING_SHOT").getExecution().extras().piercing());
        assertEquals("polymorph", byId.get("POLYMORPH").getExecution().extras().hitEffect());
        assertEquals(0xFFFF3030, byId.get("COLOUR_RED").getExecution().extras().color());
        assertEquals(150, byId.get("LIFETIME").getExecution().extras().lifetimeDelta());
        assertTrue(byId.get("LIFETIME_DOWN").getExecution().extras().lifetimeDelta() < 0);
    }

    @Test
    void untouchedModifiersKeepDefaults() throws Exception {
        Map<String, SpellDefinition> byId = loadById();
        SpellModifierExtras extras = byId.get("REMOVE_BOUNCE").getExecution().extras();
        assertFalse(extras.hasAny());
    }
}
