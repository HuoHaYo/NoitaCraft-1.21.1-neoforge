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
        super(properties.stacksTo(1));
        this.spellDataSupplier = spellDataSupplier;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);

        SpellData data = getSpellData(stack);

        tooltipComponents.add(Component.literal(""));
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.info").withStyle(ChatFormatting.GOLD));

        // Description (from JSON "description" field, translation key like "$actiondesc_xxx")
        String descKey = data.description();
        if (!descKey.isEmpty()) {
            // Strip leading "$" if present — the JSON "$" prefix marks a translation key
            String key = descKey.startsWith("$") ? descKey.substring(1) : descKey;
            tooltipComponents.add(Component.translatable(key).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        }

        tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.type", formatType(data.type()))
                .withStyle(ChatFormatting.AQUA));

        // Flag spells whose behaviour is not implemented yet.
        if (!SpellImplementationStatus.isImplemented(data)) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.not_implemented")
                    .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.mana_cost", data.manaCost())
                .withStyle(ChatFormatting.BLUE));

        if (data.castDelay() > 0) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.cast_delay", data.castDelay())
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (data.rechargeTime() > 0) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.recharge_time", data.rechargeTime())
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (data.spread() != 0) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.spread", String.format("%.1f", data.spread()))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        int displayedCount = switch (data.type()) {
            case PROJECTILE, STATIC_PROJECTILE, MATERIAL -> data.projectileCount();
            default -> data.spellCount();
        };
        if (displayedCount > 1) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.spells", displayedCount)
                    .withStyle(ChatFormatting.GREEN));
        }

        // Trigger info
        if (data.isTriggered()) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.trigger", data.builtinTriggerCount())
                    .withStyle(ChatFormatting.GOLD));
        }

        // Damage and speed
        if (data.damage() > 0) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.damage", String.format("%.1f", data.damage()))
                    .withStyle(ChatFormatting.RED));
        }
        if (data.speed() != 1.0f) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.speed", String.format("%.2f", data.speed()))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }

        // Always cast
        if (data.isAlwaysCast()) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.always_cast")
                    .withStyle(ChatFormatting.GOLD));
        }

        if (!data.isUnlimited()) {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.uses", data.uses(), data.maxUses())
                    .withStyle(data.uses() > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        } else {
            tooltipComponents.add(Component.translatable("tooltip.noitacraft.spell.uses_unlimited")
                    .withStyle(ChatFormatting.GREEN));
        }
    }

    private Component formatType(SpellType type) {
        return switch (type) {
            case PROJECTILE -> Component.translatable("spelltype.noitacraft.projectile");
            case STATIC_PROJECTILE -> Component.translatable("spelltype.noitacraft.static_projectile");
            case MODIFIER -> Component.translatable("spelltype.noitacraft.modifier");
            case MULTICAST -> Component.translatable("spelltype.noitacraft.multicast");
            case TRIGGER_HIT -> Component.translatable("spelltype.noitacraft.trigger_hit");
            case TRIGGER_TIMER -> Component.translatable("spelltype.noitacraft.trigger_timer");
            case TRIGGER_DEATH -> Component.translatable("spelltype.noitacraft.trigger_death");
            case MATERIAL -> Component.translatable("spelltype.noitacraft.material");
            case OTHER -> Component.translatable("spelltype.noitacraft.other");
            case UTILITY -> Component.translatable("spelltype.noitacraft.utility");
            case PASSIVE -> Component.translatable("spelltype.noitacraft.passive");
            case DIVIDE_BY -> Component.translatable("spelltype.noitacraft.divide_by");
            case LAMBDA -> Component.translatable("spelltype.noitacraft.lambda");
        };
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    @SuppressWarnings("unchecked")
    public SpellData getSpellData(ItemStack stack) {
        DataComponentType<SpellData> type = (DataComponentType<SpellData>) ModSpellComponents.SPELL_DATA.get();
        SpellData persisted = stack.get(type);
        SpellData fresh = spellDataSupplier.get();

        if (persisted != null) {
            // Static definition data always comes from the current supplier. Only
            // runtime use counters survive a data-pack/code update. The previous
            // implementation compared the counters first and therefore returned a
            // completely stale persisted definition whenever the counters happened
            // to match.
            int runtimeUses = persisted.isUnlimited() && !fresh.isUnlimited()
                ? fresh.uses() : persisted.uses();
            SpellData merged = fresh.withUses(runtimeUses);
            if (!fresh.isUnlimited() && persisted.maxUses() > fresh.maxUses()) {
                merged = merged.withMaxUses(persisted.maxUses());
            }
            if (!merged.equals(persisted)) {
                stack.set(type, merged);
            }
            return merged;
        }

        stack.set(type, fresh);
        return fresh;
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
