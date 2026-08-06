package com.noitacraft.noiracraftmod.entity;

import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.phys.Vec3;

/**
 * A falling hazard dropped by the meteor-rain / worm-rain static spells.
 *
 * <p>The hazard accelerates downward, leaves a particle trail and explodes when it
 * touches the ground. Meteors are destructive fiery rocks; worms are a lighter
 * green variant that tunnels a small area (documented simplification — a real Noita
 * worm burrows, here it simply detonates a small destructive blast).</p>
 */
public class HazardEntity extends Entity {
    public enum Kind { METEOR, WORM }

    private Kind kind = Kind.METEOR;
    private float explosionRadius = 3.0f;
    private boolean destroysBlocks = true;
    private UUID ownerUUID;
    private int ticksAlive;

    public HazardEntity(EntityType<? extends HazardEntity> type, Level level) {
        super(type, level);
    }

    public static void spawn(ServerLevel level, Kind kind, Vec3 pos, UUID owner,
                             float radius, boolean destroysBlocks) {
        HazardEntity hazard = new HazardEntity(ModEntities.HAZARD.get(), level);
        hazard.kind = kind;
        hazard.ownerUUID = owner;
        hazard.explosionRadius = radius;
        hazard.destroysBlocks = destroysBlocks;
        hazard.setPos(pos.x, pos.y, pos.z);
        hazard.setDeltaMovement(0, -0.35, 0);
        level.addFreshEntity(hazard);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        this.ticksAlive++;
        if (this.level().isClientSide) return;

        Vec3 vel = this.getDeltaMovement().add(0, -0.08, 0);
        double vy = Math.max(vel.y, -1.3);
        this.setDeltaMovement(new Vec3(vel.x, vy, vel.z));
        this.move(MoverType.SELF, new Vec3(vel.x, vy, vel.z));

        if (this.level() instanceof ServerLevel server) {
            if (this.kind == Kind.METEOR) {
                server.sendParticles(ParticleTypes.FLAME,
                    this.getX(), this.getY(), this.getZ(), 3, 0.2, 0.2, 0.2, 0.02);
                server.sendParticles(ParticleTypes.SMOKE,
                    this.getX(), this.getY() + 0.4, this.getZ(), 1, 0.1, 0.1, 0.1, 0.01);
            } else {
                server.sendParticles(ParticleTypes.WITCH,
                    this.getX(), this.getY(), this.getZ(), 3, 0.2, 0.2, 0.2, 0.02);
            }
        }

        if (this.onGround() || this.ticksAlive > 240) {
            explode();
            this.discard();
        }
    }

    private void explode() {
        ServerLevel server = (ServerLevel) this.level();
        Entity owner = ownerUUID == null ? null : server.getEntity(ownerUUID);
        server.explode(owner != null ? owner : this,
            this.getX(), this.getY(), this.getZ(), this.explosionRadius,
            this.destroysBlocks ? ExplosionInteraction.BLOCK : ExplosionInteraction.NONE);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        tag.putString("HazardKind", kind.name());
        tag.putFloat("ExplosionRadius", explosionRadius);
        tag.putBoolean("DestroysBlocks", destroysBlocks);
        if (ownerUUID != null) tag.putUUID("Owner", ownerUUID);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("HazardKind")) {
            this.kind = Kind.valueOf(tag.getString("HazardKind"));
        }
        this.explosionRadius = tag.getFloat("ExplosionRadius");
        this.destroysBlocks = tag.getBoolean("DestroysBlocks");
        if (tag.hasUUID("Owner")) this.ownerUUID = tag.getUUID("Owner");
    }
}
