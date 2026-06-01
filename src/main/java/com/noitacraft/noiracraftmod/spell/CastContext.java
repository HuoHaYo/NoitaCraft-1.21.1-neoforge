package com.noitacraft.noiracraftmod.spell;

import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;
import com.noitacraft.noiracraftmod.wand.WandSpellInventory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * CastContext represents the state during a single cast operation.
 * This handles all the complex logic of spell chains, multicast, triggers, and recall.
 *
 * Key concepts:
 * - Cast Count (施法数): Number of spell chains to fire in one right-click
 * - Read Count (读法数): How many more spells to read in current chain
 * - Trigger Count (触发数): Spells read for triggered projectiles (separate block)
 * - Spell Chain (法术链): A sequence of spells loaded in one iteration
 * - Spell Block (法术块): Independent block of spells (e.g., triggered spells)
 * - Loaded (上膛): Spells ready to fire
 * - Casted (已释放): Spells that have been processed
 * - Recall (召回): Re-reading already cast spells when queue is empty
 */
public class CastContext {
    // Wand properties (constants for this cast)
    private final boolean wandShuffle;
    private final int wandCastDelay;
    private final int wandRechargeTime;
    private final int wandManaMax;
    private final int wandManaChargeSpeed;
    private final int wandCapacity;
    private final float wandSpread;
    private final int wandSpellsPerCast;
    private final float wandSpeedMultiplier;

    // Current state
    private int currentMana;
    private int remainingCasts;          // 施法数 - number of spell chains to cast
    private int readCount;               // 读法数 - spells remaining to read in current chain
    private int triggerCount;            // 触发数 - for triggered projectile blocks

    // Accumulated values for current cast
    private int totalManaCost;
    private int totalCastDelay;
    private int totalRechargeTime;
    private float totalSpread;

    // Spell queues and lists
    private Queue<ItemStack> spellQueue;        // Spells waiting to be read
    private List<ItemStack> castedSpells;       // Spells already processed (for recall)
    private List<LoadedSpell> loadedSpells;     // Spells ready to fire
    private List<SpellModifierData> activeModifiers; // Active modifiers for current chain

    // Track spells being recalled to prevent infinite loops
    private List<ItemStack> recalledSpells;

    // Shape information for multicast
    private ShapeType currentShape;
    private float shapeSpread;

    // Trigger accumulators — accumulated by TRIGGER_HIT/TIMER/DEATH, transferred to next projectile
    private int pendingHitTrigger;
    private int pendingTimerTrigger;
    private int pendingDeathTrigger;

    // Divide-by accumulator — multiplied by DIVIDE_BY spells, consumed by next projectile
    private int divideFactor = 1;

    // Modifier snapshot for payload boundary restore
    private List<SpellModifierData> savedModifiers;

    // State flags
    private boolean forceBreak;
    private boolean manaDepletedBeforeProjectile;

    // Copy mode: Lambda spells copy other spells without consuming their uses
    private boolean copyMode;
    private boolean ignoreCopyEffects;  // MU/PHI/SIGMA skip delay/recharge/mana
    private WandSpellInventory wandInventory;  // For lambda spells to access wand
    private Player caster;

    // For trigger blocks - saved state
    private int savedCastDelay;
    private float savedSpread;

    /**
     * Represents a spell loaded and ready to fire
     */
    public static class LoadedSpell {
        public final ItemStack sourceStack;
        public final SpellData spellData;
        public final List<SpellModifierData> modifiers;
        public final int triggerCount;  // 0 for normal, >0 for triggered spells
        /** Payload spells keyed by trigger type; fired when the parent projectile triggers */
        public final Map<TriggerType, List<LoadedSpell>> payloads;

        public LoadedSpell(ItemStack sourceStack, SpellData spellData,
                          List<SpellModifierData> modifiers, int triggerCount) {
            this(sourceStack, spellData, modifiers, triggerCount, null);
        }

