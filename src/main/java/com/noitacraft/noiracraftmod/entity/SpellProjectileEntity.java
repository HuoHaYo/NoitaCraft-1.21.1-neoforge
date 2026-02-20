package com.noitacraft.noiracraftmod.entity;

import java.util.List;

import com.noitacraft.noiracraftmod.spell.SpellData;
import com.noitacraft.noiracraftmod.spell.SpellType;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class SpellProjectileEntity extends AbstractHurtingProjectile {
    private static final EntityDataAccessor<String> DATA_SPELL_ID = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_DAMAGE = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LIFETIME = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HOMING = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_HOMING_STRENGTH = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_LIGHT = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_EXPLOSION_RADIUS = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.FLOAT);

    private int ticksAlive = 0;
    private float projectileSpeed = 1.5f;
    private List<SpellData> spellChain;
    private int chainIndex = 0;

    public SpellProjectileEntity(EntityType<? extends SpellProjectileEntity> type, Level level) {
        super(type, level);
    }

    public SpellProjectileEntity(Level level, Player shooter, Vec3 direction, SpellData spellData) {
        super(ModEntities.SPELL_PROJECTILE.get(), level);
        this.setOwner(shooter);
        this.setPos(shooter.getX(), shooter.getEyeY() - 0.1, shooter.getZ());
        this.setSpellData(spellData);
        
        float speed = spellData != null ? 1.5f : 1.0f;
        this.projectileSpeed = speed;
        
        Vec3 normalizedDir = direction.normalize();
        this.shoot(normalizedDir.x, normalizedDir.y, normalizedDir.z, speed, 0.0f);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_SPELL_ID, "spark_bolt");
        builder.define(DATA_DAMAGE, 5);
        builder.define(DATA_LIFETIME, 100);
        builder.define(DATA_HOMING, false);
        builder.define(DATA_HOMING_STRENGTH, 0.0f);
        builder.define(DATA_LIGHT, false);
        builder.define(DATA_EXPLOSION_RADIUS, 0.0f);
    }

    public void setSpellData(SpellData data) {
        if (data != null) {
            this.entityData.set(DATA_SPELL_ID, data.id());
            this.entityData.set(DATA_DAMAGE, getDamageForSpell(data));
            this.entityData.set(DATA_LIFETIME, 100);
        }
    }

    private int getDamageForSpell(SpellData data) {
        return switch (data.id()) {
            case "spark_bolt" -> 5;
            case "healing_circle" -> 0;
            default -> 3;
        };
    }

    public void setHoming(boolean homing, float strength) {
        this.entityData.set(DATA_HOMING, homing);
        this.entityData.set(DATA_HOMING_STRENGTH, strength);
    }

    public void setLight(boolean light) {
        this.entityData.set(DATA_LIGHT, light);
    }

    public void setExplosionRadius(float radius) {
        this.entityData.set(DATA_EXPLOSION_RADIUS, radius);
    }

    public boolean hasLight() {
        return this.entityData.get(DATA_LIGHT);
    }

    public void setSpellChain(List<SpellData> chain) {
        this.spellChain = chain;
    }

    @Override
    public void tick() {
        super.tick();
        
        ticksAlive++;
        int maxLifetime = this.entityData.get(DATA_LIFETIME);
        if (ticksAlive > maxLifetime) {
            this.discard();
            return;
        }

        if (this.entityData.get(DATA_HOMING)) {
            LivingEntity target = findNearestTarget();
            if (target != null) {
                float strength = this.entityData.get(DATA_HOMING_STRENGTH);
                Vec3 currentVel = this.getDeltaMovement();
                Vec3 targetDir = (new Vec3(target.getX() - this.getX(), target.getEyeY() - this.getY(), target.getZ() - this.getZ())).normalize();
                Vec3 newVel = currentVel.add(targetDir.scale(strength * 0.1)).normalize().scale(currentVel.length());
                this.setDeltaMovement(newVel);
            }
        }

        if (this.entityData.get(DATA_LIGHT)) {
            this.level().addParticle(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }

        if (this.level().isClientSide) {
            this.level().addParticle(ParticleTypes.ENCHANT, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }
    }

    private LivingEntity findNearestTarget() {
        double range = 15.0;
        List<LivingEntity> entities = this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(range));
        LivingEntity nearest = null;
        double nearestDist = Double.MAX_VALUE;
        
        Entity owner = this.getOwner();
        
        for (LivingEntity entity : entities) {
            if (entity == owner) continue;
            if (entity instanceof Player player && player.isCreative()) continue;
            
            double dist = this.distanceToSqr(entity);
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = entity;
            }
        }
        return nearest;
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        Entity target = result.getEntity();
        Entity owner = this.getOwner();
        
        if (target == owner) return;
        
        int damage = this.entityData.get(DATA_DAMAGE);
        
        String spellId = this.entityData.get(DATA_SPELL_ID);
        if ("healing_circle".equals(spellId)) {
            if (target instanceof LivingEntity living) {
                living.heal(4.0f);
                living.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
            }
        } else {
            if (target instanceof LivingEntity living) {
                living.hurt(this.damageSources().magic(), damage);
                if (owner instanceof LivingEntity ownerLiving) {
                    living.hurt(this.damageSources().indirectMagic(this, ownerLiving), damage);
                }
            }
        }

        float explosionRadius = this.entityData.get(DATA_EXPLOSION_RADIUS);
        if (explosionRadius > 0) {
            this.level().explode(this, this.getX(), this.getY(), this.getZ(), explosionRadius, Level.ExplosionInteraction.MOB);
        }

        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        
        float explosionRadius = this.entityData.get(DATA_EXPLOSION_RADIUS);
        if (explosionRadius > 0) {
            this.level().explode(this, this.getX(), this.getY(), this.getZ(), explosionRadius, Level.ExplosionInteraction.MOB);
        }
        
        this.discard();
    }

    @Override
    protected void onHit(HitResult result) {
        if (result.getType() == HitResult.Type.MISS) return;
        super.onHit(result);
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Override
    protected float getInertia() {
        return 0.95F;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("SpellId", this.entityData.get(DATA_SPELL_ID));
        tag.putInt("Damage", this.entityData.get(DATA_DAMAGE));
        tag.putInt("Lifetime", this.entityData.get(DATA_LIFETIME));
        tag.putBoolean("Homing", this.entityData.get(DATA_HOMING));
        tag.putFloat("HomingStrength", this.entityData.get(DATA_HOMING_STRENGTH));
        tag.putBoolean("Light", this.entityData.get(DATA_LIGHT));
        tag.putFloat("ExplosionRadius", this.entityData.get(DATA_EXPLOSION_RADIUS));
        tag.putFloat("Speed", this.projectileSpeed);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_SPELL_ID, tag.getString("SpellId"));
        this.entityData.set(DATA_DAMAGE, tag.getInt("Damage"));
        this.entityData.set(DATA_LIFETIME, tag.getInt("Lifetime"));
        this.entityData.set(DATA_HOMING, tag.getBoolean("Homing"));
        this.entityData.set(DATA_HOMING_STRENGTH, tag.getFloat("HomingStrength"));
        this.entityData.set(DATA_LIGHT, tag.getBoolean("Light"));
        this.entityData.set(DATA_EXPLOSION_RADIUS, tag.getFloat("ExplosionRadius"));
        this.projectileSpeed = tag.getFloat("Speed");
    }
}
