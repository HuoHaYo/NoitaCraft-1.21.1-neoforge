package com.noitacraft.noiracraftmod.spell.material;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

/**
 * Assigns numeric strength tiers to blocks for material spell replacement logic.
 * Higher tier spells can replace lower tier blocks. Fluids are the weakest.
 * Bedrock is a special case that can always be replaced by spells.
 */
public class BlockStrength {
    public static final int TIER_FLUID = 0;
    public static final int TIER_SOFT = 1;
    public static final int TIER_WOOD = 2;
    public static final int TIER_STONE = 3;
    public static final int TIER_HARD = 4;
    public static final int TIER_BEDROCK = 5;

    public static int getStrength(BlockState state) {
        if (state.isAir()) return -1;
        if (state.getBlock() == Blocks.BEDROCK) return TIER_BEDROCK;
        if (isFluid(state)) return TIER_FLUID;

        float hardness = state.getDestroySpeed(null, null);

        if (hardness < 0) return TIER_BEDROCK; // Unbreakable (except bedrock which is handled above)
        if (hardness <= 0.8f) return TIER_SOFT;
        if (hardness <= 2.5f) return TIER_WOOD;
        if (hardness <= 30f) return TIER_STONE;
        return TIER_HARD;
    }

    public static boolean isFluid(BlockState state) {
        if (state.getBlock() instanceof LiquidBlock) return true;
        FluidState fluid = state.getFluidState();
        return !fluid.isEmpty();
    }

    public static boolean canReplaceExisting(BlockState spellBlock, BlockState existingBlock) {
        if (existingBlock.isAir()) return true;
        int spellStrength = getStrength(spellBlock);
        int existingStrength = getStrength(existingBlock);
        // Spells can always break bedrock
        if (existingBlock.getBlock() == Blocks.BEDROCK) return true;
        return spellStrength >= existingStrength;
    }
}
