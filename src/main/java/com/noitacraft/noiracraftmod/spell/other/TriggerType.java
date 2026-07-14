package com.noitacraft.noiracraftmod.spell.other;

/**
 * Defines when a spell's payload (载荷) is activated.
 *
 * HIT    — fires payload at the impact position when the projectile hits a block or entity
 * TIMER  — fires payload after a configurable delay (ticks) from the projectile's position
 * DEATH  — fires payload when the projectile is discarded/destroyed
 */
public enum TriggerType {
    HIT,
    TIMER,
    DEATH,
    /** No built-in trigger. Used by data definitions, never as a payload-map key. */
    NONE
}
