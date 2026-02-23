package com.noitacraft.noiracraftmod.fluid;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class FluidBlockEntityRenderer implements BlockEntityRenderer<FluidBlockEntity> {

    private static final ResourceLocation WATER_STILL = ResourceLocation.withDefaultNamespace("block/water_still");
    private static final ResourceLocation LAVA_STILL = ResourceLocation.withDefaultNamespace("block/lava_still");

    public FluidBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(FluidBlockEntity entity, float partialTick, PoseStack poseStack, 
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        FluidData fluidData = entity.getFluidData();
        if (fluidData == null || fluidData.isEmpty()) return;
        
        FluidType fluidType = entity.getFluidType();
        if (fluidType == null) return;
        
        Level level = entity.getLevel();
        if (level == null) return;
        
        BlockPos pos = entity.getBlockPos();
        BlockState state = entity.getBlockState();
        int volume = state.getValue(FluidBlock.VOLUME);
        
        BlockPos abovePos = pos.above();
        BlockState aboveState = level.getBlockState(abovePos);
        if (aboveState.getBlock() instanceof FluidBlock) {
            return;
        }
        
        float height = volume / 16.0f;
        
        boolean isThin = fluidType.isThin();
        ResourceLocation textureLoc = isThin ? WATER_STILL : LAVA_STILL;
        int color = fluidType.color();
        
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(textureLoc);
        
        RenderType renderType = isThin ? RenderType.translucent() : RenderType.solid();
        VertexConsumer consumer = bufferSource.getBuffer(renderType);
        
        poseStack.pushPose();
        
        PoseStack.Pose pose = poseStack.last();
        
        float minX = 0, minY = 0, minZ = 0;
        float maxX = 1, maxY = height, maxZ = 1;
        
        float u1 = sprite.getU0();
        float u2 = sprite.getU1();
        float v1 = sprite.getV0();
        float v2 = sprite.getV1();
        
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = isThin ? 180 : 255;
        
        addVertex(consumer, pose, minX, minY, minZ, r, g, b, a, packedLight, u1, v2, 0, -1, 0);
        addVertex(consumer, pose, maxX, minY, minZ, r, g, b, a, packedLight, u2, v2, 0, -1, 0);
        addVertex(consumer, pose, maxX, minY, maxZ, r, g, b, a, packedLight, u2, v1, 0, -1, 0);
        addVertex(consumer, pose, minX, minY, maxZ, r, g, b, a, packedLight, u1, v1, 0, -1, 0);
        
        addVertex(consumer, pose, minX, maxY, minZ, r, g, b, a, packedLight, u1, v1, 0, 1, 0);
        addVertex(consumer, pose, minX, maxY, maxZ, r, g, b, a, packedLight, u1, v2, 0, 1, 0);
        addVertex(consumer, pose, maxX, maxY, maxZ, r, g, b, a, packedLight, u2, v2, 0, 1, 0);
        addVertex(consumer, pose, maxX, maxY, minZ, r, g, b, a, packedLight, u2, v1, 0, 1, 0);
        
        addVertex(consumer, pose, minX, minY, maxZ, r, g, b, a, packedLight, u1, v2, 0, 0, 1);
        addVertex(consumer, pose, maxX, minY, maxZ, r, g, b, a, packedLight, u2, v2, 0, 0, 1);
        addVertex(consumer, pose, maxX, maxY, maxZ, r, g, b, a, packedLight, u2, v1, 0, 0, 1);
        addVertex(consumer, pose, minX, maxY, maxZ, r, g, b, a, packedLight, u1, v1, 0, 0, 1);
        
        addVertex(consumer, pose, minX, minY, minZ, r, g, b, a, packedLight, u1, v1, 0, 0, -1);
        addVertex(consumer, pose, minX, maxY, minZ, r, g, b, a, packedLight, u1, v2, 0, 0, -1);
        addVertex(consumer, pose, maxX, maxY, minZ, r, g, b, a, packedLight, u2, v2, 0, 0, -1);
        addVertex(consumer, pose, maxX, minY, minZ, r, g, b, a, packedLight, u2, v1, 0, 0, -1);
        
        addVertex(consumer, pose, minX, minY, minZ, r, g, b, a, packedLight, u1, v1, -1, 0, 0);
        addVertex(consumer, pose, minX, minY, maxZ, r, g, b, a, packedLight, u1, v2, -1, 0, 0);
        addVertex(consumer, pose, minX, maxY, maxZ, r, g, b, a, packedLight, u2, v2, -1, 0, 0);
        addVertex(consumer, pose, minX, maxY, minZ, r, g, b, a, packedLight, u2, v1, -1, 0, 0);
        
        addVertex(consumer, pose, maxX, minY, minZ, r, g, b, a, packedLight, u1, v1, 1, 0, 0);
        addVertex(consumer, pose, maxX, maxY, minZ, r, g, b, a, packedLight, u1, v2, 1, 0, 0);
        addVertex(consumer, pose, maxX, maxY, maxZ, r, g, b, a, packedLight, u2, v2, 1, 0, 0);
        addVertex(consumer, pose, maxX, minY, maxZ, r, g, b, a, packedLight, u2, v1, 1, 0, 0);
        
        poseStack.popPose();
    }
    
    private void addVertex(VertexConsumer consumer, PoseStack.Pose pose, 
                           float x, float y, float z, int r, int g, int b, int a, 
                           int packedLight, float u, float v, float nx, float ny, float nz) {
        consumer.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(0)
                .setLight(packedLight)
                .setNormal(pose, nx, ny, nz);
    }
}
