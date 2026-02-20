package com.noitacraft.noiracraftmod.client;

import com.noitacraft.noiracraftmod.entity.SpellProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

public class SpellProjectileRenderer extends EntityRenderer<SpellProjectileEntity> {
    private static final ResourceLocation TEXTURE = ResourceLocation.parse("noitacraft:textures/entity/spell_projectile.png");

    public SpellProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SpellProjectileEntity entity, float entityYaw, float partialTick, PoseStack poseStack, 
                       MultiBufferSource bufferSource, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SpellProjectileEntity entity) {
        return TEXTURE;
    }
}
