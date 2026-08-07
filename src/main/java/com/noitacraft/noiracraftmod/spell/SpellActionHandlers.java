package com.noitacraft.noiracraftmod.spell;

import java.util.HashMap;
import java.util.Map;

import com.noitacraft.noiracraftmod.entity.SpellProjectileEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Immediate, caster-side effects for UTILITY / OTHER spells that do not load a
 * projectile (teleports, temporary structures, x-ray, blood/money magic, music
 * notes, field cleansers).
 *
 * <p>These run during deck reading, which mirrors Noita where utility actions
 * happen at cast time. Documented simplifications: temporary blocks auto-remove
 * after a fixed lifetime instead of being physically collapsible; blood/money
 * magic map onto vanilla health/items rather than the Noita mana economy.</p>
 */
public final class SpellActionHandlers {
    private SpellActionHandlers() {}

    public static void apply(CastContext ctx, SpellData data) {
        Player caster = ctx.getCaster();
        if (caster == null) return;
        switch (data.id().toUpperCase()) {
            case "TELEPORT_CAST" -> teleportForward(caster, 12.0);
            case "SUPER_TELEPORT_CAST" -> teleportForward(caster, 30.0);
            case "LONG_DISTANCE_CAST" -> teleportForward(caster, 20.0);
            case "TEMPORARY_PLATFORM" -> platform(caster);
            case "TEMPORARY_WALL" -> wall(caster);
            case "X_RAY" -> xray(caster);
            case "BLOOD_MAGIC" -> bloodMagic(caster);
            case "BLOOD_TO_POWER" -> bloodToPower(caster);
            case "MONEY_MAGIC" -> moneyMagic(caster);
            case "CESSATION" -> cessation(caster);
            case "TELEPATHY" -> telepathy(caster);
            case "SUMMON_WANDGHOST", "SUMMON_PORTAL", "CASTER_CAST", "RESET", "DUPLICATE" -> { }
            default -> { if (isNote(data.id())) playNote(caster, data.id()); }
        }
    }

    private static boolean isNote(String id) {
        String upper = id.toUpperCase();
        return upper.startsWith("OCARINA_") || upper.startsWith("KANTELE_");
    }

