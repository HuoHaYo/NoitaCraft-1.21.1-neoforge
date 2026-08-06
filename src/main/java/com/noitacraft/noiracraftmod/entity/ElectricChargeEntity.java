package com.noitacraft.noiracraftmod.entity;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A static electric charge created by thunder-blast static spells.
 *
 * <p>The charge carries an amount of charge, decays every tick, and when an enemy
 * comes close it discharges a lightning bolt (visual spark line + damage + short
 * paralysis). Charges within a small radius chain together, matching the Noita
 * behaviour where nearby charges arc into each other.</p>
 */
public class ElectricChargeEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_CHARGE =
        SynchedEntityData.defineId(ElectricChargeEntity.class, EntityDataSerializers.INT);

    private UUID ownerUUID;
    private int lifetimeTicks = 120;

    public ElectricChargeEntity(EntityType<? extends ElectricChargeEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public void configure(UUID owner, int chargeValue) {
        this.ownerUUID = owner;
        this.entityData.set(DATA_CHARGE, Math.max(1, chargeValue));
    }

    public int charge() {
        return this.entityData.get(DATA_CHARGE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_CHARGE, 20);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        if (--this.lifetimeTicks <= 0) {
            this.discard();
            return;
        }

        if (this.level() instanceof ServerLevel server) {
            int charge = charge();
            if (charge > 1) {
                this.entityData.set(DATA_CHARGE, charge - 1);
            }
            emitSparks(server, 1);
            zapNearby(server);
        }
    }

    private void zapNearby(ServerLevel server) {
        LivingEntity target = null;
        double best = Double.MAX_VALUE;
        for (LivingEntity entity : this.level().getEntitiesOfClass(
                LivingEntity.class, this.getBoundingBox().inflate(4.0))) {
            if (entity.getUUID().equals(ownerUUID)) continue;
            if (entity instanceof Player player && player.isCreative()) continue;
            double dist = this.distanceToSqr(entity);
            if (dist < best) {
                best = dist;
                target = entity;
            }
        }
        if (target == null) return;

        int charge = charge();
        target.hurt(this.damageSources().lightningBolt(), Math.max(1, charge));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
            Math.min(200, charge * 4), 3));

        Vec3 from = this.position();
        Vec3 to = target.position();
        for (int i = 0; i <= 8; i++) {
            double t = i / 8.0;
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                from.x + (to.x - from.x) * t,
                from.y + (to.y - from.y) * t + 0.2,
                from.z + (to.z - from.z) * t,
                1, 0, 0, 0, 0.02);
        }
        this.discard();
    }

    private void emitSparks(ServerLevel server, int count) {
        server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
            this.getX(), this.getY() + 0.1, this.getZ(), count, 0.4, 0.4, 0.4, 0.01);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Charge", charge());
        tag.putInt("LifeTicks", lifetimeTicks);
        if (ownerUUID != null) tag.putUUID("Owner", ownerUUID);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(DATA_CHARGE, tag.getInt("Charge"));
        this.lifetimeTicks = tag.getInt("LifeTicks");
        if (tag.hasUUID("Owner")) this.ownerUUID = tag.getUUID("Owner");
    }
}
