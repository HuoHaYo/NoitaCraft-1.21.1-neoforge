package com.noitacraft.noiracraftmod.spell;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;
import com.noitacraft.noiracraftmod.wand.WandSpellInventory;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Shared state for one right-click cast.
 *
 * <p>This object owns only state which is genuinely shared by every nested block:
 * the deck cursor, recall pool, aggregate resource cost and final launch plan.
 * Chain-local state lives in {@link SpellBlockState}; keeping that distinction is
 * what makes recursive triggers deterministic.</p>
 */
public final class CastContext {
    private final boolean wandShuffle;
    private final int wandCastDelay;
    private final int wandRechargeTime;
    private final int wandManaMax;
    private final int wandManaChargeSpeed;
    private final int wandCapacity;
    private final float wandSpread;
    private final int wandSpellsPerCast;
    private final float wandSpeedMultiplier;

    private final int currentMana;
    private int remainingCasts;
    private int totalManaCost;
    private int totalCastDelay;
    private int totalRechargeTime;
    private float totalSpread;

    private final Deque<ItemStack> spellQueue;
    private final List<ItemStack> castedSpells;
    private final List<LoadedSpell> loadedSpells = new ArrayList<>();
    private final IdentityHashMap<ItemStack, PendingUse> pendingUses = new IdentityHashMap<>();

    private boolean forceBreak;
    private boolean manaDepletedBeforeProjectile;
    private int nextGroupId;

