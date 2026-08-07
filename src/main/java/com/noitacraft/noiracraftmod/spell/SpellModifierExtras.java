package com.noitacraft.noiracraftmod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Data-driven effects for projectile modifiers which cannot be expressed through
 * the numeric fields in {@link SpellExecutionData}.
 *
 * <p>Each field is parsed from the spell JSON by {@link SpellDefinition} and
 * carried into {@link SpellModifierData} at modifier-application time. The entity
 * layer ({@code SpellProjectileEntity}) consumes these during tick / on-hit.</p>
 *
 * <p>Documented interpretation of string fields: {@code trail} names a material
 * emitted behind the projectile ("water", "blood", "oil", "acid", "poison",
 * "gunpowder", "fire", "rainbow", "spark"); {@code pathType} selects a flight-path
 * behaviour ("sine", "orbit", "spiral", "pingpong", "avoiding"); {@code hitEffect}
 * selects an on-hit side effect ("explosion", "lightning", "fire", "poison",
 * "freeze", "polymorph", "berserk", "charm", "blindness", "petrify", "knockback");
 * {@code homingType} refines homing ("short", "full", "rotate", "area", "shooter",
 * "projectile").</p>
 */
public record SpellModifierExtras(
    String trail,
    int bounceCount,
    String pathType,
    int color,
    boolean piercing,
    boolean penetrating,
    String hitEffect,
    int lifetimeDelta,
    float gravityModifier,
    float knockback,
    String homingType
) {
    public static final SpellModifierExtras DEFAULT = new SpellModifierExtras(
        "", 0, "", 0xFFFFFFFF, false, false, "", 0, 1.0f, 0.0f, "");

    public static Codec<SpellModifierExtras> codec() {
        return CodecHolder.CODEC;
    }

    public static StreamCodec<ByteBuf, SpellModifierExtras> streamCodec() {
        return CodecHolder.STREAM_CODEC;
    }

    /** Keep DFU codec initialization lazy so the data model is unit-testable. */
    private static final class CodecHolder {
        private static final Codec<SpellModifierExtras> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                Codec.STRING.optionalFieldOf("trail", "").forGetter(SpellModifierExtras::trail),
                Codec.INT.optionalFieldOf("bounce_count", 0).forGetter(SpellModifierExtras::bounceCount),
                Codec.STRING.optionalFieldOf("path_type", "").forGetter(SpellModifierExtras::pathType),
                Codec.INT.optionalFieldOf("color", 0xFFFFFFFF).forGetter(SpellModifierExtras::color),
                Codec.BOOL.optionalFieldOf("piercing", false).forGetter(SpellModifierExtras::piercing),
                Codec.BOOL.optionalFieldOf("penetrating", false).forGetter(SpellModifierExtras::penetrating),
                Codec.STRING.optionalFieldOf("hit_effect", "").forGetter(SpellModifierExtras::hitEffect),
                Codec.INT.optionalFieldOf("lifetime_delta", 0).forGetter(SpellModifierExtras::lifetimeDelta),
                Codec.FLOAT.optionalFieldOf("gravity_modifier", 1.0f).forGetter(SpellModifierExtras::gravityModifier),
                Codec.FLOAT.optionalFieldOf("knockback", 0.0f).forGetter(SpellModifierExtras::knockback),
                Codec.STRING.optionalFieldOf("homing_type", "").forGetter(SpellModifierExtras::homingType)
            ).apply(instance, SpellModifierExtras::new)
        );

        private static final StreamCodec<ByteBuf, SpellModifierExtras> STREAM_CODEC = StreamCodec.of(
            (buf, data) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, data.trail);
                buf.writeInt(data.bounceCount);
                ByteBufCodecs.STRING_UTF8.encode(buf, data.pathType);
                buf.writeInt(data.color);
                buf.writeBoolean(data.piercing);
                buf.writeBoolean(data.penetrating);
                ByteBufCodecs.STRING_UTF8.encode(buf, data.hitEffect);
                buf.writeInt(data.lifetimeDelta);
                buf.writeFloat(data.gravityModifier);
                buf.writeFloat(data.knockback);
                ByteBufCodecs.STRING_UTF8.encode(buf, data.homingType);
            },
            buf -> new SpellModifierExtras(
                ByteBufCodecs.STRING_UTF8.decode(buf),
                buf.readInt(),
                ByteBufCodecs.STRING_UTF8.decode(buf),
                buf.readInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                ByteBufCodecs.STRING_UTF8.decode(buf),
                buf.readInt(),
                buf.readFloat(),
                buf.readFloat(),
                ByteBufCodecs.STRING_UTF8.decode(buf)
            )
        );
    }

    public SpellModifierExtras {
        trail = trail == null ? "" : trail;
        pathType = pathType == null ? "" : pathType;
        hitEffect = hitEffect == null ? "" : hitEffect;
        homingType = homingType == null ? "" : homingType;
        bounceCount = Math.max(0, bounceCount);
        color = color == 0 ? 0xFFFFFFFF : color;
        lifetimeDelta = Math.max(-2000, Math.min(2000, lifetimeDelta));
        gravityModifier = Math.max(0.0f, gravityModifier);
        knockback = Math.max(0.0f, knockback);
    }

    public boolean hasAny() {
        return !trail.isEmpty() || bounceCount > 0 || !pathType.isEmpty()
            || color != 0xFFFFFFFF || piercing || penetrating || !hitEffect.isEmpty()
            || lifetimeDelta != 0 || gravityModifier != 1.0f || knockback != 0.0f
            || !homingType.isEmpty();
    }
}
