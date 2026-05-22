package com.noitacraft.noiracraftmod.spell;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import com.noitacraft.noiracraftmod.entity.SpellProjectileEntity;
import com.noitacraft.noiracraftmod.spell.material.MaterialSpellData;
import com.noitacraft.noiracraftmod.spell.material.MaterialSpellItem;
import com.noitacraft.noiracraftmod.spell.multicast.MulticastShapeCalculator;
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

        // Main casting loop - one iteration per cast count
        while (ctx.getRemainingCasts() > 0 && !ctx.isForceBreak()) {
            ctx.resetReadCount();
            ctx.clearRecalledSpells();
            ctx.clearModifiersForNewChain();

            // Process spell block for this cast
            processSpellBlock(level, player, ctx);

            ctx.decrementRemainingCasts();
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
            case PASSIVE -> {
                // Passive spells don't consume read count in main loop
                // They were already processed at the start
                ctx.decrementReadCount();
            }
            case MATERIAL -> processMaterialSpell(ctx, stack, data, item);
            case UTILITY, OTHER -> processOtherSpell(ctx, stack, data);
        }
    }

    /**
     * Process a projectile spell
     * Projectile spells consume read count and are loaded for firing
     */
    private static void processProjectileSpell(CastContext ctx, ItemStack stack,
                                               SpellData data, SpellItem item) {
        ctx.decrementReadCount();

        // Add mana cost
        ctx.addManaCost(data.manaCost());

        // Add delays and spread
        ctx.addCastDelay(data.castDelay());
        ctx.updateRechargeTime(data.rechargeTime());
        ctx.addSpread(data.spread());

        // Check if this is a triggered projectile
        // spellCount > 1 means it's a trigger spell with spellCount-1 triggered spells
        // Or use isTriggered field with triggerCount
        int triggerCount = 0;
        if (data.isTriggered() && data.triggerCount() > 0) {
            triggerCount = data.triggerCount();
        } else if (data.spellCount() > 1) {
            triggerCount = data.spellCount() - 1;
        }

        // Load the projectile (trigger count stored for later firing)
        ctx.loadProjectile(stack, data, triggerCount);

        // Consume use
        item.setSpellData(stack, data.consumeUse());

        // Process triggered spells AFTER loading the trigger projectile
        // These spells will be fired when the trigger projectile hits something
        if (triggerCount > 0) {
            // Mark this as a triggered spell block
            processTriggeredBlock(ctx, triggerCount);
        }
    }

    /**
     * Process a triggered spell block (for spells like Trigger Spark Bolt)
     * Triggered blocks are independent - they don't add to cast delay or spread
     */
    private static void processTriggeredBlock(CastContext ctx, int triggerCount) {
        ctx.saveTriggerState();

        int innerReadCount = triggerCount;

        while (innerReadCount > 0 && !ctx.isForceBreak()) {
            ItemStack spellStack = ctx.getNextSpell();

            if (spellStack == null || spellStack.isEmpty()) {
                break;
            }

            if (!(spellStack.getItem() instanceof SpellItem spellItem)) {
                innerReadCount--;
                continue;
            }

            SpellData spellData = spellItem.getSpellData(spellStack);

            if (!spellData.hasUses()) {
                innerReadCount--;
                continue;
            }

            // Check mana
            if (!ctx.canAfford(spellData.manaCost())) {
                ctx.setForceBreak();
                break;
            }

            switch (spellData.type()) {
                case PROJECTILE, STATIC_PROJECTILE -> {
                    innerReadCount--;

                    ctx.addManaCost(spellData.manaCost());
                    // Triggered spells don't add to cast delay or spread
                    ctx.updateRechargeTime(spellData.rechargeTime());

                    ctx.loadProjectile(spellStack, spellData, 0);
                    ctx.markAsCasted(spellStack);
                    spellItem.setSpellData(spellStack, spellData.consumeUse());
                }
                case MULTICAST -> {
                    innerReadCount += spellData.spellCount() - 1;
                    ctx.addManaCost(spellData.manaCost());
                }
                case MODIFIER -> {
                    ctx.addManaCost(spellData.manaCost());
                    ctx.addModifier(createModifierData(spellData));
                    ctx.markAsCasted(spellStack);
                }
                default -> {
                    innerReadCount--;
                    ctx.addManaCost(spellData.manaCost());
                }
            }
        }

        ctx.restoreTriggerState();
    }

    /**
     * Process a multicast spell
     * Multicast adds to read count, extending the chain
     */
    private static void processMulticastSpell(CastContext ctx, ItemStack stack, SpellData data) {
        int count = data.spellCount();

        // Check for exhaustive multicast (BURST_X)
        if (data.isExhaustive()) {
            // Read all remaining spells
            int remaining = ctx.getRemainingCasts(); // Approximate
            ctx.addReadCount(remaining + 100); // Large number to read all
        } else {
            // Add read count
            ctx.addReadCount(count - 1);

            // Extend modifier applications
            ctx.extendModifiers(count - 1);
        }

        // Add mana cost
        ctx.addManaCost(data.manaCost());

        // Add delays and spread
        ctx.addCastDelay(data.castDelay());
        ctx.updateRechargeTime(data.rechargeTime());
        ctx.addSpread(data.spread());

        // Set shape
        ctx.setShape(data.shapeType(), data.spread());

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

        ctx.loadProjectile(stack, data, 0);
        ctx.markAsCasted(stack);

        if (item instanceof MaterialSpellItem matItem) {
            matItem.consumePlacementUse(stack);
        }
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
     * Fire a single projectile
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
     * Simple passive effect data
     */
    private record PassiveEffect(String id, int manaCost) {}
}