        public LoadedSpell(ItemStack sourceStack, SpellData spellData,
                          List<SpellModifierData> modifiers, int triggerCount,
                          Map<TriggerType, List<LoadedSpell>> payloads) {
            this.sourceStack = sourceStack;
            this.spellData = spellData;
            this.modifiers = new ArrayList<>(modifiers);
            this.triggerCount = triggerCount;
            this.payloads = payloads;
        }

        /** Whether this projectile carries any trigger payload */
        public boolean hasPayload() {
            return payloads != null && !payloads.isEmpty();
        }
    }

    public CastContext(boolean shuffle, int castDelay, int rechargeTime,
                       int manaMax, int manaChargeSpeed, int capacity,
                       float spread, int spellsPerCast, float speedMultiplier,
                       int currentMana, List<ItemStack> initialSpells) {
        this(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed, capacity,
             spread, spellsPerCast, speedMultiplier, currentMana, initialSpells, List.of());
    }

    public CastContext(boolean shuffle, int castDelay, int rechargeTime,
                       int manaMax, int manaChargeSpeed, int capacity,
                       float spread, int spellsPerCast, float speedMultiplier,
                       int currentMana, List<ItemStack> initialSpells,
                       List<ItemStack> initialCasted) {
        this.wandShuffle = shuffle;
        this.wandCastDelay = castDelay;
        this.wandRechargeTime = rechargeTime;
        this.wandManaMax = manaMax;
        this.wandManaChargeSpeed = manaChargeSpeed;
        this.wandCapacity = capacity;
        this.wandSpread = spread;
        this.wandSpellsPerCast = spellsPerCast;
        this.wandSpeedMultiplier = speedMultiplier;
        this.currentMana = currentMana;

        this.remainingCasts = spellsPerCast;
        this.readCount = 1;
        this.triggerCount = 0;

        this.totalManaCost = 0;
        this.totalCastDelay = castDelay;
        this.totalRechargeTime = rechargeTime;
        this.totalSpread = spread;

        // Initialize spell queue - shuffle if needed (only for fresh cycles)
        List<ItemStack> spellsToLoad = new ArrayList<>(initialSpells);
        if (shuffle && !spellsToLoad.isEmpty() && initialCasted.isEmpty()) {
            Collections.shuffle(spellsToLoad);
        }

        this.spellQueue = new LinkedList<>(spellsToLoad);
        this.castedSpells = new ArrayList<>(initialCasted);
        this.loadedSpells = new ArrayList<>();
        this.activeModifiers = new ArrayList<>();
        this.recalledSpells = new ArrayList<>();

        this.currentShape = ShapeType.NONE;
        this.shapeSpread = 0;

        this.forceBreak = false;
        this.manaDepletedBeforeProjectile = false;
    }

    // Getters
    public int getRemainingCasts() { return remainingCasts; }
    public int getReadCount() { return readCount; }
    public int getCurrentMana() { return currentMana; }
    public int getTotalManaCost() { return totalManaCost; }
    public int getTotalCastDelay() { return totalCastDelay; }
    public int getTotalRechargeTime() { return totalRechargeTime; }
    public float getTotalSpread() { return totalSpread; }
    public List<LoadedSpell> getLoadedSpells() { return loadedSpells; }
    public boolean isForceBreak() { return forceBreak; }
    public boolean isManaDepletedBeforeProjectile() { return manaDepletedBeforeProjectile; }
    public ShapeType getCurrentShape() { return currentShape; }
    public float getShapeSpread() { return shapeSpread; }
    public float getSpeedMultiplier() { return wandSpeedMultiplier; }
    public int getWandSpellsPerCast() { return wandSpellsPerCast; }

    // --- Trigger accumulator accessors ---

    public int getPendingHitTrigger() { return pendingHitTrigger; }
    public int getPendingTimerTrigger() { return pendingTimerTrigger; }
    public int getPendingDeathTrigger() { return pendingDeathTrigger; }

    public void incrementPendingTrigger(TriggerType type) {
        switch (type) {
            case HIT    -> pendingHitTrigger++;
            case TIMER  -> pendingTimerTrigger++;
            case DEATH  -> pendingDeathTrigger++;
        }
    }

