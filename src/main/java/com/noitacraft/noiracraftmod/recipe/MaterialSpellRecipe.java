package com.noitacraft.noiracraftmod.recipe;

import com.noitacraft.noiracraftmod.spell.material.MaterialSpellData;
import com.noitacraft.noiracraftmod.spell.material.MaterialSpellItem;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * Custom shapeless recipe for charging material spells with blocks.
 * Matches: 1 MaterialSpellItem + 1-8 identical block items
 * Output: MaterialSpellItem with increased uses
 */
public class MaterialSpellRecipe implements CraftingRecipe {

    public MaterialSpellRecipe() {}

    @Override
    public boolean matches(CraftingInput input, Level level) {
        ItemStack spellStack = ItemStack.EMPTY;
        ItemStack firstBlock = ItemStack.EMPTY;
        int blockCount = 0;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;

            if (stack.getItem() instanceof MaterialSpellItem) {
                if (!spellStack.isEmpty()) return false;
                spellStack = stack;
            } else if (isValidChargeItem(stack)) {
                if (firstBlock.isEmpty()) {
                    firstBlock = stack;
                } else if (!ItemStack.isSameItemSameComponents(firstBlock, stack)) {
                    return false;
                }
                blockCount++;
            } else {
                return false;
            }
        }

        if (spellStack.isEmpty() || blockCount == 0 || blockCount > 8) return false;

        MaterialSpellItem matItem = (MaterialSpellItem) spellStack.getItem();
        MaterialSpellData matData = matItem.getMaterialData(spellStack);

        if (!matData.isBlank()) {
            if (firstBlock.getItem() instanceof BlockItem blockItem) {
                String inputBlockId = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getKey(blockItem.getBlock()).toString();
                if (!matData.blockId().equals(inputBlockId)) return false;
            } else if (matData.isFluid()) {
                return isMatchingFluidCharge(matData, firstBlock);
            } else {
                return false;
            }
        }

        return true;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack spellStack = ItemStack.EMPTY;
        ItemStack firstBlock = ItemStack.EMPTY;
        int blockCount = 0;

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) continue;
            if (stack.getItem() instanceof MaterialSpellItem) {
                spellStack = stack;
            } else if (isValidChargeItem(stack)) {
                if (firstBlock.isEmpty()) firstBlock = stack;
                blockCount++;
            }
        }

        if (spellStack.isEmpty()) return ItemStack.EMPTY;

        ItemStack result = spellStack.copy();
        MaterialSpellItem matItem = (MaterialSpellItem) result.getItem();
        MaterialSpellData matData = matItem.getMaterialData(result);

        String blockId;
        boolean isFluid;
        int tintColor;
        int usesToAdd;

        if (firstBlock.getItem() instanceof BlockItem blockItem) {
            var block = blockItem.getBlock();
            blockId = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString();
            isFluid = false;
            tintColor = MaterialSpellItem.computeBlockColor(block.defaultBlockState());
            usesToAdd = blockCount;
        } else {
            blockId = matData.isBlank() ? "" : matData.blockId();
            isFluid = true;
            tintColor = matData.tintColor();
            usesToAdd = blockCount;
        }

        matItem.addUses(result, blockId, isFluid, usesToAdd, tintColor);
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);

        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.getItem() instanceof BucketItem
                || stack.getItem() == Items.WATER_BUCKET
                || stack.getItem() == Items.LAVA_BUCKET) {
                remaining.set(i, new ItemStack(Items.BUCKET));
            } else if (stack.getItem() == Items.POTION
                || stack.getItem() == Items.GLASS_BOTTLE) {
                remaining.set(i, new ItemStack(Items.GLASS_BOTTLE));
            }
        }

        return remaining;
    }

    private static boolean isValidChargeItem(ItemStack stack) {
        return stack.getItem() instanceof BlockItem
            || stack.getItem() instanceof BucketItem
            || stack.getItem() == Items.WATER_BUCKET
            || stack.getItem() == Items.LAVA_BUCKET
            || stack.getItem() == Items.POTION
            || stack.getItem() == Items.GLASS_BOTTLE;
    }

    private static boolean isMatchingFluidCharge(MaterialSpellData matData, ItemStack stack) {
        if (matData.blockId().contains("water")) {
            return stack.getItem() == Items.WATER_BUCKET
                || stack.getItem() == Items.POTION
                || stack.getItem() == Items.GLASS_BOTTLE;
        } else if (matData.blockId().contains("lava")) {
            return stack.getItem() == Items.LAVA_BUCKET;
        }
        return false;
    }

    // ===== Recipe identity =====

    @Override
    public RecipeSerializer<MaterialSpellRecipe> getSerializer() {
        return ModRecipes.MATERIAL_SPELL_RECIPE_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return RecipeType.CRAFTING;
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.MISC;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    // ===== Serializer =====

    public static class Serializer implements RecipeSerializer<MaterialSpellRecipe> {
        public static final MaterialSpellRecipe INSTANCE = new MaterialSpellRecipe();

        private static final MapCodec<MaterialSpellRecipe> CODEC =
            MapCodec.unit(INSTANCE);

        private static final StreamCodec<RegistryFriendlyByteBuf, MaterialSpellRecipe> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

        @Override
        public MapCodec<MaterialSpellRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MaterialSpellRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
