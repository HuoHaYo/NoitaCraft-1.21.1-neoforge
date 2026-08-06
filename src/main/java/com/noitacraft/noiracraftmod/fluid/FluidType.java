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

    /** Clear water produced by water-cloud / water-sea static spells. */
    public static final FluidType WATER = new FluidType("water", 4, 1, 0x3F76E4);
    /** Blood produced by blood-cloud static spells. */
    public static final FluidType BLOOD = new FluidType("blood", 10, 1, 0xA61C1C);
    /** Combustible oil produced by oil-cloud / oil-sea static spells. */
    public static final FluidType OIL = new FluidType("oil", 14, 2, 0x5A4A2A);
    /** Corrosive acid produced by acid-cloud / acid-sea static spells. */
    public static final FluidType ACID = new FluidType("acid", 5, 1, 0x8FBF3F);
    /** Alcohol splashed by alcohol-blast / alcohol-sea static spells. */
    public static final FluidType ALCOHOL = new FluidType("alcohol", 12, 1, 0xE8D8C0);
    /** Purple poison produced by purple-explosion static spells. */
    public static final FluidType POISON = new FluidType("poison", 9, 1, 0x8A3FB0);
    /** Murky swamp water produced by the sea-of-swamp static spell. */
    public static final FluidType SWAMP = new FluidType("swamp", 20, 3, 0x4A6B2A);

    public boolean isThin() {
        return viscosity <= 1;
    }

    public boolean isThick() {
        return viscosity >= 3;
    }
}
