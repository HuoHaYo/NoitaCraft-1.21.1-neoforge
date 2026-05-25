package com.noitacraft.noiracraftmod.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.noitacraft.noiracraftmod.spell.SpellModifierData;
import com.noitacraft.noiracraftmod.spell.SpellType;
import com.noitacraft.noiracraftmod.spell.other.TriggerType;

import net.minecraft.world.phys.Vec3;

/**
 * Immutable debug snapshots recorded during casting.
 */
public final class DebugSnapshots {

    /** Captured after each SpellCasterEngine.cast() call. */
    public record WandSnapshot(
        long worldTick,
        long systemTimeMs,
        int remainingCasts,
        int spellsPerCast,
        int totalManaCost,
        int currentMana,
        int manaMax,
        int totalCastDelay,
        int totalRechargeTime,
        float totalSpread,
        boolean shuffle,
        int divideFactor,
        int spellQueueSize,
        int loadedSpellCount,
        int modifierCount,
        int pendingHitTrigger,
        int pendingTimerTrigger,
        int pendingDeathTrigger,
        boolean forceBreak,
        boolean manaDepleted,
        String resultStatus,
        List<String> spellQueueOrder,
        List<SpellSnapshot> spellDetails,
        List<ModifierSnapshot> activeModifiers,
        List<String> loadedSpellIds
    ) {
        public String oneLine() {
            return String.format(
                "[t=%d] casts=%d/%d mana=%d/%d cost=%d delay=%d rch=%d spread=%.1f° loaded=%d mods=%d df=%d %s",
                worldTick, remainingCasts, spellsPerCast,
                currentMana, manaMax, totalManaCost,
                totalCastDelay, totalRechargeTime, totalSpread,
                loadedSpellCount, modifierCount, divideFactor, resultStatus);
        }
    }

    /** Captured per-spell as it is processed. */
    public record SpellSnapshot(
        int slotIndex,
        String spellId,
        SpellType type,
        int uses,
        int maxUses,
        int manaCost,
        boolean wasRead,
        boolean wasCasted,
        boolean wasLoaded,
        int triggerCount,
        int divideCopiesApplied,
        String extraInfo
    ) {
        public String oneLine() {
            return String.format(
                "[%d] %s %s uses=%d/%d read=%s cast=%s load=%s %s",
                slotIndex, spellId, type,
                uses, maxUses,
                wasRead ? "Y" : "N", wasCasted ? "Y" : "N", wasLoaded ? "Y" : "N",
                extraInfo.isEmpty() ? "" : "| " + extraInfo);
        }
    }

    /** Active modifier snapshot. */
    public record ModifierSnapshot(
        String modifierId,
        int remainingApplications,
        boolean alwaysCast
    ) {
        public static ModifierSnapshot from(SpellModifierData mod) {
            return new ModifierSnapshot(
                mod.getId(),
                mod.getRemainingApplications(),
                mod.isAlwaysCast());
        }
    }

    /** Captured per-projectile lifecycle. */
    public record ProjectileSnapshot(
        UUID entityUuid,
        String spellId,
        SpellType spellType,
        long spawnTick,
        Vec3 spawnPos,
        Vec3 spawnDir,
        float spawnSpeed,
        List<String> appliedModifiers,
        String materialBlockId,
        int hitPayloadCount,
        int timerPayloadCount,
        int deathPayloadCount,
        // Lifecycle events
        List<ProjectileEvent> events
    ) {
        public long currentLifeTicks(long nowTick) {
            return nowTick - spawnTick;
        }

        public String oneLine(long nowTick) {
            ProjectileEvent last = events.isEmpty() ? null : events.get(events.size() - 1);
            String status = last != null ? last.type() : "ALIVE";
            return String.format(
                "[%s] %s age=%d pos=(%.1f,%.1f,%.1f) dir=(%.2f,%.2f) spd=%.2f mods=%d mat=%s hit=%d tim=%d dth=%d %s",
                uuid8(), spellId, currentLifeTicks(nowTick),
                spawnPos.x, spawnPos.y, spawnPos.z,
                spawnDir.x, spawnDir.y, spawnSpeed,
                appliedModifiers.size(),
                materialBlockId.isEmpty() ? "-" : materialBlockId,
                hitPayloadCount, timerPayloadCount, deathPayloadCount,
                status);
        }

        public String uuid8() {
            return entityUuid.toString().substring(0, 8);
        }

        public ProjectileSnapshot withEvent(ProjectileEvent event) {
            List<ProjectileEvent> newEvents = new ArrayList<>(events);
            newEvents.add(event);
            return new ProjectileSnapshot(entityUuid, spellId, spellType, spawnTick, spawnPos,
                spawnDir, spawnSpeed, appliedModifiers, materialBlockId,
                hitPayloadCount, timerPayloadCount, deathPayloadCount, newEvents);
        }
    }

    public record ProjectileEvent(
        long tick,
        String type,    // SPAWN, TICK, HIT_BLOCK, HIT_ENTITY, TRIGGER_HIT, TRIGGER_TIMER, TRIGGER_DEATH, TIMEOUT, DISCARD
        Vec3 pos,
        Vec3 velocity,
        String detail
    ) {
        public static ProjectileEvent spawn(long tick, Vec3 pos, Vec3 vel) {
            return new ProjectileEvent(tick, "SPAWN", pos, vel, "");
        }

        public static ProjectileEvent tick(long tick, Vec3 pos, Vec3 vel) {
            return new ProjectileEvent(tick, "TICK", pos, vel, "");
        }

        public static ProjectileEvent hitBlock(long tick, Vec3 pos, String blockId) {
            return new ProjectileEvent(tick, "HIT_BLOCK", pos, Vec3.ZERO, blockId);
        }

        public static ProjectileEvent hitEntity(long tick, Vec3 pos, String entityName) {
            return new ProjectileEvent(tick, "HIT_ENTITY", pos, Vec3.ZERO, entityName);
        }

        public static ProjectileEvent triggerFire(long tick, Vec3 pos, TriggerType tt, int count) {
            return new ProjectileEvent(tick, "TRIGGER_" + tt.name(), pos, Vec3.ZERO, "payload=" + count);
        }

        public static ProjectileEvent timeout(long tick, Vec3 pos) {
            return new ProjectileEvent(tick, "TIMEOUT", pos, Vec3.ZERO, "");
        }

        public static ProjectileEvent discard(long tick, Vec3 pos, String reason) {
            return new ProjectileEvent(tick, "DISCARD", pos, Vec3.ZERO, reason);
        }
    }

    private DebugSnapshots() {}
}
