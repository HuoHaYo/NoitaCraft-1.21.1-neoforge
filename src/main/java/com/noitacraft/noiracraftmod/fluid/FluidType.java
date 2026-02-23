package com.noitacraft.noiracraftmod.fluid;

public record FluidType(
    String id,
    int tickRate,
    int viscosity,
    int color
) {
    public static final FluidType THIN_LIQUID = new FluidType(
        "thin_liquid",
        5,
        1,
        0x3F76E4
    );

    public static final FluidType THICK_LIQUID = new FluidType(
        "thick_liquid",
        30,
        3,
        0xE25800
    );

    public boolean isThin() {
        return viscosity <= 1;
    }

    public boolean isThick() {
        return viscosity >= 3;
    }
}
