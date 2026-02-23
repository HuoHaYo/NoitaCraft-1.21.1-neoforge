package com.noitacraft.noiracraftmod;

import com.noitacraft.noiracraftmod.client.SpellProjectileRenderer;
import com.noitacraft.noiracraftmod.entity.ModEntities;
import com.noitacraft.noiracraftmod.fluid.FluidBlockEntityRenderer;
import com.noitacraft.noiracraftmod.fluid.ModBlockEntities;
import com.noitacraft.noiracraftmod.wand.ModMenuTypes;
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
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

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
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_BLOCK_ENTITY.get(), FluidBlockEntityRenderer::new);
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
