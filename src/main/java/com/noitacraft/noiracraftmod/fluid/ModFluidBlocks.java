package com.noitacraft.noiracraftmod.fluid;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModFluidBlocks {
    public static final DeferredRegister.Blocks FLUID_BLOCKS = DeferredRegister.createBlocks(NoitaCraft.MODID);

    public static final DeferredBlock<FluidBlock> FLUID_BLOCK = FLUID_BLOCKS.register("fluid_block",
            () -> new FluidBlock(Block.Properties.of()
                    .noCollission()
                    .strength(100.0f)
                    .noLootTable()
                    .replaceable()));
}
