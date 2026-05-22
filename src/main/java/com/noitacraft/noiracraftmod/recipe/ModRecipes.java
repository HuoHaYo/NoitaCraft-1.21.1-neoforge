package com.noitacraft.noiracraftmod.recipe;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, NoitaCraft.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MaterialSpellRecipe>>
        MATERIAL_SPELL_RECIPE_SERIALIZER = RECIPE_SERIALIZERS.register("material_spell_charging",
            MaterialSpellRecipe.Serializer::new);

    public static void register(IEventBus eventBus) {
        RECIPE_SERIALIZERS.register(eventBus);
    }
}
