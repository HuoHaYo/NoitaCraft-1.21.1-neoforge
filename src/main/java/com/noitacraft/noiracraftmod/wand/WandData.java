package com.noitacraft.noiracraftmod.wand;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

public record WandData(
    boolean shuffle,
    int castDelay,
    int rechargeTime,
    int manaMax,
    int manaChargeSpeed,
    int capacity,
    float spread,
    int spellsPerCast,
    int currentMana,
    int currentRechargeTime,
    int currentCastDelay
) {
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
            Codec.INT.fieldOf("currentMana").forGetter(WandData::currentMana),
            Codec.INT.fieldOf("currentRechargeTime").forGetter(WandData::currentRechargeTime),
            Codec.INT.fieldOf("currentCastDelay").forGetter(WandData::currentCastDelay)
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
            buf.writeInt(data.currentMana);
            buf.writeInt(data.currentRechargeTime);
            buf.writeInt(data.currentCastDelay);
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
            buf.readInt(),
            buf.readInt(),
            buf.readInt()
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
            props.getCurrentMana(),
            props.getCurrentRechargeTime(),
            props.getCurrentCastDelay()
        );
    }

    public WandProperties toProperties() {
        WandProperties props = new WandProperties(
            shuffle, castDelay, rechargeTime,
            manaMax, manaChargeSpeed, capacity,
            spread, spellsPerCast
        );
        props.setCurrentMana(currentMana);
        props.setCurrentRechargeTime(currentRechargeTime);
        props.setCurrentCastDelay(currentCastDelay);
        return props;
    }

    public WandData withCurrentMana(int newMana) {
        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, newMana, currentRechargeTime, currentCastDelay);
    }

    public WandData withRechargeTime(int newRechargeTime) {
        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, currentMana, newRechargeTime, currentCastDelay);
    }

    public WandData withCastDelay(int newCastDelay) {
        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, currentMana, currentRechargeTime, newCastDelay);
    }

    public WandData tick() {
        int newCastDelay = currentCastDelay;
        int newRechargeTime = currentRechargeTime;
        int newMana = currentMana;

        if (newCastDelay > 0) {
            newCastDelay--;
        } else if (newRechargeTime > 0) {
            newRechargeTime--;
        } else if (newMana < manaMax) {
            newMana = Math.min(manaMax, newMana + manaChargeSpeed);
        }

        return new WandData(shuffle, castDelay, rechargeTime, manaMax, manaChargeSpeed,
            capacity, spread, spellsPerCast, newMana, newRechargeTime, newCastDelay);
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
            capacity, spread, spellsPerCast, newMana, newRechargeTime, newCastDelay);
    }
}
