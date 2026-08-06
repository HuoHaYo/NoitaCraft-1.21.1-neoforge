package com.noitacraft.noiracraftmod.client;

import com.noitacraft.noiracraftmod.entity.SpellProjectileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.joml.Vector3f;

import java.util.Map;

/**
 * Renderer for spell projectile entities.
 * Renders a 3D cube model with dynamic textures based on spell type.
 */
public class SpellProjectileRenderer extends EntityRenderer<SpellProjectileEntity> {

    private static final ResourceLocation DEFAULT_TEXTURE =
        ResourceLocation.parse("noitacraft:textures/entity/spell_projectile.png");

    private static final Map<String, ResourceLocation> SPELL_TEXTURES = Map.of(
        "light_bullet", ResourceLocation.parse("noitacraft:textures/entity/projectiles/light_bullet.png"),
        "spark_bolt", ResourceLocation.parse("noitacraft:textures/entity/spell_projectile.png")
    );

    public SpellProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(SpellProjectileEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {

        // Static projectiles are anchored and convey their visuals through
        // particles emitted by their behaviour, so no cube is drawn.
        if (entity.isStaticProjectile()) {
            return;
        }

        poseStack.pushPose();

        // Center the cube (entity position is at its feet)
        poseStack.translate(0, 0.125, 0);

        // Scale to appropriate projectile size (2x2x2 cube scaled down)
        poseStack.scale(0.25f, 0.25f, 0.25f);

        // Get the vertex consumer for textured rendering
        ResourceLocation texture = getTextureLocation(entity);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture));

        // Extract tint color from projectile (for material spells)
        int tintColor = entity.getTintColor();
        int r = (tintColor >> 16) & 0xFF;
        int g = (tintColor >> 8) & 0xFF;
        int b = tintColor & 0xFF;

        // Render the cube with dynamic coloring
        renderCube(poseStack, consumer, packedLight, r, g, b);

        poseStack.popPose();

        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    /**
     * Renders a 2x2x2 cube centered at origin.
     * Based on Blockbench model: cube from (-1, -2, -1) to (1, 0, 1)
     */
    private void renderCube(PoseStack poseStack, VertexConsumer consumer, int packedLight,
                             int r, int g, int b) {
        var pose = poseStack.last().pose();

        // Cube dimensions: 2x2x2, centered at origin
        float min = -1.0f;
        float max = 1.0f;

        // Front face (Z+)
        addQuad(consumer, pose,
            min, min, max,  max, min, max,  max, max, max,  min, max, max,
            0.0f, 0.5f, 0.5f, 0.5f, 0.5f, 0.0f, 0.0f, 0.0f,
            new Vector3f(0, 0, 1), packedLight, r, g, b);

        // Back face (Z-)
        addQuad(consumer, pose,
            max, min, min,  min, min, min,  min, max, min,  max, max, min,
            0.0f, 0.5f, 0.5f, 0.5f, 0.5f, 0.0f, 0.0f, 0.0f,
            new Vector3f(0, 0, -1), packedLight, r, g, b);

        // Right face (X+)
        addQuad(consumer, pose,
            max, min, max,  max, min, min,  max, max, min,  max, max, max,
            0.0f, 0.5f, 0.5f, 0.5f, 0.5f, 0.0f, 0.0f, 0.0f,
            new Vector3f(1, 0, 0), packedLight, r, g, b);

        // Left face (X-)
        addQuad(consumer, pose,
            min, min, min,  min, min, max,  min, max, max,  min, max, min,
            0.0f, 0.5f, 0.5f, 0.5f, 0.5f, 0.0f, 0.0f, 0.0f,
            new Vector3f(-1, 0, 0), packedLight, r, g, b);

        // Top face (Y+)
        addQuad(consumer, pose,
            min, max, max,  max, max, max,  max, max, min,  min, max, min,
            0.0f, 0.5f, 0.5f, 0.5f, 0.5f, 0.0f, 0.0f, 0.0f,
            new Vector3f(0, 1, 0), packedLight, r, g, b);

        // Bottom face (Y-)
        addQuad(consumer, pose,
            min, min, min,  max, min, min,  max, min, max,  min, min, max,
            0.0f, 0.5f, 0.5f, 0.5f, 0.5f, 0.0f, 0.0f, 0.0f,
            new Vector3f(0, -1, 0), packedLight, r, g, b);
    }

    private void addQuad(VertexConsumer consumer, org.joml.Matrix4f pose,
                         float x1, float y1, float z1,
                         float x2, float y2, float z2,
                         float x3, float y3, float z3,
                         float x4, float y4, float z4,
                         float u1, float v1, float u2, float v2,
                         float u3, float v3, float u4, float v4,
                         Vector3f normal, int packedLight,
                         int r, int g, int b) {
        consumer.addVertex(pose, x1, y1, z1).setColor(r, g, b, 255).setUv(u1, v1).setOverlay(0).setLight(packedLight).setNormal(normal.x(), normal.y(), normal.z());
        consumer.addVertex(pose, x2, y2, z2).setColor(r, g, b, 255).setUv(u2, v2).setOverlay(0).setLight(packedLight).setNormal(normal.x(), normal.y(), normal.z());
        consumer.addVertex(pose, x3, y3, z3).setColor(r, g, b, 255).setUv(u3, v3).setOverlay(0).setLight(packedLight).setNormal(normal.x(), normal.y(), normal.z());
        consumer.addVertex(pose, x4, y4, z4).setColor(r, g, b, 255).setUv(u4, v4).setOverlay(0).setLight(packedLight).setNormal(normal.x(), normal.y(), normal.z());
    }

    @Override
    public ResourceLocation getTextureLocation(SpellProjectileEntity entity) {
        String spellId = entity.getSpellId();
        return SPELL_TEXTURES.getOrDefault(spellId, DEFAULT_TEXTURE);
    }
}