    public void resetPendingTriggers() {
        pendingHitTrigger = 0;
        pendingTimerTrigger = 0;
        pendingDeathTrigger = 0;
    }

    public int getTotalPendingTriggers() {
        return pendingHitTrigger + pendingTimerTrigger + pendingDeathTrigger;
    }

    // --- Divide-by accumulator ---

    /** Multiply the divide factor (stacks multiplicatively: 2 × 3 = 6 copies) */
    public void multiplyDivideFactor(int factor) {
        this.divideFactor *= factor;
    }

    /** Reset divide factor to 1 (no multiplication) */
    public void resetDivideFactor() {
        this.divideFactor = 1;
    }

    /** Consume and return the current divide factor, resetting it to 1 */
    public int consumeDivideFactor() {
        int f = this.divideFactor;
        this.divideFactor = 1;
        return f;
    }

    public int getDivideFactor() {
        return divideFactor;
    }

    // --- Copy mode for Lambda spells ---

    public void setCopyMode(boolean v) { this.copyMode = v; }
    public boolean isCopyMode() { return copyMode; }
    public void setIgnoreCopyEffects(boolean v) { this.ignoreCopyEffects = v; }
    public boolean isIgnoreCopyEffects() { return ignoreCopyEffects; }
    public void setWandInventory(WandSpellInventory inv) { this.wandInventory = inv; }
    public WandSpellInventory getWandInventory() { return wandInventory; }
    public void setCaster(Player p) { this.caster = p; }
    public Player getCaster() { return caster; }

    // --- Modifier snapshot/restore for payload boundaries ---

    public void snapshotModifiers() {
        savedModifiers = new ArrayList<>(activeModifiers);
    }

    public void restoreModifiers() {
        if (savedModifiers != null) {
            activeModifiers = savedModifiers;
            savedModifiers = null;
        }
    }

    // --- Persistent state accessors ---

    /** Remaining spells in the queue (not yet polled), for persistence across right-clicks. */
    public List<ItemStack> getRemainingSpellQueue() {
        return new ArrayList<>(spellQueue);
    }

    /** All spells cast since last recharge, for persistence across right-clicks. */
    public List<ItemStack> getCastedSpells() {
        return new ArrayList<>(castedSpells);
    }

    // --- Remaining casts management ---

    public void addRemainingCasts(int amount) {
        remainingCasts += amount;
    }

    /**
     * Estimate remaining readable spells (queue + recall pool).
     * Used by exhaustive multicast to know how many spells remain.
     */
    public int estimateRemainingSpells() {
        return spellQueue.size() + castedSpells.size();
    }

    /**
     * Check if there are more unread spells in the queue.
     * Only checks spellQueue — castedSpells is the recall pool, used
     * internally by getNextSpell() during readCount>0, not a reason to
     * keep the outer casting loop alive (would be an infinite loop).
     */
    public boolean hasMoreSpells() {
        return !spellQueue.isEmpty();
    }

    /**
     * Get the next spell from queue or recall
     */
    public ItemStack getNextSpell() {
        if (!spellQueue.isEmpty()) {
            return spellQueue.poll();
        }

        // Recall: spells that don't consume readCount (modifiers, multicasts, triggers)
        // need another spell to be useful. When readCount > 0 and queue is empty,
        // recall from castedSpells to find one. When readCount == 0, the chain is
        // satisfied and recall does not fire.
        if (readCount <= 0) {
            return null;
        }

        // Recall from casted spells
        if (!castedSpells.isEmpty()) {
            for (int i = 0; i < castedSpells.size(); i++) {
                ItemStack spell = castedSpells.get(i);
                // Don't recall if already in current chain
                if (!isInCurrentChain(spell)) {
                    recalledSpells.add(spell);
                    return spell;
                }
            }
        }

        return null;
    }

