package com.noitacraft.noiracraftmod.spell;

/**
 * Defines the shape/direction pattern for MULTICAST spells
 */
public enum ShapeType {
    NONE,       // Normal multicast, all projectiles in same direction
    BURST,      // BURST series - multiple projectiles in same direction
    SCATTER,    // SCATTER series - multiple projectiles with random spread
    I_SHAPE,    // Two projectiles: one forward, one backward
    Y_SHAPE,    // Two projectiles: left-front and right-front at 90 degrees
    T_SHAPE,    // Three projectiles: forward, left, right (perpendicular)
    W_SHAPE,    // Three projectiles: forward, up 45deg, down 45deg
    CIRCLE,     // Six projectiles: forward, back, left, right, up, down
    PENTAGRAM   // Six projectiles: forward, back, left, right, up, down
}