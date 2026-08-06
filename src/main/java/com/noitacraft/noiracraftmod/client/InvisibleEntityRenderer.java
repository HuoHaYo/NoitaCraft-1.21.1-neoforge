package com.noitacraft.noiracraftmod.client;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * Renders nothing. Used for entities whose visuals are conveyed entirely through
 * particles (swarm minions, electric charges, falling hazards).
 */
public class InvisibleEntityRenderer<T extends Entity> extends EntityRenderer<T> {

    private static final ResourceLocation EMPTY_TEXTURE =
        ResourceLocation.parse("noitacraft:textures/entity/spell_projectile.png");

    public InvisibleEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        // Intentionally empty — the entity is only visible through particles.
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return EMPTY_TEXTURE;
    }
}
