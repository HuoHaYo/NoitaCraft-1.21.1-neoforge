package com.noitacraft.noiracraftmod.spell;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModSpellComponents {
    public static final DeferredRegister<DataComponentType<?>> SPELL_COMPONENTS =
        DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, NoitaCraft.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SpellData>> SPELL_DATA =
        SPELL_COMPONENTS.register("spell_data",
            () -> DataComponentType.<SpellData>builder()
                .persistent(SpellData.CODEC)
                .networkSynchronized(SpellData.STREAM_CODEC)
                .build());

    public static void register(IEventBus eventBus) {
        SPELL_COMPONENTS.register(eventBus);
    }
}
