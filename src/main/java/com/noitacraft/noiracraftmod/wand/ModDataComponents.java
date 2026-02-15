package com.noitacraft.noiracraftmod.wand;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModDataComponents {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, NoitaCraft.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WandData>> WAND_DATA =
        DATA_COMPONENTS.register("wand_data",
            () -> DataComponentType.<WandData>builder()
                .persistent(WandData.CODEC)
                .networkSynchronized(WandData.STREAM_CODEC)
                .build());

    public static void register(IEventBus eventBus) {
        DATA_COMPONENTS.register(eventBus);
    }
}
