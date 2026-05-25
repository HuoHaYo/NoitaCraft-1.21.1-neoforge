package com.noitacraft.noiracraftmod.worldgen;

import com.noitacraft.noiracraftmod.NoitaCraft;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Holds block and item registration for the dimension entry system.
 */
public class ModDimensionBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(NoitaCraft.MODID);
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(NoitaCraft.MODID);

    // Giant Egg — crafted item, placed as block, breaks into portal
    public static final DeferredBlock<GiantEggBlock> GIANT_EGG =
            BLOCKS.register("giant_egg", GiantEggBlock::new);
    public static final DeferredItem<BlockItem> GIANT_EGG_ITEM =
            ITEMS.registerSimpleBlockItem("giant_egg", GIANT_EGG);

    // Portal block — not in creative inventory, spawned by egg breaking
    public static final DeferredBlock<NoitaPortalBlock> NOITA_PORTAL =
            BLOCKS.register("noita_portal", NoitaPortalBlock::new);

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
