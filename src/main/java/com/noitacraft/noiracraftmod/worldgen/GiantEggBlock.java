package com.noitacraft.noiracraftmod.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

/**
 * Giant Egg block — reuses the dragon egg model.
 * When broken, spawns a NoitaPortalBlock at its position.
 * Pale yellow tint is applied via block color handler in the client.
 */
public class GiantEggBlock extends Block {

    public GiantEggBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(3.0F, 9.0F)
                .requiresCorrectToolForDrops()
                .pushReaction(PushReaction.DESTROY));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos,
                            BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()) {
            // Egg was broken — spawn the portal
            level.setBlock(pos, ModDimensionBlocks.NOITA_PORTAL.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
