package com.noitacraft.noiracraftmod.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;

class SpellBlockStateTest {
    @Test
    void nestedBlocksDoNotShareEphemeralState() {
        SpellBlockState main = new SpellBlockState(1, false, 1, 3.0f);
        main.incrementTrigger(TriggerType.HIT);
        main.tryMultiplyDivideFactor(10);
        main.setShape(ShapeType.SCATTER, 12.0f);
        main.addModifier(new SpellModifierData.Builder("critical")
            .critical(true, 0.3f).build());

        SpellBlockState payload = new SpellBlockState(1, true, 2, 0.0f);

        assertEquals(0, payload.pendingTriggerCount(TriggerType.HIT));
        assertEquals(1, payload.divideFactor());
        assertEquals(ShapeType.NONE, payload.shape());
        assertTrue(payload.modifiersSnapshot().isEmpty());

        assertEquals(1, main.pendingTriggerCount(TriggerType.HIT));
        assertEquals(10, main.divideFactor());
        assertEquals(ShapeType.SCATTER, main.shape());
        assertEquals(1, main.modifiersSnapshot().size());
    }

    @Test
    void multicastExtendsModifierApplicationsAndConsumptionIsLocal() {
        SpellBlockState block = new SpellBlockState(1, false, 1, 0.0f);
        block.addModifier(new SpellModifierData.Builder("light")
            .light(true).remainingApplications(1).build());

        block.addReads(2);
        block.extendModifiers(2);
        assertEquals(3, block.remainingReads());
        assertEquals(3, block.modifiersSnapshot().getFirst().getRemainingApplications());

        block.consumeModifiers();
        assertEquals(2, block.modifiersSnapshot().getFirst().getRemainingApplications());
        block.consumeModifiers();
        block.consumeModifiers();
        assertTrue(block.modifiersSnapshot().isEmpty());
    }

    @Test
    void pendingTriggersAreConsumedAtomically() {
        SpellBlockState block = new SpellBlockState(1, false, 1, 0.0f);
        block.addTrigger(TriggerType.HIT, 2);
        block.incrementTrigger(TriggerType.TIMER);

        var snapshot = block.consumePendingTriggers();
        assertEquals(2, snapshot.get(TriggerType.HIT));
        assertEquals(1, snapshot.get(TriggerType.TIMER));
        assertEquals(0, block.pendingTriggerCount(TriggerType.HIT));
        assertEquals(0, block.pendingTriggerCount(TriggerType.TIMER));
    }

    @Test
    void divideBySaturatesLocksRejectsFurtherCardsAndResetsAfterConsumption() {
        SpellBlockState block = new SpellBlockState(1, false, 1, 0.0f);
        assertTrue(block.tryMultiplyDivideFactor(Integer.MAX_VALUE));
        assertTrue(block.isDivideLocked());
        assertFalse(block.tryMultiplyDivideFactor(Integer.MAX_VALUE));
        assertEquals(SpellBlockState.MAX_DIVIDE_COPIES, block.consumeDivideFactor());
        assertEquals(1, block.divideFactor());
        assertFalse(block.isDivideLocked());
        assertTrue(block.tryMultiplyDivideFactor(2));
        assertEquals(2, block.divideFactor());
    }

    @Test
    void seenSourcesUseIdentityRatherThanValueEquality() {
        SpellBlockState block = new SpellBlockState(1, false, 1, 0.0f);
        Object first = new String("same");
        Object second = new String("same");
        assertTrue(block.markSeen(first));
        assertFalse(block.markSeen(first));
        assertTrue(block.markSeen(second));
    }

    @Test
    void negativeBaseSpreadOffsetsLaterPositiveSpreadBeforeFinalClamp() {
        SpellBlockState block = new SpellBlockState(1, false, 1, -10.0f);
        block.addSpread(15.0f);
        assertEquals(5.0f, block.spread());

        SpellBlockState stillNegative = new SpellBlockState(1, false, 2, -10.0f);
        stillNegative.addSpread(3.0f);
        assertEquals(0.0f, stillNegative.spread());
    }
}
