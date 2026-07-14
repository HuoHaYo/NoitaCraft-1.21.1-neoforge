package com.noitacraft.noiracraftmod.wand;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.noitacraft.noiracraftmod.spell.CastContext;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

public record WandData(
    boolean shuffle,
    int castDelay,
    int rechargeTime,
    int manaMax,
    int manaChargeSpeed,
    int capacity,
    float spread,
    int spellsPerCast,
    float speedMultiplier,
    int currentMana,
    int currentRechargeTime,
    int currentCastDelay,
    int currentSpellIndex,
    int lastCastStatus,
    boolean isInstanced
) {
    private static final Random RANDOM = new Random();

    public static final Codec<WandData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.BOOL.fieldOf("shuffle").forGetter(WandData::shuffle),
            Codec.INT.fieldOf("castDelay").forGetter(WandData::castDelay),
            Codec.INT.fieldOf("rechargeTime").forGetter(WandData::rechargeTime),
            Codec.INT.fieldOf("manaMax").forGetter(WandData::manaMax),
            Codec.INT.fieldOf("manaChargeSpeed").forGetter(WandData::manaChargeSpeed),
            Codec.INT.fieldOf("capacity").forGetter(WandData::capacity),
            Codec.FLOAT.fieldOf("spread").forGetter(WandData::spread),
            Codec.INT.fieldOf("spellsPerCast").forGetter(WandData::spellsPerCast),
            Codec.FLOAT.fieldOf("speedMultiplier").forGetter(WandData::speedMultiplier),
            Codec.INT.fieldOf("currentMana").forGetter(WandData::currentMana),
            Codec.INT.fieldOf("currentRechargeTime").forGetter(WandData::currentRechargeTime),
            Codec.INT.fieldOf("currentCastDelay").forGetter(WandData::currentCastDelay),
            Codec.INT.fieldOf("currentSpellIndex").forGetter(WandData::currentSpellIndex),
            Codec.INT.fieldOf("lastCastStatus").forGetter(WandData::lastCastStatus),
            Codec.BOOL.fieldOf("isInstanced").forGetter(WandData::isInstanced)
        ).apply(instance, WandData::new)
    );

    public static final StreamCodec<ByteBuf, WandData> STREAM_CODEC = StreamCodec.of(
        (buf, data) -> {
            buf.writeBoolean(data.shuffle);
            buf.writeInt(data.castDelay);
            buf.writeInt(data.rechargeTime);
            buf.writeInt(data.manaMax);
            buf.writeInt(data.manaChargeSpeed);
            buf.writeInt(data.capacity);
            buf.writeFloat(data.spread);
            buf.writeInt(data.spellsPerCast);
            buf.writeFloat(data.speedMultiplier);
            buf.writeInt(data.currentMana);
            buf.writeInt(data.currentRechargeTime);
            buf.writeInt(data.currentCastDelay);
            buf.writeInt(data.currentSpellIndex);
            buf.writeInt(data.lastCastStatus);
            buf.writeBoolean(data.isInstanced);
        },
        buf -> new WandData(
            buf.readBoolean(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readFloat(),
            buf.readInt(),
            buf.readFloat(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readBoolean()
        )
    );

    public static WandData fromProperties(WandProperties props) {
        return new WandData(
            props.isShuffle(),
            props.getCastDelay(),
            props.getRechargeTime(),
            props.getManaMax(),
            props.getManaChargeSpeed(),
            props.getCapacity(),
            props.getSpread(),
            props.getSpellsPerCast(),
            props.getSpeedMultiplier(),
            props.getCurrentMana(),
            props.getCurrentRechargeTime(),
            props.getCurrentCastDelay(),
            0,
            0,
            false
        );
    }

    /**
     * Creates an instanced wand with randomized stats based on template properties.
     * This should be called when a wand is first obtained (picked up, crafted, spawned).
     */
    public WandData createInstanced() {
        if (isInstanced) {
            return this;
        }

        // Apply random variations to stats (±20% variation)
        int newManaMax = applyVariation(manaMax, 0.2f);
        int newManaChargeSpeed = applyVariation(manaChargeSpeed, 0.25f);
        int newCastDelay = Math.max(0, applyVariation(castDelay, 0.3f));
        int newRechargeTime = Math.max(1, applyVariation(rechargeTime, 0.25f));
        int newCapacity = Math.max(2, Math.min(26, capacity + RANDOM.nextInt(3) - 1));
        float newSpread = Math.max(-10.0f, Math.min(20.0f, spread + (RANDOM.nextFloat() * 4.0f - 2.0f)));
        float newSpeedMultiplier = Math.max(0.5f, speedMultiplier + (RANDOM.nextFloat() * 0.4f - 0.2f));
        int newSpellsPerCast = spellsPerCast;
        // Small chance to increase spells per cast for non-shuffle wands
        if (!shuffle && RANDOM.nextFloat() < 0.1f && newSpellsPerCast < newCapacity) {
            newSpellsPerCast++;
        }

        return new WandData(
            shuffle,
            newCastDelay,
            newRechargeTime,
            newManaMax,
            newManaChargeSpeed,
            newCapacity,
            newSpread,
            newSpellsPerCast,
            newSpeedMultiplier,
            newManaMax, // Start with full mana
            0,
            0,
            0,
            0,
            true // Mark as instanced
        );
    }

    private int applyVariation(int base, float variationPercent) {
        int variation = (int) (base * variationPercent);
        return base + RANDOM.nextInt(variation * 2 + 1) - variation;
    }

    public WandProperties toProperties() {
        WandProperties props = new WandProperties(
            shuffle, castDelay, rechargeTime,
            manaMax, manaChargeSpeed, capacity,
            spread, spellsPerCast, speedMultiplier
        );
        props.setCurrentMana(currentMana);
        props.setCurrentRechargeTime(currentRechargeTime);
        props.setCurrentCastDelay(currentCastDelay);
        return props;
    }

    public WandData withCurrentMana(int newMana) {
        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, speedMultiplier, newMana, currentRechargeTime, currentCastDelay, currentSpellIndex, lastCastStatus, isInstanced);
    }

    public WandData withRechargeTime(int newRechargeTime) {
        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, speedMultiplier, currentMana, newRechargeTime, currentCastDelay, currentSpellIndex, lastCastStatus, isInstanced);
    }

    public WandData withCastDelay(int newCastDelay) {
        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, speedMultiplier, currentMana, currentRechargeTime, newCastDelay, currentSpellIndex, lastCastStatus, isInstanced);
    }

    public WandData withCurrentSpellIndex(int newIndex) {
        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, speedMultiplier, currentMana, currentRechargeTime, currentCastDelay, newIndex, lastCastStatus, isInstanced);
    }

    public WandData withLastCastStatus(CastContext.CastStatus status) {
        int statusCode = status != null ? status.ordinal() : 0;
        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, speedMultiplier, currentMana, currentRechargeTime, currentCastDelay, currentSpellIndex, statusCode, isInstanced);
    }

    public CastContext.CastStatus getLastCastStatus() {
        return CastContext.CastStatus.values()[lastCastStatus];
    }

    public WandData tick() {
        int newCastDelay = currentCastDelay;
        int newRechargeTime = currentRechargeTime;
        int newMana = currentMana;

        boolean coolingDown = newCastDelay > 0 || newRechargeTime > 0;
        if (newCastDelay > 0) {
            newCastDelay--;
        }
        if (newRechargeTime > 0) {
            newRechargeTime--;
        }
        if (!coolingDown && newMana < manaMax) {
            newMana = Math.min(manaMax, newMana + manaChargeSpeed);
        }

        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, speedMultiplier, newMana, newRechargeTime, newCastDelay, currentSpellIndex, lastCastStatus, isInstanced);
    }

    public boolean canCast(int manaCost) {
        return currentMana >= manaCost && currentCastDelay <= 0 && currentRechargeTime <= 0;
    }

    public WandData consumeMana(int cost) {
        int newMana = currentMana - cost;
        int newCastDelay = castDelay;
        int newRechargeTime = currentRechargeTime;

        if (newMana < manaMax) {
            newRechargeTime = rechargeTime;
        }

        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, speedMultiplier, newMana, newRechargeTime, newCastDelay, currentSpellIndex, lastCastStatus, isInstanced);
    }

    public int getNextSpellIndex(int spellCount) {
        if (spellCount == 0) return 0;
        if (shuffle) {
            return (int) (Math.random() * spellCount);
        } else {
            return (currentSpellIndex + 1) % spellCount;
        }
    }
}
