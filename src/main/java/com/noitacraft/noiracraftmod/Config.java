package com.noitacraft.noiracraftmod;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

// An example config class. This is not required, but it's a good idea to have one to keep your config organized.
// Demonstrates how to use Neo's config APIs
public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue LOG_DIRT_BLOCK = BUILDER
            .comment("Whether to log the dirt block on common setup")
            .define("logDirtBlock", true);

    public static final ModConfigSpec.IntValue MAGIC_NUMBER = BUILDER
            .comment("A magic number")
            .defineInRange("magicNumber", 42, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.ConfigValue<String> MAGIC_NUMBER_INTRODUCTION = BUILDER
            .comment("What you want the introduction message to be for the magic number")
            .define("magicNumberIntroduction", "The magic number is... ");

    // a list of strings that are treated as resource locations for items
    public static final ModConfigSpec.ConfigValue<List<? extends String>> ITEM_STRINGS = BUILDER
            .comment("A list of items to log on common setup.")
            .defineListAllowEmpty("items", List.of("minecraft:iron_ingot"), () -> "", Config::validateItemName);

    // --- Debug Monitor ---
    public static final ModConfigSpec.BooleanValue DEBUG_MODE = BUILDER
            .comment("Enable NoitaCraft debug monitor. When enabled, casting data is collected and displayed.")
            .define("debugMode", false);

    public static final ModConfigSpec.BooleanValue DEBUG_HUD_ENABLED = BUILDER
            .comment("Show the debug HUD overlay on screen. Requires debugMode=true.")
            .define("debugHudEnabled", true);

    public static final ModConfigSpec.BooleanValue DEBUG_LOG_ENABLED = BUILDER
            .comment("Output detailed debug logs to the game log. Requires debugMode=true.")
            .define("debugLogEnabled", false);

    public static final ModConfigSpec.BooleanValue DEBUG_PROJECTILE_TRAIL = BUILDER
            .comment("Render projectile flight trail particles when debug mode is active.")
            .define("debugProjectileTrail", false);

    static final ModConfigSpec SPEC = BUILDER.build();

    // Convenience accessors
    public static boolean debugEnabled() { return DEBUG_MODE.getAsBoolean(); }
    public static boolean debugHudEnabled() { return DEBUG_HUD_ENABLED.getAsBoolean(); }
    public static boolean debugLogEnabled() { return DEBUG_LOG_ENABLED.getAsBoolean(); }
    public static boolean debugProjectileTrail() { return DEBUG_PROJECTILE_TRAIL.getAsBoolean(); }

    private static boolean validateItemName(final Object obj) {
        return obj instanceof String itemName && BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse(itemName));
    }
}
