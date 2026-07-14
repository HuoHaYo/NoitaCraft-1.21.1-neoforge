package com.noitacraft.noiracraftmod.wand;

import java.util.List;
import java.util.function.Supplier;

import com.noitacraft.noiracraftmod.spell.CastContext;
import com.noitacraft.noiracraftmod.spell.SpellCasterEngine;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class WandItem extends Item {
    private final Supplier<WandProperties> propertiesSupplier;

    public WandItem(Properties properties, Supplier<WandProperties> propertiesSupplier) {
        super(properties.stacksTo(1));
        this.propertiesSupplier = propertiesSupplier;
    }

    @Override
    @SuppressWarnings("unchecked")
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.isShiftKeyDown()) {
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                openWandEditor(serverPlayer, stack, hand);
            }
            return InteractionResultHolder.success(stack);
        }

        WandData wandData = getWandData(stack);

        if (!wandData.canCast(0)) {
            if (!level.isClientSide) {
                if (wandData.currentCastDelay() > 0 || wandData.currentRechargeTime() > 0) {
                    player.sendSystemMessage(Component.translatable("message.noitacraft.wand.cooldown").withStyle(ChatFormatting.YELLOW));
                } else {
                    player.sendSystemMessage(Component.translatable("message.noitacraft.wand.no_mana").withStyle(ChatFormatting.RED));
                }
            }
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide && level instanceof ServerLevel serverLevel) {
            CastContext.CastResult result = SpellCasterEngine.cast(serverLevel, player, stack, wandData, hand);

            WandData newData = wandData.withLastCastStatus(result.status);

            if (result.success) {
                newData = newData.consumeMana(result.manaUsed)
                    .withCastDelay(result.castDelay)
                    .withRechargeTime(result.rechargeTime);

                DataComponentType<WandData> type = (DataComponentType<WandData>) ModDataComponents.WAND_DATA.get();
                stack.set(type, newData);

                player.sendSystemMessage(Component.translatable("message.noitacraft.wand.cast_success", newData.currentMana(), newData.manaMax())
                    .withStyle(ChatFormatting.GREEN));
            } else if (result.message != null) {
                player.sendSystemMessage(Component.literal(result.message).withStyle(ChatFormatting.RED));
            } else {
                DataComponentType<WandData> type = (DataComponentType<WandData>) ModDataComponents.WAND_DATA.get();
                stack.set(type, newData);
            }
        }

        return InteractionResultHolder.success(stack);
    }

    private void openWandEditor(ServerPlayer player, ItemStack wandStack, InteractionHand hand) {
        player.openMenu(new WandEditorMenuProvider(wandStack, hand));
    }

    @Override
    @SuppressWarnings("unchecked")
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);

        WandData data = getWandData(stack);

        tooltipComponents.add(Component.literal(""));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.properties").withStyle(ChatFormatting.GOLD));

        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.shuffle", data.shuffle() ? Component.translatable("tooltip.noitacraft.wand.yes") : Component.translatable("tooltip.noitacraft.wand.no"))
                .withStyle(data.shuffle() ? ChatFormatting.RED : ChatFormatting.GREEN));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.spells_per_cast", data.spellsPerCast())
                .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.cast_delay", data.castDelay())
                .withStyle(ChatFormatting.YELLOW));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.recharge_time", data.rechargeTime())
                .withStyle(ChatFormatting.YELLOW));

        tooltipComponents.add(Component.literal(""));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.mana", data.currentMana(), data.manaMax())
                .withStyle(ChatFormatting.BLUE));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.mana_charge_speed", data.manaChargeSpeed())
                .withStyle(ChatFormatting.BLUE));

        tooltipComponents.add(Component.literal(""));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.capacity", data.capacity())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.spread", String.format("%.1f", data.spread()))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.speed_multiplier", String.format("%.2f", data.speedMultiplier()))
                .withStyle(ChatFormatting.LIGHT_PURPLE));

        tooltipComponents.add(Component.literal(""));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.wand.usage")
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    @SuppressWarnings("unchecked")
    public WandData getWandData(ItemStack stack) {
        DataComponentType<WandData> type = (DataComponentType<WandData>) ModDataComponents.WAND_DATA.get();
        WandData data = stack.get(type);
        if (data == null) {
            WandProperties props = propertiesSupplier.get();
            data = WandData.fromProperties(props).createInstanced();
            stack.set(type, data);
        }
        return data;
    }

    @SuppressWarnings("unchecked")
    public void tickWand(ItemStack stack) {
        DataComponentType<WandData> type = (DataComponentType<WandData>) ModDataComponents.WAND_DATA.get();
        WandData data = getWandData(stack);
        WandData newData = data.tick();
        // Only write back if something actually changed — avoids marking
        // the stack dirty every tick, which can interfere with save.
        if (!newData.equals(data)) {
            stack.set(type, newData);
        }
    }
}
