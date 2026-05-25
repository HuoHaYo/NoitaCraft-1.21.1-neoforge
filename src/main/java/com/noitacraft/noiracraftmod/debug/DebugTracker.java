package com.noitacraft.noiracraftmod.debug;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.noitacraft.noiracraftmod.Config;
import com.noitacraft.noiracraftmod.NoitaCraft;

/**
 * Singleton tracker for debug monitoring data.
 * Hooks in SpellCasterEngine and SpellProjectileEntity push snapshots here.
 * The HUD overlay reads from here.
 *
 * All methods are guarded by Config.debugEnabled() — when debug is off,
 * no data is collected and the tracker is a no-op.
 */
public final class DebugTracker {
    private static final DebugTracker INSTANCE = new DebugTracker();

    // --- Wand cast history ---
    private static final int MAX_WAND_SNAPSHOTS = 20;
    private final LinkedHashMap<Long, DebugSnapshots.WandSnapshot> wandHistory = new LinkedHashMap<>();

    // --- Last cast details ---
    private volatile DebugSnapshots.WandSnapshot lastWandSnapshot;
    private final List<DebugSnapshots.SpellSnapshot> lastSpellSnapshots = new ArrayList<>();

    // --- Projectile tracking ---
    private static final int MAX_PROJECTILES = 100;
    private final Map<UUID, DebugSnapshots.ProjectileSnapshot> activeProjectiles =
        Collections.synchronizedMap(new LinkedHashMap<>() {
            @Override
            protected boolean removeEldestEntry(Map.Entry<UUID, DebugSnapshots.ProjectileSnapshot> eldest) {
                return size() > MAX_PROJECTILES;
            }
        });

    private final List<DebugSnapshots.ProjectileSnapshot> recentProjectiles = new ArrayList<>();
    private static final int MAX_RECENT_PROJECTILES = 50;

    private DebugTracker() {}

    public static DebugTracker getInstance() {
        return INSTANCE;
    }

    // ========== Wand ==========

    public void recordWandCast(DebugSnapshots.WandSnapshot snapshot) {
        if (!Config.debugEnabled()) return;

        long key = snapshot.worldTick();
        wandHistory.put(key, snapshot);
        while (wandHistory.size() > MAX_WAND_SNAPSHOTS) {
            wandHistory.remove(wandHistory.keySet().iterator().next());
        }
        lastWandSnapshot = snapshot;
        lastSpellSnapshots.clear();
        lastSpellSnapshots.addAll(snapshot.spellDetails());

        // Log to debug
        if (Config.debugLogEnabled()) {
            NoitaCraft.LOGGER.info("[NoitaCraft-Debug] Wand cast: {}", snapshot.oneLine());
            for (var s : snapshot.spellDetails()) {
                NoitaCraft.LOGGER.info("[NoitaCraft-Debug]   Spell: {}", s.oneLine());
            }
            for (var m : snapshot.activeModifiers()) {
                NoitaCraft.LOGGER.info("[NoitaCraft-Debug]   Modifier: {} x{} always={}",
                    m.modifierId(), m.remainingApplications(), m.alwaysCast());
            }
        }
    }

    // ========== Projectile ==========

    public void onProjectileSpawn(DebugSnapshots.ProjectileSnapshot snapshot) {
        if (!Config.debugEnabled()) return;

        activeProjectiles.put(snapshot.entityUuid(), snapshot);

        if (Config.debugLogEnabled()) {
            NoitaCraft.LOGGER.info("[NoitaCraft-Debug] Proj SPAWN: {}", snapshot.oneLine(snapshot.spawnTick()));
        }
    }

    public void onProjectileEvent(UUID uuid, DebugSnapshots.ProjectileEvent event) {
        if (!Config.debugEnabled()) return;

        DebugSnapshots.ProjectileSnapshot snap = activeProjectiles.get(uuid);
        if (snap != null) {
            snap = snap.withEvent(event);
            activeProjectiles.put(uuid, snap);
        }

        if (Config.debugLogEnabled()) {
            NoitaCraft.LOGGER.info("[NoitaCraft-Debug] Proj {}: {} at t={} pos=({},{},{}) {}",
                uuid.toString().substring(0, 8),
                event.type(), event.tick(),
                String.format("%.1f", event.pos() != null ? event.pos().x : 0),
                String.format("%.1f", event.pos() != null ? event.pos().y : 0),
                String.format("%.1f", event.pos() != null ? event.pos().z : 0),
                event.detail().isEmpty() ? "" : "| " + event.detail());
        }
    }

    public void onProjectileRemoved(UUID uuid, String reason) {
        if (!Config.debugEnabled()) return;

        DebugSnapshots.ProjectileSnapshot snap = activeProjectiles.remove(uuid);
        if (snap != null) {
            long lifeTicks = snap.currentLifeTicks(System.currentTimeMillis());
            // Use the system time as approximate
            snap = snap.withEvent(DebugSnapshots.ProjectileEvent.discard(
                0, snap.spawnPos(), reason));
            recentProjectiles.add(snap);
            while (recentProjectiles.size() > MAX_RECENT_PROJECTILES) {
                recentProjectiles.remove(0);
            }

            if (Config.debugLogEnabled()) {
                NoitaCraft.LOGGER.info("[NoitaCraft-Debug] Proj REMOVED [{}] {} reason={} ~lifetime={} ticks",
                    uuid.toString().substring(0, 8), snap.spellId(), reason, lifeTicks);
            }
        }
    }

    // ========== Getters for HUD ==========

    public DebugSnapshots.WandSnapshot getLastWandSnapshot() {
        return lastWandSnapshot;
    }

    public List<DebugSnapshots.SpellSnapshot> getLastSpellSnapshots() {
        return Collections.unmodifiableList(lastSpellSnapshots);
    }

    public List<DebugSnapshots.ProjectileSnapshot> getActiveProjectiles() {
        synchronized (activeProjectiles) {
            return List.copyOf(activeProjectiles.values());
        }
    }

    public List<DebugSnapshots.ProjectileSnapshot> getRecentProjectiles() {
        return Collections.unmodifiableList(recentProjectiles);
    }

    public Map<Long, DebugSnapshots.WandSnapshot> getWandHistory() {
        return Collections.unmodifiableMap(wandHistory);
    }

    // ========== Cleanup ==========

    public void clear() {
        wandHistory.clear();
        lastWandSnapshot = null;
        lastSpellSnapshots.clear();
        activeProjectiles.clear();
        recentProjectiles.clear();
    }

    /**
     * Called periodically from tick to flush stale projectiles.
     */
    public void tickClient(long worldTick) {
        if (!Config.debugEnabled()) return;

        // Remove projectiles that haven't been seen in 10 seconds
        synchronized (activeProjectiles) {
            Iterator<Map.Entry<UUID, DebugSnapshots.ProjectileSnapshot>> it =
                activeProjectiles.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, DebugSnapshots.ProjectileSnapshot> entry = it.next();
                // Check if entity still exists by looking up via Minecraft instance
                // For now, age-based cleanup: >600 ticks stale
                long age = entry.getValue().currentLifeTicks(worldTick);
                if (age > 600) {
                    it.remove();
                }
            }
        }
    }
}
