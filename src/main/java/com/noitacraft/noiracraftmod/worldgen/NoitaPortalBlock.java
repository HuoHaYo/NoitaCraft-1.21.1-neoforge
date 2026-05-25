package com.noitacraft.noiracraftmod.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

/**
 * Portal block that teleports entities between the Overworld and noita_world.
 * Spawned when the Giant Egg is broken.
 * Teleports back to the Overworld when used in noita_world.
 */
public class NoitaPortalBlock extends Block {

    public static final ResourceKey<Level> NOITA_WORLD =
            ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
                    ResourceLocation.fromNamespaceAndPath("noitacraft", "noita_world"));

    public NoitaPortalBlock() {
        super(BlockBehaviour.Properties.of()
                .strength(-1.0F, 3600000.0F)
                .noLootTable()
                .noCollission()
                .noOcclusion()
                .lightLevel(state -> 11)
                .pushReaction(PushReaction.BLOCK));
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide) return;
        if (!(entity instanceof ServerPlayer player)) return;
        if (!entity.isOnPortalCooldown()) {
            entity.setPortalCooldown();

            ServerLevel destination;
            BlockPos targetPos;

            if (level.dimension() == NOITA_WORLD) {
                // Return to Overworld at 1:1 coordinates
                destination = level.getServer().getLevel(Level.OVERWORLD);
                targetPos = pos;
            } else {
                // Go to noita_world at 1:1 coordinates
                destination = level.getServer().getLevel(NOITA_WORLD);
                targetPos = pos;
            }

            if (destination != null) {
                // Place a return portal in the destination
                BlockPos safePos = findSafePos(destination, targetPos);
                destination.setBlock(safePos, this.defaultBlockState(), Block.UPDATE_ALL);
                player.teleportTo(destination,
                        safePos.getX() + 0.5,
                        safePos.getY() + 0.5,
                        safePos.getZ() + 0.5,
                        player.getYRot(), player.getXRot());
            }
        }
    }

    private BlockPos findSafePos(ServerLevel level, BlockPos original) {
        // Try the original position first, then search upward
        for (int y = original.getY(); y < level.getMaxBuildHeight() - 2; y++) {
            BlockPos check = new BlockPos(original.getX(), y, original.getZ());
            if (level.getBlockState(check).isAir()
                    && level.getBlockState(check.above()).isAir()) {
                return check;
            }
        }
        return original;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        // Portal swirl particles
        for (int i = 0; i < 3; i++) {
            double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.6;
            double y = pos.getY() + 1.0 + random.nextDouble() * 0.5;
            double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.6;
            level.addParticle(ParticleTypes.PORTAL, x, y, z,
                    (random.nextDouble() - 0.5) * 0.3,
                    random.nextDouble() * 0.2,
                    (random.nextDouble() - 0.5) * 0.3);
        }
    }
}
