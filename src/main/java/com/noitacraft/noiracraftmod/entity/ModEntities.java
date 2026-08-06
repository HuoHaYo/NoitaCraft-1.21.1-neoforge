package com.noitacraft.noiracraftmod.entity;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.ENTITY_TYPE, NoitaCraft.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<SpellProjectileEntity>> SPELL_PROJECTILE =
        ENTITIES.register("spell_projectile",
            () -> EntityType.Builder.<SpellProjectileEntity>of(SpellProjectileEntity::new, MobCategory.MISC)
                .sized(0.25F, 0.25F)
                .clientTrackingRange(4)
                .updateInterval(1)
                .build(NoitaCraft.MODID + ":spell_projectile"));

    public static final DeferredHolder<EntityType<?>, EntityType<SwarmMinionEntity>> SWARM_MINION =
        ENTITIES.register("swarm_minion",
            () -> EntityType.Builder.<SwarmMinionEntity>of(SwarmMinionEntity::new, MobCategory.MISC)
                .sized(0.35F, 0.35F)
                .clientTrackingRange(6)
                .updateInterval(2)
                .build(NoitaCraft.MODID + ":swarm_minion"));

    public static final DeferredHolder<EntityType<?>, EntityType<ElectricChargeEntity>> ELECTRIC_CHARGE =
        ENTITIES.register("electric_charge",
            () -> EntityType.Builder.<ElectricChargeEntity>of(ElectricChargeEntity::new, MobCategory.MISC)
                .sized(0.15F, 0.15F)
                .clientTrackingRange(6)
                .updateInterval(1)
                .build(NoitaCraft.MODID + ":electric_charge"));

    public static final DeferredHolder<EntityType<?>, EntityType<HazardEntity>> HAZARD =
        ENTITIES.register("hazard",
            () -> EntityType.Builder.<HazardEntity>of(HazardEntity::new, MobCategory.MISC)
                .sized(0.4F, 0.4F)
                .clientTrackingRange(8)
                .updateInterval(1)
                .build(NoitaCraft.MODID + ":hazard"));

    public static void register(IEventBus eventBus) {
        ENTITIES.register(eventBus);
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(SWARM_MINION.get(), SwarmMinionEntity.createAttributes().build());
    }
}
