package com.noitacraft.noiracraftmod.entity;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A single swarm insect (fly / firebug / wasp / friendly fly) spawned by the
 * static swarm spells.
 *
 * <p>Adaptation notes for Minecraft: the minion is an invisible {@link Mob} with
 * no AI goals. Movement is driven manually every tick — it hovers around the
 * caster and darts toward the nearest enemy. It is a piercing attacker: it deals
 * contact damage with a 6-tick cooldown (≈3 hits/second) and keeps flying instead
 * of being destroyed on impact. Visuals are conveyed through particles so no
 * renderer or model is required.</p>
 */
public class SwarmMinionEntity extends Mob {
    private UUID casterUUID;
    private float contactDamage = 2.0f;
    private boolean friendly;
    private int hitCooldown = 0;
    private int lifetimeTicks = 6000;

    public SwarmMinionEntity(EntityType<? extends SwarmMinionEntity> type, Level level) {
        super(type, level);
        this.setNoAi(true);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
            .add(Attributes.MAX_HEALTH, 20.0)
            .add(Attributes.MOVEMENT_SPEED, 0.35);
    }

    /**
     * @param caster    the entity that summoned this minion (owner)
     * @param maxHealth total hit points (fly=15, firebug=25, wasp=35)
     * @param damage    contact damage dealt on hit
     * @param friendly  when true the minion never seeks or hurts other mobs
     */
    public void configure(UUID caster, int maxHealth, float damage, boolean friendly) {
        this.casterUUID = caster;
        this.contactDamage = damage;
        this.friendly = friendly;
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
        this.setHealth(maxHealth);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        if (this.hitCooldown > 0) this.hitCooldown--;
        if (--this.lifetimeTicks <= 0) {
            this.discard();
            return;
        }

        LivingEntity caster = caster();
        if (caster == null || !caster.isAlive()) {
            this.discard();
            return;
        }
        if (this.distanceToSqr(caster) > 90 * 90) {
            this.discard();
            return;
        }

        Vec3 center = caster.position();
        double orbit = 2.2;
        Vec3 hoverPos = center.add(
            Math.sin(this.tickCount * 0.08 + this.getId()) * orbit,
            Math.sin(this.tickCount * 0.05) * 0.9 + 1.1,
            Math.cos(this.tickCount * 0.08 + this.getId()) * orbit
        );

        LivingEntity target = friendly ? null : findTarget();
        Vec3 goal = target != null ? target.position() : hoverPos;
        Vec3 toGoal = goal.subtract(this.position());
        double dist = toGoal.lengthSqr();

        if (dist > 0.01) {
            double speed = 0.28 * (target != null ? 1.5 : 1.0);
            Vec3 move = toGoal.normalize().scale(Math.min(speed, Math.sqrt(dist)));
            this.setDeltaMovement(move);
            this.move(net.minecraft.world.entity.MoverType.SELF, move);
        } else {
            this.setDeltaMovement(Vec3.ZERO);
        }

        if (this.tickCount % 2 == 0 && this.level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                this.getX(), this.getY() + 0.1, this.getZ(), 1, 0, 0, 0, 0);
        }

        if (target != null && this.distanceToSqr(target) < 1.6 && this.hitCooldown <= 0) {
            target.hurt(this.damageSources().mobAttack(this), this.contactDamage);
            this.hitCooldown = 6;
        }
    }

    private LivingEntity caster() {
        if (casterUUID == null || !(this.level() instanceof ServerLevel server)) return null;
        Entity entity = server.getEntity(casterUUID);
        return entity instanceof LivingEntity living ? living : null;
    }

    private LivingEntity findTarget() {
        if (casterUUID == null) return null;
        List<LivingEntity> nearby = this.level().getEntitiesOfClass(
            LivingEntity.class, this.getBoundingBox().inflate(14.0));
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (LivingEntity entity : nearby) {
            if (entity == this || entity.getUUID().equals(casterUUID)) continue;
            if (entity instanceof Player player
                    && (player.isCreative() || player.isSpectator())) continue;
            double dist = this.distanceToSqr(entity);
            if (dist < bestDist) {
                bestDist = dist;
                best = entity;
            }
        }
        return best;
    }
}
