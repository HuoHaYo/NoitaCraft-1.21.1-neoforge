package com.noitacraft.noiracraftmod;

import com.noitacraft.noiracraftmod.client.InvisibleEntityRenderer;
import com.noitacraft.noiracraftmod.client.SpellProjectileRenderer;
import com.noitacraft.noiracraftmod.entity.ModEntities;
import com.noitacraft.noiracraftmod.fluid.FluidBlockEntityRenderer;
import com.noitacraft.noiracraftmod.fluid.ModBlockEntities;
import com.noitacraft.noiracraftmod.spell.material.MaterialSpellItem;
import com.noitacraft.noiracraftmod.spell.ModSpells;
import com.noitacraft.noiracraftmod.spell.SpellItem;
import com.noitacraft.noiracraftmod.spell.SpellType;
import com.noitacraft.noiracraftmod.wand.ModMenuTypes;
import com.noitacraft.noiracraftmod.worldgen.ModDimensionBlocks;
import com.noitacraft.noiracraftmod.wand.WandEditorMenu;
import com.noitacraft.noiracraftmod.wand.WandEditorScreen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.registries.DeferredItem;

@Mod(value = NoitaCraft.MODID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = NoitaCraft.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class NoitaCraftClient {
    public NoitaCraftClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        NoitaCraft.LOGGER.info("HELLO FROM CLIENT SETUP");
        NoitaCraft.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
        
        event.enqueueWork(NoitaCraftClient::registerScreens);
    }
    
    @SubscribeEvent
    static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SPELL_PROJECTILE.get(), SpellProjectileRenderer::new);
        event.registerEntityRenderer(ModEntities.SWARM_MINION.get(), InvisibleEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.ELECTRIC_CHARGE.get(), InvisibleEntityRenderer::new);
        event.registerEntityRenderer(ModEntities.HAZARD.get(), InvisibleEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_BLOCK_ENTITY.get(), FluidBlockEntityRenderer::new);
    }

    // Pale yellow tint: 0xFFF5E6A0
    private static final int PALE_YELLOW = 0xFF_F5E6A0;

    @SubscribeEvent
    static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        for (DeferredItem<SpellItem> entry : ModSpells.getSpellsByType(SpellType.MATERIAL)) {
            if (entry.get() instanceof MaterialSpellItem matItem) {
                event.register((stack, tintIndex) -> {
                    if (tintIndex == 1) {
                        return matItem.getMaterialData(stack).tintColor();
                    }
                    return 0xFFFFFFFF;
                }, entry.get());
            }
        }
    }

    @SubscribeEvent
    static void registerBlockColors(RegisterColorHandlersEvent.Block event) {
        // Giant Egg tinted pale yellow (reuses dragon egg model)
        event.register((state, level, pos, tintIndex) -> PALE_YELLOW,
                ModDimensionBlocks.GIANT_EGG.get());
    }
    
    @SuppressWarnings("unchecked")
    private static void registerScreens() {
        MenuType<WandEditorMenu> menuType = ModMenuTypes.WAND_EDITOR.get();
        MenuScreens.ScreenConstructor<WandEditorMenu, WandEditorScreen> factory = WandEditorScreen::new;
        try {
            var method = MenuScreens.class.getDeclaredMethod("register", MenuType.class, MenuScreens.ScreenConstructor.class);
            method.setAccessible(true);
            method.invoke(null, menuType, factory);
        } catch (Exception e) {
            NoitaCraft.LOGGER.error("Failed to register wand editor screen", e);
        }
    }
}
