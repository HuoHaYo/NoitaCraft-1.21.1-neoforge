package com.noitacraft.noiracraftmod.fluid;

public record FluidData(
    String fluidType,
    int volume
) {
    public static final int MAX_VOLUME = 16;
    public static final int BUCKET_VOLUME = 6;
    public static final int BOTTLE_VOLUME = 1;

    public FluidData {
        if (volume < 0) volume = 0;
        if (volume > MAX_VOLUME) volume = MAX_VOLUME;
    }

    public boolean isEmpty() {
        return volume <= 0;
    }

    public boolean isFull() {
        return volume >= MAX_VOLUME;
    }

    public FluidData withVolume(int newVolume) {
        return new FluidData(fluidType, newVolume);
    }

    public FluidData addVolume(int amount) {
        return new FluidData(fluidType, Math.min(MAX_VOLUME, volume + amount));
    }

    public FluidData removeVolume(int amount) {
        return new FluidData(fluidType, Math.max(0, volume - amount));
    }

    public float getHeightFraction() {
        return volume / (float) MAX_VOLUME;
    }

    public int getVisualHeight() {
        return volume;
    }

    public boolean canMergeWith(FluidData other) {
        if (other == null || other.isEmpty()) return true;
        return this.fluidType.equals(other.fluidType);
    }
}
