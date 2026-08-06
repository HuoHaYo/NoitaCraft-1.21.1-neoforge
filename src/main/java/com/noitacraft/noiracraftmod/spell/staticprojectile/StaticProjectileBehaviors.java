package com.noitacraft.noiracraftmod.spell.staticprojectile;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

import com.noitacraft.noiracraftmod.entity.ElectricChargeEntity;
import com.noitacraft.noiracraftmod.entity.HazardEntity;
import com.noitacraft.noiracraftmod.entity.ModEntities;
import com.noitacraft.noiracraftmod.entity.SpellProjectileEntity;
import com.noitacraft.noiracraftmod.entity.SwarmMinionEntity;
import com.noitacraft.noiracraftmod.fluid.FluidBlock;
import com.noitacraft.noiracraftmod.fluid.FluidBlockEntity;
import com.noitacraft.noiracraftmod.fluid.FluidData;
import com.noitacraft.noiracraftmod.fluid.FluidType;
import com.noitacraft.noiracraftmod.fluid.ModFluidBlocks;
import com.noitacraft.noiracraftmod.spell.ModSpells;
import com.noitacraft.noiracraftmod.spell.SpellData;
import com.noitacraft.noiracraftmod.spell.SpellItem;
import com.noitacraft.noiracraftmod.spell.SpellType;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredItem;

import org.joml.Vector3f;

/**
 * Server-side behaviours for static projectile spells. Each behaviour is looked
 * up by lower-cased spell id and dispatched from {@code SpellProjectileEntity}.
 *
 * <p>The behaviours below adapt the Noita static-projectile families to the
 * Minecraft entity model: instant behaviours (explosions, detonators, swarms)
 * run once on spawn, persistent behaviours (fields, clouds, walls, holes, rain)
 * tick for the spell's {@code lifetime_ticks} and may clean up on expiry.</p>
 *
 * <p>Documented adaptations: block-scale fluid placement instead of per-pixel
 * simulation; mob-contact damage zones for particle walls; and polymorph only
 * converts non-player mobs (players receive a cosmetic slow + invisibility).</p>
 */
public final class StaticProjectileBehaviors {
    private static final Random RANDOM = new Random();
    private static final Vector3f WALL_COLOR = new Vector3f(0.2f, 0.9f, 0.2f);

    private static final Map<String, StaticProjectileBehavior> BEHAVIORS = buildBehaviors();

    private StaticProjectileBehaviors() {}

    // ---------------------------------------------------------------------
    // Public dispatch
    // ---------------------------------------------------------------------

    public static boolean hasBehavior(String spellId) {
        return BEHAVIORS.containsKey(normalize(spellId));
    }

    public static void handleSpawn(ServerLevel level, SpellProjectileEntity entity) {
        StaticProjectileBehavior behavior = BEHAVIORS.get(normalize(entity.getSpellId()));
        if (behavior == null) return;
        behavior.onSpawn(level, entity);
        if (behavior.instant() && !entity.isRemoved()) {
            entity.discard();
        }
    }

    public static void handleTick(ServerLevel level, SpellProjectileEntity entity) {
        StaticProjectileBehavior behavior = BEHAVIORS.get(normalize(entity.getSpellId()));
        if (behavior == null || behavior.instant()) return;
        behavior.onTick(level, entity);
    }

    public static void handleExpire(ServerLevel level, SpellProjectileEntity entity) {
        StaticProjectileBehavior behavior = BEHAVIORS.get(normalize(entity.getSpellId()));
        if (behavior == null) return;
        behavior.onExpire(level, entity);
    }

    private static String normalize(String id) {
        return id == null ? "" : id.toLowerCase(Locale.ROOT);
    }

    // ---------------------------------------------------------------------
    // Registry
    // ---------------------------------------------------------------------

