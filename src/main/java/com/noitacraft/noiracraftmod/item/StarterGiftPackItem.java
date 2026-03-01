package com.noitacraft.noiracraftmod.item;

import java.util.Random;

import com.noitacraft.noiracraftmod.NoitaCraft;
import com.noitacraft.noiracraftmod.spell.ModSpells;
import com.noitacraft.noiracraftmod.spell.SpellItem;
import com.noitacraft.noiracraftmod.wand.ModDataComponents;
import com.noitacraft.noiracraftmod.wand.ModWands;
import com.noitacraft.noiracraftmod.wand.WandData;
import com.noitacraft.noiracraftmod.wand.WandItem;
import com.noitacraft.noiracraftmod.wand.WandSpellInventory;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredItem;

public class StarterGiftPackItem extends Item {
    private static final Random RANDOM = new Random();

    public StarterGiftPackItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            giveStarterItems(serverPlayer);
            if (!player.isCreative()) {
                stack.shrink(1);
            }
            return InteractionResultHolder.success(stack);
        }
        return InteractionResultHolder.pass(stack);
    }

    private void giveStarterItems(ServerPlayer player) {
        // 1. Random wand with light bullet pre-loaded
        ItemStack wand = createWandWithLightBullet();
        if (!wand.isEmpty()) {
            player.getInventory().add(wand);
        }

        // 2. 2 Light Bullets
        DeferredItem<SpellItem> lightBullet = ModSpells.getSpell("light_bullet");
        if (lightBullet != null) {
            ItemStack lightBullets = new ItemStack(lightBullet.get(), 2);
            player.getInventory().add(lightBullets);
        }

        // 3. 1 Double Cast (burst_2)
        DeferredItem<SpellItem> burst2 = ModSpells.getSpell("burst_2");
        if (burst2 != null) {
            player.getInventory().add(new ItemStack(burst2.get()));
        }

        // 4. 1 Bomb
        DeferredItem<SpellItem> bomb = ModSpells.getSpell("bomb");
        if (bomb != null) {
            player.getInventory().add(new ItemStack(bomb.get()));
        }

        player.sendSystemMessage(Component.translatable("message.noitacraft.starter_gift.opened"));
    }

    @SuppressWarnings("unchecked")
    private ItemStack createWandWithLightBullet() {
        var wands = ModWands.getWandList();
        if (wands.isEmpty()) {
            NoitaCraft.LOGGER.warn("No wands registered for starter gift pack");
            return ItemStack.EMPTY;
        }

        DeferredItem<SpellItem> lightBullet = ModSpells.getSpell("light_bullet");
        if (lightBullet == null) {
            NoitaCraft.LOGGER.warn("light_bullet spell not found for starter gift pack");
            return ItemStack.EMPTY;
        }

        var wandItem = wands.get(RANDOM.nextInt(wands.size()));
        ItemStack wandStack = new ItemStack(wandItem.get());

        // Get wand data to determine capacity
        WandData wandData = ((WandItem) wandItem.get()).getWandData(wandStack);

        // Create light bullet
        ItemStack lightBulletStack = new ItemStack(lightBullet.get());

        // Create spell inventory
        WandSpellInventory inventory = new WandSpellInventory(wandData.capacity());
        inventory.setStack(0, lightBulletStack);

        // Store to wand
        DataComponentType<WandSpellInventory> type =
            (DataComponentType<WandSpellInventory>) ModDataComponents.WAND_SPELLS.get();
        wandStack.set(type, inventory);

        NoitaCraft.LOGGER.info("Created starter wand {} with light bullet pre-loaded", wandItem.getId());

        return wandStack;
    }
}