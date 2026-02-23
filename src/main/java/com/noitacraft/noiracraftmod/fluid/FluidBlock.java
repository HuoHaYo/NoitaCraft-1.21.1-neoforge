package com.noitacraft.noiracraftmod.fluid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FluidBlock extends Block implements EntityBlock {
    public static final IntegerProperty VOLUME = IntegerProperty.create("volume", 1, 16);
    private static final Random random = new Random();

    public FluidBlock(Properties properties) {
        super(properties.noCollission().strength(100.0f).noLootTable().replaceable());
        this.registerDefaultState(this.stateDefinition.any().setValue(VOLUME, 16));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VOLUME);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (lvl, pos, st, be) -> tickFluid(lvl, pos, st, (FluidBlockEntity) be);
    }

    private static void tickFluid(Level level, BlockPos pos, BlockState state, FluidBlockEntity entity) {
        if (entity == null) return;
        
        FluidData fluidData = entity.getFluidData();
        if (fluidData.isEmpty()) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            return;
        }

        FluidType fluidType = entity.getFluidType();
        if (fluidType == null) return;

        entity.incrementTickCounter();
        if (!entity.shouldUpdate()) {
            return;
        }
        entity.resetTickCounter();

        updateFluid(level, pos, entity, fluidData, fluidType);
    }

    private static void updateFluid(Level level, BlockPos pos, FluidBlockEntity entity, FluidData fluidData, FluidType fluidType) {
        BlockPos belowPos = pos.below();
        BlockState belowState = level.getBlockState(belowPos);

        if (belowState.isAir()) {
            moveDown(level, pos, entity, fluidData, belowPos);
            return;
        }

        if (belowState.getBlock() instanceof FluidBlock) {
            FluidBlockEntity belowEntity = getFluidEntity(level, belowPos);
            if (belowEntity != null) {
                FluidData belowData = belowEntity.getFluidData();
                if (fluidData.canMergeWith(belowData)) {
                    if (belowData.volume() < FluidData.MAX_VOLUME) {
                        mergeDown(level, pos, entity, fluidData, belowPos, belowEntity, belowData);
                        return;
                    }
                }
            }
        }

        spreadHorizontally(level, pos, entity, fluidData, fluidType);
    }

    private static void moveDown(Level level, BlockPos pos, FluidBlockEntity entity, FluidData fluidData, BlockPos belowPos) {
        level.setBlockAndUpdate(belowPos, entity.getBlockState());
        FluidBlockEntity newEntity = getFluidEntity(level, belowPos);
        if (newEntity != null) {
            newEntity.setFluidData(fluidData);
        }
        level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
    }

    private static void mergeDown(Level level, BlockPos pos, FluidBlockEntity entity, FluidData fluidData, 
                                   BlockPos belowPos, FluidBlockEntity belowEntity, FluidData belowData) {
        int totalVolume = fluidData.volume() + belowData.volume();
        
        if (totalVolume <= FluidData.MAX_VOLUME) {
            belowEntity.setFluidData(new FluidData(fluidData.fluidType(), totalVolume));
            updateBlockVolume(level, belowPos, totalVolume);
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        } else {
            int transfer = FluidData.MAX_VOLUME - belowData.volume();
            belowEntity.setFluidData(belowData.addVolume(transfer));
            updateBlockVolume(level, belowPos, FluidData.MAX_VOLUME);
            entity.setFluidData(fluidData.removeVolume(transfer));
            updateBlockVolume(level, pos, fluidData.volume() - transfer);
        }
    }

    private static void spreadHorizontally(Level level, BlockPos pos, FluidBlockEntity entity, 
                                            FluidData fluidData, FluidType fluidType) {
        int volume = fluidData.volume();
        if (volume <= 1) return;

        List<Direction> directions = new ArrayList<>();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            directions.add(dir);
        }

        if (volume < 4) {
            int dirsToSpread = volume - 1;
            Collections.shuffle(directions, random);
            directions = directions.subList(0, Math.min(dirsToSpread, directions.size()));
        }

        int spreadCount = directions.size();
        if (spreadCount == 0) return;

        int volumePerDirection = 1;
        int totalSpread = spreadCount * volumePerDirection;
        
        if (totalSpread >= volume) {
            totalSpread = volume - 1;
            spreadCount = Math.min(spreadCount, totalSpread);
            directions = directions.subList(0, spreadCount);
        }

        int remainingVolume = volume;

        for (Direction dir : directions) {
            if (remainingVolume <= 1) break;
            BlockPos targetPos = pos.relative(dir);
            if (trySpreadTo(level, targetPos, fluidData, entity)) {
                remainingVolume--;
            }
        }

        if (remainingVolume <= 0) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        } else {
            entity.setFluidData(new FluidData(fluidData.fluidType(), remainingVolume));
            updateBlockVolume(level, pos, remainingVolume);
        }
    }

    private static boolean trySpreadTo(Level level, BlockPos targetPos, FluidData fluidData, FluidBlockEntity sourceEntity) {
        BlockState targetState = level.getBlockState(targetPos);
        
        if (!targetState.isAir()) {
            if (targetState.getBlock() instanceof FluidBlock) {
                FluidBlockEntity targetEntity = getFluidEntity(level, targetPos);
                if (targetEntity != null) {
                    FluidData targetData = targetEntity.getFluidData();
                    if (fluidData.canMergeWith(targetData) && fluidData.volume() > targetData.volume()) {
                        targetEntity.setFluidData(targetData.addVolume(1));
                        updateBlockVolume(level, targetPos, targetData.volume() + 1);
                        return true;
                    }
                }
            }
            return false;
        }

        BlockPos belowTarget = targetPos.below();
        BlockState belowTargetState = level.getBlockState(belowTarget);
        
        if (belowTargetState.isAir()) {
            level.setBlockAndUpdate(targetPos, sourceEntity.getBlockState());
            FluidBlockEntity newEntity = getFluidEntity(level, targetPos);
            if (newEntity != null) {
                newEntity.setFluidData(new FluidData(fluidData.fluidType(), 1));
                updateBlockVolume(level, targetPos, 1);
            }
            return true;
        }

        if (belowTargetState.getBlock() instanceof FluidBlock) {
            FluidBlockEntity belowEntity = getFluidEntity(level, belowTarget);
            if (belowEntity != null) {
                FluidData belowData = belowEntity.getFluidData();
                if (fluidData.canMergeWith(belowData)) {
                    belowEntity.setFluidData(belowData.addVolume(1));
                    updateBlockVolume(level, belowTarget, belowData.volume() + 1);
                    return true;
                }
            }
            return false;
        }

        if (belowTargetState.isSolid()) {
            level.setBlockAndUpdate(targetPos, sourceEntity.getBlockState());
            FluidBlockEntity newEntity = getFluidEntity(level, targetPos);
            if (newEntity != null) {
                newEntity.setFluidData(new FluidData(fluidData.fluidType(), 1));
                updateBlockVolume(level, targetPos, 1);
            }
            return true;
        }

        return false;
    }

    private static FluidBlockEntity getFluidEntity(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof FluidBlockEntity fluidEntity) {
            return fluidEntity;
        }
        return null;
    }

    private static void updateBlockVolume(Level level, BlockPos pos, int volume) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof FluidBlock && volume >= 1 && volume <= 16) {
            level.setBlock(pos, state.setValue(VOLUME, volume), 2);
        }
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int volume = state.getValue(VOLUME);
        float height = volume / 16.0f;
        return Shapes.box(0, 0, 0, 1, height, 1);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public PushReaction getPistonPushReaction(BlockState state) {
        return PushReaction.DESTROY;
    }

    @Override
    public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0f;
    }
}
