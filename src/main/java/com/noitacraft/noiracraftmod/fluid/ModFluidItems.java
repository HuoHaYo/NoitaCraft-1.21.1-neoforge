package com.noitacraft.noiracraftmod.fluid;

import java.util.function.Supplier;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModFluidItems {
    public static final DeferredRegister.Items FLUID_ITEMS = DeferredRegister.createItems(NoitaCraft.MODID);

    public static final DeferredItem<FluidBucketItem> THIN_LIQUID_BUCKET = FLUID_ITEMS.register("thin_liquid_bucket",
            () -> new FluidBucketItem(FluidType.THIN_LIQUID, new Item.Properties().stacksTo(16)));

    public static final DeferredItem<FluidBucketItem> THICK_LIQUID_BUCKET = FLUID_ITEMS.register("thick_liquid_bucket",
            () -> new FluidBucketItem(FluidType.THICK_LIQUID, new Item.Properties().stacksTo(16)));

    public static final DeferredItem<FluidBottleItem> THIN_LIQUID_BOTTLE = FLUID_ITEMS.register("thin_liquid_bottle",
            () -> new FluidBottleItem(FluidType.THIN_LIQUID, new Item.Properties().stacksTo(16)));

    public static final DeferredItem<FluidBottleItem> THICK_LIQUID_BOTTLE = FLUID_ITEMS.register("thick_liquid_bottle",
            () -> new FluidBottleItem(FluidType.THICK_LIQUID, new Item.Properties().stacksTo(16)));

    public static class FluidBucketItem extends Item {
        private final FluidType fluidType;

        public FluidBucketItem(FluidType fluidType, Properties properties) {
            super(properties);
            this.fluidType = fluidType;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            Direction direction = context.getClickedFace();
            BlockPos placePos = pos.relative(direction);
            Player player = context.getPlayer();
            InteractionHand hand = context.getHand();

            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }

            BlockState targetState = level.getBlockState(placePos);
            if (!targetState.isAir() && !targetState.canBeReplaced()) {
                return InteractionResult.FAIL;
            }

            placeFluid(level, placePos, fluidType, FluidData.BUCKET_VOLUME);

            if (player != null && !player.isCreative()) {
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            }

            level.playSound(null, placePos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0f, 1.0f);

            return InteractionResult.CONSUME;
        }
    }

    public static class FluidBottleItem extends Item {
        private final FluidType fluidType;

        public FluidBottleItem(FluidType fluidType, Properties properties) {
            super(properties);
            this.fluidType = fluidType;
        }

        @Override
        public InteractionResult useOn(UseOnContext context) {
            Level level = context.getLevel();
            BlockPos pos = context.getClickedPos();
            Direction direction = context.getClickedFace();
            BlockPos placePos = pos.relative(direction);
            Player player = context.getPlayer();
            InteractionHand hand = context.getHand();

            if (level.isClientSide) {
                return InteractionResult.SUCCESS;
            }

            BlockState targetState = level.getBlockState(placePos);
            if (!targetState.isAir() && !targetState.canBeReplaced()) {
                return InteractionResult.FAIL;
            }

            placeFluid(level, placePos, fluidType, FluidData.BOTTLE_VOLUME);

            if (player != null && !player.isCreative()) {
                player.setItemInHand(hand, new ItemStack(Items.GLASS_BOTTLE));
            }

            level.playSound(null, placePos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 1.0f, 1.0f);

            return InteractionResult.CONSUME;
        }
    }

    private static void placeFluid(Level level, BlockPos pos, FluidType fluidType, int volume) {
        level.setBlockAndUpdate(pos, ModFluidBlocks.FLUID_BLOCK.get().defaultBlockState());
        if (level.getBlockEntity(pos) instanceof FluidBlockEntity entity) {
            entity.setFluidData(new FluidData(fluidType.id(), volume));
            entity.setFluidType(fluidType);
            level.setBlock(pos, entity.getBlockState().setValue(FluidBlock.VOLUME, volume), 2);
        }
    }
}
