package com.noitacraft.noiracraftmod.wand;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModWands {
    public static final DeferredRegister.Items WANDS = DeferredRegister.createItems(NoitaCraft.MODID);

    public static final DeferredItem<WandItem> BASIC_WAND = WANDS.register("basic_wand",
            () -> new WandItem(new Item.Properties(), WandProperties::createDefault));

    public static final DeferredItem<WandItem> BOMB_WAND = WANDS.register("bomb_wand",
            () -> new WandItem(new Item.Properties(), WandProperties::createBombWand));

    public static final DeferredItem<WandItem> RAPID_FIRE_WAND = WANDS.register("rapid_fire_wand",
            () -> new WandItem(new Item.Properties(), WandProperties::createRapidFireWand));

    public static final DeferredItem<WandItem> SHUFFLE_WAND = WANDS.register("shuffle_wand",
            () -> new WandItem(new Item.Properties(), WandProperties::createShuffleWand));

    public static final DeferredItem<WandItem> MAGIC_MISSILE_WAND = WANDS.register("magic_missile_wand",
            () -> new WandItem(new Item.Properties(), WandProperties::createMagicMissileWand));
}
