package com.noitacraft.noiracraftmod.spell;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class SpellItem extends Item {
    private final Supplier<SpellData> spellDataSupplier;

    public SpellItem(Properties properties, Supplier<SpellData> spellDataSupplier) {
        super(properties);
        this.spellDataSupplier = spellDataSupplier;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);

        SpellData data = getSpellData(stack);

        tooltipComponents.add(Component.literal(""));
        tooltipComponents.add(Component.literal("=== Spell Info ===").withStyle(ChatFormatting.GOLD));

        tooltipComponents.add(Component.literal("Type: " + formatType(data.type()))
                .withStyle(ChatFormatting.AQUA));
        tooltipComponents.add(Component.literal("Mana Cost: " + data.manaCost())
                .withStyle(ChatFormatting.BLUE));

        if (data.castDelay() > 0) {
            tooltipComponents.add(Component.literal("Cast Delay: +" + data.castDelay() + " ticks")
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (data.rechargeTime() > 0) {
            tooltipComponents.add(Component.literal("Recharge Time: +" + data.rechargeTime() + " ticks")
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (data.spread() != 0) {
            tooltipComponents.add(Component.literal("Spread: " + String.format("%.1f", data.spread()) + "°")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        if (data.spellCount() > 1) {
            tooltipComponents.add(Component.literal("Spells: " + data.spellCount())
                    .withStyle(ChatFormatting.GREEN));
        }

        // Trigger info
        if (data.isTriggered() || data.triggerCount() > 0) {
            tooltipComponents.add(Component.literal("Trigger: " + data.triggerCount() + " spells")
                    .withStyle(ChatFormatting.GOLD));
        }

        // Damage and speed
        if (data.damage() > 0) {
            tooltipComponents.add(Component.literal("Damage: " + String.format("%.1f", data.damage()))
                    .withStyle(ChatFormatting.RED));
        }
        if (data.speed() != 1.0f) {
            tooltipComponents.add(Component.literal("Speed: " + String.format("%.2f", data.speed()) + "x")
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        // Always cast
        if (data.isAlwaysCast()) {
            tooltipComponents.add(Component.literal("Always Cast")
                    .withStyle(ChatFormatting.GOLD));
        }

        if (!data.isUnlimited()) {
            tooltipComponents.add(Component.literal("Uses: " + data.uses() + "/" + data.maxUses())
                    .withStyle(data.uses() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        } else {
            tooltipComponents.add(Component.literal("Uses: Unlimited")
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    private String formatType(SpellType type) {
        return switch (type) {
            case PROJECTILE -> "Projectile";
            case STATIC_PROJECTILE -> "Static Projectile";
            case MODIFIER -> "Modifier";
            case MULTICAST -> "Multicast";
            case MATERIAL -> "Material";
            case OTHER -> "Other";
            case UTILITY -> "Utility";
            case PASSIVE -> "Passive";
        };
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @SuppressWarnings("unchecked")
    public SpellData getSpellData(ItemStack stack) {
        DataComponentType<SpellData> type = (DataComponentType<SpellData>) ModSpellComponents.SPELL_DATA.get();
        SpellData data = stack.get(type);
        if (data == null) {
            data = spellDataSupplier.get();
            stack.set(type, data);
        }
        return data;
    }

    @SuppressWarnings("unchecked")
    public void setSpellData(ItemStack stack, SpellData data) {
        DataComponentType<SpellData> type = (DataComponentType<SpellData>) ModSpellComponents.SPELL_DATA.get();
        stack.set(type, data);
    }

    public SpellData getDefaultSpellData() {
        return spellDataSupplier.get();
    }
}