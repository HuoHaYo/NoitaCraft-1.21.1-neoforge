package com.noitacraft.noiracraftmod.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Common card data kept within RecordCodecBuilder's sixteen-field limit.
 * Explicit execution semantics are grouped in {@link SpellExecutionData}.
 */
public record SpellData(
    String id,
    SpellType type,
    int manaCost,
    int castDelay,
    int rechargeTime,
    int uses,
    int maxUses,
    float spread,
    int spellCount,
    boolean isUnlimited,
    // Combined flags into one field: bits 0=isTriggered, 1=isExhaustive, 2=isAlwaysCast
    int flags,
    // Trigger and shape info combined
    int triggerCount,      // Also used for shape ordinal when type is MULTICAST
    float damage,
    float speed,
    // Localisation key for the spell's in-game description (e.g. "$actiondesc_spark_bolt")
    String description,
    // Explicit execution semantics and data-driven projectile/modifier effects
    SpellExecutionData execution
) {
    // Flag bit positions
    public static final int FLAG_TRIGGERED = 1;
    public static final int FLAG_EXHAUSTIVE = 2;
    public static final int FLAG_ALWAYS_CAST = 4;

    public static final Codec<SpellData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.STRING.fieldOf("id").forGetter(SpellData::id),
            Codec.STRING.xmap(SpellType::valueOf, SpellType::name).fieldOf("type").forGetter(SpellData::type),
            Codec.INT.fieldOf("manaCost").forGetter(SpellData::manaCost),
            Codec.INT.fieldOf("castDelay").forGetter(SpellData::castDelay),
            Codec.INT.fieldOf("rechargeTime").forGetter(SpellData::rechargeTime),
            Codec.INT.fieldOf("uses").forGetter(SpellData::uses),
            Codec.INT.fieldOf("maxUses").forGetter(SpellData::maxUses),
            Codec.FLOAT.fieldOf("spread").forGetter(SpellData::spread),
            Codec.INT.fieldOf("spellCount").forGetter(SpellData::spellCount),
            Codec.BOOL.fieldOf("isUnlimited").forGetter(SpellData::isUnlimited),
            Codec.INT.fieldOf("flags").forGetter(SpellData::flags),
            Codec.INT.fieldOf("triggerCount").forGetter(SpellData::triggerCount),
            Codec.FLOAT.fieldOf("damage").forGetter(SpellData::damage),
            Codec.FLOAT.fieldOf("speed").forGetter(SpellData::speed),
            Codec.STRING.optionalFieldOf("description", "").forGetter(SpellData::description),
            SpellExecutionData.codec().optionalFieldOf("execution", SpellExecutionData.DEFAULT)
                .forGetter(SpellData::execution)
        ).apply(instance, SpellData::new)
    );

    public static final StreamCodec<ByteBuf, SpellData> STREAM_CODEC = StreamCodec.of(
        (buf, data) -> {
            ByteBufCodecs.STRING_UTF8.encode(buf, data.id);
            buf.writeInt(data.type.ordinal());
            buf.writeInt(data.manaCost);
            buf.writeInt(data.castDelay);
            buf.writeInt(data.rechargeTime);
            buf.writeInt(data.uses);
            buf.writeInt(data.maxUses);
            buf.writeFloat(data.spread);
            buf.writeInt(data.spellCount);
            buf.writeBoolean(data.isUnlimited);
            buf.writeInt(data.flags);
            buf.writeInt(data.triggerCount);
            buf.writeFloat(data.damage);
            buf.writeFloat(data.speed);
            ByteBufCodecs.STRING_UTF8.encode(buf, data.description);
            SpellExecutionData.streamCodec().encode(buf, data.execution);
        },
        buf -> new SpellData(
            ByteBufCodecs.STRING_UTF8.decode(buf),
            SpellType.values()[buf.readInt()],
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readFloat(),
            buf.readInt(),
            buf.readBoolean(),
            buf.readInt(),
            buf.readInt(),
            buf.readFloat(),
            buf.readFloat(),
            ByteBufCodecs.STRING_UTF8.decode(buf),
            SpellExecutionData.streamCodec().decode(buf)
        )
    );

    public SpellData {
        execution = execution == null ? SpellExecutionData.DEFAULT : execution;
        description = description == null ? "" : description;
    }

    // Convenience getters for flags
    public boolean isTriggered() { return (flags & FLAG_TRIGGERED) != 0 || execution.hasTrigger(); }
    public boolean isExhaustive() { return (flags & FLAG_EXHAUSTIVE) != 0; }
    public boolean isAlwaysCast() { return (flags & FLAG_ALWAYS_CAST) != 0; }

    // Shape type from triggerCount (used for MULTICAST)
    public ShapeType shapeType() {
        if (execution.shape() != ShapeType.NONE) {
            return execution.shape();
        }
        if (triggerCount >= 0 && triggerCount < ShapeType.values().length) {
            return ShapeType.values()[triggerCount];
        }
        return ShapeType.NONE;
    }

    public SpellData withUses(int newUses) {
        return new SpellData(id, type, manaCost, castDelay, rechargeTime, newUses, maxUses, spread,
            spellCount, isUnlimited, flags, triggerCount, damage, speed, description, execution);
    }

    public SpellData withMaxUses(int newMaxUses) {
        return new SpellData(id, type, manaCost, castDelay, rechargeTime, uses, newMaxUses, spread,
            spellCount, isUnlimited, flags, triggerCount, damage, speed, description, execution);
    }

    /** Trigger type carried by this projectile, without overloading multicast shape data. */
    public com.noitacraft.noiracraftmod.spell.other.TriggerType builtinTriggerType() {
        if (execution.hasTrigger()) {
            return execution.triggerType();
        }
        return (flags & FLAG_TRIGGERED) != 0
            ? com.noitacraft.noiracraftmod.spell.other.TriggerType.HIT
            : com.noitacraft.noiracraftmod.spell.other.TriggerType.NONE;
    }

    public int builtinTriggerCount() {
        if (execution.hasTrigger()) {
            return execution.triggerCount();
        }
        return (flags & FLAG_TRIGGERED) != 0 ? Math.max(0, triggerCount) : 0;
    }

    /** Number of physical projectiles produced by one projectile card. */
    public int projectileCount() {
        return Math.max(1, execution.projectileCount());
    }

    public boolean hasUses() {
        return isUnlimited || uses > 0;
    }

    public SpellData consumeUse() {
        if (isUnlimited) return this;
        return withUses(Math.max(0, uses - 1));
    }

    public static Builder builder(String id, SpellType type) {
        return new Builder(id, type);
    }

    public static class Builder {
        private final String id;
        private final SpellType type;
        private int manaCost = 10;
        private int castDelay = 0;
        private int rechargeTime = 0;
        private int uses = -1;
        private int maxUses = -1;
        private float spread = 0.0f;
        private int spellCount = 1;
        private boolean isUnlimited = true;
        private int flags = 0;
        private int triggerCount = 0;
        private float damage = 0.0f;
        private float speed = 1.0f;
        private String description = "";
        private SpellExecutionData execution = SpellExecutionData.DEFAULT;

        public Builder(String id, SpellType type) {
            this.id = id;
            this.type = type;
        }

        public Builder manaCost(int manaCost) {
            this.manaCost = manaCost;
            return this;
        }

        public Builder castDelay(int castDelay) {
            this.castDelay = castDelay;
            return this;
        }

        public Builder rechargeTime(int rechargeTime) {
            this.rechargeTime = rechargeTime;
            return this;
        }

        public Builder uses(int uses) {
            this.uses = uses;
            this.maxUses = uses;
            this.isUnlimited = false;
            return this;
        }

        public Builder spread(float spread) {
            this.spread = spread;
            return this;
        }

        public Builder spellCount(int spellCount) {
            this.spellCount = spellCount;
            return this;
        }

        public Builder unlimited() {
            this.isUnlimited = true;
            this.uses = -1;
            this.maxUses = -1;
            return this;
        }

        public Builder shapeType(ShapeType shapeType) {
            this.triggerCount = shapeType.ordinal();
            this.execution = this.execution.withShape(shapeType);
            return this;
        }

        public Builder exhaustive(boolean isExhaustive) {
            if (isExhaustive) {
                this.flags |= FLAG_EXHAUSTIVE;
            } else {
                this.flags &= ~FLAG_EXHAUSTIVE;
            }
            return this;
        }

        public Builder triggered(boolean isTriggered) {
            if (isTriggered) {
                this.flags |= FLAG_TRIGGERED;
            } else {
                this.flags &= ~FLAG_TRIGGERED;
                this.execution = this.execution.withTrigger(
                    com.noitacraft.noiracraftmod.spell.other.TriggerType.NONE, 0);
            }
            return this;
        }

        public Builder triggerCount(int triggerCount) {
            this.triggerCount = triggerCount;
            if (triggerCount > 0) {
                this.flags |= FLAG_TRIGGERED;
                this.execution = this.execution.withTrigger(
                    com.noitacraft.noiracraftmod.spell.other.TriggerType.HIT, triggerCount);
            }
            return this;
        }

        public Builder execution(SpellExecutionData execution) {
            this.execution = execution == null ? SpellExecutionData.DEFAULT : execution;
            if (this.execution.hasTrigger()) {
                this.flags |= FLAG_TRIGGERED;
                this.triggerCount = this.execution.triggerCount();
            }
            if (type == SpellType.MULTICAST && this.execution.shape() != ShapeType.NONE) {
                this.triggerCount = this.execution.shape().ordinal();
            }
            return this;
        }

        public Builder damage(float damage) {
            this.damage = damage;
            return this;
        }

        public Builder speed(float speed) {
            this.speed = speed;
            return this;
        }

        public Builder description(String description) {
            this.description = description != null ? description : "";
            return this;
        }

        public Builder alwaysCast(boolean isAlwaysCast) {
            if (isAlwaysCast) {
                this.flags |= FLAG_ALWAYS_CAST;
            } else {
                this.flags &= ~FLAG_ALWAYS_CAST;
            }
            return this;
        }

        public SpellData build() {
            return new SpellData(id, type, manaCost, castDelay, rechargeTime, uses, maxUses,
                spread, spellCount, isUnlimited, flags, triggerCount, damage, speed, description,
                execution);
        }
    }
}
