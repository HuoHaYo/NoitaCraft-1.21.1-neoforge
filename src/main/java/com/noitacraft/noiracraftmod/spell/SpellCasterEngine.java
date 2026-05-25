package com.noitacraft.noiracraftmod.spell;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.noitacraft.noiracraftmod.debug.DebugSnapshots;
import com.noitacraft.noiracraftmod.debug.DebugTracker;
import com.noitacraft.noiracraftmod.entity.SpellProjectileEntity;
import com.noitacraft.noiracraftmod.spell.material.MaterialSpellData;
import com.noitacraft.noiracraftmod.spell.material.MaterialSpellItem;
import com.noitacraft.noiracraftmod.spell.multicast.MulticastShapeCalculator;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;
import com.noitacraft.noiracraftmod.wand.WandData;
import com.noitacraft.noiracraftmod.wand.WandSpellInventory;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * SpellCasterEngine implements the complete Noita-style spell casting logic.
 *
 * Key concepts:
 * 1. Passive spells are processed first and their effects stored
 * 2. Spells are arranged linearly (or shuffled) from inventory
 * 3. Each right-click has a while loop for loading spells
 * 4. Cast Count, Read Count, and Trigger Count control the loading process
 * 5. Modifiers only affect subsequent spells in the current chain
 * 6. Multicast extends read count and can extend modifier applications
 * 7. Triggered spells form independent spell blocks
 * 8. Recall allows re-reading cast spells when queue is empty
 */
public class SpellCasterEngine {
    private static final Random random = new Random();

    /**
     * Main entry point for casting spells from a wand
     */
    public static CastContext.CastResult cast(ServerLevel level, Player player,
                                              ItemStack wandStack, WandData wandData, InteractionHand hand) {
        // Get spells from wand inventory
        @SuppressWarnings("unchecked")
        DataComponentType<WandSpellInventory> type =
            (DataComponentType<WandSpellInventory>) com.noitacraft.noiracraftmod.wand.ModDataComponents.WAND_SPELLS.get();
        WandSpellInventory inventory = wandStack.get(type);

        if (inventory == null || inventory.isEmpty()) {
            return CastContext.CastResult.fail("No spells in wand!");
        }

        // Get spells in order (respecting shuffle)
        List<ItemStack> spells = getSpellsInOrder(inventory, wandData.shuffle());
        if (spells.isEmpty()) {
            return CastContext.CastResult.fail("No spells to cast!");
        }

        // Process passive spells first
        List<PassiveEffect> passiveEffects = processPassiveSpells(spells);

        // Create casting context
        CastContext ctx = new CastContext(
            wandData.shuffle(),
            wandData.castDelay(),
            wandData.rechargeTime(),
            wandData.manaMax(),
            wandData.manaChargeSpeed(),
            wandData.capacity(),
            wandData.spread(),
            wandData.spellsPerCast(),
            1.0f, // speed multiplier - can be added to wand data later
            wandData.currentMana(),
            spells
        );

        // Apply passive effects to context
        applyPassiveEffects(ctx, passiveEffects);

        // Main casting loop — exhausts the entire spell queue like Noita.
        // remainingCasts (from spellsPerCast) controls the initial chain count;
        // the loop continues past it to process all queued spells.
        while ((ctx.getRemainingCasts() > 0 || ctx.hasMoreSpells()) && !ctx.isForceBreak()) {
            ctx.resetReadCount();
            ctx.clearRecalledSpells();
            ctx.clearModifiersForNewChain();

            // Process spell block for this cast
            processSpellBlock(level, player, ctx);

            if (ctx.getRemainingCasts() > 0) {
                ctx.decrementRemainingCasts();
            }
        }

        // Check results
        if (ctx.getLoadedSpells().isEmpty()) {
            if (ctx.isManaDepletedBeforeProjectile()) {
                return CastContext.CastResult.invalid(ctx.getTotalManaCost());
            }
            return CastContext.CastResult.fail("No projectile spells to cast!");
        }

        // Fire all loaded spells
        fireLoadedSpells(level, player, ctx, hand);

        // Debug: record casting snapshot
        recordDebugSnapshot(level, player, ctx, wandData, spells);

        return ctx.getResult();
    }

