package com.noitacraft.noiracraftmod.spell;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;

/**
 * Mutable state local to exactly one spell block.
 *
 * <p>A main wand chain, a HIT payload, a TIMER payload and a nested payload each
 * receive a different instance. Only the deck cursor and aggregate mana/recharge
 * accounting live in {@link CastContext}. This boundary prevents modifiers,
 * pending triggers, Divide By factors and multicast geometry from leaking between
 * sibling payloads or later wand chains.</p>
 */
public final class SpellBlockState {
    /** Hard cap for stacked Divide By cards. Change this one constant to tune it. */
    public static final int MAX_DIVIDE_COPIES = 4096;
    /** Final launch-plan safety cap, currently identical to the Divide By cap. */
    public static final int MAX_PROJECTILE_COPIES = MAX_DIVIDE_COPIES;

    private int remainingReads;
    private final boolean payload;
    private final int groupId;
    private final float initialSpread;
    private float spread;
    private ShapeType shape = ShapeType.NONE;
    private float shapeSpread;
    private int divideFactor = 1;
    private boolean divideLocked;

    /** Conditional (IF_*) control-flow: 0 = normal, 1 = skip until IF_ELSE, 2 = skip until IF_END. */
    private int conditionalSkip = 0;
    private boolean ifWasTrue = false;
    private final EnumMap<TriggerType, Integer> pendingTriggers =
        new EnumMap<>(TriggerType.class);
    private List<SpellModifierData> modifiers;
    private final Set<Object> seenSources = java.util.Collections.newSetFromMap(
        new IdentityHashMap<>());

    public SpellBlockState(int reads, boolean payload, int groupId, float initialSpread) {
        this(reads, payload, groupId, initialSpread, List.of());
    }

    public SpellBlockState(int reads, boolean payload, int groupId, float initialSpread,
                           List<SpellModifierData> initialModifiers) {
        this.remainingReads = Math.max(0, reads);
        this.payload = payload;
        this.groupId = groupId;
        this.initialSpread = initialSpread;
        this.spread = this.initialSpread;
        this.modifiers = new ArrayList<>(initialModifiers);
        for (TriggerType type : TriggerType.values()) {
            if (type != TriggerType.NONE) {
                pendingTriggers.put(type, 0);
            }
        }
    }

    public int remainingReads() { return remainingReads; }
    public boolean needsMoreSpells() { return remainingReads > 0; }
    public boolean isPayload() { return payload; }
    public int groupId() { return groupId; }
    public float spread() { return Math.max(0.0f, spread); }
    public ShapeType shape() { return shape; }
    public float shapeSpread() { return shapeSpread; }
    public int divideFactor() { return divideFactor; }
    public boolean isDivideLocked() { return divideLocked; }

    public void consumeRead() {
        if (remainingReads > 0) remainingReads--;
    }

    public void addReads(int amount) {
        if (amount <= 0) return;
        long expanded = (long) remainingReads + amount;
        remainingReads = (int) Math.min(expanded, MAX_PROJECTILE_COPIES);
    }

    public void addSpread(float amount) {
        spread += amount;
    }

    public void setShape(ShapeType newShape, float newShapeSpread) {
        shape = newShape == null ? ShapeType.NONE : newShape;
        shapeSpread = newShapeSpread;
    }

    public void incrementTrigger(TriggerType type) {
        if (type != null && type != TriggerType.NONE) {
            pendingTriggers.merge(type, 1, Integer::sum);
        }
    }

    public void addTrigger(TriggerType type, int count) {
        if (type != null && type != TriggerType.NONE && count > 0) {
            pendingTriggers.merge(type, count, Integer::sum);
        }
    }

    /** Returns and clears all trigger accumulators atomically. */
    public Map<TriggerType, Integer> consumePendingTriggers() {
        EnumMap<TriggerType, Integer> result = new EnumMap<>(TriggerType.class);
        for (Map.Entry<TriggerType, Integer> entry : pendingTriggers.entrySet()) {
            if (entry.getValue() > 0) result.put(entry.getKey(), entry.getValue());
            entry.setValue(0);
        }
        return result;
    }

    public int pendingTriggerCount(TriggerType type) {
        return pendingTriggers.getOrDefault(type, 0);
    }

    // ---- Conditional (IF_*) control-flow ----

    public boolean isConditionalSkipping() {
        return conditionalSkip != 0;
    }

    /** Called when an IF_* card is evaluated. */
    public void evaluateCondition(boolean result) {
        ifWasTrue = result;
        if (!result) {
            conditionalSkip = 1; // skip the then-branch until IF_ELSE / IF_END
        }
    }

    /** Called when an IF_ELSE card is read. */
    public void onConditionalElse() {
        if (conditionalSkip == 1) {
            conditionalSkip = 0;      // IF was false -> run the else branch
        } else if (conditionalSkip == 0 && ifWasTrue) {
            conditionalSkip = 2;      // IF was true -> skip the else branch
        }
    }

    /** Called when an IF_END card is read. */
    public void onConditionalEnd() {
        conditionalSkip = 0;
        ifWasTrue = false;
    }

    /**
     * Saturating multiplication for a Divide By card.
     *
     * @return {@code true} when this card was applied; {@code false} when the
     *         accumulator was already capped and the card must be discarded free.
     */
    public boolean tryMultiplyDivideFactor(int factor) {
        if (divideLocked) return false;
        if (factor <= 1) return true;
        long multiplied = (long) divideFactor * factor;
        divideFactor = (int) Math.min(multiplied, MAX_DIVIDE_COPIES);
        divideLocked = divideFactor >= MAX_DIVIDE_COPIES;
        return true;
    }

    public int consumeDivideFactor() {
        int result = divideFactor;
        divideFactor = 1;
        divideLocked = false;
        return result;
    }

    public void addModifier(SpellModifierData modifier) {
        if (modifier != null) modifiers.add(modifier);
    }

    public List<SpellModifierData> modifiersSnapshot() {
        return List.copyOf(modifiers);
    }

    public void consumeModifiers() {
        List<SpellModifierData> remaining = new ArrayList<>();
        for (SpellModifierData modifier : modifiers) {
            SpellModifierData consumed = modifier.consume();
            if (consumed != null) remaining.add(consumed);
        }
        modifiers = remaining;
    }

    public void extendModifiers(int extraApplications) {
        if (extraApplications <= 0) return;
        List<SpellModifierData> extended = new ArrayList<>(modifiers.size());
        for (SpellModifierData modifier : modifiers) {
            extended.add(modifier.extendApplications(extraApplications));
        }
        modifiers = extended;
    }

    /** Marks a physical deck entry as seen by this block and returns true once. */
    public boolean markSeen(Object source) {
        return source != null && seenSources.add(source);
    }

    public boolean hasSeen(Object source) {
        return source != null && seenSources.contains(source);
    }

    /** Reset only reusable geometry; payload/main state is otherwise never recycled. */
    public void resetSpread() {
        spread = initialSpread;
    }
}
