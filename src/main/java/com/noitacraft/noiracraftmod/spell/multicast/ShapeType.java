package com.noitacraft.noiracraftmod.spell.multicast;

/**
 * Defines the shape/direction pattern for MULTICAST spells.
 * All directions are computed relative to the player's local axes:
 *   Forward = look direction
 *   Right   = forward × worldUp
 *   Up      = right × forward
 */
public enum ShapeType {
    NONE,       // All projectiles in same direction (forward)
    BURST,      // All projectiles in same direction (no pattern, just burst)
    SCATTER,    // Random cone around forward, spread controls cone angle
    I_SHAPE,    // 一前一后: forward + backward (2 directions)
    Y_SHAPE,    // 左前右前: left-forward at -45° + right-forward at +45° (2 directions)
    T_SHAPE,    // 前左右三向: forward + left at -90° + right at +90° (3 directions)
    W_SHAPE,    // 前/上30°/下30°: forward + tilted up 30° + tilted down 30° (3 directions)
    CIRCLE,     // 任意方向: fully random directions on the unit sphere
    PENTAGRAM   // 五芒星: 5 evenly-spaced directions in the horizontal plane, starting from forward
}
