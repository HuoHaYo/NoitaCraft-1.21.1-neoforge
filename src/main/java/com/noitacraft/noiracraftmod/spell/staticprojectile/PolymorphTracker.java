package com.noitacraft.noiracraftmod.spell.staticprojectile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Tracks entities temporarily polymorphed into another mob (a sheep by default).
 *
 * <p>Polymorphing uses {@link Mob#convertTo} so the target's full data is captured
 * before conversion and written back when the polymorph expires. A sheep that dies
 * while polymorphed is never restored — the original is considered dead as well,
 * matching the Noita rule "if the sheep dies, the transformed entity dies".</p>
 */
public final class PolymorphTracker {

    /** A single polymorph conversion pending restoration. */
    private static final class Entry {
        final UUID originalUuid;
        final String originalTypeId;
        final CompoundTag savedData;
        final int morphedEntityId;
        int remainingTicks;

        Entry(UUID originalUuid, String originalTypeId, CompoundTag savedData,
              int morphedEntityId, int remainingTicks) {
            this.originalUuid = originalUuid;
            this.originalTypeId = originalTypeId;
            this.savedData = savedData;
            this.morphedEntityId = morphedEntityId;
            this.remainingTicks = remainingTicks;
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    /**
     * Polymorph a living entity into {@code morphType} for {@code durationTicks}.
     * Only {@link Mob}s can be converted; players and already-polymorphed targets
     * are ignored (players get a cosmetic effect instead — see callers).
     */
    public void polymorph(ServerLevel level, LivingEntity target, EntityType<?> morphType,
                          int durationTicks) {
        if (target.level() != level || target.isRemoved()) return;
        if (!(target instanceof Mob mob)) return;
        if (contains(target.getUUID())) return;
        if (!(morphType.create(level) instanceof Mob)) return;

        CompoundTag saved = target.saveWithoutId(new CompoundTag());
        String typeId = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString();
        UUID originalUuid = target.getUUID();

        @SuppressWarnings("unchecked")
        EntityType<Mob> typed = (EntityType<Mob>) (Object) morphType;
        Mob morphed = mob.convertTo(typed, false);
        if (morphed == null) return;

        entries.add(new Entry(originalUuid, typeId, saved, morphed.getId(), durationTicks));
    }

    public boolean contains(UUID uuid) {
        for (Entry entry : entries) {
            if (entry.originalUuid.equals(uuid)) return true;
        }
        return false;
    }

    /** Decrements timers and restores conversions whose time has elapsed. */
    public void tick(ServerLevel level) {
        for (int i = entries.size() - 1; i >= 0; i--) {
            Entry entry = entries.get(i);
            if (--entry.remainingTicks <= 0) {
                restore(level, entry);
                entries.remove(i);
            }
        }
    }

    /** Restores every pending conversion immediately. */
    public void restoreAll(ServerLevel level) {
        for (Entry entry : entries) {
            restore(level, entry);
        }
        entries.clear();
    }

    private static void restore(ServerLevel level, Entry entry) {
        Entity morphed = level.getEntity(entry.morphedEntityId);
        if (morphed == null || !morphed.isAlive()) {
            // The sheep died while polymorphed → the original stays dead.
            return;
        }
        CompoundTag tag = entry.savedData.copy();
        tag.putString("id", entry.originalTypeId);
        EntityType.create(tag, level).ifPresent(restored -> {
            restored.setUUID(entry.originalUuid);
            restored.moveTo(morphed.getX(), morphed.getY(), morphed.getZ(),
                morphed.getYRot(), morphed.getXRot());
            level.addFreshEntity(restored);
            morphed.discard();
        });
    }
}
