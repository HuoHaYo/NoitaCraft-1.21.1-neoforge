package com.noitacraft.noiracraftmod.entity;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.noitacraft.noiracraftmod.debug.DebugSnapshots;
import com.noitacraft.noiracraftmod.debug.DebugTracker;
import com.noitacraft.noiracraftmod.fluid.FluidType;
import com.noitacraft.noiracraftmod.spell.CastContext;
import com.noitacraft.noiracraftmod.spell.SpellData;
import com.noitacraft.noiracraftmod.spell.SpellModifierData;
import com.noitacraft.noiracraftmod.spell.SpellType;
import com.noitacraft.noiracraftmod.spell.material.BlockStrength;
import com.noitacraft.noiracraftmod.spell.material.MaterialSpellItem;
import com.noitacraft.noiracraftmod.spell.multicast.MulticastShapeCalculator;
import com.noitacraft.noiracraftmod.spell.multicast.ShapeType;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;
import com.noitacraft.noiracraftmod.spell.staticprojectile.StaticProjectileBehaviors;
import com.noitacraft.noiracraftmod.wand.ModDataComponents;
import com.noitacraft.noiracraftmod.wand.WandSpellInventory;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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
    private static final EntityDataAccessor<String> DATA_MATERIAL_BLOCK_ID = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_TINT_COLOR = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_STATIC_PROJECTILE = SynchedEntityData.defineId(SpellProjectileEntity.class, EntityDataSerializers.BOOLEAN);

    private int ticksAlive = 0;
    private float projectileSpeed = 1.5f;
    private Vec3 launchDirection = new Vec3(0.0, 0.0, 1.0);
    private List<SpellData> spellChain;
    private int chainIndex = 0;

    // Trigger payload system
    private Map<TriggerType, List<CastContext.LoadedSpell>> payloads;
    private int timerDelay = -1;     // -1 = no timer, 0 = fire this tick, >0 = countdown
    private boolean hasHit = false;  // ensures HIT trigger fires only on first impact

    // Material spell tracking — used to consume uses on successful block placement
    private java.util.UUID casterUUID;
    private InteractionHand castHand = InteractionHand.MAIN_HAND;

    // Transient per-entity state used by static projectile behaviours (walls, rain).
    private final Map<String, Object> staticBehaviorState = new HashMap<>();

    // Modifier extras (from SpellModifierExtras): trail, bounce, path, homing type,
    // piercing / penetrating, on-hit side effect, gravity and knockback.
    private String trail = "";
    private int bouncesLeft = 0;
    private String pathType = "";
    private String homingType = "";
    private boolean piercing = false;
    private boolean penetrating = false;
    private String hitEffect = "";
    private float gravityModifier = 1.0f;
    private float knockback = 0.0f;
    private final Map<java.util.UUID, Boolean> penetratedTargets = new HashMap<>();
    private float pathPhase = 0.0f;
    private float pathAmp = 0.0f;

    public SpellProjectileEntity(EntityType<? extends SpellProjectileEntity> type, Level level) {
        super(type, level);
    }

    public SpellProjectileEntity(Level level, Player shooter, Vec3 direction, SpellData spellData) {
        this(level, shooter, direction, spellData, InteractionHand.MAIN_HAND);
    }

    public SpellProjectileEntity(Level level, Player shooter, Vec3 direction, SpellData spellData, InteractionHand hand) {
        super(ModEntities.SPELL_PROJECTILE.get(), level);
        this.setOwner(shooter);

        Vec3 spawnPos = calculateSpawnPosition(shooter, hand, spellData);
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setSpellData(spellData);
        initializeMotion(direction, spellData);

        // Debug: register projectile spawn
        debugOnSpawn(direction, projectileSpeed);
    }

    private static Vec3 calculateSpawnPosition(Player player, InteractionHand hand,
                                               SpellData spellData) {
        if (spellData != null && spellData.type() == SpellType.STATIC_PROJECTILE) {
            return new Vec3(player.getX(), player.getY() + player.getBbHeight() * 0.5,
                player.getZ());
        }
        return calculateHandPosition(player, hand);
    }

    /**
     * 计算玩家手部位置
     * @param player 玩家
     * @param hand 使用的手（主手/副手）
     * @return 手部在世界中的位置
     */
    private static Vec3 calculateHandPosition(Player player, InteractionHand hand) {
        // 手部高度：眼睛下约 0.4 格（头部下一格）
        double handHeight = player.getEyeY() - 0.4;

        // 根据玩家朝向计算侧向偏移
        float yaw = player.getYRot();
        float yawRad = (float) Math.toRadians(yaw);

        // 手部侧向偏移：主手 +0.3，副手 -0.3
        boolean isMainHand = hand == InteractionHand.MAIN_HAND;
        float sideOffset = isMainHand ? 0.3f : -0.3f;

        // 根据玩家朝向旋转侧向偏移
        double offsetX = -Math.sin(yawRad) * sideOffset;
        double offsetZ = Math.cos(yawRad) * sideOffset;

        // 向玩家朝向方向偏移一格，防止与玩家碰撞体积重合
        Vec3 lookVec = player.getLookAngle();
        double forwardOffset = 1.0;
        offsetX += lookVec.x * forwardOffset;
        offsetZ += lookVec.z * forwardOffset;

        return new Vec3(player.getX() + offsetX, handHeight, player.getZ() + offsetZ);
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
        builder.define(DATA_MATERIAL_BLOCK_ID, "");
        builder.define(DATA_TINT_COLOR, 0xFFFFFFFF);
        builder.define(DATA_STATIC_PROJECTILE, false);
    }

    public void setSpellData(SpellData data) {
        if (data != null) {
            this.entityData.set(DATA_SPELL_ID, data.id());
            this.entityData.set(DATA_DAMAGE, getDamageForSpell(data));
            this.entityData.set(DATA_LIFETIME, data.execution().lifetimeTicks());
            boolean staticProjectile = data.type() == SpellType.STATIC_PROJECTILE;
            this.entityData.set(DATA_STATIC_PROJECTILE, staticProjectile);
            this.setNoGravity(staticProjectile);
        }
    }

    private void initializeMotion(Vec3 direction, SpellData spellData) {
        Vec3 normalizedDir = direction == null ? Vec3.ZERO : direction.normalize();
        if (normalizedDir.lengthSqr() > 1.0E-8) this.launchDirection = normalizedDir;

        this.projectileSpeed = baseSpeed(spellData);
        if (isStaticProjectile()) {
            this.setDeltaMovement(Vec3.ZERO);
            return;
        }
        this.shoot(normalizedDir.x, normalizedDir.y, normalizedDir.z,
            projectileSpeed, 0.0f);
    }

    private int getDamageForSpell(SpellData data) {
        if (data.damage() > 0.0f) {
            return Math.max(0, Math.round(data.damage()));
        }
        return switch (data.id()) {
            case "spark_bolt", "light_bullet" -> 5;
            case "healing_circle" -> 0;
            default -> 3;
        };
    }

    private static float baseSpeed(SpellData data) {
        if (data == null) return 1.0f;
        if (data.type() == SpellType.STATIC_PROJECTILE) {
            return 0.0f;
        }
        return Math.max(0.0f, 1.5f * data.speed());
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

    public void multiplyDamage(float multiplier) {
        if (multiplier == 1.0f) return;
        int current = this.entityData.get(DATA_DAMAGE);
        this.entityData.set(DATA_DAMAGE, Math.max(0, Math.round(current * multiplier)));
    }

    public void multiplySpeed(float multiplier) {
        if (isStaticProjectile()) return;
        if (multiplier == 1.0f) return;
        float safeMultiplier = Math.max(0.0f, multiplier);
        this.projectileSpeed *= safeMultiplier;
        this.setDeltaMovement(this.getDeltaMovement().scale(safeMultiplier));
    }

    public boolean hasLight() {
        return this.entityData.get(DATA_LIGHT);
    }

    public boolean isStaticProjectile() {
        return this.entityData.get(DATA_STATIC_PROJECTILE);
    }

    public Object getStaticState(String key) {
        return staticBehaviorState.get(key);
    }

    public void putStaticState(String key, Object value) {
        staticBehaviorState.put(key, value);
    }

    public int getTicksAlive() {
        return ticksAlive;
    }

    public Vec3 getLaunchDirection() {
        return launchDirection;
    }

    public float getExplosionRadius() {
        return this.entityData.get(DATA_EXPLOSION_RADIUS);
    }

    /**
     * Apply data-driven modifier extras (trail / bounce / path / color / piercing /
     * hit-effect / lifetime / gravity / knockback / homing type) to this projectile.
     */
    public void applyModifierExtras(com.noitacraft.noiracraftmod.spell.SpellModifierExtras extras) {
        if (extras == null) return;
        if (!extras.trail().isEmpty()) this.trail = extras.trail();
        if (extras.bounceCount() > 0) this.bouncesLeft += extras.bounceCount();
        if (!extras.pathType().isEmpty()) this.pathType = extras.pathType();
        if (extras.color() != 0xFFFFFFFF) this.setTintColor(extras.color());
        if (extras.piercing()) this.piercing = true;
        if (extras.penetrating()) this.penetrating = true;
        if (!extras.hitEffect().isEmpty()) this.hitEffect = extras.hitEffect();
        if (extras.lifetimeDelta() != 0) {
            int lifetime = this.entityData.get(DATA_LIFETIME);
            this.entityData.set(DATA_LIFETIME, Math.max(1, lifetime + extras.lifetimeDelta()));
        }
        this.gravityModifier *= extras.gravityModifier();
        this.knockback = Math.max(this.knockback, extras.knockback());
        if (!extras.homingType().isEmpty()) this.homingType = extras.homingType();
        this.pathAmp += 0.12f;
    }

    public void setSpellChain(List<SpellData> chain) {
        this.spellChain = chain;
    }

    /**
     * Attach trigger payloads to this projectile.
     * Called by SpellCasterEngine when the projectile is created.
     */
    public void setPayloads(Map<TriggerType, List<CastContext.LoadedSpell>> payloads) {
        setPayloads(payloads, 60);
    }

    public void setPayloads(Map<TriggerType, List<CastContext.LoadedSpell>> payloads,
                            int timerDelayTicks) {
        this.payloads = payloads;

        // Set timer delay from TIMER trigger layers (60 ticks = 3 seconds default)
        if (payloads.containsKey(TriggerType.TIMER)) {
            this.timerDelay = Math.max(1, timerDelayTicks);
        }
    }

    public boolean hasPayload() {
        return payloads != null && !payloads.isEmpty();
    }

    public String getSpellId() {
        return this.entityData.get(DATA_SPELL_ID);
    }

    public void setMaterialBlockId(String blockId) {
        this.entityData.set(DATA_MATERIAL_BLOCK_ID, blockId);
    }

    public String getMaterialBlockId() {
        return this.entityData.get(DATA_MATERIAL_BLOCK_ID);
    }

    public void setTintColor(int color) {
        this.entityData.set(DATA_TINT_COLOR, color);
    }

    public void setCaster(Player player, InteractionHand hand) {
        this.casterUUID = player.getUUID();
        this.castHand = hand;
    }

    public int getTintColor() {
        return this.entityData.get(DATA_TINT_COLOR);
    }

    @Override
    public void tick() {
        if (isStaticProjectile()) this.setDeltaMovement(Vec3.ZERO);
        super.tick();
        if (isStaticProjectile()) this.setDeltaMovement(Vec3.ZERO);

        ticksAlive++;
        int maxLifetime = this.entityData.get(DATA_LIFETIME);

        debugTickRecord();

        // Static projectile behaviours (fields, explosions, walls, holes, swarms...).
        if (isStaticProjectile() && this.level() instanceof ServerLevel serverLevel) {
            if (ticksAlive == 1) {
                StaticProjectileBehaviors.handleSpawn(serverLevel, this);
                if (this.isRemoved()) return;
            } else {
                StaticProjectileBehaviors.handleTick(serverLevel, this);
            }
        }

        // Timer trigger countdown
        if (timerDelay > 0) {
            timerDelay--;
            if (timerDelay == 0 && hasPayload() && payloads.containsKey(TriggerType.TIMER)) {
                Vec3 pos = this.position();
                Vec3 dir = payloadDirection();
                firePayloadAt(pos, dir, payloads.get(TriggerType.TIMER));
            }
        }

        if (ticksAlive > maxLifetime) {
            if (isStaticProjectile() && this.level() instanceof ServerLevel serverLevel) {
                StaticProjectileBehaviors.handleExpire(serverLevel, this);
            }
            fireDeathPayloads();
            debugOnRemove("timeout age=" + ticksAlive);
            this.discard();
            return;
        }

        if (!isStaticProjectile()) {
            applyHoming();
            applyPathMovement();
            applyGravityModifier();
            emitTrail();
        }

        if (this.entityData.get(DATA_LIGHT)) {
            this.level().addParticle(ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }

        if (this.level().isClientSide) {
            this.level().addParticle(ParticleTypes.ENCHANT, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
        }
    }

    /** Homing behaviour, refined by homingType when present. */
    private void applyHoming() {
        if (!this.entityData.get(DATA_HOMING)) return;
        float strength = this.entityData.get(DATA_HOMING_STRENGTH);
        double range = 15.0;
        if ("short".equals(homingType)) { strength = Math.max(strength, 0.35f); range = 8.0; }
        else if ("full".equals(homingType)) { strength = Math.max(strength, 0.6f); range = 20.0; }
        else if ("rotate".equals(homingType)) { strength = 0.15f; range = 12.0; }
        else if ("area".equals(homingType)) { range = 30.0; }
        else if ("projectile".equals(homingType)) { homeToProjectiles(range); return; }

        LivingEntity target = findNearestTarget(range);
        if (target != null) {
            Vec3 currentVel = this.getDeltaMovement();
            Vec3 targetDir = new Vec3(target.getX() - this.getX(),
                target.getEyeY() - this.getY(), target.getZ() - this.getZ()).normalize();
            Vec3 newVel = currentVel.add(targetDir.scale(strength * 0.1))
                .normalize().scale(currentVel.length());
            this.setDeltaMovement(newVel);
        }
    }

    /** Home toward other projectiles instead of living entities. */
    private void homeToProjectiles(double range) {
        SpellProjectileEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (SpellProjectileEntity other : this.level().getEntitiesOfClass(
                SpellProjectileEntity.class, this.getBoundingBox().inflate(range))) {
            if (other == this) continue;
            Entity owner = this.getOwner();
            if (owner != null && other.getOwner() == owner) continue;
            double dist = this.distanceToSqr(other);
            if (dist < bestDist) { bestDist = dist; best = other; }
        }
        if (best != null) {
            Vec3 vel = this.getDeltaMovement();
            Vec3 dir = best.position().subtract(this.position()).normalize();
            this.setDeltaMovement(vel.add(dir.scale(0.06)).normalize().scale(vel.length()));
        }
    }

    /** Sine / orbit / spiral / pingpong flight-path adjustments. */
    private void applyPathMovement() {
        if (pathType.isEmpty() || pathAmp <= 0.0f) return;
        Vec3 vel = this.getDeltaMovement();
        double len = vel.length();
        if (len < 0.01) return;
        switch (pathType) {
            case "sine" -> {
                pathPhase += 0.22f;
                Vec3 dir = vel.normalize();
                Vec3 right = dir.yRot((float) (Math.PI / 2));
                this.setDeltaMovement(right.scale(Math.sin(pathPhase) * pathAmp)
                    .add(dir.scale(len)));
            }
            case "orbit", "spiral" -> {
                pathPhase += 0.08f;
                this.setDeltaMovement(vel.yRot((float) Math.sin(pathPhase) * 0.04f));
            }
            case "pingpong" -> {
                if (this.ticksAlive % 60 == 0) {
                    this.setDeltaMovement(new Vec3(-vel.x, vel.y, -vel.z));
                }
            }
            case "avoiding" -> {
                LivingEntity target = findNearestTarget(6.0);
                if (target != null) {
                    Vec3 away = this.position().subtract(target.position()).normalize();
                    this.setDeltaMovement(vel.add(away.scale(0.12)).normalize().scale(len));
                }
            }
            default -> { }
        }
    }

    /** Apply a gravity multiplier (0 = no gravity, default 1). */
    private void applyGravityModifier() {
        if (gravityModifier == 1.0f || isStaticProjectile()) return;
        Vec3 vel = this.getDeltaMovement();
        this.setDeltaMovement(new Vec3(vel.x, vel.y - 0.04 * (1.0f - gravityModifier), vel.z));
    }

    /** Emit a material/particle trail behind the projectile. */
    private void emitTrail() {
        if (trail.isEmpty()) return;
        if (this.ticksAlive % 3 != 0) return;
        Vec3 pos = this.position();
        switch (trail) {
            case "fire" -> this.level().addParticle(ParticleTypes.FLAME, pos.x, pos.y, pos.z, 0, 0, 0);
            case "burn" -> this.level().addParticle(ParticleTypes.SMOKE, pos.x, pos.y, pos.z, 0, 0, 0);
            case "rainbow" -> this.level().addParticle(ParticleTypes.WAX_ON, pos.x, pos.y, pos.z, 0, 0, 0);
            case "spark" -> this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 0, 0, 0);
            case "water", "blood", "oil", "acid", "poison", "gunpowder" ->
                placeTrailFluid(pos);
            default -> this.level().addParticle(ParticleTypes.ENCHANT, pos.x, pos.y, pos.z, 0, 0, 0);
        }
    }

    private void placeTrailFluid(Vec3 pos) {
        if (!(this.level() instanceof ServerLevel server)) return;
        FluidType type = switch (trail) {
            case "blood" -> FluidType.BLOOD;
            case "oil" -> FluidType.OIL;
            case "acid" -> FluidType.ACID;
            case "poison" -> FluidType.POISON;
            case "gunpowder" -> FluidType.THIN_LIQUID;
            default -> FluidType.WATER;
        };
        StaticProjectileBehaviors.placeFluid(server,
            BlockPos.containing(pos).below(), type, 3);
    }

    private LivingEntity findNearestTarget(double range) {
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
        // A penetrating projectile only damages each target once.
        if (penetrating && penetratedTargets.containsKey(target.getUUID())) return;
        if (penetrating) penetratedTargets.put(target.getUUID(), true);
        
        int damage = this.entityData.get(DATA_DAMAGE);
        
        String spellId = this.entityData.get(DATA_SPELL_ID);
        if ("healing_circle".equals(spellId)) {
            if (target instanceof LivingEntity living) {
                living.heal(4.0f);
                living.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0));
            }
        } else {
            if (target instanceof LivingEntity living) {
                if (owner instanceof LivingEntity ownerLiving) {
                    living.hurt(this.damageSources().indirectMagic(this, ownerLiving), damage);
                } else {
                    living.hurt(this.damageSources().magic(), damage);
                }
            }
        }

        applyHitEffect(target);

        float explosionRadius = this.entityData.get(DATA_EXPLOSION_RADIUS);

        fireHitPayload(result);

        if (explosionRadius > 0) {
            this.level().explode(this, this.getX(), this.getY(), this.getZ(), explosionRadius, Level.ExplosionInteraction.MOB);
        }

        // Piercing / penetrating projectiles keep flying.
        if (piercing || penetrating) {
            debugOnRemove("hit_entity_pierce");
            return;
        }

        // Fire DEATH payloads before projectile is discarded
        fireDeathPayloads();
        debugOnRemove("hit_entity");
        this.discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);

        String materialBlockId = this.entityData.get(DATA_MATERIAL_BLOCK_ID);
        if (!materialBlockId.isEmpty()) {
            fireHitPayload(result);
            if (!this.level().isClientSide) {
                placeMaterialBlock(materialBlockId, result);
            }
            fireDeathPayloads();
            debugOnRemove("material_placed block=" + materialBlockId);
            this.discard();
            return;
        }

        // Fire HIT payloads only on first impact
        fireHitPayload(result);

        float explosionRadius = this.entityData.get(DATA_EXPLOSION_RADIUS);
        if (explosionRadius > 0) {
            this.level().explode(this, this.getX(), this.getY(), this.getZ(), explosionRadius, Level.ExplosionInteraction.MOB);
        }

        // Bouncing projectiles reflect off terrain instead of dying.
        if (bouncesLeft > 0 && this.level() instanceof ServerLevel server) {
            bounceOff(result);
            bouncesLeft--;
            return;
        }

        // Fire DEATH payloads before projectile is discarded
        fireDeathPayloads();
        debugOnRemove("hit_block");
        this.discard();
    }

    /** Reflect the projectile velocity off the hit block face. */
    private void bounceOff(BlockHitResult result) {
        Vec3 vel = this.getDeltaMovement();
        Direction face = result.getDirection();
        Vec3 normal = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
        double dot = vel.dot(normal);
        if (Math.abs(dot) < 0.05) {
            dot = 0.05 * Math.signum(dot == 0 ? 1 : dot);
        }
        this.setDeltaMovement(vel.subtract(normal.scale(2 * dot)).scale(0.8));
        this.level().addParticle(ParticleTypes.CRIT, this.getX(), this.getY(), this.getZ(), 0, 0, 0);
    }

    /** Apply an on-hit side effect (status / explosion / lightning / ...). */
    private void applyHitEffect(Entity target) {
        if (hitEffect.isEmpty() || !(target instanceof LivingEntity living)) return;
        switch (hitEffect) {
            case "fire" -> living.igniteForSeconds(4);
            case "poison" -> living.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
            case "freeze" -> living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 2));
            case "blindness" -> living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
            case "berserk" -> {
                living.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 100, 0));
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 100, 0));
            }
            case "petrify" -> living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 5));
            case "polymorph", "sheep" -> {
                living.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 200, 0));
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 3));
            }
            case "lightning" -> {
                living.hurt(this.damageSources().lightningBolt(), 6.0f);
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
            }
            case "explosion" -> this.level().explode(this,
                target.getX(), target.getY(), target.getZ(), 2.0f, Level.ExplosionInteraction.MOB);
            case "charm" -> {
                // Friendly-fire immunity stand-in: briefly calm the target.
                living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
            }
            case "glow" -> living.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0));
            case "teleport" -> {
                Vec3 offset = new Vec3((this.random.nextDouble() - 0.5) * 16,
                    this.random.nextDouble() * 4, (this.random.nextDouble() - 0.5) * 16);
                living.teleportTo(living.getX() + offset.x, living.getY() + offset.y,
                    living.getZ() + offset.z);
            }
            default -> { }
        }
        if (knockback > 0.0f) {
            Vec3 push = living.position().subtract(this.position()).normalize().scale(knockback);
            living.setDeltaMovement(living.getDeltaMovement().add(push));
        }
    }

    private void fireHitPayload(HitResult result) {
        if (!hasHit && hasPayload() && payloads.containsKey(TriggerType.HIT)) {
            hasHit = true;
            Vec3 hitPos = result.getLocation();
            Vec3 dir = payloadDirection();
            firePayloadAt(hitPos, dir, payloads.get(TriggerType.HIT));
        }
    }

    /**
     * Fire DEATH trigger payloads if present. Safe to call regardless of
     * whether this projectile has payloads — it silently no-ops when empty.
     */
    private void fireDeathPayloads() {
        if (hasPayload() && payloads.containsKey(TriggerType.DEATH)) {
            Vec3 pos = this.position();
            Vec3 dir = payloadDirection();
            firePayloadAt(pos, dir, payloads.get(TriggerType.DEATH));
        }
    }

    private Vec3 payloadDirection() {
        Vec3 movement = this.getDeltaMovement();
        return movement.lengthSqr() > 1.0E-8 ? movement.normalize() : launchDirection;
    }

    /**
     * Fire payload spells at the given position, using parentDir as the
     * local forward axis for the payload's coordinate system.
     *
     * This implements the user's requirement: "触发的法术块应用本法术的坐标系"
     * — payloads orient themselves relative to the parent projectile's direction,
     * not the original player look angle.
     */
    private void firePayloadAt(Vec3 hitPos, Vec3 parentDir,
                               List<CastContext.LoadedSpell> payloadSpells) {
        if (payloadSpells == null || payloadSpells.isEmpty()) return;
        if (!(this.level() instanceof ServerLevel serverLevel)) return;

        Entity owner = this.getOwner();
        if (!(owner instanceof LivingEntity shooter)) return;

        int start = 0;
        while (start < payloadSpells.size()) {
            int groupId = payloadSpells.get(start).groupId;
            int end = start + 1;
            while (end < payloadSpells.size() && payloadSpells.get(end).groupId == groupId) end++;

            CastContext.LoadedSpell first = payloadSpells.get(start);
            List<Vec3> directions = MulticastShapeCalculator.calculateShapeDirections(
                first.shape, end - start, parentDir, first.shapeSpread);
            for (int i = start; i < end; i++) {
                CastContext.LoadedSpell payload = payloadSpells.get(i);
                Vec3 dir = applyPayloadSpread(
                    directions.get((i - start) % directions.size()), payload.spread);
                SpellProjectileEntity proj = new SpellProjectileEntity(
                    serverLevel, hitPos, dir, payload.spellData, shooter);
                proj.multiplySpeed(payload.wandSpeedMultiplier);
                com.noitacraft.noiracraftmod.spell.SpellCasterEngine.applyExecutionData(
                    proj, payload.spellData.execution());

                for (SpellModifierData mod : payload.modifiers) {
                    com.noitacraft.noiracraftmod.spell.SpellCasterEngine.applyModifier(proj, mod);
                }
                if (payload.sourceStack.getItem() instanceof com.noitacraft.noiracraftmod.spell.material.MaterialSpellItem materialItem) {
                    com.noitacraft.noiracraftmod.spell.material.MaterialSpellData material =
                        materialItem.getMaterialData(payload.sourceStack);
                    proj.setMaterialBlockId(material.blockId());
                    proj.setTintColor(material.tintColor());
                    if (shooter instanceof Player player) {
                        proj.setCaster(player, this.castHand);
                    }
                }
                if (payload.hasPayload()) {
                    proj.setPayloads(payload.payloads, payload.timerDelayTicks);
                }
                serverLevel.addFreshEntity(proj);
            }
            start = end;
        }
    }

    private Vec3 applyPayloadSpread(Vec3 direction, float spread) {
        if (spread <= 0.0f) return direction;
        float radians = (float) Math.toRadians(spread);
        float yaw = (this.random.nextFloat() - 0.5f) * radians;
        float pitch = (this.random.nextFloat() - 0.5f) * radians * 0.5f;
        return direction.yRot(yaw).xRot(pitch);
    }

    /**
     * Constructor for payload-fired projectiles at a specific position.
     */
    public SpellProjectileEntity(Level level, Vec3 pos, Vec3 direction,
                                  SpellData spellData, LivingEntity shooter) {
        super(ModEntities.SPELL_PROJECTILE.get(), level);
        this.setOwner(shooter);
        this.setPos(pos.x, pos.y, pos.z);
        this.setSpellData(spellData);
        initializeMotion(direction, spellData);
    }

    private void placeMaterialBlock(String blockId, BlockHitResult result) {
        BlockState spellState = BuiltInRegistries.BLOCK
            .get(ResourceLocation.parse(blockId)).defaultBlockState();
        if (spellState.isAir()) return;

        BlockPos targetPos = result.getBlockPos().relative(result.getDirection());
        BlockState existing = this.level().getBlockState(targetPos);
        boolean placed = false;

        if (BlockStrength.canReplaceExisting(spellState, existing)) {
            if (!existing.isAir()) {
                boolean dropItems = existing.getBlock() != Blocks.BEDROCK;
                this.level().destroyBlock(targetPos, dropItems);
            }
            this.level().setBlock(targetPos, spellState, 3);
            placed = true;
        } else {
            BlockPos[] neighbors = {
                targetPos.above(), targetPos.below(),
                targetPos.north(), targetPos.south(),
                targetPos.east(), targetPos.west()
            };
            for (BlockPos neighbor : neighbors) {
                if (this.level().getBlockState(neighbor).isAir()) {
                    this.level().setBlock(neighbor, spellState, 3);
                    placed = true;
                    break;
                }
            }
        }

        if (placed) {
            consumeMaterialUse(blockId);
        }
    }

    /** Find the source material spell in the caster's wand and consume one use. */
    @SuppressWarnings("unchecked")
    private void consumeMaterialUse(String blockId) {
        if (casterUUID == null || this.level().isClientSide) return;
        ServerLevel serverLevel = (ServerLevel) this.level();
        Player player = serverLevel.getPlayerByUUID(casterUUID);
        if (player == null) return;

        ItemStack wandStack = player.getItemInHand(castHand);
        var type = (net.minecraft.core.component.DataComponentType<WandSpellInventory>)
            ModDataComponents.WAND_SPELLS.get();
        WandSpellInventory inventory = wandStack.get(type);
        if (inventory == null) return;

        for (int i = 0; i < inventory.size(); i++) {
            ItemStack spellStack = inventory.getStack(i);
            if (spellStack.getItem() instanceof MaterialSpellItem matItem) {
                if (matItem.getMaterialData(spellStack).blockId().equals(blockId)) {
                    matItem.consumePlacementUse(spellStack);
                    wandStack.set(type, inventory);
                    return;
                }
            }
        }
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
        tag.putInt("TicksAlive", ticksAlive);
        tag.putBoolean("Homing", this.entityData.get(DATA_HOMING));
        tag.putFloat("HomingStrength", this.entityData.get(DATA_HOMING_STRENGTH));
        tag.putBoolean("Light", this.entityData.get(DATA_LIGHT));
        tag.putFloat("ExplosionRadius", this.entityData.get(DATA_EXPLOSION_RADIUS));
        tag.putFloat("Speed", this.projectileSpeed);
        tag.putDouble("LaunchDirectionX", launchDirection.x);
        tag.putDouble("LaunchDirectionY", launchDirection.y);
        tag.putDouble("LaunchDirectionZ", launchDirection.z);
        tag.putString("MaterialBlockId", this.entityData.get(DATA_MATERIAL_BLOCK_ID));
        tag.putInt("TintColor", this.entityData.get(DATA_TINT_COLOR));
        tag.putBoolean("StaticProjectile", isStaticProjectile());
        if (casterUUID != null) {
            tag.putUUID("CasterUUID", casterUUID);
        }
        tag.putString("CastHand", castHand.name());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_SPELL_ID, tag.getString("SpellId"));
        this.entityData.set(DATA_DAMAGE, tag.getInt("Damage"));
        this.entityData.set(DATA_LIFETIME, tag.getInt("Lifetime"));
        this.ticksAlive = Math.max(0, tag.getInt("TicksAlive"));
        this.entityData.set(DATA_HOMING, tag.getBoolean("Homing"));
        this.entityData.set(DATA_HOMING_STRENGTH, tag.getFloat("HomingStrength"));
        this.entityData.set(DATA_LIGHT, tag.getBoolean("Light"));
        this.entityData.set(DATA_EXPLOSION_RADIUS, tag.getFloat("ExplosionRadius"));
        this.projectileSpeed = tag.getFloat("Speed");
        if (tag.contains("LaunchDirectionX")) {
            this.launchDirection = new Vec3(
                tag.getDouble("LaunchDirectionX"),
                tag.getDouble("LaunchDirectionY"),
                tag.getDouble("LaunchDirectionZ")
            ).normalize();
        }
        this.entityData.set(DATA_MATERIAL_BLOCK_ID, tag.getString("MaterialBlockId"));
        this.entityData.set(DATA_TINT_COLOR, tag.getInt("TintColor"));
        boolean staticProjectile = tag.contains("StaticProjectile")
            ? tag.getBoolean("StaticProjectile")
            : this.projectileSpeed <= 1.0E-6f;
        this.entityData.set(DATA_STATIC_PROJECTILE, staticProjectile);
        this.setNoGravity(staticProjectile);
        if (tag.hasUUID("CasterUUID")) {
            this.casterUUID = tag.getUUID("CasterUUID");
        }
        if (tag.contains("CastHand")) {
            this.castHand = InteractionHand.valueOf(tag.getString("CastHand"));
        }
    }

    // ========== Debug hooks ==========

    private int debugTickCounter = 0;
    private static final int DEBUG_TICK_INTERVAL = 5;

    private void debugOnSpawn(Vec3 direction, float speed) {
        if (!com.noitacraft.noiracraftmod.Config.debugEnabled()) return;

        String spellId = this.entityData.get(DATA_SPELL_ID);
        String materialBlockId = this.entityData.get(DATA_MATERIAL_BLOCK_ID);

        int hit = hasPayload() && payloads.containsKey(TriggerType.HIT) ? payloads.get(TriggerType.HIT).size() : 0;
        int timer = hasPayload() && payloads.containsKey(TriggerType.TIMER) ? payloads.get(TriggerType.TIMER).size() : 0;
        int death = hasPayload() && payloads.containsKey(TriggerType.DEATH) ? payloads.get(TriggerType.DEATH).size() : 0;

        DebugTracker.getInstance().onProjectileSpawn(new DebugSnapshots.ProjectileSnapshot(
            getUUID(), spellId,
            isStaticProjectile() ? SpellType.STATIC_PROJECTILE : SpellType.PROJECTILE,
            level().getGameTime(),
            position(), direction, speed,
            new ArrayList<>(),
            materialBlockId != null ? materialBlockId : "",
            hit, timer, death,
            new ArrayList<>()));
    }

    private void debugTickRecord() {
        if (!com.noitacraft.noiracraftmod.Config.debugEnabled()) return;

        debugTickCounter++;
        if (debugTickCounter % DEBUG_TICK_INTERVAL != 0) return;

        DebugTracker.getInstance().onProjectileEvent(getUUID(),
            DebugSnapshots.ProjectileEvent.tick(level().getGameTime(), position(), getDeltaMovement()));

        // Trail particles
        if (com.noitacraft.noiracraftmod.Config.debugProjectileTrail() && level().isClientSide) {
            level().addParticle(net.minecraft.core.particles.ParticleTypes.END_ROD,
                getX(), getY(), getZ(), 0, 0, 0);
        }
    }

    private void debugOnRemove(String reason) {
        if (!com.noitacraft.noiracraftmod.Config.debugEnabled()) return;
        DebugTracker.getInstance().onProjectileRemoved(getUUID(), reason);
    }
}
