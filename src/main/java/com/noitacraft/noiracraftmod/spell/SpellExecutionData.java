package com.noitacraft.noiracraftmod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * Data-driven execution details which do not belong to a spell's common card stats.
 *
 * <p>This record deliberately gives previously overloaded values distinct names:
 * multicast shape, built-in trigger count, and projectile count are no longer all
 * encoded through {@link SpellData#spellCount()} or {@link SpellData#triggerCount()}.
 * Keeping these details in one nested record also leaves {@code SpellData}'s codec
 * within Mojang's sixteen-field RecordCodecBuilder limit.</p>
 */
public record SpellExecutionData(
    ShapeType shape,
    TriggerType triggerType,
    int triggerCount,
    int projectileCount,
    float manaCostModifier,
    float damageMultiplier,
    float speedMultiplier,
    float projectileCountMultiplier,
    int modifierApplications,
    float explosionRadius,
    boolean light,
    float homingStrength,
    float criticalChance,
    int timerDelayTicks,
    int lifetimeTicks,
    SpellModifierExtras extras
) {
    public static final SpellExecutionData DEFAULT = new SpellExecutionData(
        ShapeType.NONE, TriggerType.NONE, 0, 1,
        0.0f, 1.0f, 1.0f, 1.0f, 1,
        0.0f, false, 0.0f, 0.0f, 60, 100,
        SpellModifierExtras.DEFAULT
    );

    public static Codec<SpellExecutionData> codec() {
        return CodecHolder.CODEC;
    }

    public static StreamCodec<ByteBuf, SpellExecutionData> streamCodec() {
        return CodecHolder.STREAM_CODEC;
    }

    /** Keep Minecraft/DFU codec initialization lazy so the data model is unit-testable. */
    private static final class CodecHolder {
        private static final Codec<SpellExecutionData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
            Codec.STRING.xmap(ShapeType::valueOf, ShapeType::name)
                .optionalFieldOf("shape", ShapeType.NONE).forGetter(SpellExecutionData::shape),
            Codec.STRING.xmap(TriggerType::valueOf, TriggerType::name)
                .optionalFieldOf("triggerType", TriggerType.NONE).forGetter(SpellExecutionData::triggerType),
            Codec.INT.optionalFieldOf("triggerCount", 0).forGetter(SpellExecutionData::triggerCount),
            Codec.INT.optionalFieldOf("projectileCount", 1).forGetter(SpellExecutionData::projectileCount),
            Codec.FLOAT.optionalFieldOf("manaCostModifier", 0.0f).forGetter(SpellExecutionData::manaCostModifier),
            Codec.FLOAT.optionalFieldOf("damageMultiplier", 1.0f).forGetter(SpellExecutionData::damageMultiplier),
            Codec.FLOAT.optionalFieldOf("speedMultiplier", 1.0f).forGetter(SpellExecutionData::speedMultiplier),
            Codec.FLOAT.optionalFieldOf("projectileCountMultiplier", 1.0f).forGetter(SpellExecutionData::projectileCountMultiplier),
            Codec.INT.optionalFieldOf("modifierApplications", 1).forGetter(SpellExecutionData::modifierApplications),
            Codec.FLOAT.optionalFieldOf("explosionRadius", 0.0f).forGetter(SpellExecutionData::explosionRadius),
            Codec.BOOL.optionalFieldOf("light", false).forGetter(SpellExecutionData::light),
            Codec.FLOAT.optionalFieldOf("homingStrength", 0.0f).forGetter(SpellExecutionData::homingStrength),
            Codec.FLOAT.optionalFieldOf("criticalChance", 0.0f).forGetter(SpellExecutionData::criticalChance),
            Codec.INT.optionalFieldOf("timerDelayTicks", 60).forGetter(SpellExecutionData::timerDelayTicks),
            Codec.INT.optionalFieldOf("lifetimeTicks", 100).forGetter(SpellExecutionData::lifetimeTicks),
            SpellModifierExtras.codec().optionalFieldOf("modifierExtras", SpellModifierExtras.DEFAULT)
                .forGetter(SpellExecutionData::extras)
            ).apply(instance, SpellExecutionData::new)
        );

        private static final StreamCodec<ByteBuf, SpellExecutionData> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
            buf.writeInt(data.shape.ordinal());
            buf.writeInt(data.triggerType.ordinal());
            buf.writeInt(data.triggerCount);
            buf.writeInt(data.projectileCount);
            buf.writeFloat(data.manaCostModifier);
            buf.writeFloat(data.damageMultiplier);
            buf.writeFloat(data.speedMultiplier);
            buf.writeFloat(data.projectileCountMultiplier);
            buf.writeInt(data.modifierApplications);
            buf.writeFloat(data.explosionRadius);
            buf.writeBoolean(data.light);
            buf.writeFloat(data.homingStrength);
            buf.writeFloat(data.criticalChance);
            buf.writeInt(data.timerDelayTicks);
            buf.writeInt(data.lifetimeTicks);
            SpellModifierExtras.streamCodec().encode(buf, data.extras);
            },
            buf -> new SpellExecutionData(
            enumValue(ShapeType.values(), buf.readInt(), ShapeType.NONE),
            enumValue(TriggerType.values(), buf.readInt(), TriggerType.NONE),
            buf.readInt(),
            buf.readInt(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readInt(),
            buf.readFloat(),
            buf.readBoolean(),
            buf.readFloat(),
            buf.readFloat(),
            buf.readInt(),
            buf.readInt(),
            SpellModifierExtras.streamCodec().decode(buf)
            )
        );
    }

    public SpellExecutionData {
        shape = shape == null ? ShapeType.NONE : shape;
        triggerType = triggerType == null ? TriggerType.NONE : triggerType;
        triggerCount = Math.max(0, triggerCount);
        projectileCount = Math.max(1, projectileCount);
        damageMultiplier = Math.max(0.0f, damageMultiplier);
        speedMultiplier = Math.max(0.0f, speedMultiplier);
        projectileCountMultiplier = Math.max(0.0f, projectileCountMultiplier);
        modifierApplications = Math.max(1, modifierApplications);
        explosionRadius = Math.max(0.0f, explosionRadius);
        homingStrength = Math.max(0.0f, homingStrength);
        criticalChance = Math.max(0.0f, Math.min(1.0f, criticalChance));
        timerDelayTicks = Math.max(1, timerDelayTicks);
        lifetimeTicks = Math.max(1, lifetimeTicks);
        extras = extras == null ? SpellModifierExtras.DEFAULT : extras;
    }

    public boolean hasTrigger() {
        return triggerType != TriggerType.NONE && triggerCount > 0;
    }

    public SpellExecutionData withShape(ShapeType newShape) {
        return new SpellExecutionData(newShape, triggerType, triggerCount, projectileCount,
            manaCostModifier, damageMultiplier, speedMultiplier, projectileCountMultiplier,
            modifierApplications, explosionRadius, light, homingStrength, criticalChance,
            timerDelayTicks, lifetimeTicks, extras);
    }

    public SpellExecutionData withTrigger(TriggerType newType, int newCount) {
        return new SpellExecutionData(shape, newType, newCount, projectileCount,
            manaCostModifier, damageMultiplier, speedMultiplier, projectileCountMultiplier,
            modifierApplications, explosionRadius, light, homingStrength, criticalChance,
            timerDelayTicks, lifetimeTicks, extras);
    }

    public SpellExecutionData withProjectileCount(int newCount) {
        return new SpellExecutionData(shape, triggerType, triggerCount, newCount,
            manaCostModifier, damageMultiplier, speedMultiplier, projectileCountMultiplier,
            modifierApplications, explosionRadius, light, homingStrength, criticalChance,
            timerDelayTicks, lifetimeTicks, extras);
    }

    private static <T> T enumValue(T[] values, int ordinal, T fallback) {
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : fallback;
    }
}