    private static Map<String, StaticProjectileBehavior> buildBehaviors() {
        Map<String, StaticProjectileBehavior> map = new HashMap<>();

        // --- 1.2.3 field family: instant explosions ---
        map.put("explosion", new ExplosionBehavior(3.0f, true, false, null, null));
        map.put("explosion_light", new ExplosionBehavior(3.0f, false, false, null, null));
        map.put("fire_blast", new ExplosionBehavior(3.0f, true, true, null, null));
        map.put("poison_blast", new ExplosionBehavior(3.0f, true, false, MobEffects.POISON, null));
        map.put("alcohol_blast", new ExplosionBehavior(3.0f, true, false, null, FluidType.ALCOHOL));
        map.put("thunder_blast", new ThunderBlastBehavior());

        // --- 1.2.3 field family: persistent effect fields ---
        map.put("purple_explosion_field", new PurpleExplosionFieldBehavior());
        map.put("berserk_field", new EffectFieldBehavior(MobEffects.DAMAGE_BOOST, 1, 3.0f));
        map.put("polymorph_field", new PolymorphFieldBehavior(false));
        map.put("chaos_polymorph_field", new PolymorphFieldBehavior(true));
        map.put("electrocution_field", new ElectrocutionFieldBehavior());
        map.put("freeze_field", new EffectFieldBehavior(MobEffects.MOVEMENT_SLOWDOWN, 2, 3.0f));
        map.put("regeneration_field", new EffectFieldBehavior(MobEffects.REGENERATION, 1, 3.0f));
        map.put("teleportation_field", new TeleportationFieldBehavior());
        map.put("levitation_field", new EffectFieldBehavior(MobEffects.LEVITATION, 1, 3.0f));
        map.put("telepathy_field", new EffectFieldBehavior(MobEffects.GLOWING, 0, 4.0f));
        map.put("shield_field", new EffectFieldBehavior(MobEffects.ABSORPTION, 1, 3.0f));
        map.put("projectile_transmutation_field", new ProjectileTransmutationFieldBehavior());
        map.put("projectile_thunder_field", new ProjectileThunderFieldBehavior());
        map.put("projectile_gravity_field", new ProjectileGravityFieldBehavior());

        // --- vacuums ---
        map.put("vacuum_powder", new VacuumBehavior(VacuumBehavior.Mode.POWDER));
        map.put("vacuum_liquid", new VacuumBehavior(VacuumBehavior.Mode.LIQUID));
        map.put("vacuum_entities", new VacuumBehavior(VacuumBehavior.Mode.ENTITIES));

        // --- 1.2.3 field family: clouds ---
        map.put("cloud_water", new CloudBehavior(FluidType.WATER));
        map.put("cloud_oil", new CloudBehavior(FluidType.OIL));
        map.put("cloud_blood", new CloudBehavior(FluidType.BLOOD));
        map.put("cloud_acid", new CloudBehavior(FluidType.ACID));
        map.put("cloud_thunder", new CloudBehavior(null));

        // --- 1.2.3 field family: element circles around the caster ---
        map.put("circle_fire", new CircleBehavior(CircleBehavior.Material.FIRE));
        map.put("circle_acid", new CircleBehavior(CircleBehavior.Material.ACID));
        map.put("circle_oil", new CircleBehavior(CircleBehavior.Material.OIL));
        map.put("circle_water", new CircleBehavior(CircleBehavior.Material.WATER));

        // --- 1.2.3 field family: seas of material ---
        map.put("sea_of_water", new SeaBehavior(SeaBehavior.Material.WATER));
        map.put("sea_of_lava", new SeaBehavior(SeaBehavior.Material.LAVA));
        map.put("sea_of_oil", new SeaBehavior(SeaBehavior.Material.OIL));
        map.put("sea_of_alcohol", new SeaBehavior(SeaBehavior.Material.ALCOHOL));
        map.put("sea_of_acid", new SeaBehavior(SeaBehavior.Material.ACID));
        map.put("sea_of_swamp", new SeaBehavior(SeaBehavior.Material.SWAMP));
        map.put("sea_of_acid_gas", new SeaBehavior(SeaBehavior.Material.ACID_GAS));
        map.put("sea_of_mimic", new SeaBehavior(SeaBehavior.Material.MIMIC));

        // --- 1.2.4 walls ---
        map.put("wall_horizontal", new WallBehavior(WallBehavior.Shape.HORIZONTAL));
        map.put("wall_vertical", new WallBehavior(WallBehavior.Shape.VERTICAL));
        map.put("wall_square", new WallBehavior(WallBehavior.Shape.SQUARE));

        // --- 1.2.5 black / white holes ---
        map.put("black_hole_big", new HoleBehavior(true, false));
        map.put("white_hole_big", new HoleBehavior(false, false));
        map.put("black_hole_giga", new HoleBehavior(true, true));
        map.put("white_hole_giga", new HoleBehavior(false, true));

        // --- 1.2.6 misc ---
        map.put("bomb_detonator", new BombDetonatorBehavior());
        map.put("destruction", new DestructionBehavior());
        map.put("mass_polymorph", new MassPolymorphBehavior());
        map.put("random_static_projectile", new RandomStaticProjectileBehavior());
        map.put("meteor_rain", new RainBehavior(RainBehavior.Kind.METEOR));
        map.put("worm_rain", new RainBehavior(RainBehavior.Kind.WORM));
        map.put("showtime", new ShowtimeBehavior());

        // --- 1.2.7 swarms ---
        map.put("swarm_fly", new SwarmBehavior(4, 15, 2.0f, false));
        map.put("swarm_firebug", new SwarmBehavior(3, 25, 3.0f, false));
        map.put("swarm_wasp", new SwarmBehavior(5, 35, 4.0f, false));
        map.put("friend_fly", new SwarmBehavior(1, 15, 1.0f, true));

        return map;
    }

    // ---------------------------------------------------------------------
    // Shared helpers
    // ---------------------------------------------------------------------

    private static LivingEntity owner(SpellProjectileEntity entity) {
        Entity owner = entity.getOwner();
        return owner instanceof LivingEntity living ? living : null;
    }

    private static void explode(ServerLevel level, Entity source, Vec3 pos,
                                float radius, boolean destroysBlocks) {
        level.explode(source, pos.x, pos.y, pos.z, radius,
            destroysBlocks ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
    }

    private static List<LivingEntity> livingInRange(Level level, Vec3 pos, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class,
            AABB.ofSize(pos, radius * 2, radius * 2, radius * 2));
    }

