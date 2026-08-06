package com.noitacraft.noiracraftmod.fluid;

import java.util.HashMap;
import java.util.Map;

public class ModFluids {
    private static final Map<String, FluidType> FLUID_TYPES = new HashMap<>();

    public static void register() {
        register(FluidType.THIN_LIQUID);
        register(FluidType.THICK_LIQUID);
        register(FluidType.WATER);
        register(FluidType.BLOOD);
        register(FluidType.OIL);
        register(FluidType.ACID);
        register(FluidType.ALCOHOL);
        register(FluidType.POISON);
        register(FluidType.SWAMP);
    }

    public static void register(FluidType type) {
        FLUID_TYPES.put(type.id(), type);
    }

    public static FluidType getFluidType(String id) {
        return FLUID_TYPES.get(id);
    }

    public static Iterable<FluidType> getAllTypes() {
        return FLUID_TYPES.values();
    }
}