    /**
     * Process passive spells and return their effects
     */
    private static List<PassiveEffect> processPassiveSpells(List<ItemStack> spells) {
        List<PassiveEffect> effects = new ArrayList<>();

        for (ItemStack stack : spells) {
            if (stack.getItem() instanceof SpellItem spellItem) {
                SpellData data = spellItem.getSpellData(stack);
                if (data.type() == SpellType.PASSIVE && data.hasUses()) {
                    effects.add(createPassiveEffect(data));
                }
            }
        }

        return effects;
    }

    /**
     * Apply passive effects to context
     */
    private static void applyPassiveEffects(CastContext ctx, List<PassiveEffect> effects) {
        for (PassiveEffect effect : effects) {
            // Passive effects can modify wand properties temporarily
            // This is handled per-cast, not per-spell
        }
    }

    /**
     * Main spell block processing loop
     */
    private static void processSpellBlock(ServerLevel level, Player player, CastContext ctx) {
        while (ctx.getReadCount() > 0 && !ctx.isForceBreak()) {
            ItemStack spellStack = ctx.getNextSpell();

            if (spellStack == null || spellStack.isEmpty()) {
                // No more spells to read
                break;
            }

            if (!(spellStack.getItem() instanceof SpellItem spellItem)) {
                ctx.decrementReadCount();
                continue;
            }

            SpellData spellData = spellItem.getSpellData(spellStack);

            // Check uses
            if (!spellData.hasUses()) {
                ctx.decrementReadCount();
                continue;
            }

            // Check mana before processing
            if (!ctx.canAfford(spellData.manaCost())) {
                ctx.setForceBreak();
                if (ctx.getLoadedSpells().isEmpty()) {
                    ctx.setManaDepletedBeforeProjectile();
                }
                break;
            }

            // Process based on spell type
            processSpellByType(ctx, spellStack, spellData, spellItem);
        }
    }

    /**
     * Process a single spell based on its type
     */
    private static void processSpellByType(CastContext ctx, ItemStack stack,
                                           SpellData data, SpellItem item) {
        switch (data.type()) {
            case PROJECTILE, STATIC_PROJECTILE -> processProjectileSpell(ctx, stack, data, item);
            case MULTICAST -> processMulticastSpell(ctx, stack, data);
            case MODIFIER -> processModifierSpell(ctx, stack, data);
            case TRIGGER_HIT -> processTriggerSpell(ctx, stack, data, TriggerType.HIT);
            case TRIGGER_TIMER -> processTriggerSpell(ctx, stack, data, TriggerType.TIMER);
            case TRIGGER_DEATH -> processTriggerSpell(ctx, stack, data, TriggerType.DEATH);
            case DIVIDE_BY -> processDivideBySpell(ctx, stack, data);
            case PASSIVE -> {
                ctx.decrementReadCount();
            }
            case MATERIAL -> processMaterialSpell(ctx, stack, data, item);
            case UTILITY, OTHER -> processOtherSpell(ctx, stack, data);
        }
    }

