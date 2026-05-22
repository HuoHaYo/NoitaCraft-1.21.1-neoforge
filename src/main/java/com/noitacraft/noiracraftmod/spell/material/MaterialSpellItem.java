package com.noitacraft.noiracraftmod.spell.material;

import java.util.List;
import java.util.function.Supplier;

import com.noitacraft.noiracraftmod.spell.ModSpellComponents;
import com.noitacraft.noiracraftmod.spell.SpellData;
import com.noitacraft.noiracraftmod.spell.SpellItem;
import com.noitacraft.noiracraftmod.spell.SpellType;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

public class MaterialSpellItem extends SpellItem {

    private final String initialBlockId;
    private final boolean initialIsFluid;
    private final int initialTintColor;

    public MaterialSpellItem(Properties properties, Supplier<SpellData> spellDataSupplier,
                              String initialBlockId, boolean isFluid, int tintColor) {
        super(properties, spellDataSupplier);
        this.initialBlockId = initialBlockId;
        this.initialIsFluid = isFluid;
        this.initialTintColor = tintColor;
    }

    @SuppressWarnings("unchecked")
    public MaterialSpellData getMaterialData(ItemStack stack) {
        DataComponentType<MaterialSpellData> type =
            (DataComponentType<MaterialSpellData>) ModSpellComponents.MATERIAL_SPELL_DATA.get();
        MaterialSpellData data = stack.get(type);
        if (data == null) {
            data = new MaterialSpellData(initialBlockId, initialIsFluid, initialTintColor);
            stack.set(type, data);
        }
        return data;
    }

    @SuppressWarnings("unchecked")
    public void setMaterialData(ItemStack stack, MaterialSpellData data) {
        DataComponentType<MaterialSpellData> type =
            (DataComponentType<MaterialSpellData>) ModSpellComponents.MATERIAL_SPELL_DATA.get();
        stack.set(type, data);
    }

    public BlockState getStoredBlockState(ItemStack stack) {
        return getMaterialData(stack).getBlockState();
    }

    public void ensureDefaultMaterialData(ItemStack stack) {
        if (!stack.has((DataComponentType<?>) ModSpellComponents.MATERIAL_SPELL_DATA.get())) {
            setMaterialData(stack, new MaterialSpellData(initialBlockId, initialIsFluid, initialTintColor));
        }
    }

    /**
     * Called when the projectile successfully places a block.
     * Consumes uses and reverts to blank if depleted.
     */
    public void consumePlacementUse(ItemStack stack) {
        MaterialSpellData matData = getMaterialData(stack);
        SpellData spellData = getSpellData(stack);

        int usesToConsume;
        if (matData.isFluid()) {
            usesToConsume = Math.min(16, spellData.uses());
        } else {
            usesToConsume = 1;
        }

        SpellData newData = spellData;
        for (int i = 0; i < usesToConsume; i++) {
            newData = newData.consumeUse();
        }
        setSpellData(stack, newData);

        if (newData.uses() <= 0 && !newData.isUnlimited()) {
            setMaterialData(stack, MaterialSpellData.EMPTY);
            setSpellData(stack, getBlankSpellData());
        }
    }

    /**
     * Add uses to this spell, for crafting/charging. Sets block type if currently blank.
     */
    public void addUses(ItemStack stack, String blockId, boolean isFluid, int amount, int tintColor) {
        MaterialSpellData matData = getMaterialData(stack);
        SpellData spellData = getSpellData(stack);

        if (matData.isBlank()) {
            setMaterialData(stack, new MaterialSpellData(blockId, isFluid, tintColor));
        }

        int newUses = Math.min(spellData.uses() + amount, 999);
        SpellData updated = spellData.withUses(newUses).withMaxUses(999);
        setSpellData(stack, updated);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        ItemStack stack = context.getItemInHand();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState clickedBlock = level.getBlockState(pos);

        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (clickedBlock.isAir()) return InteractionResult.PASS;
        if (BlockStrength.isFluid(clickedBlock)) return InteractionResult.PASS;

        MaterialSpellData matData = getMaterialData(stack);
        String clickedBlockId = net.minecraft.core.registries.BuiltInRegistries.BLOCK
            .getKey(clickedBlock.getBlock()).toString();

        if (!matData.isBlank() && !matData.blockId().equals(clickedBlockId)) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                    Component.translatable("tooltip.noitacraft.material_spell.wrong_block"), true);
            }
            return InteractionResult.PASS;
        }

        int tintColor = computeBlockColor(clickedBlock);
        addUses(stack, clickedBlockId, false, 1, tintColor);

        if (!level.isClientSide) {
            level.destroyBlock(pos, false);
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                 List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        MaterialSpellData matData = getMaterialData(stack);

        if (matData.isBlank()) {
            tooltip.add(Component.translatable("tooltip.noitacraft.material_spell.blank")
                .withStyle(ChatFormatting.GRAY));
        } else {
            BlockState state = matData.getBlockState();
            String blockName = state.getBlock().getName().getString();
            tooltip.add(Component.translatable("tooltip.noitacraft.material_spell.block", blockName)
                .withStyle(ChatFormatting.GREEN));
        }

        tooltip.add(Component.translatable("tooltip.noitacraft.material_spell.charge_hint")
            .withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        MaterialSpellData matData = getMaterialData(stack);
        return !matData.isBlank();
    }

    @Override
    public Component getName(ItemStack stack) {
        MaterialSpellData matData = getMaterialData(stack);
        if (!matData.isBlank()) {
            BlockState state = matData.getBlockState();
            String blockName = state.getBlock().getName().getString();
            return Component.translatable("item.noitacraft.material_spell_filled",
                blockName);
        }
        return super.getName(stack);
    }

    public static int computeBlockColor(BlockState state) {
        MapColor mapColor = state.getMapColor(null, null);
        if (mapColor != null) {
            return 0xFF000000 | mapColor.col;
        }
        return 0xFFFFFFFF;
    }

    private SpellData getBlankSpellData() {
        return SpellData.builder("material_blank", SpellType.MATERIAL)
            .manaCost(0)
            .castDelay(0)
            .rechargeTime(0)
            .spread(0.0f)
            .spellCount(1)
            .uses(999)
            .damage(0.0f)
            .speed(1.0f)
            .build();
    }
}
