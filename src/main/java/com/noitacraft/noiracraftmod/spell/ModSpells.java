package com.noitacraft.noiracraftmod.spell;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModSpells {
    public static final DeferredRegister.Items SPELLS = DeferredRegister.createItems(NoitaCraft.MODID);

    // ========== 投射物法术 ==========
    public static final DeferredItem<SpellItem> SPARK_BOLT = SPELLS.register("spark_bolt",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("spark_bolt", SpellType.PROJECTILE)
                            .manaCost(5)
                            .castDelay(5)
                            .spread(2.0f)
                            .unlimited()
                            .build()));

    // ========== 静态投射物法术 ==========
    public static final DeferredItem<SpellItem> HEALING_CIRCLE = SPELLS.register("healing_circle",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("healing_circle", SpellType.STATIC_PROJECTILE)
                            .manaCost(80)
                            .castDelay(30)
                            .rechargeTime(60)
                            .uses(3)
                            .build()));

    // ========== 投射修正法术 ==========
    public static final DeferredItem<SpellItem> LIGHT = SPELLS.register("light_modifier",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("light_modifier", SpellType.MODIFIER)
                            .manaCost(2)
                            .unlimited()
                            .build()));

    public static final DeferredItem<SpellItem> CRITICAL_HIT = SPELLS.register("critical_hit",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("critical_hit", SpellType.MODIFIER)
                            .manaCost(15)
                            .spread(5.0f)
                            .unlimited()
                            .build()));

    public static final DeferredItem<SpellItem> HOMING_SHORT = SPELLS.register("homing_short",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("homing_short", SpellType.MODIFIER)
                            .manaCost(25)
                            .castDelay(5)
                            .unlimited()
                            .build()));

    // ========== 多重释放法术 ==========
    public static final DeferredItem<SpellItem> DOUBLE_CAST = SPELLS.register("double_cast",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("double_cast", SpellType.MULTICAST)
                            .manaCost(0)
                            .spellCount(2)
                            .spread(10.0f)
                            .unlimited()
                            .build()));

    // ========== 材料法术 ==========
    public static final DeferredItem<SpellItem> WATER = SPELLS.register("water",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("water", SpellType.MATERIAL)
                            .manaCost(10)
                            .castDelay(10)
                            .uses(50)
                            .build()));

    // ========== 其他法术 ==========
    public static final DeferredItem<SpellItem> ALPHA = SPELLS.register("alpha",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("alpha", SpellType.OTHER)
                            .manaCost(0)
                            .unlimited()
                            .build()));

    public static final DeferredItem<SpellItem> SPLIT_IN_TWO = SPELLS.register("split_in_two",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("split_in_two", SpellType.OTHER)
                            .manaCost(20)
                            .spellCount(2)
                            .spread(-5.0f)
                            .unlimited()
                            .build()));

    // ========== 实用法术 ==========
    public static final DeferredItem<SpellItem> WAND_REFRESH = SPELLS.register("wand_refresh",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("wand_refresh", SpellType.UTILITY)
                            .manaCost(0)
                            .rechargeTime(-50)
                            .uses(3)
                            .build()));

    // ========== 被动法术 ==========
    public static final DeferredItem<SpellItem> TORCH = SPELLS.register("torch",
            () -> new SpellItem(new Item.Properties(),
                    () -> SpellData.builder("torch", SpellType.PASSIVE)
                            .manaCost(0)
                            .unlimited()
                            .build()));
}
