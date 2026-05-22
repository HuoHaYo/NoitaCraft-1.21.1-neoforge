package com.noitacraft.noiracraftmod.spell;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Queue;
import java.util.Random;

import com.noitacraft.noiracraftmod.entity.SpellProjectileEntity;
import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;
import com.noitacraft.noiracraftmod.wand.WandData;
import com.noitacraft.noiracraftmod.wand.WandSpellInventory;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class SpellCaster {
    private static final Random random = new Random();

    public enum CastStatus {
        INVALID,
        PARTIAL,
        COMPLETE
    }

    public static class CastResult {
        public final boolean success;
        public final int manaUsed;
        public final int castDelay;
        public final int rechargeTime;
        public final String message;
        public final CastStatus status;

        public CastResult(boolean success, int manaUsed, int castDelay, int rechargeTime, String message, CastStatus status) {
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

    private static class LoadedSpell {
        final SpellData spellData;
        final List<SpellModifier> modifiers;
        final ItemStack sourceStack;

        LoadedSpell(SpellData spellData, List<SpellModifier> modifiers, ItemStack sourceStack) {
            this.spellData = spellData;
            this.modifiers = new ArrayList<>(modifiers);
            this.sourceStack = sourceStack;
        }
    }

    private static class CastContext {
        int remainingCasts;
        int readCount = 1;
        int totalManaCost = 0;
        int totalCastDelay = 0;
        int totalRechargeTime = 0;
        float totalSpread = 0;
        List<SpellModifier> activeModifiers = new ArrayList<>();
        List<LoadedSpell> loadedSpells = new ArrayList<>();
        Queue<ItemStack> spellQueue = new LinkedList<>();
        List<ItemStack> castedSpells = new ArrayList<>();
        int currentMana;
        boolean forceBreak = false;
        int initialSpellCount;
        boolean manaDepletedBeforeProjectile = false;
        ShapeType currentShape = ShapeType.NONE;
        float shapeSpread = 0;
        boolean isExhaustive = false;
    }

    public static CastResult castSpell(ServerLevel level, Player player, ItemStack wandStack, WandData wandData) {
        @SuppressWarnings("unchecked")
        DataComponentType<WandSpellInventory> type = 
            (DataComponentType<WandSpellInventory>) com.noitacraft.noiracraftmod.wand.ModDataComponents.WAND_SPELLS.get();
        WandSpellInventory inventory = wandStack.get(type);
        
        if (inventory == null || inventory.isEmpty()) {
            return CastResult.fail("No spells in wand!");
        }

        List<ItemStack> spells = getSpellsInOrder(inventory, wandData.shuffle());
        if (spells.isEmpty()) {
            return CastResult.fail("No spells to cast!");
        }

        CastContext ctx = new CastContext();
        ctx.remainingCasts = wandData.spellsPerCast();
        ctx.currentMana = wandData.currentMana();
        ctx.totalCastDelay = wandData.castDelay();
        ctx.totalRechargeTime = wandData.rechargeTime();
        ctx.totalSpread = wandData.spread();
        ctx.initialSpellCount = spells.size();
        
        for (ItemStack spell : spells) {
            ctx.spellQueue.add(spell);
        }

        processCastLoop(level, player, ctx);

        if (ctx.loadedSpells.isEmpty()) {
            if (ctx.manaDepletedBeforeProjectile) {
                return CastResult.invalid(ctx.totalManaCost);
            }
            return CastResult.fail("No projectile spells to cast!");
        }

        if (ctx.currentMana < ctx.totalManaCost) {
            return CastResult.partial(ctx.totalManaCost, ctx.totalCastDelay, ctx.totalRechargeTime);
        }

        fireLoadedSpells(level, player, ctx);

        boolean allCastsComplete = ctx.remainingCasts == 0 && ctx.readCount <= 0;
        if (allCastsComplete && ctx.loadedSpells.size() >= ctx.remainingCasts + wandData.spellsPerCast()) {
            return CastResult.complete(ctx.totalManaCost, ctx.totalCastDelay, ctx.totalRechargeTime);
        }
        
        return CastResult.partial(ctx.totalManaCost, ctx.totalCastDelay, ctx.totalRechargeTime);
    }

    private static void processCastLoop(ServerLevel level, Player player, CastContext ctx) {
        while (ctx.remainingCasts > 0 && !ctx.forceBreak) {
            ctx.readCount = 1;
            
            processSpellBlock(level, player, ctx);
            
            ctx.remainingCasts--;
        }
    }

    private static void processSpellBlock(ServerLevel level, Player player, CastContext ctx) {
        while (ctx.readCount > 0 && !ctx.forceBreak) {
            ItemStack spellStack = getNextSpell(ctx);
            
            if (spellStack == null || spellStack.isEmpty()) {
                break;
            }

            if (!(spellStack.getItem() instanceof SpellItem spellItem)) {
                ctx.readCount--;
                continue;
            }

            SpellData spellData = spellItem.getSpellData(spellStack);
            
            if (!spellData.hasUses()) {
                ctx.readCount--;
                continue;
            }

            if (ctx.currentMana < ctx.totalManaCost + spellData.manaCost()) {
                ctx.forceBreak = true;
                if (ctx.loadedSpells.isEmpty()) {
                    ctx.manaDepletedBeforeProjectile = true;
                }
                break;
            }

            switch (spellData.type()) {
                case PROJECTILE, STATIC_PROJECTILE -> processProjectileSpell(ctx, spellData, spellStack, spellItem);
                case MULTICAST -> processMulticastSpell(ctx, spellData, spellStack);
                case MODIFIER -> processModifierSpell(ctx, spellData, spellStack);
                case PASSIVE -> ctx.readCount--;
                default -> processOtherSpell(ctx, spellData, spellStack);
            }
        }
    }

    private static ItemStack getNextSpell(CastContext ctx) {
        if (!ctx.spellQueue.isEmpty()) {
            return ctx.spellQueue.poll();
        }
        
        if (!ctx.castedSpells.isEmpty()) {
            return ctx.castedSpells.remove(0);
        }
        
        return null;
    }

    private static void processProjectileSpell(CastContext ctx, SpellData spellData, ItemStack spellStack, SpellItem spellItem) {
        ctx.readCount--;

        ctx.totalManaCost += spellData.manaCost();
        ctx.totalCastDelay += spellData.castDelay();
        ctx.totalRechargeTime = Math.max(ctx.totalRechargeTime, spellData.rechargeTime());
        // Spread accumulates - negative spread reduces total spread (makes shots more precise)
        ctx.totalSpread = ctx.totalSpread + spellData.spread();

        LoadedSpell loaded = new LoadedSpell(spellData, ctx.activeModifiers, spellStack);
        ctx.loadedSpells.add(loaded);

        ctx.castedSpells.add(spellStack);
        spellItem.setSpellData(spellStack, spellData.consumeUse());

        if (spellData.spellCount() > 1) {
            processTriggeredSpells(ctx, spellData.spellCount() - 1);
        }
    }

    private static void processTriggeredSpells(CastContext ctx, int triggerCount) {
        int savedCastDelay = ctx.totalCastDelay;
        float savedSpread = ctx.totalSpread;
        
        int innerReadCount = triggerCount;
        
        while (innerReadCount > 0 && !ctx.forceBreak) {
            ItemStack spellStack = getNextSpell(ctx);
            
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

            if (ctx.currentMana < ctx.totalManaCost + spellData.manaCost()) {
                ctx.forceBreak = true;
                break;
            }

            switch (spellData.type()) {
                case PROJECTILE, STATIC_PROJECTILE -> {
                    innerReadCount--;
                    
                    ctx.totalManaCost += spellData.manaCost();
                    ctx.totalRechargeTime = Math.max(ctx.totalRechargeTime, spellData.rechargeTime());
                    
                    LoadedSpell loaded = new LoadedSpell(spellData, ctx.activeModifiers, spellStack);
                    ctx.loadedSpells.add(loaded);
                    
                    ctx.castedSpells.add(spellStack);
                    spellItem.setSpellData(spellStack, spellData.consumeUse());
                }
                case MULTICAST -> {
                    innerReadCount += spellData.spellCount() - 1;
                    ctx.totalManaCost += spellData.manaCost();
                }
                case MODIFIER -> {
                    ctx.totalManaCost += spellData.manaCost();
                    ctx.activeModifiers.add(createModifier(spellData));
                    ctx.castedSpells.add(spellStack);
                }
                default -> {
                    innerReadCount--;
                    ctx.totalManaCost += spellData.manaCost();
                }
            }
        }
        
        ctx.totalCastDelay = savedCastDelay;
        ctx.totalSpread = savedSpread;
    }

    private static void processMulticastSpell(CastContext ctx, SpellData spellData, ItemStack spellStack) {
        ShapeType shape = spellData.shapeType();
        int count = spellData.spellCount();
        boolean exhaustive = spellData.isExhaustive();

        if (exhaustive) {
            // BURST_X: 穷尽施法，读取所有剩余法术
            int remaining = ctx.spellQueue.size() + ctx.castedSpells.size();
            ctx.readCount += remaining;
            ctx.isExhaustive = true;
        } else {
            ctx.readCount += count - 1;
        }

        // Store shape information for firing
        ctx.currentShape = shape;
        ctx.shapeSpread = spellData.spread();

        ctx.totalManaCost += spellData.manaCost();
        ctx.totalCastDelay += spellData.castDelay();
        ctx.totalRechargeTime = Math.max(ctx.totalRechargeTime, spellData.rechargeTime());
        // Spread accumulates - negative spread reduces total spread (makes shots more precise)
        ctx.totalSpread = ctx.totalSpread + spellData.spread();

        ctx.castedSpells.add(spellStack);
    }

    private static void processModifierSpell(CastContext ctx, SpellData spellData, ItemStack spellStack) {
        ctx.totalManaCost += spellData.manaCost();
        ctx.totalCastDelay += spellData.castDelay();
        ctx.totalRechargeTime = Math.max(ctx.totalRechargeTime, spellData.rechargeTime());
        // Spread accumulates - negative spread reduces total spread
        ctx.totalSpread = ctx.totalSpread + spellData.spread();

        ctx.activeModifiers.add(createModifier(spellData));
        ctx.castedSpells.add(spellStack);
    }

    private static void processOtherSpell(CastContext ctx, SpellData spellData, ItemStack spellStack) {
        ctx.readCount--;
        ctx.totalManaCost += spellData.manaCost();
        ctx.totalCastDelay += spellData.castDelay();
        ctx.totalRechargeTime = Math.max(ctx.totalRechargeTime, spellData.rechargeTime());
        // Spread accumulates - negative spread reduces total spread
        ctx.totalSpread = ctx.totalSpread + spellData.spread();

        ctx.castedSpells.add(spellStack);
    }

    private static void fireLoadedSpells(ServerLevel level, Player player, CastContext ctx) {
        if (ctx.loadedSpells.isEmpty()) {
            return;
        }

        Vec3 baseLook = player.getLookAngle();
        int count = ctx.loadedSpells.size();

        // Calculate directions based on shape type
        List<Vec3> directions = calculateShapeDirections(ctx.currentShape, count, baseLook, ctx.shapeSpread);

        for (int i = 0; i < ctx.loadedSpells.size(); i++) {
            LoadedSpell loaded = ctx.loadedSpells.get(i);
            Vec3 direction = directions.get(i % directions.size());
            fireProjectile(level, player, loaded.spellData, loaded.modifiers, direction);
        }
    }

    /**
     * Calculate firing directions based on shape type
     */
    private static List<Vec3> calculateShapeDirections(ShapeType shape, int count, Vec3 baseLook, float spread) {
        List<Vec3> directions = new ArrayList<>();

        switch (shape) {
            case I_SHAPE -> {
                // Two projectiles: one forward, one backward
                directions.add(baseLook);
                directions.add(baseLook.reverse());
            }
            case Y_SHAPE -> {
                // Two projectiles: left-front and right-front at 90 degrees
                directions.add(baseLook.yRot((float) Math.toRadians(-45)));
                directions.add(baseLook.yRot((float) Math.toRadians(45)));
            }
            case T_SHAPE -> {
                // Three projectiles: forward, left, right (perpendicular)
                directions.add(baseLook);
                directions.add(baseLook.yRot((float) Math.toRadians(-90)));
                directions.add(baseLook.yRot((float) Math.toRadians(90)));
            }
            case W_SHAPE -> {
                // Three projectiles: forward, up 45deg, down 45deg
                directions.add(baseLook);
                directions.add(baseLook.xRot((float) Math.toRadians(-45)));
                directions.add(baseLook.xRot((float) Math.toRadians(45)));
            }
            case CIRCLE, PENTAGRAM -> {
                // Six projectiles: forward, back, left, right, up, down (perpendicular)
                directions.add(baseLook);                                          // Forward
                directions.add(baseLook.reverse());                             // Back
                directions.add(baseLook.yRot((float) Math.toRadians(-90)));  // Left
                directions.add(baseLook.yRot((float) Math.toRadians(90)));   // Right
                directions.add(baseLook.xRot((float) Math.toRadians(-90)));  // Up
                directions.add(baseLook.xRot((float) Math.toRadians(90)));   // Down
            }
            case SCATTER -> {
                // Scatter: multiple projectiles with random spread
                float spreadRad = (float) Math.toRadians(spread);
                for (int i = 0; i < count; i++) {
                    float randomAngle = (random.nextFloat() - 0.5f) * spreadRad;
                    float randomPitch = (random.nextFloat() - 0.5f) * spreadRad * 0.5f;
                    Vec3 dir = baseLook.yRot(randomAngle).xRot(randomPitch);
                    directions.add(dir);
                }
            }
            default -> {
                // BURST or NONE: all in same direction
                for (int i = 0; i < count; i++) {
                    directions.add(baseLook);
                }
            }
        }

        return directions;
    }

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

    private static void fireProjectile(ServerLevel level, Player player, SpellData spellData,
                                       List<SpellModifier> modifiers, Vec3 direction) {
        SpellProjectileEntity projectile = new SpellProjectileEntity(level, player, direction, spellData);

        for (SpellModifier modifier : modifiers) {
            applyModifier(projectile, modifier);
        }

        level.addFreshEntity(projectile);
    }

    // Keep the old method for backward compatibility with spread-based firing
    private static void fireProjectile(ServerLevel level, Player player, SpellData spellData,
                                       List<SpellModifier> modifiers, float spread, int index, int totalCount) {
        Vec3 lookVec = player.getLookAngle();

        float spreadRad = (float) Math.toRadians(spread);

        if (spread > 0 && totalCount > 1) {
            float angleOffset = (index - (totalCount - 1) / 2.0f) * spreadRad * 0.3f;
            lookVec = lookVec.yRot(angleOffset);

            float randomSpread = (random.nextFloat() - 0.5f) * spreadRad * 0.5f;
            lookVec = lookVec.xRot(randomSpread).yRot(randomSpread);
        }

        fireProjectile(level, player, spellData, modifiers, lookVec);
    }

    private static SpellModifier createModifier(SpellData data) {
        return switch (data.id()) {
            case "light_modifier" -> new SpellModifier(SpellModifier.Type.LIGHT, 1.0f);
            case "critical_hit" -> new SpellModifier(SpellModifier.Type.CRITICAL, 0.3f);
            case "homing_short" -> new SpellModifier(SpellModifier.Type.HOMING, 0.5f);
            case "speed_up" -> new SpellModifier(SpellModifier.Type.SPEED, 0.5f);
            case "damage_up" -> new SpellModifier(SpellModifier.Type.DAMAGE, 5.0f);
            default -> new SpellModifier(SpellModifier.Type.NONE, 0.0f);
        };
    }

    private static void applyModifier(SpellProjectileEntity projectile, SpellModifier modifier) {
        switch (modifier.type) {
            case LIGHT -> projectile.setLight(true);
            case HOMING -> projectile.setHoming(true, modifier.value);
            case CRITICAL -> {
                if (random.nextFloat() < modifier.value) {
                    projectile.setExplosionRadius(1.0f);
                }
            }
            default -> {}
        }
    }

    public static class SpellModifier {
        public enum Type {
            NONE,
            LIGHT,
            CRITICAL,
            HOMING,
            EXPLOSION,
            SPEED,
            DAMAGE
        }
        
        public final Type type;
        public final float value;
        
        public SpellModifier(Type type, float value) {
            this.type = type;
            this.value = value;
        }
    }
}