    private static void teleportForward(Player caster, double distance) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        Vec3 pos = caster.position();
        Vec3 look = caster.getLookAngle();
        Vec3 lastAir = pos;
        for (int i = 1; i <= (int) (distance * 2); i++) {
            Vec3 candidate = pos.add(look.scale(i * 0.5));
            BlockState state = level.getBlockState(BlockPos.containing(candidate));
            if (state.isSolid()) break;
            lastAir = candidate;
        }
        caster.teleportTo(lastAir.x, lastAir.y + 0.2, lastAir.z);
        level.sendParticles(ParticleTypes.PORTAL, caster.getX(), caster.getY(),
            caster.getZ(), 20, 0.5, 0.5, 0.5, 0.05);
    }

    private static void platform(Player caster) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        Vec3 look = new Vec3(caster.getLookAngle().x, 0, caster.getLookAngle().z).normalize();
        Vec3 right = look.yRot((float) (Math.PI / 2));
        Vec3 base = caster.position().add(look.scale(2.0));
        for (int r = -1; r <= 1; r++) {
            for (int f = 0; f <= 2; f++) {
                Vec3 p = base.add(right.scale(r)).add(look.scale(f));
                BlockPos pos = BlockPos.containing(p);
                if (level.getBlockState(pos).isAir()) {
                    TemporaryBlockManager.place(level, pos, Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
        }
        level.sendParticles(ParticleTypes.WAX_ON, base.x, base.y, base.z, 10, 1, 0.5, 1, 0.02);
    }

    private static void wall(Player caster) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        Vec3 look = new Vec3(caster.getLookAngle().x, 0, caster.getLookAngle().z).normalize();
        Vec3 right = look.yRot((float) (Math.PI / 2));
        Vec3 base = caster.position().add(look.scale(2.5));
        for (int u = 0; u <= 2; u++) {
            for (int r = -1; r <= 1; r++) {
                Vec3 p = base.add(right.scale(r)).add(0, u, 0);
                BlockPos pos = BlockPos.containing(p);
                if (level.getBlockState(pos).isAir()) {
                    TemporaryBlockManager.place(level, pos, Blocks.OAK_PLANKS.defaultBlockState());
                }
            }
        }
        level.sendParticles(ParticleTypes.WAX_ON, base.x, base.y, base.z, 10, 1, 1, 1, 0.02);
    }

    private static void xray(Player caster) {
        caster.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 600, 0));
    }

    private static void bloodMagic(Player caster) {
        caster.hurt(caster.damageSources().magic(), 2.0f);
        caster.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 100, 0));
    }

    private static void bloodToPower(Player caster) {
        if (caster.getHealth() > 1.0f) {
            caster.hurt(caster.damageSources().magic(), 2.0f);
        }
        caster.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 60, 0));
    }

    private static void moneyMagic(Player caster) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        ItemStack nuggets = new ItemStack(Items.GOLD_NUGGET, 3);
        caster.drop(nuggets, false, false);
        level.sendParticles(ParticleTypes.GLOW, caster.getX(), caster.getY() + 1,
            caster.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
    }

    private static void cessation(Player caster) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        Vec3 pos = caster.position();
        for (SpellProjectileEntity projectile : level.getEntitiesOfClass(
                SpellProjectileEntity.class, caster.getBoundingBox().inflate(24))) {
            projectile.discard();
        }
        level.sendParticles(ParticleTypes.POOF, pos.x, pos.y, pos.z, 20, 3, 3, 3, 0.05);
    }

    private static void telepathy(Player caster) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        for (net.minecraft.world.entity.LivingEntity entity : level.getEntitiesOfClass(
                net.minecraft.world.entity.LivingEntity.class,
                caster.getBoundingBox().inflate(20))) {
            if (entity == caster) continue;
            entity.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
        }
    }

    private static void playNote(Player caster, String id) {
        if (!(caster.level() instanceof ServerLevel level)) return;
        String upper = id.toUpperCase();
        int index;
        if (upper.startsWith("KANTELE_")) {
            index = switch (upper) {
                case "KANTELE_A" -> 0;
                case "KANTELE_D" -> 1;
                case "KANTELE_DIS" -> 2;
                case "KANTELE_E" -> 3;
                default -> 4;
            };
        } else {
            index = switch (upper) {
                case "OCARINA_A" -> 0;
                case "OCARINA_B" -> 1;
                case "OCARINA_C" -> 2;
                case "OCARINA_D" -> 3;
                case "OCARINA_E" -> 4;
                case "OCARINA_F" -> 5;
                case "OCARINA_GSHARP" -> 6;
                default -> 7;
            };
        }
        float pitch = 0.5f + index * 0.12f;
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
            SoundEvents.NOTE_BLOCK_HARP, SoundSource.PLAYERS, 1.0f, pitch);
        level.sendParticles(ParticleTypes.NOTE, caster.getX(), caster.getY() + 1.4,
            caster.getZ(), 1, 0, 0, 0, 0);
    }

    /**
     * Places blocks that auto-remove after a fixed lifetime. Kept as a static,
     * server-tick driven map so temporary platforms/walls fade without custom
     * block types.
     */
    public static final class TemporaryBlockManager {
        private static final long LIFETIME_TICKS = 200;
        private static final Map<ResourceKey<Level>, Map<BlockPos, Long>> BLOCKS = new HashMap<>();

        private TemporaryBlockManager() {}

        public static void place(ServerLevel level, BlockPos pos, BlockState state) {
            level.setBlockAndUpdate(pos, state);
            BLOCKS.computeIfAbsent(level.dimension(), k -> new HashMap<>())
                .put(pos.immutable(), level.getGameTime());
        }

        @SubscribeEvent
        public static void onServerTick(ServerTickEvent.Post event) {
            for (Map.Entry<ResourceKey<Level>, Map<BlockPos, Long>> entry : BLOCKS.entrySet()) {
                ServerLevel level = event.getServer().getLevel(entry.getKey());
                if (level == null) continue;
                long now = level.getGameTime();
                entry.getValue().entrySet().removeIf(b -> {
                    if (now - b.getValue() > LIFETIME_TICKS) {
                        level.setBlockAndUpdate(b.getKey(), Blocks.AIR.defaultBlockState());
                        return true;
                    }
                    return false;
                });
            }
        }
    }
}