    /**
     * Process a projectile spell.
     * If there are pending triggers, they are transferred to this projectile
     * and payload spells are read recursively.
     */
    private static void processProjectileSpell(CastContext ctx, ItemStack stack,
                                               SpellData data, SpellItem item) {
        ctx.decrementReadCount();

        ctx.addManaCost(data.manaCost());
        ctx.addCastDelay(data.castDelay());
        ctx.updateRechargeTime(data.rechargeTime());
        ctx.addSpread(data.spread());

        // Determine built-in trigger count (from isTriggered/triggerCount fields)
        int builtinTrigger = 0;
        if (data.isTriggered() && data.triggerCount() > 0) {
            builtinTrigger = data.triggerCount();
        } else if (data.spellCount() > 1) {
            builtinTrigger = data.spellCount() - 1;
        }

        // Collect pending trigger layers from accumulator
        int addLayers   = ctx.getPendingHitTrigger();
        int timerLayers = ctx.getPendingTimerTrigger();
        int deathLayers = ctx.getPendingDeathTrigger();
        ctx.resetPendingTriggers();

        // Built-in trigger (PROJECTILE with isTriggered=true) is always ADD type
        if (builtinTrigger > 0) {
            addLayers += builtinTrigger;
        }

        int totalLayers = addLayers + timerLayers + deathLayers;

        // === Consume divide factor before loading the projectile ===
        int divideCopies = ctx.consumeDivideFactor();

        // === Load the projectile ===
        Map<TriggerType, List<CastContext.LoadedSpell>> payloads = null;

        if (totalLayers > 0) {
            // Snapshot main-chain modifiers before reading payloads
            ctx.snapshotModifiers();

            payloads = new EnumMap<>(TriggerType.class);

            // Each trigger type independently reads its payload spells
            if (addLayers > 0) {
                payloads.put(TriggerType.HIT, readPayloadSpells(ctx, addLayers));
            }
            if (timerLayers > 0) {
                payloads.put(TriggerType.TIMER, readPayloadSpells(ctx, timerLayers));
            }
            if (deathLayers > 0) {
                payloads.put(TriggerType.DEATH, readPayloadSpells(ctx, deathLayers));
            }

            // Restore main-chain modifier stack
            ctx.restoreModifiers();
        }

        // Load the projectile with its payloads, multiplied by divide factor
        for (int i = 0; i < divideCopies; i++) {
            if (i == divideCopies - 1) {
                // Last copy: consumes modifiers
                ctx.loadProjectileWithPayload(stack, data, payloads);
            } else {
                // Intermediate copies: share the same modifier stack
                ctx.loadProjectileWithPayloadNoConsume(stack, data, payloads);
            }
        }
        ctx.markAsCasted(stack);
        item.setSpellData(stack, data.consumeUse());
    }

    /**
     * Process a trigger applicator spell (ADD_TRIGGER, ADD_TIMER, ADD_DEATH).
     * These don't fire projectiles themselves — they increment a pending accumulator
     * that the next projectile spell will inherit.
     */
    private static void processTriggerSpell(CastContext ctx, ItemStack stack,
                                            SpellData data, TriggerType triggerType) {
        ctx.addManaCost(data.manaCost());
        ctx.addCastDelay(data.castDelay());
        ctx.updateRechargeTime(data.rechargeTime());
        ctx.addSpread(data.spread());

        ctx.incrementPendingTrigger(triggerType);

        ctx.markAsCasted(stack);
        // NOTE: trigger spells do NOT decrement readCount — they "stick" to the next projectile
    }

    /**
     * Process a divide-by spell ("一分为多").
     * Multiplies the cast count of the next projectile spell.
     * Stacks multiplicatively: two Divide By 10 = 100 copies.
     * Does NOT consume readCount — it "sticks" to the next projectile like a trigger.
     */
    private static void processDivideBySpell(CastContext ctx, ItemStack stack, SpellData data) {
        ctx.addManaCost(data.manaCost());
        ctx.addCastDelay(data.castDelay());
        ctx.updateRechargeTime(data.rechargeTime());
        ctx.addSpread(data.spread());

        // Multiply the divide factor (spellCount is the "N" in "Divide By N")
        ctx.multiplyDivideFactor(data.spellCount());

        ctx.markAsCasted(stack);
        // NOTE: divide-by does NOT decrement readCount — it attaches to the next projectile
    }