    private static void applyEffect(LivingEntity entity, Holder<MobEffect> effect,
                                    int durationTicks, int amplifier) {
        entity.addEffect(new MobEffectInstance(effect, durationTicks, amplifier));
    }

    private static Vec3 randomOffset(double radius) {
        return new Vec3(
            (RANDOM.nextDouble() - 0.5) * 2 * radius,
            (RANDOM.nextDouble() - 0.5) * 2 * radius,
            (RANDOM.nextDouble() - 0.5) * 2 * radius);
    }

    private static Vec3 randomHorizontalOffset(double radius) {
        double angle = RANDOM.nextDouble() * Math.PI * 2;
        double dist = RANDOM.nextDouble() * radius;
        return new Vec3(Math.cos(angle) * dist, 0, Math.sin(angle) * dist);
    }

    private static void placeFluid(ServerLevel level, BlockPos pos, FluidType type, int volume) {
        BlockState state = level.getBlockState(pos);
        if (!state.isAir() && !state.canBeReplaced()) return;
        if (state.getBlock() instanceof FluidBlock) return;
        level.setBlockAndUpdate(pos, ModFluidBlocks.FLUID_BLOCK.get().defaultBlockState());
        if (level.getBlockEntity(pos) instanceof FluidBlockEntity entity) {
            entity.setFluidData(new FluidData(type.id(), volume));
            entity.setFluidType(type);
            level.setBlock(pos, entity.getBlockState().setValue(FluidBlock.VOLUME, volume), 2);
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.3 — instant explosions
    // ---------------------------------------------------------------------

    private static final class ExplosionBehavior implements StaticProjectileBehavior {
        private final float radius;
        private final boolean destroysBlocks;
        private final boolean fire;
        private final Holder<MobEffect> statusEffect;
        private final FluidType splashFluid;

        ExplosionBehavior(float radius, boolean destroysBlocks, boolean fire,
                          Holder<MobEffect> statusEffect, FluidType splashFluid) {
            this.radius = radius;
            this.destroysBlocks = destroysBlocks;
            this.fire = fire;
            this.statusEffect = statusEffect;
            this.splashFluid = splashFluid;
        }

        @Override
        public boolean instant() {
            return true;
        }

        @Override
        public void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 pos = entity.position();
            explode(level, entity, pos, radius, destroysBlocks);
            LivingEntity owner = owner(entity);

            if (fire) {
                for (LivingEntity target : livingInRange(level, pos, radius)) {
                    target.igniteForSeconds(4);
                }
            }
            if (statusEffect != null) {
                for (LivingEntity target : livingInRange(level, pos, radius)) {
                    if (target == owner) continue;
                    applyEffect(target, statusEffect, 100, 1);
                }
            }
            if (splashFluid != null) {
                for (int i = 0; i < 8; i++) {
                    Vec3 off = pos.add(randomOffset(radius));
                    placeFluid(level, BlockPos.containing(off), splashFluid, 4);
                }
            }

            level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z,
                1, 0, 0, 0, 0);
            if (fire) {
                level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z,
                    14, radius, radius, radius, 0.02);
            }
        }
    }

    private static final class ThunderBlastBehavior implements StaticProjectileBehavior {
        @Override
        public boolean instant() {
            return true;
        }

        @Override
        public void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 pos = entity.position();
            explode(level, entity, pos, 3.0f, true);

            Entity source = entity.getOwner();
            UUID ownerId = source != null ? source.getUUID() : null;

            int charges = 7 + RANDOM.nextInt(4);
            for (int i = 0; i < charges; i++) {
                Vec3 off = pos.add(randomOffset(1.0));
                ElectricChargeEntity charge =
                    new ElectricChargeEntity(ModEntities.ELECTRIC_CHARGE.get(), level);
                charge.setPos(off.x, off.y, off.z);
                charge.configure(ownerId, 15 + RANDOM.nextInt(11));
                level.addFreshEntity(charge);
            }

            for (LivingEntity target : livingInRange(level, pos, 6.0)) {
                if (source != null && target == source) continue;
                target.hurt(level.damageSources().lightningBolt(), 8.0f);
            }

            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z,
                30, 3, 3, 3, 0.1);
        }
    }

    private static final class PurpleExplosionFieldBehavior implements StaticProjectileBehavior {
        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            if (entity.getTicksAlive() % 11 != 0) return;
            Vec3 pos = entity.position();
            for (int i = 0; i < 3; i++) {
                Vec3 off = pos.add(randomOffset(4.0));
                placeFluid(level, BlockPos.containing(off), FluidType.POISON, 4);
            }
            for (LivingEntity target : livingInRange(level, pos, 4.0)) {
                applyEffect(target, MobEffects.POISON, 80, 1);
            }
            level.sendParticles(ParticleTypes.WITCH, pos.x, pos.y + 0.5, pos.z,
                2, 2, 2, 2, 0);
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.3 — persistent effect fields
    // ---------------------------------------------------------------------

    private static final class EffectFieldBehavior implements StaticProjectileBehavior {
        private final Holder<MobEffect> effect;
        private final int amplifier;
        private final float radius;

        EffectFieldBehavior(Holder<MobEffect> effect, int amplifier, float radius) {
            this.effect = effect;
            this.amplifier = amplifier;
            this.radius = radius;
        }

        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            if (entity.getTicksAlive() % 15 != 0) return;
            Vec3 pos = entity.position();
            for (LivingEntity target : livingInRange(level, pos, radius)) {
                applyEffect(target, effect, 60, amplifier);
            }
            level.sendParticles(ParticleTypes.ENCHANT, pos.x, pos.y + 0.5, pos.z,
                4, radius, radius, radius, 0);
        }
    }

    private static final class ElectrocutionFieldBehavior implements StaticProjectileBehavior {
        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            if (entity.getTicksAlive() % 15 != 0) return;
            Vec3 pos = entity.position();
            for (LivingEntity target : livingInRange(level, pos, 3.5)) {
                target.hurt(level.damageSources().lightningBolt(), 4.0f);
                applyEffect(target, MobEffects.MOVEMENT_SLOWDOWN, 60, 3);
            }
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z,
                6, 3, 3, 3, 0.1);
        }
    }

    private static final class TeleportationFieldBehavior implements StaticProjectileBehavior {
        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            if (entity.getTicksAlive() % 40 != 0) return;
            Vec3 pos = entity.position();
            for (LivingEntity target : livingInRange(level, pos, 4.0)) {
                Vec3 offset = randomHorizontalOffset(15.0);
                Vec3 newPos = target.position().add(offset).add(0, 1, 0);
                target.teleportTo(newPos.x, newPos.y, newPos.z);
            }
            level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y, pos.z,
                10, 4, 4, 4, 0.1);
        }
    }

    private static final class ProjectileTransmutationFieldBehavior implements StaticProjectileBehavior {
        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 pos = entity.position();
            LivingEntity owner = owner(entity);
            for (SpellProjectileEntity projectile : level.getEntitiesOfClass(
                    SpellProjectileEntity.class, AABB.ofSize(pos, 8, 8, 8))) {
                if (projectile == entity) continue;
                Entity projectileOwner = projectile.getOwner();
                if (projectileOwner != null && owner != null
                        && projectileOwner.getUUID().equals(owner.getUUID())) continue;
                if (projectile.isStaticProjectile()) continue;
                level.sendParticles(ParticleTypes.SPIT, projectile.getX(),
                    projectile.getY(), projectile.getZ(), 4, 0.2, 0.2, 0.2, 0.05);
                projectile.discard();
            }
        }
    }

    private static final class ProjectileThunderFieldBehavior implements StaticProjectileBehavior {
        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            if (entity.getTicksAlive() % 20 != 0) return;
            Vec3 pos = entity.position();
            List<LivingEntity> targets = livingInRange(level, pos, 4.0);
            if (targets.isEmpty()) return;
            LivingEntity target = targets.get(RANDOM.nextInt(targets.size()));
            target.hurt(level.damageSources().lightningBolt(), 5.0f);
            applyEffect(target, MobEffects.MOVEMENT_SLOWDOWN, 40, 2);
            Vec3 t = target.position();
            for (int i = 0; i <= 8; i++) {
                double f = i / 8.0;
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    pos.x + (t.x - pos.x) * f,
                    pos.y + 1 + (t.y - pos.y) * f,
                    pos.z + (t.z - pos.z) * f,
                    1, 0, 0, 0, 0.02);
            }
        }
    }

    private static final class ProjectileGravityFieldBehavior implements StaticProjectileBehavior {
        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 pos = entity.position();
            for (SpellProjectileEntity projectile : level.getEntitiesOfClass(
                    SpellProjectileEntity.class, AABB.ofSize(pos, 12, 12, 12))) {
                if (projectile == entity || projectile.isStaticProjectile()) continue;
                Vec3 toCenter = pos.subtract(projectile.position());
                double dist = toCenter.lengthSqr();
                if (dist < 0.01) continue;
                Vec3 pull = toCenter.normalize().scale(0.08 / Math.sqrt(dist));
                projectile.setDeltaMovement(projectile.getDeltaMovement().add(pull));
            }
        }
    }

    private static final class PolymorphFieldBehavior implements StaticProjectileBehavior {
        private final boolean chaos;
        private final PolymorphTracker tracker = new PolymorphTracker();

        PolymorphFieldBehavior(boolean chaos) {
            this.chaos = chaos;
        }

        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            tracker.tick(level);
            if (entity.getTicksAlive() % 20 != 0) return;
            Vec3 pos = entity.position();
            for (LivingEntity target : livingInRange(level, pos, 4.0)) {
                if (target instanceof Player || tracker.contains(target.getUUID())) continue;
                tracker.polymorph(level, target, morphType(), 200);
            }
        }

        @Override
        public void onExpire(ServerLevel level, SpellProjectileEntity entity) {
            tracker.restoreAll(level);
        }

        private EntityType<?> morphType() {
            if (!chaos) return EntityType.SHEEP;
            return switch (RANDOM.nextInt(5)) {
                case 0 -> EntityType.SHEEP;
                case 1 -> EntityType.COW;
                case 2 -> EntityType.PIG;
                case 3 -> EntityType.CHICKEN;
                default -> EntityType.RABBIT;
            };
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.3 — vacuums
    // ---------------------------------------------------------------------

    private static final class VacuumBehavior implements StaticProjectileBehavior {
        enum Mode { POWDER, LIQUID, ENTITIES }

        private final Mode mode;

        VacuumBehavior(Mode mode) {
            this.mode = mode;
        }

        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 pos = entity.position();
            if (mode == Mode.LIQUID && entity.getTicksAlive() % 5 == 0) {
                // Suck up nearby fluid sources.
                for (int x = -3; x <= 3; x++) {
                    for (int y = -2; y <= 2; y++) {
                        for (int z = -3; z <= 3; z++) {
                            BlockPos p = entity.blockPosition().offset(x, y, z);
                            if (level.getBlockState(p).getBlock() instanceof FluidBlock) {
                                level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                            }
                        }
                    }
                }
            }

            double range = mode == Mode.ENTITIES ? 8.0 : 6.0;
            AABB box = AABB.ofSize(pos, range * 2, range * 2, range * 2);
            for (Entity target : level.getEntities(null, box)) {
                if (target == entity) continue;
                if (target instanceof SpellProjectileEntity) continue;
                if (mode == Mode.ENTITIES) {
                    if (target instanceof Player player && player.isCreative()) continue;
                } else if (!(target instanceof net.minecraft.world.entity.item.ItemEntity)) {
                    continue;
                }
                Vec3 toCenter = pos.subtract(target.position());
                double dist = toCenter.length();
                if (dist < 0.5) continue;
                double strength = mode == Mode.ENTITIES ? 0.12 : 0.10;
                target.setDeltaMovement(target.getDeltaMovement()
                    .add(toCenter.normalize().scale(strength)));
            }
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.3 — clouds
    // ---------------------------------------------------------------------

    private static final class CloudBehavior implements StaticProjectileBehavior {
        private final FluidType fluid;

        /** @param fluid the material to rain down; {@code null} means lightning. */
        CloudBehavior(FluidType fluid) {
            this.fluid = fluid;
        }

        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            if (entity.getTicksAlive() % 10 != 0) return;
            Vec3 center = entity.position();
            if (fluid == null) {
                Vec3 target = center.add(randomHorizontalOffset(1.5)).add(0, 1, 0);
                BlockPos strikePos = new BlockPos(
                    BlockPos.containing(target).getX(),
                    findGround(level, BlockPos.containing(target)),
                    BlockPos.containing(target).getZ());
                for (LivingEntity mob : livingInRange(level, Vec3.atCenterOf(strikePos), 2.5)) {
                    mob.hurt(level.damageSources().lightningBolt(), 6.0f);
                }
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    strikePos.getX() + 0.5, strikePos.getY() + 0.5, strikePos.getZ() + 0.5,
                    12, 1.5, 1.5, 1.5, 0.02);
                return;
            }

            for (int i = 0; i < 3; i++) {
                Vec3 drop = center.add(randomHorizontalOffset(1.5)).add(0, 1, 0);
                BlockPos pos = BlockPos.containing(drop);
                placeFluid(level, pos, fluid, 5);
            }
            level.sendParticles(ParticleTypes.CLOUD,
                center.x, center.y + 1.5, center.z, 2, 1.5, 1, 1.5, 0);
        }

        private static int findGround(ServerLevel level, BlockPos from) {
            BlockPos.MutableBlockPos cursor = from.mutable();
            while (cursor.getY() > level.getMinBuildHeight()
                    && level.getBlockState(cursor).isAir()) {
                cursor.move(0, -1, 0);
            }
            return cursor.getY();
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.3 — element circles (ring of material around the caster)
    // ---------------------------------------------------------------------

    private static final class CircleBehavior implements StaticProjectileBehavior {
        enum Material { FIRE, ACID, OIL, WATER }

        private final Material material;

        CircleBehavior(Material material) {
            this.material = material;
        }

        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 center = entity.position();
            // Refresh the ring periodically so fire/fluid lingers during the effect.
            if (entity.getTicksAlive() % 15 != 0) return;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    if (dist < 2.5 || dist > 3.5) continue;
                    BlockPos pos = BlockPos.containing(center).offset(dx, 0, dz);
                    if (material == Material.FIRE) {
                        if (level.getBlockState(pos).isAir()) {
                            level.setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
                        }
                    } else {
                        placeFluid(level, pos, fluidType(), 5);
                    }
                }
            }
        }

        private FluidType fluidType() {
            return switch (material) {
                case ACID -> FluidType.ACID;
                case OIL -> FluidType.OIL;
                case WATER -> FluidType.WATER;
                case FIRE -> FluidType.WATER;
            };
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.3 — seas of material (large area effects)
    // ---------------------------------------------------------------------

    private static final class SeaBehavior implements StaticProjectileBehavior {
        enum Material { WATER, LAVA, OIL, ALCOHOL, ACID, SWAMP, ACID_GAS, MIMIC }

        private final Material material;

        SeaBehavior(Material material) {
            this.material = material;
        }

        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            if (entity.getTicksAlive() % 10 != 0) return;
            Vec3 center = entity.position();
            int radius = 10;
            for (int i = 0; i < 6; i++) {
                Vec3 offset = randomHorizontalOffset(radius);
                BlockPos pos = BlockPos.containing(center.add(offset).add(0, 1, 0));
                if (material == Material.LAVA) {
                    if (level.getBlockState(pos).isAir()) {
                        level.setBlockAndUpdate(pos, Blocks.LAVA.defaultBlockState());
                    }
                } else {
                    placeFluid(level, pos, fluidType(), 6);
                }
            }
            level.sendParticles(ParticleTypes.SPLASH, center.x, center.y + 1, center.z,
                3, radius, 1, radius, 0);
        }

        private FluidType fluidType() {
            return switch (material) {
                case WATER -> FluidType.WATER;
                case OIL -> FluidType.OIL;
                case ALCOHOL -> FluidType.ALCOHOL;
                case ACID, ACID_GAS -> FluidType.ACID;
                case SWAMP -> FluidType.SWAMP;
                case MIMIC -> FluidType.POISON;
                case LAVA -> FluidType.WATER;
            };
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.4 — particle walls
    // ---------------------------------------------------------------------

    private static final class WallBehavior implements StaticProjectileBehavior {
        enum Shape { HORIZONTAL, VERTICAL, SQUARE }

        private static final String STATE_POSITIONS = "wall_positions";
        private static final String STATE_COOLDOWNS = "wall_cooldowns";

        private final Shape shape;

        WallBehavior(Shape shape) {
            this.shape = shape;
        }

        @Override
        public void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
            List<Vec3> positions = computePositions(entity);
            entity.putStaticState(STATE_POSITIONS, positions);
        }

        @Override
        @SuppressWarnings("unchecked")
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            tickCooldowns(entity);

            Object state = entity.getStaticState(STATE_POSITIONS);
            if (!(state instanceof List<?> raw)) return;
            List<Vec3> positions = (List<Vec3>) raw;

            // Particles: thin the square shell so we do not spam hundreds per tick.
            int step = shape == Shape.SQUARE ? 4 : 1;
            for (int i = 0; i < positions.size(); i += step) {
                Vec3 p = positions.get(i);
                level.sendParticles(new DustParticleOptions(WALL_COLOR, 0.9f),
                    p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }

            if (shape == Shape.SQUARE) {
                damageWithinBox(level, entity, positions);
            } else {
                damageNearPositions(level, entity, positions);
            }
        }

        private void damageNearPositions(ServerLevel level, SpellProjectileEntity entity,
                                         List<Vec3> positions) {
            for (Vec3 p : positions) {
                for (LivingEntity target : livingInRange(level, p, 0.9)) {
                    if (target == owner(entity)) continue;
                    if (contactCooldown(entity, target) > 0) continue;
                    target.hurt(level.damageSources().magic(), 1.0f);
                    markContact(entity, target);
                }
            }
        }

        private void damageWithinBox(ServerLevel level, SpellProjectileEntity entity,
                                     List<Vec3> positions) {
            double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
            for (Vec3 p : positions) {
                minX = Math.min(minX, p.x);
                minY = Math.min(minY, p.y);
                minZ = Math.min(minZ, p.z);
                maxX = Math.max(maxX, p.x);
                maxY = Math.max(maxY, p.y);
                maxZ = Math.max(maxZ, p.z);
            }
            AABB box = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1);
            for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box)) {
                if (target == owner(entity)) continue;
                if (contactCooldown(entity, target) > 0) continue;
                target.hurt(level.damageSources().magic(), 1.0f);
                markContact(entity, target);
            }
        }

        private static int contactCooldown(SpellProjectileEntity entity, LivingEntity target) {
            Object state = entity.getStaticState(STATE_COOLDOWNS);
            if (state instanceof Map<?, ?> map && map.get(target.getUUID()) instanceof Integer ticks) {
                return ticks;
            }
            return 0;
        }

        @SuppressWarnings("unchecked")
        private static void tickCooldowns(SpellProjectileEntity entity) {
            Object state = entity.getStaticState(STATE_COOLDOWNS);
            if (!(state instanceof Map<?, ?> map)) return;
            Map<UUID, Integer> cooldowns = (Map<UUID, Integer>) map;
            cooldowns.values().removeIf(ticks -> ticks <= 1);
            cooldowns.replaceAll((uuid, ticks) -> ticks - 1);
        }

        @SuppressWarnings("unchecked")
        private static void markContact(SpellProjectileEntity entity, LivingEntity target) {
            Object state = entity.getStaticState(STATE_COOLDOWNS);
            Map<UUID, Integer> cooldowns;
            if (state instanceof Map<?, ?> map) {
                cooldowns = (Map<UUID, Integer>) map;
            } else {
                cooldowns = new HashMap<>();
                entity.putStaticState(STATE_COOLDOWNS, cooldowns);
            }
            cooldowns.put(target.getUUID(), 10);
        }

        private List<Vec3> computePositions(SpellProjectileEntity entity) {
            Vec3 center = entity.position();
            List<Vec3> result = new ArrayList<>();
            switch (shape) {
                case HORIZONTAL -> {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            result.add(center.add(dx, 0, dz));
                        }
                    }
                }
                case VERTICAL -> {
                    Vec3 forward = entity.getLaunchDirection();
                    forward = new Vec3(forward.x, 0, forward.z).normalize();
                    Vec3 right = forward.yRot((float) (-Math.PI / 2));
                    for (int u = -1; u <= 1; u++) {
                        for (int r = -1; r <= 1; r++) {
                            result.add(center.add(right.scale(r)).add(0, u, 0));
                        }
                    }
                }
                case SQUARE -> {
                    for (int x = -2; x <= 2; x++) {
                        for (int y = -2; y <= 2; y++) {
                            for (int z = -2; z <= 2; z++) {
                                if (Math.abs(x) == 2 || Math.abs(y) == 2 || Math.abs(z) == 2) {
                                    result.add(center.add(x, y, z));
                                }
                            }
                        }
                    }
                }
            }
            return result;
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.5 — black / white holes
    // ---------------------------------------------------------------------

    private static final class HoleBehavior implements StaticProjectileBehavior {
        private final boolean black;
        private final boolean giga;

        HoleBehavior(boolean black, boolean giga) {
            this.black = black;
            this.giga = giga;
        }

        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 pos = entity.position();
            float horizon = giga ? 5.0f : 2.5f;
            float range = giga ? 60.0f : 30.0f;
            double pull = giga ? 4.0 : 0.6;
            float damage = giga ? 1000.0f : 100.0f;
            LivingEntity owner = owner(entity);

            for (LivingEntity target : livingInRange(level, pos, range)) {
                if (target == owner) continue;
                Vec3 toCenter = pos.subtract(target.position());
                double dist = toCenter.length();
                if (dist < 0.1) continue;
                Vec3 dir = toCenter.normalize();
                double strength = pull * (1.0 - Math.min(1.0, dist / range));
                if (black) {
                    target.setDeltaMovement(target.getDeltaMovement().add(dir.scale(strength)));
                    if (dist < horizon) {
                        target.hurt(level.damageSources().magic(), damage);
                    }
                } else {
                    target.setDeltaMovement(target.getDeltaMovement().add(dir.scale(-strength * 2)));
                    if (dist < horizon * 0.5) {
                        target.hurt(level.damageSources().magic(), 2.0f);
                    }
                }
            }

            if (black) {
                // Drill terrain at the centre so the hole consumes blocks around it.
                int radius = giga ? 2 : 1;
                for (int x = -radius; x <= radius; x++) {
                    for (int y = -radius; y <= radius; y++) {
                        for (int z = -radius; z <= radius; z++) {
                            if (x * x + y * y + z * z > (radius + 0.5) * (radius + 0.5)) continue;
                            BlockPos blockPos = BlockPos.containing(pos).offset(x, y, z);
                            BlockState state = level.getBlockState(blockPos);
                            if (state.isAir() || state.getBlock() == Blocks.BEDROCK) continue;
                            if (state.getDestroySpeed(level, blockPos) < 0) continue;
                            level.destroyBlock(blockPos, false);
                        }
                    }
                }
                level.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y, pos.z,
                    3, horizon, horizon, horizon, 0.01);
            } else {
                level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z,
                    3, horizon, horizon, horizon, 0.01);
            }
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.6 — misc
    // ---------------------------------------------------------------------

    private static final class BombDetonatorBehavior implements StaticProjectileBehavior {
        @Override
        public boolean instant() {
            return true;
        }

        @Override
        public void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 pos = entity.position();
            for (SpellProjectileEntity projectile : level.getEntitiesOfClass(
                    SpellProjectileEntity.class, AABB.ofSize(pos, 24, 24, 24))) {
                if (projectile == entity) continue;
                String id = projectile.getSpellId();
                if (id.contains("bomb") || projectile.getExplosionRadius() > 0) {
                    explode(level, projectile, projectile.position(), 3.0f, true);
                    projectile.discard();
                }
            }
            level.sendParticles(ParticleTypes.EXPLOSION, pos.x, pos.y, pos.z,
                1, 0, 0, 0, 0);
        }
    }

    private static final class DestructionBehavior implements StaticProjectileBehavior {
        @Override
        public boolean instant() {
            return true;
        }

        @Override
        public void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 pos = entity.position();
            LivingEntity owner = owner(entity);

            if (owner != null) {
                // Cost: 7.5% of current health (minimum 12.5 hearts), but never lethal.
                float cost = Math.max(25.0f, owner.getHealth() * 0.075f);
                owner.setHealth(Math.max(1.0f, owner.getHealth() - cost));
            }

            for (LivingEntity target : livingInRange(level, pos, 40.0)) {
                if (target == owner || target instanceof Player) continue;
                if (target instanceof Monster || target instanceof NeutralMob) {
                    target.kill();
                }
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, pos.x, pos.y, pos.z,
                20, 40, 40, 40, 0.01);
        }
    }

    private static final class MassPolymorphBehavior implements StaticProjectileBehavior {
        private final PolymorphTracker tracker = new PolymorphTracker();

        @Override
        public void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
            Vec3 pos = entity.position();
            LivingEntity owner = owner(entity);

            // Players cannot be converted to a mob; give them a cosmetic sheep form.
            if (owner instanceof Player player) {
                applyEffect(player, MobEffects.INVISIBILITY, 200, 0);
                applyEffect(player, MobEffects.MOVEMENT_SLOWDOWN, 200, 4);
            }

            for (LivingEntity target : livingInRange(level, pos, 3.0)) {
                if (target == owner || target instanceof Player) continue;
                tracker.polymorph(level, target, EntityType.SHEEP, 200);
            }
        }

        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            tracker.tick(level);
        }

        @Override
        public void onExpire(ServerLevel level, SpellProjectileEntity entity) {
            tracker.restoreAll(level);
        }
    }

    private static final class RandomStaticProjectileBehavior implements StaticProjectileBehavior {
        @Override
        public boolean instant() {
            return true;
        }

        @Override
        public void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
            LivingEntity owner = owner(entity);
            if (owner == null) return;

            List<DeferredItem<SpellItem>> candidates = new ArrayList<>();
            for (DeferredItem<SpellItem> item : ModSpells.getSpellsByType(SpellType.STATIC_PROJECTILE)) {
                SpellData data = item.get().getDefaultSpellData();
                if ("random_static_projectile".equals(data.id())) continue;
                candidates.add(item);
            }
            if (candidates.isEmpty()) return;

            DeferredItem<SpellItem> pick = candidates.get(RANDOM.nextInt(candidates.size()));
            SpellData data = pick.get().getDefaultSpellData();
            SpellProjectileEntity projectile = new SpellProjectileEntity(
                level, entity.position(), entity.getLaunchDirection(), data, owner);
            level.addFreshEntity(projectile);
            level.sendParticles(ParticleTypes.ENCHANT, entity.getX(), entity.getY(),
                entity.getZ(), 8, 0.5, 0.5, 0.5, 0.05);
        }
    }

    private static final class RainBehavior implements StaticProjectileBehavior {
        enum Kind { METEOR, WORM }

        private final Kind kind;

        RainBehavior(Kind kind) {
            this.kind = kind;
        }

        @Override
        public void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
            entity.putStaticState("rain_remaining", kind == Kind.METEOR ? 8 : 5);
        }

        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            if (entity.getTicksAlive() % 10 != 0) return;
            Object state = entity.getStaticState("rain_remaining");
            int remaining = state instanceof Integer value ? value : 0;
            if (remaining <= 0) return;
            entity.putStaticState("rain_remaining", remaining - 1);

            Vec3 base = entity.position();
            Vec3 offset = randomHorizontalOffset(kind == Kind.METEOR ? 9.0 : 6.0);
            double height = kind == Kind.METEOR ? 45.0 : 30.0;
            Vec3 spawnPos = base.add(offset).add(0, height, 0);

            Entity source = entity.getOwner();
            UUID ownerId = source != null ? source.getUUID() : null;
            if (kind == Kind.METEOR) {
                HazardEntity.spawn(level, HazardEntity.Kind.METEOR, spawnPos, ownerId, 3.0f, true);
            } else {
                HazardEntity.spawn(level, HazardEntity.Kind.WORM, spawnPos, ownerId, 2.5f, true);
            }
        }
    }

    private static final class ShowtimeBehavior implements StaticProjectileBehavior {
        @Override
        public void onTick(ServerLevel level, SpellProjectileEntity entity) {
            if (entity.getTicksAlive() > 30) return;
            if (entity.getTicksAlive() % 3 != 0) return;
            Vec3 pos = entity.position().add(randomHorizontalOffset(10.0)).add(0, 1, 0);
            explode(level, entity, pos, 1.5f, false);
            level.sendParticles(ParticleTypes.FLAME, pos.x, pos.y, pos.z,
                6, 1, 1, 1, 0.02);
        }
    }

    // ---------------------------------------------------------------------
    // 1.2.7 — swarms
    // ---------------------------------------------------------------------

    private static final class SwarmBehavior implements StaticProjectileBehavior {
        private final int count;
        private final int maxHealth;
        private final float damage;
        private final boolean friendly;

        SwarmBehavior(int count, int maxHealth, float damage, boolean friendly) {
            this.count = count;
            this.maxHealth = maxHealth;
            this.damage = damage;
            this.friendly = friendly;
        }

        @Override
        public boolean instant() {
            return true;
        }

        @Override
        public void onSpawn(ServerLevel level, SpellProjectileEntity entity) {
            LivingEntity owner = owner(entity);
            if (owner == null) return;
            UUID ownerId = owner.getUUID();

            for (int i = 0; i < count; i++) {
                Vec3 off = randomOffset(1.0);
                SwarmMinionEntity minion =
                    new SwarmMinionEntity(ModEntities.SWARM_MINION.get(), level);
                minion.setPos(entity.getX() + off.x, entity.getY() + 1.0 + off.y,
                    entity.getZ() + off.z);
                minion.configure(ownerId, maxHealth, damage, friendly);
                level.addFreshEntity(minion);
            }

            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, entity.getX(),
                entity.getY() + 1, entity.getZ(), count * 4, 1, 1, 1, 0.05);
        }
    }
}
