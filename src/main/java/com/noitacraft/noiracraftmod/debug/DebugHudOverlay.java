package com.noitacraft.noiracraftmod.debug;

import java.util.List;

import com.noitacraft.noiracraftmod.Config;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * Renders the NoitaCraft debug HUD overlay when debug mode is enabled.
 * Shows last wand cast snapshot, spell details, and active projectile info.
 */
@EventBusSubscriber(value = Dist.CLIENT)
public final class DebugHudOverlay {

    private static final int BG_COLOR = 0xCC000000;
    private static final int BORDER_COLOR = 0xFF444444;
    private static final int HEADER_COLOR = 0xFFFFAA00;
    private static final int TEXT_COLOR = 0xFFFFFFFF;
    private static final int DIM_COLOR = 0xFFAAAAAA;
    private static final int WARN_COLOR = 0xFFFF6666;
    private static final int GOOD_COLOR = 0xFF66FF66;
    private static final int LINE_HEIGHT = 10;

    // Panel state
    private static boolean panelVisible = false;
    private static int panelScroll = 0;
    private static int panelTab = 0; // 0=Wand, 1=Spells, 2=Projectiles

    @SubscribeEvent
    static void onRenderOverlay(RenderGuiLayerEvent.Post event) {
        if (!event.getName().equals(VanillaGuiLayers.HOTBAR)) return;
        if (!Config.debugEnabled() || !Config.debugHudEnabled()) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;

        GuiGraphics g = event.getGuiGraphics();
        DebugTracker tracker = DebugTracker.getInstance();

        renderPanel(g, tracker, mc);
    }

    private static void renderPanel(GuiGraphics g, DebugTracker tracker, Minecraft mc) {
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        // Panel positioned on the right side, below crosshair
        int panelX = screenW - 320;
        int panelY = 5;
        int panelW = 315;
        int maxLines = (screenH - 50) / LINE_HEIGHT;

        DebugSnapshots.WandSnapshot wand = tracker.getLastWandSnapshot();
        List<DebugSnapshots.SpellSnapshot> spells = tracker.getLastSpellSnapshots();
        List<DebugSnapshots.ProjectileSnapshot> projectiles = tracker.getActiveProjectiles();

        // Build lines
        StringBuilder sb = new StringBuilder();
        String title;
        switch (panelTab) {
            case 0 -> title = buildWandLines(sb, wand, spells);
            case 1 -> title = buildSpellLines(sb, spells);
            case 2 -> title = buildProjectileLines(sb, projectiles, mc.level != null ? mc.level.getGameTime() : 0);
            default -> title = "NoitaCraft Debug";
        }

        String[] lines = sb.toString().split("\n");
        int totalLines = lines.length;
        if (totalLines == 0) return;

        // Draw background
        int panelH = Math.min(totalLines, maxLines) * LINE_HEIGHT + 16;
        g.fill(panelX, panelY, panelX + panelW, panelY + panelH, BG_COLOR);
        g.fill(panelX, panelY, panelX + panelW, panelY + 1, BORDER_COLOR);
        g.fill(panelX, panelY + panelH - 1, panelX + panelW, panelY + panelH, BORDER_COLOR);

        // Title
        g.drawString(mc.font, "§l" + title, panelX + 4, panelY + 4, HEADER_COLOR);

        // Tab bar
        String[] tabNames = {"[W]and", "[S]pells", "[P]roj"};
        int tabX = panelX + panelW - 60;
        for (int t = 0; t < 3; t++) {
            int color = (t == panelTab) ? HEADER_COLOR : DIM_COLOR;
            g.drawString(mc.font, tabNames[t], tabX + t * 45, panelY + 4, color);
        }

        // Lines
        int visibleStart = Math.max(0, panelScroll);
        int visibleEnd = Math.min(totalLines, visibleStart + maxLines);
        for (int i = visibleStart; i < visibleEnd; i++) {
            int ly = panelY + 16 + (i - visibleStart) * LINE_HEIGHT;
            String line = lines[i];
            if (line.isEmpty()) continue;

            int color = TEXT_COLOR;
            if (line.startsWith(">")) color = GOOD_COLOR;
            else if (line.startsWith("!")) color = WARN_COLOR;
            else if (line.startsWith("#")) color = HEADER_COLOR;

            g.drawString(mc.font, line, panelX + 4, ly, color);
        }
    }

