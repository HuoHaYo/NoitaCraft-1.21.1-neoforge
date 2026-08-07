package com.noitacraft.noiracraftmod;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.noitacraft.noiracraftmod.data.ModAttachments;
import com.noitacraft.noiracraftmod.entity.ModEntities;
import com.noitacraft.noiracraftmod.fluid.ModBlockEntities;
import com.noitacraft.noiracraftmod.fluid.ModFluidBlocks;
import com.noitacraft.noiracraftmod.fluid.ModFluidItems;
import com.noitacraft.noiracraftmod.fluid.ModFluids;
import com.noitacraft.noiracraftmod.item.StarterGiftPackItem;
import com.noitacraft.noiracraftmod.recipe.ModRecipes;
import com.noitacraft.noiracraftmod.spell.ModSpellComponents;
import com.noitacraft.noiracraftmod.spell.ModSpells;
import com.noitacraft.noiracraftmod.spell.SpellItem;
import com.noitacraft.noiracraftmod.spell.SpellType;
import com.noitacraft.noiracraftmod.wand.ModDataComponents;
import com.noitacraft.noiracraftmod.wand.ModMenuTypes;
import com.noitacraft.noiracraftmod.wand.ModWands;
import com.noitacraft.noiracraftmod.wand.WandItem;
import com.noitacraft.noiracraftmod.worldgen.ChestTypeManager;
import com.noitacraft.noiracraftmod.worldgen.LootTableModifier;
import com.noitacraft.noiracraftmod.worldgen.ModDimensionBlocks;
import com.noitacraft.noiracraftmod.worldgen.SpawnChestGenerator;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

@Mod(NoitaCraft.MODID)
public class NoitaCraft {
    public static final String MODID = "noitacraft";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredBlock<Block> EXAMPLE_BLOCK = BLOCKS.registerSimpleBlock("example_block", BlockBehaviour.Properties.of().mapColor(MapColor.STONE));
    public static final DeferredItem<BlockItem> EXAMPLE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("example_block", EXAMPLE_BLOCK);

    public static final DeferredItem<Item> EXAMPLE_ITEM = ITEMS.registerSimpleItem("example_item", new Item.Properties().food(new FoodProperties.Builder()
            .alwaysEdible().nutrition(1).saturationModifier(2f).build()));

