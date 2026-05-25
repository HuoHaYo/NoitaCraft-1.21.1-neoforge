package com.noitacraft.noiracraftmod.spell;

public enum SpellType {
    PROJECTILE,
    STATIC_PROJECTILE,
    MODIFIER,
    MULTICAST,
    /** Adds on-hit trigger layers to the next projectile spell */
    TRIGGER_HIT,
    /** Adds on-timer trigger layers to the next projectile spell */
    TRIGGER_TIMER,
    /** Adds on-death trigger layers to the next projectile spell */
    TRIGGER_DEATH,
    /** Multiplies the next projectile spell by N copies (stacks multiplicatively) */
    DIVIDE_BY,
    /** Meta-spell that copies other spells (Alpha, Gamma, Tau, Omega, Mu, Phi, Sigma, Zeta) */
    LAMBDA,
    MATERIAL,
    OTHER,
    UTILITY,
    PASSIVE
}
