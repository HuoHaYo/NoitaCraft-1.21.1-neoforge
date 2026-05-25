package com.noitacraft.noiracraftmod.debug;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.noitacraft.noiracraftmod.Config;
import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /noitacraft debug command for runtime toggle of debug monitor features.
 *
 * Usage:
 *   /noitacraft debug on|off         — enable/disable debug mode entirely
 *   /noitacraft debug hud on|off     — show/hide HUD overlay
 *   /noitacraft debug log on|off     — enable/disable debug log output
 *   /noitacraft debug trail on|off   — enable/disable projectile trail particles
 *   /noitacraft debug status         — show current debug settings
 *   /noitacraft debug clear          — clear all tracked debug data
 */
@EventBusSubscriber
public final class DebugCommand {

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();

        dispatcher.register(Commands.literal("noitacraft")
            .then(Commands.literal("debug")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("on")
                    .executes(ctx -> setDebugMode(ctx, true)))
                .then(Commands.literal("off")
                    .executes(ctx -> setDebugMode(ctx, false)))
                .then(Commands.literal("hud")
                    .then(Commands.literal("on")
                        .executes(ctx -> setHud(ctx, true)))
                    .then(Commands.literal("off")
                        .executes(ctx -> setHud(ctx, false))))
                .then(Commands.literal("log")
                    .then(Commands.literal("on")
                        .executes(ctx -> setLog(ctx, true)))
                    .then(Commands.literal("off")
                        .executes(ctx -> setLog(ctx, false))))
                .then(Commands.literal("trail")
                    .then(Commands.literal("on")
                        .executes(ctx -> setTrail(ctx, true)))
                    .then(Commands.literal("off")
                        .executes(ctx -> setTrail(ctx, false))))
                .then(Commands.literal("status")
                    .executes(DebugCommand::showStatus))
                .then(Commands.literal("clear")
                    .executes(ctx -> {
                        DebugTracker.getInstance().clear();
                        ctx.getSource().sendSuccess(() ->
                            Component.literal("NoitaCraft debug data cleared."), true);
                        return 1;
                    }))
                .executes(DebugCommand::showStatus)
            ));
    }

    private static int setDebugMode(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        Config.DEBUG_MODE.set(enabled);
        Config.DEBUG_MODE.save();
        ctx.getSource().sendSuccess(() ->
            Component.literal("NoitaCraft debug mode: " + (enabled ? "ON" : "OFF")), true);
        NoitaCraft.LOGGER.info("Debug mode {}", enabled ? "enabled" : "disabled");
        if (!enabled) {
            DebugTracker.getInstance().clear();
        }
        return 1;
    }

    private static int setHud(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        Config.DEBUG_HUD_ENABLED.set(enabled);
        Config.DEBUG_HUD_ENABLED.save();
        ctx.getSource().sendSuccess(() ->
            Component.literal("Debug HUD: " + (enabled ? "ON" : "OFF")), true);
        return 1;
    }

    private static int setLog(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        Config.DEBUG_LOG_ENABLED.set(enabled);
        Config.DEBUG_LOG_ENABLED.save();
        ctx.getSource().sendSuccess(() ->
            Component.literal("Debug log: " + (enabled ? "ON" : "OFF")), true);
        return 1;
    }

    private static int setTrail(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        Config.DEBUG_PROJECTILE_TRAIL.set(enabled);
        Config.DEBUG_PROJECTILE_TRAIL.save();
        ctx.getSource().sendSuccess(() ->
            Component.literal("Projectile trail: " + (enabled ? "ON" : "OFF")), true);
        return 1;
    }

    private static int showStatus(CommandContext<CommandSourceStack> ctx) {
        boolean mode = Config.debugEnabled();
        boolean hud = Config.debugHudEnabled();
        boolean log = Config.debugLogEnabled();
        boolean trail = Config.debugProjectileTrail();

        ctx.getSource().sendSuccess(() -> Component.literal(
            "=== NoitaCraft Debug Status ===\n" +
            "Debug Mode: " + (mode ? "ON" : "OFF") + "\n" +
            "HUD Overlay: " + (hud ? "ON" : "OFF") + "\n" +
            "Log Output: " + (log ? "ON" : "OFF") + "\n" +
            "Projectile Trail: " + (trail ? "ON" : "OFF") + "\n" +
            "Active Projectiles: " + DebugTracker.getInstance().getActiveProjectiles().size() + "\n" +
            "Recent Projectiles: " + DebugTracker.getInstance().getRecentProjectiles().size() + "\n" +
            "Wand Casts Recorded: " + DebugTracker.getInstance().getWandHistory().size()
        ), false);
        return 1;
    }
}
