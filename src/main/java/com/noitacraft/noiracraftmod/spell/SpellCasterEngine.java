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
import com.noitacraft.noiracraftmod.wand.CastingState;
import com.noitacraft.noiracraftmod.wand.ModDataComponents;
import com.noitacraft.noiracraftmod.wand.WandData;
import com.noitacraft.noiracraftmod.wand.WandItem;
import com.noitacraft.noiracraftmod.wand.WandSpellInventory;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Orchestrates one wand cast: build an immutable launch plan, then materialise it
 * in the server world.
 *
 * <p>The interpreter is deliberately world-independent until {@link #fireLoadedSpells}.
 * Main chains and recursive payloads go through the same type dispatcher and differ
 * only by their {@link SpellBlockState}. This removes the former duplicated payload
 * mini-engine, which was the main source of state leaks and feature drift.</p>
 */
public final class SpellCasterEngine {
    private static final Random RANDOM = new Random();
    private static final int MAX_COPY_DEPTH = 32;

    private SpellCasterEngine() {}

    public static CastContext.CastResult cast(ServerLevel level, Player player,
                                               ItemStack wandStack, WandData wandData,
                                               InteractionHand hand) {
        DataComponentType<WandSpellInventory> invType = wandInventoryType();
        WandSpellInventory inventory = wandStack.get(invType);
        if (inventory == null || inventory.isEmpty()) {
            return CastContext.CastResult.fail("No spells in wand!");
        }

        DataComponentType<CastingState> stateType = castingStateType();
        CastingState castingState = wandStack.get(stateType);

        List<ItemStack> alwaysCast = getAlwaysCastSpells(inventory);
        List<ItemStack> spellList;
        List<ItemStack> initialCasted;
        if (castingState != null && !castingState.needsRecharge()) {
            RestoredDeck restored = restoreLiveDeck(castingState, inventory);
            if (restored != null) {
                spellList = filterNormalSpells(restored.queue());
                initialCasted = filterNormalSpells(restored.casted());
            } else {
                spellList = getSpellsInOrder(inventory, wandData.shuffle(), false);
                initialCasted = List.of();
            }
        } else {
            spellList = getSpellsInOrder(inventory, wandData.shuffle(), false);
            initialCasted = List.of();
        }

        boolean hasAlwaysProjectile = alwaysCast.stream().anyMatch(
            stack -> isProjectileLike(spellData(stack).type()));
        if (spellList.isEmpty() && !hasAlwaysProjectile) {
            return CastContext.CastResult.fail("No spells to cast!");
        }

        CastContext ctx = new CastContext(
            wandData.shuffle(), wandData.castDelay(), wandData.rechargeTime(),
            wandData.manaMax(), wandData.manaChargeSpeed(), wandData.capacity(),
            wandData.spread(), wandData.spellsPerCast(), wandData.speedMultiplier(),
            wandData.currentMana(), spellList, initialCasted
        );
        ctx.setWandInventory(inventory);
        ctx.setCaster(player);

        processPassiveSpells(inventory);
        AlwaysCastPlan alwaysPlan = prepareAlwaysCastModifiers(ctx, alwaysCast);

        while (ctx.getRemainingCasts() > 0 && ctx.hasMoreSpells() && !ctx.isForceBreak()) {
            SpellBlockState block = ctx.newMainBlock(alwaysPlan.modifiers());
            block.addSpread(alwaysPlan.spread());
            List<CastContext.LoadedSpell> drafts = processSpellBlock(ctx, block);
            ctx.commitMainBlock(block, drafts);
            ctx.decrementRemainingCasts();
        }

        // Always-cast projectiles are injected after normal chains on every click.
        for (ItemStack stack : alwaysCast) {
            SpellData data = spellData(stack);
            if (!isProjectileLike(data.type())) continue;
            SpellBlockState block = ctx.newMainBlock(alwaysPlan.modifiers());
            block.addSpread(alwaysPlan.spread());
            List<CastContext.LoadedSpell> drafts = new ArrayList<>();
            processResolvedSpell(ctx, block, drafts,
                new CastContext.SpellRead(stack, false), data,
                (SpellItem) stack.getItem(), ProcessingMode.ALWAYS_CAST);
            ctx.commitMainBlock(block, drafts);
        }

        if (ctx.getLoadedSpells().isEmpty()) {
            return ctx.isManaDepletedBeforeProjectile()
                ? CastContext.CastResult.invalid(ctx.getTotalManaCost())
                : CastContext.CastResult.fail("No projectile spells to cast!");
        }

        ctx.commitScheduledUses();
        // WandSpellInventory contains mutable ItemStacks; write the component back
        // explicitly so component hashing/serialization observes updated use counts.
        wandStack.set(invType, inventory);
        fireLoadedSpells(level, player, ctx.getLoadedSpells(), player.getLookAngle(), hand);
        wandStack.set(stateType, buildCastingState(ctx, inventory, wandData.shuffle()));
        recordDebugSnapshot(level, ctx, wandData, spellList);
        return ctx.getResult();
    }

    private static List<CastContext.LoadedSpell> processSpellBlock(CastContext ctx,
                                                                   SpellBlockState block) {
        List<CastContext.LoadedSpell> drafts = new ArrayList<>();
        while (block.needsMoreSpells() && !ctx.isForceBreak()) {
            CastContext.SpellRead read = ctx.drawNext(block);
            if (read == null || read.stack().isEmpty()) break;
            if (!(read.stack().getItem() instanceof SpellItem item)) {
                block.consumeRead();
                continue;
            }

            SpellData data = item.getSpellData(read.stack());
            // A saturated Divide By accumulator turns further Divide By cards into
            // free discards until a projectile consumes the factor. This check must
            // precede the generic exhausted-card path: even an exhausted discarded
            // Divide By must not consume the target projectile's read slot.
            if (data.type() == SpellType.DIVIDE_BY && block.isDivideLocked()) {
                continue;
            }
            if (!ctx.hasUsesAvailable(read.stack(), data)) {
                block.consumeRead();
                continue;
            }
            processResolvedSpell(ctx, block, drafts, read, data, item,
                ProcessingMode.NORMAL);
        }
        return drafts;
    }

    /**
     * The single type dispatcher used for normal cards, copied cards and payloads.
     * Type handlers mutate only the supplied block; shared accounting is explicit.
     */
    private static boolean processResolvedSpell(CastContext ctx, SpellBlockState block,
                                                List<CastContext.LoadedSpell> drafts,
                                                CastContext.SpellRead read, SpellData data,
                                                SpellItem item, ProcessingMode mode) {
        if (mode.depth() > MAX_COPY_DEPTH) return false;

        // Once this block's Divide By accumulator is saturated, later Divide By
        // cards before the target projectile are true discards: draw past them,
        // but do not charge mana/delay/uses or add them to the recall pool.
        if (data.type() == SpellType.DIVIDE_BY && block.isDivideLocked()) {
            return true;
        }

        int manaCost = mode.ignoreCardEffects() || mode.alwaysCast() ? 0 : data.manaCost();
        if (!ctx.canAfford(manaCost)) {
            ctx.restoreUnread(read);
            ctx.setForceBreak();
            if (ctx.getLoadedSpells().isEmpty() && drafts.isEmpty()) {
                ctx.setManaDepletedBeforeProjectile();
            }
            return false;
        }

        switch (data.type()) {
            case PROJECTILE, STATIC_PROJECTILE, MATERIAL ->
                processProjectileLike(ctx, block, drafts, read.stack(), data, mode);
            case MULTICAST -> processMulticast(ctx, block, data, mode);
            case MODIFIER -> processModifier(ctx, block, data, mode);
            case TRIGGER_HIT -> processTrigger(ctx, block, data, TriggerType.HIT, mode);
            case TRIGGER_TIMER -> processTrigger(ctx, block, data, TriggerType.TIMER, mode);
            case TRIGGER_DEATH -> processTrigger(ctx, block, data, TriggerType.DEATH, mode);
            case DIVIDE_BY -> processDivide(ctx, block, data, mode);
            case LAMBDA -> processLambda(ctx, block, drafts, read.stack(), data, mode);
            case PASSIVE -> block.consumeRead();
            case UTILITY, OTHER -> {
                if (!mode.copy()) block.consumeRead();
                applyCardCosts(ctx, block, data, mode);
            }
        }

        if (!mode.copy() && !mode.alwaysCast() && data.type() != SpellType.PASSIVE) {
            ctx.markAsCasted(read.stack());
        }
        if (shouldConsumeUse(data, mode)) {
            ctx.scheduleUse(read.stack(), item);
        }
        return true;
    }

    private static void processProjectileLike(CastContext ctx, SpellBlockState block,
                                              List<CastContext.LoadedSpell> drafts,
                                              ItemStack stack, SpellData data,
                                              ProcessingMode mode) {
        if (!mode.copy()) block.consumeRead();
        applyCardCosts(ctx, block, data, mode);

        Map<TriggerType, Integer> triggerCounts = new EnumMap<>(TriggerType.class);
        triggerCounts.putAll(block.consumePendingTriggers());
        TriggerType builtinType = data.builtinTriggerType();
        if (builtinType != TriggerType.NONE && data.builtinTriggerCount() > 0) {
            triggerCounts.merge(builtinType, data.builtinTriggerCount(), Integer::sum);
        }

        Map<TriggerType, List<CastContext.LoadedSpell>> payloads = new EnumMap<>(TriggerType.class);
        for (TriggerType type : List.of(TriggerType.HIT, TriggerType.TIMER, TriggerType.DEATH)) {
            int count = triggerCounts.getOrDefault(type, 0);
            if (count > 0 && !ctx.isForceBreak()) {
                payloads.put(type, readPayloadSpells(ctx, count));
            }
        }

        int copies = boundedProduct(block.consumeDivideFactor(), data.projectileCount());
        List<SpellModifierData> modifiers = block.modifiersSnapshot();
        float countMultiplier = 1.0f;
        for (SpellModifierData modifier : modifiers) {
            countMultiplier *= Math.max(0.0f, modifier.getProjectileCountModifier());
        }
        copies = Math.min(SpellBlockState.MAX_PROJECTILE_COPIES,
            Math.max(1, Math.round(copies * countMultiplier)));
        for (int i = 0; i < copies; i++) {
            drafts.add(new CastContext.LoadedSpell(stack, data, modifiers, 0, payloads));
        }
        block.consumeModifiers();
    }

    private static List<CastContext.LoadedSpell> readPayloadSpells(CastContext ctx, int reads) {
        SpellBlockState payloadBlock = ctx.newPayloadBlock(reads);
        List<CastContext.LoadedSpell> drafts = processSpellBlock(ctx, payloadBlock);
        return ctx.finishPayloadBlock(payloadBlock, drafts);
    }

    private static void processMulticast(CastContext ctx, SpellBlockState block,
                                         SpellData data, ProcessingMode mode) {
        applyCardCosts(ctx, block, data, mode);
        block.setShape(data.shapeType(), data.spread());
        if (data.isExhaustive()) {
            int targetReads = ctx.estimateRemainingSpells(block);
            int extraReads = Math.max(0, targetReads - block.remainingReads());
            block.addReads(extraReads);
            block.extendModifiers(extraReads);
        } else {
            int extraReads = Math.max(0, data.spellCount() - 1);
            block.addReads(extraReads);
            block.extendModifiers(extraReads);
        }
    }

    private static void processModifier(CastContext ctx, SpellBlockState block,
                                        SpellData data, ProcessingMode mode) {
        applyCardCosts(ctx, block, data, mode);
        block.addModifier(createModifierData(data));
    }

    private static void processTrigger(CastContext ctx, SpellBlockState block,
                                       SpellData data, TriggerType type,
                                       ProcessingMode mode) {
        applyCardCosts(ctx, block, data, mode);
        block.incrementTrigger(type);
    }

    private static void processDivide(CastContext ctx, SpellBlockState block,
                                      SpellData data, ProcessingMode mode) {
        applyCardCosts(ctx, block, data, mode);
        block.tryMultiplyDivideFactor(Math.max(1, data.spellCount()));
    }

    private static void applyCardCosts(CastContext ctx, SpellBlockState block,
                                       SpellData data, ProcessingMode mode) {
        if (mode.ignoreCardEffects()) return;
        ctx.addManaCost(mode.alwaysCast() ? 0 : data.manaCost());
        // Trigger payloads pay mana and recharge, but never alter the wand action's
        // cast delay or spread.
        ctx.updateRechargeTime(data.rechargeTime());
        if (!block.isPayload()) {
            ctx.addCastDelay(data.castDelay());
            ctx.addSpread(data.spread());
            block.addSpread(data.spread());
        }
    }

    private static boolean shouldConsumeUse(SpellData data, ProcessingMode mode) {
        return !mode.copy() && !mode.alwaysCast() && data.type() != SpellType.PASSIVE
            && data.type() != SpellType.MATERIAL;
    }

    // -------------------------------------------------------------------------
    // Lambda / Greek-letter copy spells
    // -------------------------------------------------------------------------

    private static void processLambda(CastContext ctx, SpellBlockState block,
                                      List<CastContext.LoadedSpell> drafts,
                                      ItemStack lambdaStack, SpellData lambdaData,
                                      ProcessingMode mode) {
        if (!mode.copy()) block.consumeRead();
        applyCardCosts(ctx, block, lambdaData, mode);
        WandSpellInventory inventory = ctx.getWandInventory();
        if (inventory == null || inventory.isEmpty()) return;

        ProcessingMode copied = mode.asCopy(false);
        ProcessingMode copiedIgnoringEffects = mode.asCopy(true);
        switch (lambdaData.id().toUpperCase()) {
            case "ALPHA" -> copySpell(ctx, block, drafts,
                getInventorySpell(inventory, 0, lambdaStack), copied);
            case "GAMMA" -> copySpell(ctx, block, drafts,
                getLastInventorySpell(inventory, lambdaStack), copied);
            case "TAU" -> copyNextFromQueue(ctx, block, drafts, 2, copied);
            case "OMEGA" -> copyAllFromInventory(ctx, block, drafts, lambdaStack,
                inventory, null, copied);
            case "MU" -> copyAllFromInventory(ctx, block, drafts, lambdaStack,
                inventory, SpellType.MODIFIER, copiedIgnoringEffects);
            case "PHI" -> copyAllFromInventory(ctx, block, drafts, lambdaStack,
                inventory, SpellType.PROJECTILE, copiedIgnoringEffects);
            case "SIGMA" -> copyAllFromInventory(ctx, block, drafts, lambdaStack,
                inventory, SpellType.STATIC_PROJECTILE, copiedIgnoringEffects);
            case "ZETA" -> copyRandomFromOtherWand(ctx, block, drafts, lambdaStack, copied);
            default -> { }
        }
    }

    private static ItemStack getInventorySpell(WandSpellInventory inventory, int start,
                                               ItemStack self) {
        for (int i = Math.max(0, start); i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && stack != self && stack.getItem() instanceof SpellItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack getLastInventorySpell(WandSpellInventory inventory,
                                                   ItemStack self) {
        for (int i = inventory.size() - 1; i >= 0; i--) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && stack != self && stack.getItem() instanceof SpellItem) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void copyNextFromQueue(CastContext ctx, SpellBlockState block,
                                          List<CastContext.LoadedSpell> drafts, int count,
                                          ProcessingMode mode) {
        for (int i = 0; i < count && !ctx.isForceBreak(); i++) {
            CastContext.SpellRead read = ctx.drawNext(block);
            if (read == null) return;
            copySpell(ctx, block, drafts, read.stack(), mode);
        }
    }

    private static void copyAllFromInventory(CastContext ctx, SpellBlockState block,
                                             List<CastContext.LoadedSpell> drafts,
                                             ItemStack self, WandSpellInventory inventory,
                                             SpellType filter, ProcessingMode mode) {
        for (int i = 0; i < inventory.size() && !ctx.isForceBreak(); i++) {
            ItemStack target = inventory.getStack(i);
            if (target.isEmpty() || target == self || !(target.getItem() instanceof SpellItem)) continue;
            SpellData data = spellData(target);
            if (data.id().toUpperCase().contains("WAND_REFRESH")) continue;
            if (filter == null || data.type() == filter) {
                copySpell(ctx, block, drafts, target, mode);
            }
        }
    }

    private static void copyRandomFromOtherWand(CastContext ctx, SpellBlockState block,
                                                List<CastContext.LoadedSpell> drafts,
                                                ItemStack self, ProcessingMode mode) {
        Player player = ctx.getCaster();
        if (player == null) return;
        List<WandSpellInventory> candidates = new ArrayList<>();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!(stack.getItem() instanceof WandItem)) continue;
            WandSpellInventory inventory = stack.get(wandInventoryType());
            if (inventory != null && inventory != ctx.getWandInventory() && !inventory.isEmpty()) {
                candidates.add(inventory);
            }
        }
        if (candidates.isEmpty()) return;
        WandSpellInventory chosen = candidates.get(RANDOM.nextInt(candidates.size()));
        List<ItemStack> spells = getSpellsInOrder(chosen, false, true);
        if (!spells.isEmpty()) {
            copySpell(ctx, block, drafts, spells.get(RANDOM.nextInt(spells.size())), mode);
        }
    }

    private static void copySpell(CastContext ctx, SpellBlockState block,
                                  List<CastContext.LoadedSpell> drafts, ItemStack target,
                                  ProcessingMode mode) {
        if (target == null || target.isEmpty() || !(target.getItem() instanceof SpellItem item)) return;
        SpellData data = item.getSpellData(target);
        if (!ctx.hasUsesAvailable(target, data)) return;
        processResolvedSpell(ctx, block, drafts, new CastContext.SpellRead(target, false),
            data, item, mode.nextDepth());
    }

    private record ProcessingMode(boolean copy, boolean ignoreCardEffects,
                                  boolean alwaysCast, int depth) {
        private static final ProcessingMode NORMAL = new ProcessingMode(false, false, false, 0);
        private static final ProcessingMode ALWAYS_CAST = new ProcessingMode(false, false, true, 0);

        ProcessingMode asCopy(boolean ignoreEffects) {
            return new ProcessingMode(true, ignoreEffects, false, depth);
        }

        ProcessingMode nextDepth() {
            return new ProcessingMode(copy, ignoreCardEffects, alwaysCast, depth + 1);
        }
    }

    // -------------------------------------------------------------------------
    // Launch plan materialisation
    // -------------------------------------------------------------------------

    private static void fireLoadedSpells(ServerLevel level, Player player,
                                         List<CastContext.LoadedSpell> spells,
                                         Vec3 baseDirection, InteractionHand hand) {
        int start = 0;
        while (start < spells.size()) {
            int groupId = spells.get(start).groupId;
            int end = start + 1;
            while (end < spells.size() && spells.get(end).groupId == groupId) end++;

            CastContext.LoadedSpell first = spells.get(start);
            List<Vec3> directions = MulticastShapeCalculator.calculateShapeDirections(
                first.shape, end - start, baseDirection, first.shapeSpread);
            for (int i = start; i < end; i++) {
                Vec3 direction = directions.get((i - start) % directions.size());
                fireProjectile(level, player, spells.get(i), direction, hand);
            }
            start = end;
        }
    }

    private static void fireProjectile(ServerLevel level, Player player,
                                       CastContext.LoadedSpell loaded, Vec3 direction,
                                       InteractionHand hand) {
        direction = applySpread(direction, loaded.spread);
        SpellProjectileEntity projectile = new SpellProjectileEntity(
            level, player, direction, loaded.spellData, hand);
        projectile.multiplySpeed(loaded.wandSpeedMultiplier);
        applyExecutionData(projectile, loaded.spellData.execution());

        if (loaded.sourceStack.getItem() instanceof MaterialSpellItem materialItem) {
            MaterialSpellData material = materialItem.getMaterialData(loaded.sourceStack);
            projectile.setMaterialBlockId(material.blockId());
            projectile.setTintColor(material.tintColor());
            projectile.setCaster(player, hand);
        }
        if (loaded.hasPayload()) {
            projectile.setPayloads(loaded.payloads, loaded.timerDelayTicks);
        }
        for (SpellModifierData modifier : loaded.modifiers) {
            applyModifier(projectile, modifier);
        }
        level.addFreshEntity(projectile);
    }

    private static Vec3 applySpread(Vec3 direction, float spread) {
        if (spread <= 0.0f) return direction;
        float radians = (float) Math.toRadians(spread);
        float yaw = (RANDOM.nextFloat() - 0.5f) * radians;
        float pitch = (RANDOM.nextFloat() - 0.5f) * radians * 0.5f;
        return direction.yRot(yaw).xRot(pitch);
    }

    public static void applyModifier(SpellProjectileEntity projectile,
                                     SpellModifierData modifier) {
        if (modifier.isLight()) projectile.setLight(true);
        if (modifier.isHoming()) projectile.setHoming(true, modifier.getHomingStrength());
        if (modifier.isCritical() && RANDOM.nextFloat() < modifier.getCriticalChance()) {
            projectile.multiplyDamage(2.0f);
        }
        if (modifier.getExplosionRadius() > 0.0f) {
            projectile.setExplosionRadius(modifier.getExplosionRadius());
        }
        projectile.multiplyDamage(modifier.getDamageModifier());
        projectile.multiplySpeed(modifier.getSpeedModifier());
    }

    public static void applyExecutionData(SpellProjectileEntity projectile,
                                          SpellExecutionData execution) {
        projectile.multiplyDamage(execution.damageMultiplier());
        projectile.multiplySpeed(execution.speedMultiplier());
        if (execution.light()) projectile.setLight(true);
        if (execution.homingStrength() > 0.0f) {
            projectile.setHoming(true, execution.homingStrength());
        }
        if (execution.explosionRadius() > 0.0f) {
            projectile.setExplosionRadius(execution.explosionRadius());
        }
        if (execution.criticalChance() > 0.0f
                && RANDOM.nextFloat() < execution.criticalChance()) {
            projectile.multiplyDamage(2.0f);
        }
    }

    private static SpellModifierData createModifierData(SpellData data) {
        SpellExecutionData execution = data.execution();
        return new SpellModifierData.Builder(data.id().toLowerCase())
            .manaCostModifier(execution.manaCostModifier())
            .damageModifier(execution.damageMultiplier())
            .speedModifier(execution.speedMultiplier())
            .projectileCountModifier(execution.projectileCountMultiplier())
            .light(execution.light())
            .homing(execution.homingStrength() > 0.0f, execution.homingStrength())
            .critical(execution.criticalChance() > 0.0f, execution.criticalChance())
            .explosion(execution.explosionRadius())
            .remainingApplications(execution.modifierApplications())
            .alwaysCast(data.isAlwaysCast())
            .build();
    }

    // -------------------------------------------------------------------------
    // Deck preparation and persistence
    // -------------------------------------------------------------------------

    private static AlwaysCastPlan prepareAlwaysCastModifiers(CastContext ctx,
                                                              List<ItemStack> spells) {
        List<SpellModifierData> modifiers = new ArrayList<>();
        float spread = 0.0f;
        for (ItemStack stack : spells) {
            SpellData data = spellData(stack);
            if (data.type() != SpellType.MODIFIER) continue;
            // Account the card once per click; every main block receives the same
            // immutable modifier seed.
            SpellBlockState accounting = new SpellBlockState(0, false, -1, 0.0f);
            applyCardCosts(ctx, accounting, data, ProcessingMode.ALWAYS_CAST);
            modifiers.add(createModifierData(data));
            spread += data.spread();
        }
        return new AlwaysCastPlan(List.copyOf(modifiers), spread);
    }

    private record AlwaysCastPlan(List<SpellModifierData> modifiers, float spread) {}

    private static void processPassiveSpells(WandSpellInventory inventory) {
        // Passive cards are intentionally scanned from the entire inventory. Their
        // concrete player effects remain a separate subsystem, but deck position no
        // longer determines whether a passive is discovered.
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && stack.getItem() instanceof SpellItem item) {
                SpellData data = item.getSpellData(stack);
                if (data.type() == SpellType.PASSIVE && data.hasUses()) {
                    // Extension hook for passive-effect services.
                }
            }
        }
    }

    private static CastingState buildCastingState(CastContext ctx,
                                                   WandSpellInventory inventory,
                                                   boolean shuffle) {
        List<ItemStack> remaining = ctx.getRemainingSpellQueue();
        if (remaining.isEmpty()) {
            return new CastingState(getSpellsInOrder(inventory, shuffle, false), List.of());
        }
        return new CastingState(remaining, ctx.getCastedSpells());
    }

    private static List<ItemStack> getSpellsInOrder(WandSpellInventory inventory,
                                                    boolean shuffle,
                                                    boolean includeAlwaysCast) {
        List<ItemStack> spells = new ArrayList<>();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isEmpty() || !(stack.getItem() instanceof SpellItem)) continue;
            if (includeAlwaysCast || !spellData(stack).isAlwaysCast()) spells.add(stack);
        }
        if (shuffle && spells.size() > 1) Collections.shuffle(spells, RANDOM);
        return spells;
    }

    private static List<ItemStack> getAlwaysCastSpells(WandSpellInventory inventory) {
        List<ItemStack> result = new ArrayList<>();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (!stack.isEmpty() && stack.getItem() instanceof SpellItem
                    && spellData(stack).isAlwaysCast()) {
                result.add(stack);
            }
        }
        return result;
    }

    private static List<ItemStack> filterNormalSpells(List<ItemStack> spells) {
        List<ItemStack> result = new ArrayList<>();
        for (ItemStack stack : spells) {
            if (!stack.isEmpty() && stack.getItem() instanceof SpellItem
                    && !spellData(stack).isAlwaysCast()) {
                result.add(stack);
            }
        }
        return result;
    }

    /**
     * CastingState is serialized separately from WandSpellInventory. After a world
     * reload its ItemStacks are copies, so reconnect them to the live inventory
     * entries before mutating uses. Legacy duplicated recall pools are rejected and
     * safely start a fresh deck cycle once.
     */
    private static RestoredDeck restoreLiveDeck(CastingState state,
                                                WandSpellInventory inventory) {
        List<ItemStack> live = inventory.getStacks();
        boolean[] used = new boolean[live.size()];
        List<ItemStack> queue = restoreList(state.spellQueue(), live, used);
        if (queue == null) return null;
        List<ItemStack> casted = restoreList(state.castedPool(), live, used);
        return casted == null ? null : new RestoredDeck(queue, casted);
    }

    private static List<ItemStack> restoreList(List<ItemStack> stored,
                                               List<ItemStack> live,
                                               boolean[] used) {
        List<ItemStack> restored = new ArrayList<>(stored.size());
        for (ItemStack saved : stored) {
            int match = findLiveMatch(saved, live, used, true);
            if (match < 0) match = findLiveMatch(saved, live, used, false);
            if (match < 0) return null;
            used[match] = true;
            ItemStack liveStack = live.get(match);
            syncLowerUseCount(saved, liveStack);
            restored.add(liveStack);
        }
        return restored;
    }

    private static int findLiveMatch(ItemStack saved, List<ItemStack> live,
                                     boolean[] used, boolean exactComponents) {
        for (int i = 0; i < live.size(); i++) {
            if (used[i] || live.get(i).isEmpty()) continue;
            boolean matches = exactComponents
                ? ItemStack.isSameItemSameComponents(saved, live.get(i))
                : saved.getItem() == live.get(i).getItem();
            if (matches) return i;
        }
        return -1;
    }

    private static void syncLowerUseCount(ItemStack saved, ItemStack live) {
        if (!(saved.getItem() instanceof SpellItem savedItem)
                || !(live.getItem() instanceof SpellItem liveItem)) return;
        SpellData savedData = savedItem.getSpellData(saved);
        SpellData liveData = liveItem.getSpellData(live);
        if (!liveData.isUnlimited() && savedData.uses() < liveData.uses()) {
            liveItem.setSpellData(live, liveData.withUses(Math.max(0, savedData.uses())));
        }
    }

    private record RestoredDeck(List<ItemStack> queue, List<ItemStack> casted) {}

    private static SpellData spellData(ItemStack stack) {
        return ((SpellItem) stack.getItem()).getSpellData(stack);
    }

    private static boolean isProjectileLike(SpellType type) {
        return type == SpellType.PROJECTILE || type == SpellType.STATIC_PROJECTILE
            || type == SpellType.MATERIAL;
    }

    private static int boundedProduct(int left, int right) {
        long product = (long) Math.max(1, left) * Math.max(1, right);
        return (int) Math.min(product, SpellBlockState.MAX_PROJECTILE_COPIES);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<WandSpellInventory> wandInventoryType() {
        return (DataComponentType<WandSpellInventory>) ModDataComponents.WAND_SPELLS.get();
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<CastingState> castingStateType() {
        return (DataComponentType<CastingState>) ModDataComponents.WAND_CASTING_STATE.get();
    }

    private static void recordDebugSnapshot(ServerLevel level, CastContext ctx,
                                            WandData wandData,
                                            List<ItemStack> originalSpells) {
        List<String> order = new ArrayList<>();
        List<DebugSnapshots.SpellSnapshot> details = new ArrayList<>();
        for (int i = 0; i < originalSpells.size(); i++) {
            ItemStack stack = originalSpells.get(i);
            if (!(stack.getItem() instanceof SpellItem item)) continue;
            SpellData data = item.getSpellData(stack);
            order.add(data.id());
            boolean loaded = ctx.getLoadedSpells().stream().anyMatch(s -> s.sourceStack == stack);
            details.add(new DebugSnapshots.SpellSnapshot(
                i, data.id(), data.type(), data.uses(), data.maxUses(), data.manaCost(),
                true, true, loaded, data.builtinTriggerCount(), 0,
                data.type() == SpellType.MODIFIER ? "modifier" :
                data.type() == SpellType.MULTICAST ? "multicast x" + data.spellCount() :
                data.type() == SpellType.DIVIDE_BY ? "divide x" + data.spellCount() : ""
            ));
        }

        List<String> loadedIds = ctx.getLoadedSpells().stream()
            .map(spell -> spell.spellData.id()).toList();
        DebugSnapshots.WandSnapshot snapshot = new DebugSnapshots.WandSnapshot(
            level.getGameTime(), System.currentTimeMillis(), ctx.getRemainingCasts(),
            wandData.spellsPerCast(), ctx.getTotalManaCost(), wandData.currentMana(),
            wandData.manaMax(), ctx.getTotalCastDelay(), ctx.getTotalRechargeTime(),
            ctx.getTotalSpread(), wandData.shuffle(), 1, originalSpells.size(),
            ctx.getLoadedSpells().size(), 0, 0, 0, 0, ctx.isForceBreak(),
            ctx.isManaDepletedBeforeProjectile(),
            "FIRED_" + ctx.getLoadedSpells().size(), order, details, List.of(), loadedIds
        );
        DebugTracker.getInstance().recordWandCast(snapshot);
    }
}