    public static final DeferredItem<StarterGiftPackItem> STARTER_GIFT_PACK = ITEMS.register(
        "starter_gift_pack",
        () -> new StarterGiftPackItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB = CREATIVE_MODE_TABS.register("example_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> {
                var firstWand = ModWands.getFirstWandOfCategory(true);
                return firstWand != null ? firstWand.get().getDefaultInstance() : ItemStack.EMPTY;
            })
            .displayItems((parameters, output) -> {
                output.accept(EXAMPLE_ITEM.get());
                output.accept(ModDimensionBlocks.GIANT_EGG_ITEM.get());
            }).build());

    // ============ Fluid Tab ============
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FLUIDS_TAB = CREATIVE_MODE_TABS.register("fluids_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.fluids"))
            .withTabsBefore(EXAMPLE_TAB.getKey())
            .icon(() -> ModFluidItems.THIN_LIQUID_BUCKET.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ModFluidItems.THIN_LIQUID_BUCKET.get());
                output.accept(ModFluidItems.THICK_LIQUID_BUCKET.get());
                output.accept(ModFluidItems.THIN_LIQUID_BOTTLE.get());
                output.accept(ModFluidItems.THICK_LIQUID_BOTTLE.get());
            }).build());

    // ============ Wand Tabs ============
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> REGULAR_WANDS_TAB = CREATIVE_MODE_TABS.register("regular_wands_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.regular_wands"))
            .withTabsBefore(FLUIDS_TAB.getKey())
            .icon(() -> ModWands.getFirstWandOfCategory(true).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<WandItem> wand : ModWands.getWandsByCategory(true)) {
                    output.accept(wand.get());
                }
            }).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPECIAL_WANDS_TAB = CREATIVE_MODE_TABS.register("special_wands_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.special_wands"))
            .withTabsBefore(REGULAR_WANDS_TAB.getKey())
            .icon(() -> ModWands.getFirstWandOfCategory(false).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<WandItem> wand : ModWands.getWandsByCategory(false)) {
                    output.accept(wand.get());
                }
            }).build());

    // ============ Spell Tabs by Type ============
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPELL_PROJECTILE_TAB = CREATIVE_MODE_TABS.register("spell_projectile_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.spell_projectile"))
            .withTabsBefore(SPECIAL_WANDS_TAB.getKey())
            .icon(() -> ModSpells.getFirstSpellOfType(SpellType.PROJECTILE).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.PROJECTILE)) {
                    output.accept(spell.get());
                }
            }).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPELL_STATIC_PROJECTILE_TAB = CREATIVE_MODE_TABS.register("spell_static_projectile_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.spell_static_projectile"))
            .withTabsBefore(SPELL_PROJECTILE_TAB.getKey())
            .icon(() -> ModSpells.getFirstSpellOfType(SpellType.STATIC_PROJECTILE).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.STATIC_PROJECTILE)) {
                    output.accept(spell.get());
                }
            }).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPELL_MODIFIER_TAB = CREATIVE_MODE_TABS.register("spell_modifier_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.spell_modifier"))
            .withTabsBefore(SPELL_STATIC_PROJECTILE_TAB.getKey())
            .icon(() -> ModSpells.getFirstSpellOfType(SpellType.MODIFIER).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.MODIFIER)) {
                    output.accept(spell.get());
                }
            }).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPELL_MULTICAST_TAB = CREATIVE_MODE_TABS.register("spell_multicast_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.spell_multicast"))
            .withTabsBefore(SPELL_MODIFIER_TAB.getKey())
            .icon(() -> ModSpells.getFirstSpellOfType(SpellType.MULTICAST).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.MULTICAST)) {
                    output.accept(spell.get());
                }
            }).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPELL_MATERIAL_TAB = CREATIVE_MODE_TABS.register("spell_material_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.spell_material"))
            .withTabsBefore(SPELL_MULTICAST_TAB.getKey())
            .icon(() -> ModSpells.getFirstSpellOfType(SpellType.MATERIAL).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.MATERIAL)) {
                    output.accept(spell.get());
                }
            }).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPELL_OTHER_TAB = CREATIVE_MODE_TABS.register("spell_other_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.spell_other"))
            .withTabsBefore(SPELL_MATERIAL_TAB.getKey())
            .icon(() -> ModSpells.getFirstSpellOfType(SpellType.OTHER).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.OTHER)) {
                    output.accept(spell.get());
                }
                // Trigger applicator spells are grouped under "Other"
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.TRIGGER_HIT)) {
                    output.accept(spell.get());
                }
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.TRIGGER_TIMER)) {
                    output.accept(spell.get());
                }
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.TRIGGER_DEATH)) {
                    output.accept(spell.get());
                }
                // Divide-by spells
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.DIVIDE_BY)) {
                    output.accept(spell.get());
                }
            }).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPELL_UTILITY_TAB = CREATIVE_MODE_TABS.register("spell_utility_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.spell_utility"))
            .withTabsBefore(SPELL_OTHER_TAB.getKey())
            .icon(() -> ModSpells.getFirstSpellOfType(SpellType.UTILITY).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.UTILITY)) {
                    output.accept(spell.get());
                }
            }).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPELL_PASSIVE_TAB = CREATIVE_MODE_TABS.register("spell_passive_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.noitacraft.spell_passive"))
            .withTabsBefore(SPELL_UTILITY_TAB.getKey())
            .icon(() -> ModSpells.getFirstSpellOfType(SpellType.PASSIVE).get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                for (DeferredItem<SpellItem> spell : ModSpells.getSpellsByType(SpellType.PASSIVE)) {
                    output.accept(spell.get());
                }
            }).build());

    public NoitaCraft(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);

        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        ModAttachments.register(modEventBus);
        ModWands.WANDS.register(modEventBus);
        ModDataComponents.register(modEventBus);
        ModSpells.SPELLS.register(modEventBus);
        ModSpellComponents.register(modEventBus);
        ModMenuTypes.register(modEventBus);
        ModEntities.register(modEventBus);
        modEventBus.addListener(ModEntities::registerAttributes);
        ModFluids.register();
        ModFluidBlocks.FLUID_BLOCKS.register(modEventBus);
        ModFluidItems.FLUID_ITEMS.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModDimensionBlocks.register(modEventBus);

        NeoForge.EVENT_BUS.register(LootTableModifier.class);
        NeoForge.EVENT_BUS.register(SpawnChestGenerator.class);
        NeoForge.EVENT_BUS.register(com.noitacraft.noiracraftmod.spell.SpellActionHandlers.TemporaryBlockManager.class);
        NeoForge.EVENT_BUS.register(this);
        modEventBus.addListener(this::addCreative);
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("HELLO FROM COMMON SETUP");

        // Initialize wand loot generation
        ChestTypeManager.loadChestTypes();
        LootTableModifier.initialize();

        if (Config.LOG_DIRT_BLOCK.getAsBoolean()) {
            LOGGER.info("DIRT BLOCK >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT));
        }

        LOGGER.info("{}{}", Config.MAGIC_NUMBER_INTRODUCTION.get(), Config.MAGIC_NUMBER.getAsInt());

        Config.ITEM_STRINGS.get().forEach((item) -> LOGGER.info("ITEM >> {}", item));
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(EXAMPLE_BLOCK_ITEM);
        }
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("HELLO from server starting");
    }
}