    /**
     * Recursive mini-engine for reading payload spells.
     * Reads layerCount projectile spells (or spell blocks) from the queue.
     * Modifiers, multicast, and nested triggers encountered here are "packaged"
     * into the payload and do not leak to the main chain.
     *
     * @param layerCount number of projectile spells to read as payload
     * @return list of loaded payload spells
     */
    private static List<CastContext.LoadedSpell> readPayloadSpells(CastContext ctx, int layerCount) {
        List<CastContext.LoadedSpell> payload = new ArrayList<>();
        int remaining = layerCount;

        while (remaining > 0 && !ctx.isForceBreak()) {
            ItemStack spellStack = ctx.getNextSpell();
            if (spellStack == null || spellStack.isEmpty()) break;

            if (!(spellStack.getItem() instanceof SpellItem spellItem)) {
                remaining--;
                continue;
            }

            SpellData spellData = spellItem.getSpellData(spellStack);
            if (!spellData.hasUses()) {
                remaining--;
                continue;
            }
            if (!ctx.canAfford(spellData.manaCost())) {
                ctx.setForceBreak();
                break;
            }

            switch (spellData.type()) {
                case PROJECTILE, STATIC_PROJECTILE -> {
                    remaining--;
                    ctx.addManaCost(spellData.manaCost());
                    ctx.updateRechargeTime(spellData.rechargeTime());
                    // Payload projectiles don't accumulate cast delay or spread

                    // Nested trigger handling for payload projectiles
                    int subAdd   = ctx.getPendingHitTrigger();
                    int subTimer = ctx.getPendingTimerTrigger();
                    int subDeath = ctx.getPendingDeathTrigger();
                    ctx.resetPendingTriggers();

                    // Built-in trigger
                    int builtin = 0;
                    if (spellData.isTriggered() && spellData.triggerCount() > 0) {
                        builtin = spellData.triggerCount();
                    } else if (spellData.spellCount() > 1) {
                        builtin = spellData.spellCount() - 1;
                    }
                    subAdd += builtin;

                    Map<TriggerType, List<CastContext.LoadedSpell>> subPayloads = null;
                    if (subAdd + subTimer + subDeath > 0) {
                        subPayloads = new EnumMap<>(TriggerType.class);
                        if (subAdd > 0) subPayloads.put(TriggerType.HIT, readPayloadSpells(ctx, subAdd));
                        if (subTimer > 0) subPayloads.put(TriggerType.TIMER, readPayloadSpells(ctx, subTimer));
                        if (subDeath > 0) subPayloads.put(TriggerType.DEATH, readPayloadSpells(ctx, subDeath));
                    }

                    // Apply divide factor: load N copies of this payload projectile
                    int subDivideCopies = ctx.consumeDivideFactor();
                    for (int d = 0; d < subDivideCopies; d++) {
                        CastContext.LoadedSpell loaded = new CastContext.LoadedSpell(
                            spellStack, spellData, ctx.getActiveModifiers(), 0, subPayloads);
                        payload.add(loaded);
                    }

                    ctx.markAsCasted(spellStack);
                    spellItem.setSpellData(spellStack, spellData.consumeUse());
                }

                case MULTICAST -> {
                    remaining += spellData.spellCount() - 1;
                    ctx.addManaCost(spellData.manaCost());
                    ctx.markAsCasted(spellStack);
                }

                case MODIFIER -> {
                    ctx.addManaCost(spellData.manaCost());
                    ctx.addModifier(createModifierData(spellData));
                    ctx.markAsCasted(spellStack);
                    // Modifiers inside payload don't consume remaining
                }

                case TRIGGER_HIT, TRIGGER_TIMER, TRIGGER_DEATH -> {
                    TriggerType tt = switch (spellData.type()) {
                        case TRIGGER_HIT -> TriggerType.HIT;
                        case TRIGGER_TIMER -> TriggerType.TIMER;
                        default -> TriggerType.DEATH;
                    };
                    ctx.incrementPendingTrigger(tt);
                    ctx.addManaCost(spellData.manaCost());
                    ctx.markAsCasted(spellStack);
                    // Trigger spells in payload don't consume remaining
                }

                case DIVIDE_BY -> {
                    ctx.addManaCost(spellData.manaCost());
                    ctx.multiplyDivideFactor(spellData.spellCount());
                    ctx.markAsCasted(spellStack);
                    // Doesn't consume remaining — attaches to next projectile in payload
                }

                default -> {
                    remaining--;
                    ctx.addManaCost(spellData.manaCost());
                    ctx.markAsCasted(spellStack);
                }
            }
        }

        return payload;
    }