    private WandSpellInventory wandInventory;
    private Player caster;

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
        this.wandSpellsPerCast = Math.max(1, spellsPerCast);
        this.wandSpeedMultiplier = Math.max(0.0f, speedMultiplier);
        this.currentMana = currentMana;
        this.remainingCasts = this.wandSpellsPerCast;
        this.totalCastDelay = castDelay;
        this.totalRechargeTime = rechargeTime;
        this.totalSpread = this.wandSpread;
        this.spellQueue = new ArrayDeque<>(initialSpells);
        this.castedSpells = new ArrayList<>(initialCasted);
    }

    /** A drawn card plus enough provenance to put it back on an aborted read. */
    public record SpellRead(ItemStack stack, boolean fromQueue) {}

    /**
     * Immutable projectile launch plan. Payload plans recursively use the same type.
     * Geometry belongs to the block which produced the projectile, not to the whole
     * right-click.
     */
    public static final class LoadedSpell {
        public final ItemStack sourceStack;
        public final SpellData spellData;
        public final List<SpellModifierData> modifiers;
        public final int triggerCount;
        public final Map<TriggerType, List<LoadedSpell>> payloads;
        public final int groupId;
        public final ShapeType shape;
        public final float shapeSpread;
        public final float spread;
        public final float wandSpeedMultiplier;
        public final int timerDelayTicks;

        public LoadedSpell(ItemStack sourceStack, SpellData spellData,
                           List<SpellModifierData> modifiers, int triggerCount) {
            this(sourceStack, spellData, modifiers, triggerCount, null);
        }

        public LoadedSpell(ItemStack sourceStack, SpellData spellData,
                           List<SpellModifierData> modifiers, int triggerCount,
                           Map<TriggerType, List<LoadedSpell>> payloads) {
            this(sourceStack, spellData, modifiers, triggerCount, payloads,
                -1, ShapeType.NONE, 0.0f, 0.0f, 1.0f,
                spellData.execution().timerDelayTicks());
        }

        private LoadedSpell(ItemStack sourceStack, SpellData spellData,
                            List<SpellModifierData> modifiers, int triggerCount,
                            Map<TriggerType, List<LoadedSpell>> payloads,
                            int groupId, ShapeType shape, float shapeSpread,
                            float spread, float wandSpeedMultiplier, int timerDelayTicks) {
            this.sourceStack = sourceStack;
            this.spellData = spellData;
            this.modifiers = List.copyOf(modifiers);
            this.triggerCount = triggerCount;
            if (payloads == null || payloads.isEmpty()) {
                this.payloads = Map.of();
            } else {
                EnumMap<TriggerType, List<LoadedSpell>> copied = new EnumMap<>(TriggerType.class);
                payloads.forEach((type, spells) -> copied.put(type, List.copyOf(spells)));
                this.payloads = Map.copyOf(copied);
            }
            this.groupId = groupId;
            this.shape = shape;
            this.shapeSpread = shapeSpread;
            this.spread = spread;
            this.wandSpeedMultiplier = wandSpeedMultiplier;
            this.timerDelayTicks = timerDelayTicks;
        }

        public boolean hasPayload() {
            return !payloads.isEmpty();
        }

        public LoadedSpell inBlock(SpellBlockState block, float speedMultiplier) {
            return new LoadedSpell(sourceStack, spellData, modifiers, triggerCount, payloads,
                block.groupId(), block.shape(), block.shapeSpread(), block.spread(),
                speedMultiplier, spellData.execution().timerDelayTicks());
        }
    }

    public SpellBlockState newMainBlock(List<SpellModifierData> initialModifiers) {
        return new SpellBlockState(1, false, nextGroupId++, wandSpread, initialModifiers);
    }

    public SpellBlockState newPayloadBlock(int reads) {
        return new SpellBlockState(reads, true, nextGroupId++, 0.0f);
    }

    public SpellRead drawNext(SpellBlockState block) {
        if (!spellQueue.isEmpty()) {
            ItemStack stack = spellQueue.removeFirst();
            block.markSeen(stack);
            return new SpellRead(stack, true);
        }

        if (!block.needsMoreSpells()) return null;
        for (ItemStack stack : castedSpells) {
            if (!stack.isEmpty() && !block.hasSeen(stack)) {
                block.markSeen(stack);
                return new SpellRead(stack, false);
            }
        }
        return null;
    }

    public void restoreUnread(SpellRead read) {
        if (read != null && read.fromQueue() && !read.stack().isEmpty()) {
            spellQueue.addFirst(read.stack());
        }
    }

    public void markAsCasted(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        for (ItemStack existing : castedSpells) {
            if (existing == stack) return;
        }
        castedSpells.add(stack);
    }

    public boolean hasUsesAvailable(ItemStack stack, SpellData data) {
        if (data.isUnlimited()) return true;
        PendingUse pending = pendingUses.get(stack);
        int scheduled = pending == null ? 0 : pending.count();
        return data.uses() - scheduled > 0;
    }

    public void scheduleUse(ItemStack stack, SpellItem item) {
        pendingUses.compute(stack, (ignored, pending) -> pending == null
            ? new PendingUse(item, 1)
            : new PendingUse(pending.item(), pending.count() + 1));
    }

    /** Commit use counters only after a launchable plan exists. */
    public void commitScheduledUses() {
        pendingUses.forEach((stack, pending) -> {
            SpellData data = pending.item().getSpellData(stack);
            for (int i = 0; i < pending.count() && data.hasUses(); i++) {
                data = data.consumeUse();
            }
            pending.item().setSpellData(stack, data);
        });
        pendingUses.clear();
    }

    private record PendingUse(SpellItem item, int count) {}

    public void commitMainBlock(SpellBlockState block, List<LoadedSpell> drafts) {
        for (LoadedSpell draft : drafts) {
            loadedSpells.add(draft.inBlock(block, wandSpeedMultiplier));
        }
    }

    public List<LoadedSpell> finishPayloadBlock(SpellBlockState block,
                                                List<LoadedSpell> drafts) {
        List<LoadedSpell> result = new ArrayList<>(drafts.size());
        for (LoadedSpell draft : drafts) {
            result.add(draft.inBlock(block, wandSpeedMultiplier));
        }
        return List.copyOf(result);
    }

    public boolean canAfford(int additionalCost) {
        return additionalCost <= 0 || currentMana >= totalManaCost + additionalCost;
    }

    public void addManaCost(int cost) {
        totalManaCost += Math.max(0, cost);
    }

    public void addCastDelay(int delay) {
        totalCastDelay += delay;
    }

    public void updateRechargeTime(int time) {
        totalRechargeTime = Math.max(totalRechargeTime, time);
    }

    public void addSpread(float spread) { totalSpread += spread; }

    public int estimateRemainingSpells(SpellBlockState block) {
        int recallable = 0;
        for (ItemStack stack : castedSpells) {
            if (!block.hasSeen(stack)) recallable++;
        }
        return spellQueue.size() + recallable;
    }

    public boolean hasMoreSpells() { return !spellQueue.isEmpty(); }
    public List<ItemStack> getRemainingSpellQueue() { return List.copyOf(spellQueue); }
    public List<ItemStack> getCastedSpells() { return List.copyOf(castedSpells); }
    public List<LoadedSpell> getLoadedSpells() { return List.copyOf(loadedSpells); }

    public int getRemainingCasts() { return remainingCasts; }
    public void decrementRemainingCasts() { remainingCasts--; }
    public int getCurrentMana() { return currentMana; }
    public int getTotalManaCost() { return totalManaCost; }
    public int getTotalCastDelay() { return totalCastDelay; }
    public int getTotalRechargeTime() { return totalRechargeTime; }
    public float getTotalSpread() { return Math.max(0.0f, totalSpread); }
    public float getSpeedMultiplier() { return wandSpeedMultiplier; }
    public int getWandSpellsPerCast() { return wandSpellsPerCast; }
    public boolean isForceBreak() { return forceBreak; }
    public boolean isManaDepletedBeforeProjectile() { return manaDepletedBeforeProjectile; }

    public void setForceBreak() { forceBreak = true; }
    public void setManaDepletedBeforeProjectile() { manaDepletedBeforeProjectile = true; }

    public void setWandInventory(WandSpellInventory inventory) { this.wandInventory = inventory; }
    public WandSpellInventory getWandInventory() { return wandInventory; }
    public void setCaster(Player caster) { this.caster = caster; }
    public Player getCaster() { return caster; }

    public CastResult getResult() {
        if (loadedSpells.isEmpty()) {
            return manaDepletedBeforeProjectile
                ? CastResult.invalid(totalManaCost)
                : CastResult.fail("No projectile spells to cast!");
        }
        return CastResult.complete(totalManaCost, Math.max(0, totalCastDelay),
            Math.max(1, totalRechargeTime));
    }

    public enum CastStatus { INVALID, PARTIAL, COMPLETE }

    public static final class CastResult {
        public final boolean success;
        public final int manaUsed;
        public final int castDelay;
        public final int rechargeTime;
        public final String message;
        public final CastStatus status;

        private CastResult(boolean success, int manaUsed, int castDelay,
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
            return new CastResult(true, manaUsed, castDelay, rechargeTime, null,
                CastStatus.PARTIAL);
        }

        public static CastResult complete(int manaUsed, int castDelay, int rechargeTime) {
            return new CastResult(true, manaUsed, castDelay, rechargeTime, null,
                CastStatus.COMPLETE);
        }
    }
}
