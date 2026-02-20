package com.noitacraft.noiracraftmod.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.noitacraft.noiracraftmod.entity.SpellProjectileEntity;
import com.noitacraft.noiracraftmod.wand.WandData;
import com.noitacraft.noiracraftmod.wand.WandSpellInventory;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class SpellCaster {
    private static final Random random = new Random();

    public static class CastResult {
        public final boolean success;
        public final int manaUsed;
        public final int castDelay;
        public final int rechargeTime;
        public final String message;

        public CastResult(boolean success, int manaUsed, int castDelay, int rechargeTime, String message) {
            this.success = success;
            this.manaUsed = manaUsed;
            this.castDelay = castDelay;
            this.rechargeTime = rechargeTime;
            this.message = message;
        }

        public static CastResult fail(String message) {
            return new CastResult(false, 0, 0, 0, message);
        }

        public static CastResult success(int manaUsed, int castDelay, int rechargeTime) {
            return new CastResult(true, manaUsed, castDelay, rechargeTime, null);
        }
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

        int totalManaCost = 0;
        int totalCastDelay = wandData.castDelay();
        int totalRechargeTime = wandData.rechargeTime();
        float totalSpread = wandData.spread();

        List<SpellData> spellDataList = new ArrayList<>();
        List<SpellModifier> activeModifiers = new ArrayList<>();

        for (ItemStack spellStack : spells) {
            if (spellStack.isEmpty() || !(spellStack.getItem() instanceof SpellItem spellItem)) continue;
            
            SpellData spellData = spellItem.getSpellData(spellStack);
            
            if (!spellData.hasUses()) continue;
            
            if (wandData.currentMana() < totalManaCost + spellData.manaCost()) {
                break;
            }

            totalManaCost += spellData.manaCost();
            totalCastDelay += spellData.castDelay();
            totalRechargeTime = Math.max(totalRechargeTime, spellData.rechargeTime());
            totalSpread += spellData.spread();

            if (spellData.type() == SpellType.MODIFIER) {
                activeModifiers.add(createModifier(spellData));
            } else if (spellData.type() == SpellType.PROJECTILE) {
                spellDataList.add(spellData);
                spellItem.setSpellData(spellStack, spellData.consumeUse());
            } else if (spellData.type() == SpellType.MULTICAST) {
                handleMulticast(spellData, spellDataList);
            }
        }

        if (spellDataList.isEmpty()) {
            return CastResult.fail("No projectile spells to cast!");
        }

        if (wandData.currentMana() < totalManaCost) {
            return CastResult.fail("Not enough mana!");
        }

        for (int i = 0; i < wandData.spellsPerCast() && i < spellDataList.size(); i++) {
            SpellData spellData = spellDataList.get(i);
            fireProjectile(level, player, spellData, activeModifiers, totalSpread, i);
        }

        return CastResult.success(totalManaCost, totalCastDelay, totalRechargeTime);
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
            for (int i = spells.size() - 1; i > 0; i--) {
                int j = random.nextInt(i + 1);
                ItemStack temp = spells.get(i);
                spells.set(i, spells.get(j));
                spells.set(j, temp);
            }
        }
        
        return spells;
    }

    private static void fireProjectile(ServerLevel level, Player player, SpellData spellData, 
                                       List<SpellModifier> modifiers, float spread, int index) {
        Vec3 lookVec = player.getLookAngle();
        
        float spreadRad = (float) Math.toRadians(spread);
        float angleOffset = (index - 0.5f * (modifiers.size() > 0 ? 2 : 1)) * spreadRad * 0.5f;
        
        if (spread > 0) {
            float randomSpread = (random.nextFloat() - 0.5f) * spreadRad;
            lookVec = lookVec.xRot(randomSpread).yRot(randomSpread);
        }
        
        lookVec = lookVec.yRot(angleOffset);

        SpellProjectileEntity projectile = new SpellProjectileEntity(level, player, lookVec, spellData);
        
        for (SpellModifier modifier : modifiers) {
            applyModifier(projectile, modifier);
        }
        
        level.addFreshEntity(projectile);
    }

    private static SpellModifier createModifier(SpellData data) {
        return switch (data.id()) {
            case "light_modifier" -> new SpellModifier(SpellModifier.Type.LIGHT, 1.0f);
            case "critical_hit" -> new SpellModifier(SpellModifier.Type.CRITICAL, 0.3f);
            case "homing_short" -> new SpellModifier(SpellModifier.Type.HOMING, 0.5f);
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

    private static void handleMulticast(SpellData multicastData, List<SpellData> spellDataList) {
        int count = multicastData.spellCount();
        if (count <= 1 || spellDataList.isEmpty()) return;
        
        SpellData lastSpell = spellDataList.get(spellDataList.size() - 1);
        for (int i = 1; i < count; i++) {
            spellDataList.add(lastSpell);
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