    /**
     * Process a multicast spell.
     *
     * Two distinct semantics depending on position in the wand:
     *
     * FIRST (start of cast, no spells loaded yet):
     *   "This right-click fires N spell chains" → remainingCasts = N
     *
     * MIDDLE (encountered during readCount consumption):
     *   "Load N projectile spells in the current chain" → readCount += N-1
     */
    private static void processMulticastSpell(CastContext ctx, ItemStack stack, SpellData data) {
        int count = data.spellCount();

        // Determine if this multicast is at the start of a cast
        boolean isFirstInCast = ctx.getRemainingCasts() == ctx.getWandSpellsPerCast()
                             && ctx.getLoadedSpells().isEmpty();

        ctx.addManaCost(data.manaCost());
        ctx.addCastDelay(data.castDelay());
        ctx.updateRechargeTime(data.rechargeTime());
        ctx.addSpread(data.spread());
        ctx.setShape(data.shapeType(), data.spread());

        if (data.isExhaustive()) {
            // BURST_X: read all remaining spells in this chain
            int remaining = ctx.estimateRemainingSpells();
            ctx.addReadCount(remaining);
        } else if (isFirstInCast) {
            // First multicast = set the number of spell chains for this right-click
            int currentRemaining = ctx.getRemainingCasts();
            if (count > currentRemaining) {
                ctx.addRemainingCasts(count - currentRemaining);
            }
        } else {
            // Middle multicast = load N projectiles in current chain
            ctx.addReadCount(count - 1);
            ctx.extendModifiers(count - 1);
        }

        ctx.markAsCasted(stack);
    }

    /**
     * Process a modifier spell
     * Modifiers don't consume read count - they apply to subsequent spells
     */
    private static void processModifierSpell(CastContext ctx, ItemStack stack, SpellData data) {
        // Add mana cost
        ctx.addManaCost(data.manaCost());

        // Add delays and spread
        ctx.addCastDelay(data.castDelay());
        ctx.updateRechargeTime(data.rechargeTime());
        ctx.addSpread(data.spread());

        // Create and add modifier
        ctx.addModifier(createModifierData(data));

        ctx.markAsCasted(stack);

        // Modifiers don't consume read count!
    }

    /**
     * Process a material spell — fires a projectile that places a block on impact.
     * Uses are consumed at cast time, consistent with projectile spells.
     */
    private static void processMaterialSpell(CastContext ctx, ItemStack stack,
                                              SpellData data, SpellItem item) {
        ctx.decrementReadCount();

        ctx.addManaCost(data.manaCost());
        ctx.addCastDelay(data.castDelay());
        ctx.updateRechargeTime(data.rechargeTime());
        ctx.addSpread(data.spread());

        int divideCopies = ctx.consumeDivideFactor();
        for (int i = 0; i < divideCopies; i++) {
            if (i == divideCopies - 1) {
                ctx.loadProjectile(stack, data, 0);
            } else {
                ctx.loadProjectileNoConsume(stack, data, 0);
            }
        }
        ctx.markAsCasted(stack);

        // Uses are NOT consumed at cast time — the projectile consumes them
        // on successful block placement (SpellProjectileEntity.placeMaterialBlock).
    }

    /**
     * Process other spell types (material, utility, etc.)
     */
    private static void processOtherSpell(CastContext ctx, ItemStack stack, SpellData data) {
        ctx.decrementReadCount();

        ctx.addManaCost(data.manaCost());
        ctx.addCastDelay(data.castDelay());
        ctx.updateRechargeTime(data.rechargeTime());
        ctx.addSpread(data.spread());

        ctx.markAsCasted(stack);
    }

