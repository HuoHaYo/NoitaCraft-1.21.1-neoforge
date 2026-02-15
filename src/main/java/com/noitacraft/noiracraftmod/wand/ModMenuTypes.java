package com.noitacraft.noiracraftmod.wand;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, NoitaCraft.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<WandEditorMenu>> WAND_EDITOR =
        MENUS.register("wand_editor",
            () -> IMenuTypeExtension.create((containerId, playerInventory, buf) -> {
                return new WandEditorMenu(containerId, playerInventory, playerInventory.player.getMainHandItem());
            }));

    public static void register(IEventBus eventBus) {
        MENUS.register(eventBus);
    }
}