    /**
     * Check if a spell is already in current chain (loaded or recalled)
     */
    private boolean isInCurrentChain(ItemStack stack) {
        // Check if already recalled
        if (recalledSpells.contains(stack)) {
            return true;
        }
        // Check if already loaded
        for (LoadedSpell loaded : loadedSpells) {
            if (loaded.sourceStack == stack) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mark a spell as cast (for recall).
     * <p>In copy mode (Lambda spells), the copied spell is discarded after loading
     * and should NOT enter the recall pool — only the Lambda spell itself does.</p>
     */
    public void markAsCasted(ItemStack stack) {
        if (!copyMode) {
            castedSpells.add(stack);
        }
    }

    /**
     * Add mana cost
     */
    public void addManaCost(int cost) {
        totalManaCost += cost;
    }

    /**
     * Check if we can afford the mana
     */
    public boolean canAfford(int additionalCost) {
        return currentMana >= totalManaCost + additionalCost;
    }

    /**
     * Check if current mana is enough for current total cost
     */
    public boolean hasEnoughMana() {
        return currentMana >= totalManaCost;
    }

    /**
     * Decrement read count
     */
    public void decrementReadCount() {
        readCount--;
    }

    /**
     * Add to read count (for multicast)
     */
    public void addReadCount(int amount) {
        readCount += amount;
    }

    /**
     * Decrement remaining casts
     */
    public void decrementRemainingCasts() {
        remainingCasts--;
    }

    /**
     * Set read count for new chain
     */
    public void resetReadCount() {
        readCount = 1;
    }

    /**
     * Add cast delay
     */
    public void addCastDelay(int delay) {
        totalCastDelay += delay;
    }

    /**
     * Add recharge time (use max)
     */
    public void updateRechargeTime(int time) {
        totalRechargeTime = Math.max(totalRechargeTime, time);
    }

    /**
     * Add spread (cumulative)
     */
    public void addSpread(float spread) {
        totalSpread += spread;
        // Clamp spread
        if (totalSpread < 0) totalSpread = 0;
    }

    /**
     * Add a modifier to active list
     */
    public void addModifier(SpellModifierData modifier) {
        activeModifiers.add(modifier);
    }

    /**
     * Get active modifiers (copy)
     */
    public List<SpellModifierData> getActiveModifiers() {
        return new ArrayList<>(activeModifiers);
    }

    /**
     * Consume modifiers after being applied to a projectile
     */
    public void consumeModifiers() {
        List<SpellModifierData> newModifiers = new ArrayList<>();
        for (SpellModifierData mod : activeModifiers) {
            SpellModifierData consumed = mod.consume();
            if (consumed != null) {
                newModifiers.add(consumed);
            }
        }
        activeModifiers = newModifiers;
    }

    /**
     * Extend modifiers by multicast count
     */
    public void extendModifiers(int count) {
        List<SpellModifierData> newModifiers = new ArrayList<>();
        for (SpellModifierData mod : activeModifiers) {
            newModifiers.add(mod.extendApplications(count));
        }
        activeModifiers = newModifiers;
    }

    /**
     * Load a projectile spell
     */
    public void loadProjectile(ItemStack stack, SpellData data, int triggerCount) {
        LoadedSpell loaded = new LoadedSpell(stack, data, getActiveModifiers(), triggerCount);
        loadedSpells.add(loaded);
        if (!copyMode) castedSpells.add(stack);
        consumeModifiers();
    }

    /**
     * Load a projectile copy without consuming modifiers.
     * Used by divide-by to create multiple copies sharing the same modifier stack.
     */
    public void loadProjectileNoConsume(ItemStack stack, SpellData data, int triggerCount) {
        LoadedSpell loaded = new LoadedSpell(stack, data, getActiveModifiers(), triggerCount);
        loadedSpells.add(loaded);
        if (!copyMode) castedSpells.add(stack);
    }

    /**
     * Load a projectile spell with trigger payloads attached.
     * The payload spells are stored in the LoadedSpell and fired when the
     * parent projectile triggers (on-hit / on-timer / on-death).
     */
    public void loadProjectileWithPayload(ItemStack stack, SpellData data,
                                          Map<TriggerType, List<LoadedSpell>> payloads) {
        LoadedSpell loaded = new LoadedSpell(stack, data, getActiveModifiers(), 0, payloads);
        loadedSpells.add(loaded);
        if (!copyMode) castedSpells.add(stack);
        consumeModifiers();
    }

    /**
     * Load a projectile with payloads, WITHOUT consuming modifiers.
     * Used by divide-by to create multiple payload-carrying copies.
     */
    public void loadProjectileWithPayloadNoConsume(ItemStack stack, SpellData data,
                                                    Map<TriggerType, List<LoadedSpell>> payloads) {
        LoadedSpell loaded = new LoadedSpell(stack, data, getActiveModifiers(), 0, payloads);
        loadedSpells.add(loaded);
        if (!copyMode) castedSpells.add(stack);
    }

    /**
     * Set force break flag
     */
    public void setForceBreak() {
        forceBreak = true;
    }

    /**
     * Set mana depleted before projectile
     */
    public void setManaDepletedBeforeProjectile() {
        manaDepletedBeforeProjectile = true;
    }

    /**
     * Set shape for current multicast
     */
    public void setShape(ShapeType shape, float spread) {
        this.currentShape = shape;
        this.shapeSpread = spread;
    }

    /**
     * Save state for trigger block
     */
    public void saveTriggerState() {
        savedCastDelay = totalCastDelay;
        savedSpread = totalSpread;
    }

    /**
     * Restore state after trigger block
     */
    public void restoreTriggerState() {
        totalCastDelay = savedCastDelay;
        totalSpread = savedSpread;
    }

    /**
     * Clear recalled spells for new chain
     */
    public void clearRecalledSpells() {
        recalledSpells.clear();
    }

    /**
     * Clear modifiers for new chain (unless always cast)
     */
    public void clearModifiersForNewChain() {
        List<SpellModifierData> kept = new ArrayList<>();
        for (SpellModifierData mod : activeModifiers) {
            if (mod.isAlwaysCast()) {
                kept.add(mod);
            }
        }
        activeModifiers = kept;
    }

    /**
     * Get final cast result
     */
    public CastResult getResult() {
        if (loadedSpells.isEmpty()) {
            if (manaDepletedBeforeProjectile) {
                return CastResult.invalid(totalManaCost);
            }
            return CastResult.fail("No projectile spells to cast!");
        }

        // Calculate actual delay
        int actualDelay = totalCastDelay;
        int actualRecharge = totalRechargeTime;

        // Clamp delay to minimum 0, recharge to minimum 1
        if (actualDelay < 0) actualDelay = 0;
        if (actualRecharge < 1) actualRecharge = 1;

        return CastResult.complete(totalManaCost, actualDelay, actualRecharge);
    }

    /**
     * Cast result class
     */
    public static class CastResult {
        public final boolean success;
        public final int manaUsed;
        public final int castDelay;
        public final int rechargeTime;
        public final String message;
        public final CastStatus status;

        public CastResult(boolean success, int manaUsed, int castDelay,
                         int rechargeTime, String message, CastStatus status) {
            this.success = success;
            this.manaUsed = manaUsed;
            this.castDelay = castDelay;
            this.rechargeTime = rechargeTime;
            this.message = message;
            this.status = status;
        }

        public static CastResult fail(String message) {
            return new CastResult(false, 0, 0, 0, message, CastStatus.INVALID);
        }

        public static CastResult invalid(int manaUsed) {
            return new CastResult(false, manaUsed, 0, 0, null, CastStatus.INVALID);
        }

        public static CastResult partial(int manaUsed, int castDelay, int rechargeTime) {
            return new CastResult(true, manaUsed, castDelay, rechargeTime, null, CastStatus.PARTIAL);
        }

        public static CastResult complete(int manaUsed, int castDelay, int rechargeTime) {
            return new CastResult(true, manaUsed, castDelay, rechargeTime, null, CastStatus.COMPLETE);
        }
    }

    public enum CastStatus {
        INVALID,
        PARTIAL,
        COMPLETE
    }
}