    /**
     * Fire all loaded spells
     */
    private static void fireLoadedSpells(ServerLevel level, Player player, CastContext ctx, InteractionHand hand) {
        if (ctx.getLoadedSpells().isEmpty()) {
            return;
        }

        Vec3 baseLook = player.getLookAngle();
        int count = ctx.getLoadedSpells().size();

        // Calculate directions based on shape type
        List<Vec3> directions = MulticastShapeCalculator.calculateShapeDirections(
            ctx.getCurrentShape(), count, baseLook, ctx.getShapeSpread()
        );

        for (int i = 0; i < ctx.getLoadedSpells().size(); i++) {
            CastContext.LoadedSpell loaded = ctx.getLoadedSpells().get(i);
            Vec3 direction = directions.get(i % directions.size());

            fireProjectile(level, player, loaded, direction, ctx.getTotalSpread(), hand);
        }
    }

    /**
     * Fire a single projectile, transferring payload data to the entity.
     */
    private static void fireProjectile(ServerLevel level, Player player,
                                       CastContext.LoadedSpell loaded,
                                       Vec3 direction, float spread, InteractionHand hand) {
        SpellData data = loaded.spellData;

        // Apply spread: rotate direction by random yaw/pitch proportional to total spread
        if (spread > 0) {
            float spreadRad = (float) Math.toRadians(spread);
            float randomYaw = (random.nextFloat() - 0.5f) * spreadRad;
            float randomPitch = (random.nextFloat() - 0.5f) * spreadRad * 0.5f;
            direction = direction.yRot(randomYaw).xRot(randomPitch);
        }

        // Create projectile entity with spread-adjusted direction
        SpellProjectileEntity projectile = new SpellProjectileEntity(level, player, direction, data, hand);

        // Transfer material spell data to projectile
        if (loaded.sourceStack.getItem() instanceof MaterialSpellItem matItem) {
            MaterialSpellData matData = matItem.getMaterialData(loaded.sourceStack);
            projectile.setMaterialBlockId(matData.blockId());
            projectile.setTintColor(matData.tintColor());
            projectile.setCaster(player, hand);
        }

        // Transfer trigger payloads to projectile
        if (loaded.hasPayload()) {
            projectile.setPayloads(loaded.payloads);
        }

        // Apply modifiers
        for (SpellModifierData mod : loaded.modifiers) {
            applyModifier(projectile, mod);
        }

        level.addFreshEntity(projectile);
    }

    /**
     * Apply a modifier to a projectile
     */
    private static void applyModifier(SpellProjectileEntity projectile, SpellModifierData mod) {
        if (mod.isLight()) {
            projectile.setLight(true);
        }
        if (mod.isHoming()) {
            projectile.setHoming(true, mod.getHomingStrength());
        }
        if (mod.isCritical() && random.nextFloat() < mod.getCriticalChance()) {
            projectile.setExplosionRadius(1.0f);
        }
        if (mod.getExplosionRadius() > 0) {
            projectile.setExplosionRadius(mod.getExplosionRadius());
        }
    }

    /**
     * Create modifier data from spell data
     */
    private static SpellModifierData createModifierData(SpellData data) {
        SpellModifierData.Builder builder = new SpellModifierData.Builder(data.id().toLowerCase());

        // Set modifier properties based on spell type/id
        switch (data.id().toLowerCase()) {
            case "light_modifier" -> {
                builder.light(true).remainingApplications(1);
            }
            case "critical_hit" -> {
                builder.critical(true, 0.3f).remainingApplications(1);
            }
            case "homing_short" -> {
                builder.homing(true, 0.5f).remainingApplications(1);
            }
            case "speed_up" -> {
                builder.speedModifier(1.5f).remainingApplications(1);
            }
            case "damage_up" -> {
                builder.damageModifier(1.5f).remainingApplications(1);
            }
            default -> {
                // Default modifier from spell data
                builder.manaCostModifier(data.manaCost())
                       .spreadModifier(data.spread())
                       .castDelayModifier(data.castDelay())
                       .rechargeTimeModifier(data.rechargeTime())
                       .remainingApplications(1);
            }
        }

        return builder.build();
    }

    /**
     * Create passive effect from spell data
     */
    private static PassiveEffect createPassiveEffect(SpellData data) {
        return new PassiveEffect(data.id(), data.manaCost());
    }

