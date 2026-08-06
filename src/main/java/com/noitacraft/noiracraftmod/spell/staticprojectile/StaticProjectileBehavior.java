package com.noitacraft.noiracraftmod.spell.staticprojectile;

import com.noitacraft.noiracraftmod.entity.SpellProjectileEntity;

import net.minecraft.server.level.ServerLevel;

/**
 * Server-side behaviour attached to a {@link SpellType#STATIC_PROJECTILE}
 * entity. Behaviours are looked up by spell id from
 * {@link StaticProjectileBehaviors} and invoked from
 * {@code SpellProjectileEntity.tick()}.
 *
 * <p>The three hooks map to distinct life-cycle points: {@code onSpawn} runs on
 * the first tick after the anchored entity appears, {@code onTick} runs every
 * tick while the entity is alive, and {@code onExpire} runs right before the
 * entity is discarded when its lifetime elapses.</p>
 */
public interface StaticProjectileBehavior {

    /** Called once, on the first tick after the static projectile spawns. */
    default void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
    }

    /** Called every tick while the static projectile is alive. */
    default void onTick(ServerLevel level, SpellProjectileEntity entity) {
    }

    /** Called immediately before the static projectile expires. */
    default void onExpire(ServerLevel level, SpellProjectileEntity entity) {
    }

    /**
     * When true the projectile performs {@link #onSpawn} and is discarded right
     * away (one-shot effects such as explosions, detonators, swarms).
     */
    default boolean instant() {
        return false;
    }
}