    private static String buildWandLines(StringBuilder sb, DebugSnapshots.WandSnapshot w,
                                          List<DebugSnapshots.SpellSnapshot> spells) {
        if (w == null) {
            sb.append("No cast data yet. Right-click a wand.");
            return "Wand Debug [none]";
        }

        sb.append(String.format("# Last cast @ tick %d | Status: %s\n", w.worldTick(), w.resultStatus()));
        sb.append(String.format("  Mana: %d/%d (cost=%d)  Delay=%d  Recharge=%d  Spread=%.1f°\n",
            w.currentMana(), w.manaMax(), w.totalManaCost(),
            w.totalCastDelay(), w.totalRechargeTime(), w.totalSpread()));
        sb.append(String.format("  Chains: %d/%d  Queue=%d  Loaded=%d  Modifiers=%d  DivideFactor=%d\n",
            w.remainingCasts(), w.spellsPerCast(), w.spellQueueSize(),
            w.loadedSpellCount(), w.modifierCount(), w.divideFactor()));
        sb.append(String.format("  Triggers: HIT=%d TIMER=%d DEATH=%d  Shuffle=%s ForceBreak=%s\n",
            w.pendingHitTrigger(), w.pendingTimerTrigger(), w.pendingDeathTrigger(),
            w.shuffle(), w.forceBreak()));

        if (!w.activeModifiers().isEmpty()) {
            sb.append("  Active Modifiers:\n");
            for (var m : w.activeModifiers()) {
                sb.append(String.format("    - %s x%d%s\n",
                    m.modifierId(), m.remainingApplications(), m.alwaysCast() ? " [always]" : ""));
            }
        }

        if (!w.spellQueueOrder().isEmpty()) {
            sb.append("  Spell Queue:\n");
            for (int i = 0; i < w.spellQueueOrder().size(); i++) {
                sb.append(String.format("    [%d] %s\n", i, w.spellQueueOrder().get(i)));
            }
        }

        if (!w.loadedSpellIds().isEmpty()) {
            sb.append("  Loaded Spells:\n");
            for (int i = 0; i < w.loadedSpellIds().size(); i++) {
                sb.append(String.format("    > %d: %s\n", i, w.loadedSpellIds().get(i)));
            }
        }

        return "Wand Debug";
    }

    private static String buildSpellLines(StringBuilder sb, List<DebugSnapshots.SpellSnapshot> spells) {
        if (spells.isEmpty()) {
            sb.append("No spell data. Cast a wand first.");
            return "Spell Debug [none]";
        }

        sb.append(String.format("# %d spells in last cast\n", spells.size()));
        for (var s : spells) {
            String status = s.wasLoaded() ? "LOADED" : s.wasCasted() ? "CAST" : s.wasRead() ? "READ" : "SKIP";
            sb.append(String.format("  [%d] %-20s %-12s uses=%3d/%-3d %s\n",
                s.slotIndex(), s.spellId(), s.type().name(),
                s.uses(), s.maxUses(), status));
            if (!s.extraInfo().isEmpty()) {
                sb.append(String.format("       %s\n", s.extraInfo()));
            }
        }
        return "Spell Debug";
    }

    private static String buildProjectileLines(StringBuilder sb,
                                                List<DebugSnapshots.ProjectileSnapshot> projs, long nowTick) {
        if (projs.isEmpty()) {
            sb.append("No active projectiles.");
            return "Projectile Debug [0]";
        }

        sb.append(String.format("# %d active projectiles  (recent: %d)\n",
            projs.size(), DebugTracker.getInstance().getRecentProjectiles().size()));
        for (var p : projs) {
            long age = p.currentLifeTicks(nowTick);
            var lastEvent = p.events().isEmpty() ? null : p.events().get(p.events().size() - 1);
            String status = lastEvent != null ? lastEvent.type() : "?";
            sb.append(String.format("  [%s] %-20s age=%-4d (%s) mods=%d mat=%s\n",
                p.uuid8(), p.spellId(), age, status,
                p.appliedModifiers().size(),
                p.materialBlockId().isEmpty() ? "-" : p.materialBlockId()));
            if (p.hitPayloadCount() + p.timerPayloadCount() + p.deathPayloadCount() > 0) {
                sb.append(String.format("       payload: HIT=%d TIMER=%d DEATH=%d\n",
                    p.hitPayloadCount(), p.timerPayloadCount(), p.deathPayloadCount()));
            }
        }
        return "Projectile Debug [" + projs.size() + "]";
    }

    // --- Keybind handling (public for command routing) ---

    public static void togglePanel() {
        if (!Config.debugEnabled()) return;
        panelVisible = !panelVisible;
    }

    public static boolean isPanelVisible() {
        return panelVisible && Config.debugEnabled() && Config.debugHudEnabled();
    }

    public static void nextTab() {
        panelTab = (panelTab + 1) % 3;
    }

    public static void prevTab() {
        panelTab = (panelTab + 2) % 3;
    }

    public static void scrollUp() {
        if (panelScroll > 0) panelScroll--;
    }

    public static void scrollDown() {
        panelScroll++;
    }
}