    /**
     * Get spells in order from inventory
     */
    private static List<ItemStack> getSpellsInOrder(WandSpellInventory inventory, boolean shuffle) {
        List<ItemStack> spells = new ArrayList<>();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty()) {
                spells.add(stack);
            }
        }

        if (shuffle && !spells.isEmpty()) {
            Collections.shuffle(spells, random);
        }

        return spells;
    }

    /**
     * Record debug snapshot after a cast completes.
     */
    private static void recordDebugSnapshot(ServerLevel level, Player player, CastContext ctx,
                                             WandData wandData, List<ItemStack> originalSpells) {
        DebugTracker tracker = DebugTracker.getInstance();

        // Build spell queue order from original spells (before draining)
        List<String> spellOrder = new ArrayList<>();
        List<DebugSnapshots.SpellSnapshot> spellDetails = new ArrayList<>();

        for (int i = 0; i < originalSpells.size(); i++) {
            ItemStack stack = originalSpells.get(i);
            if (stack.getItem() instanceof SpellItem si) {
                SpellData sd = si.getSpellData(stack);
                spellOrder.add(sd.id());
                boolean inLoaded = ctx.getLoadedSpells().stream()
                    .anyMatch(ls -> ls.sourceStack == stack);
                spellDetails.add(new DebugSnapshots.SpellSnapshot(
                    i, sd.id(), sd.type(), sd.uses(), sd.maxUses(), sd.manaCost(),
                    true, // wasRead — all spells in queue are read during cast
                    ctx.getLoadedSpells().stream().anyMatch(ls -> ls.sourceStack == stack)
                        || spellOrder.contains(sd.id()),
                    inLoaded,
                    sd.triggerCount(),
                    0,
                    sd.type() == SpellType.MODIFIER ? "modifier" :
                    sd.type() == SpellType.MULTICAST ? "multicast x" + sd.spellCount() :
                    sd.type() == SpellType.DIVIDE_BY ? "divide x" + sd.spellCount() :
                    sd.type() == SpellType.TRIGGER_HIT ? "add HIT trigger" :
                    sd.isTriggered() ? "triggered x" + sd.triggerCount() : ""
                ));
            }
        }

        // Build loaded spell IDs
        List<String> loadedIds = new ArrayList<>();
        for (var ls : ctx.getLoadedSpells()) {
            loadedIds.add(ls.spellData.id());
        }

        // Build modifier snapshots
        List<DebugSnapshots.ModifierSnapshot> modSnaps = new ArrayList<>();
        for (var mod : ctx.getActiveModifiers()) {
            modSnaps.add(DebugSnapshots.ModifierSnapshot.from(mod));
        }

        String resultStatus = ctx.getLoadedSpells().isEmpty()
            ? (ctx.isManaDepletedBeforeProjectile() ? "MANA_DEPLETED" : "NO_PROJECTILES")
            : "FIRED_" + ctx.getLoadedSpells().size();

        DebugSnapshots.WandSnapshot snap = new DebugSnapshots.WandSnapshot(
            level.getGameTime(),
            System.currentTimeMillis(),
            ctx.getRemainingCasts(),
            wandData.spellsPerCast(),
            ctx.getTotalManaCost(),
            wandData.currentMana(),
            wandData.manaMax(),
            ctx.getTotalCastDelay(),
            ctx.getTotalRechargeTime(),
            ctx.getTotalSpread(),
            wandData.shuffle(),
            ctx.getDivideFactor(),
            originalSpells.size(),
            ctx.getLoadedSpells().size(),
            ctx.getActiveModifiers().size(),
            ctx.getPendingHitTrigger(),
            ctx.getPendingTimerTrigger(),
            ctx.getPendingDeathTrigger(),
            ctx.isForceBreak(),
            ctx.isManaDepletedBeforeProjectile(),
            resultStatus,
            spellOrder,
            spellDetails,
            modSnaps,
            loadedIds
        );

        tracker.recordWandCast(snap);
    }

    /**
     * Simple passive effect data
     */
    private record PassiveEffect(String id, int manaCost) {}
}