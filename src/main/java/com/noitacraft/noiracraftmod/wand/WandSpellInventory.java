package com.noitacraft.noiracraftmod.wand;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;

import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

public class WandSpellInventory {
    private final NonNullList<ItemStack> stacks;

    public WandSpellInventory(int size) {
        this.stacks = NonNullList.withSize(size, ItemStack.EMPTY);
    }

    public WandSpellInventory(NonNullList<ItemStack> stacks) {
        this.stacks = NonNullList.create();
        this.stacks.addAll(stacks);
    }

    private WandSpellInventory(List<ItemStack> list) {
        this.stacks = NonNullList.create();
        this.stacks.addAll(list);
    }

    public static final Codec<WandSpellInventory> CODEC = ItemStack.OPTIONAL_CODEC
        .listOf()
        .xmap(WandSpellInventory::new, inv -> {
            List<ItemStack> result = new ArrayList<>();
            for (ItemStack stack : inv.stacks) {
                result.add(stack.copy());
            }
            return result;
        });

    public static final StreamCodec<RegistryFriendlyByteBuf, WandSpellInventory> STREAM_CODEC = StreamCodec.of(
        (buf, inv) -> {
            buf.writeInt(inv.stacks.size());
            for (ItemStack stack : inv.stacks) {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
            }
        },
        buf -> {
            int size = buf.readInt();
            NonNullList<ItemStack> stacks = NonNullList.withSize(size, ItemStack.EMPTY);
            for (int i = 0; i < size; i++) {
                stacks.set(i, ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
            }
            return new WandSpellInventory(stacks);
        }
    );

    public int size() {
        return stacks.size();
    }

    public ItemStack getStack(int slot) {
        if (slot >= 0 && slot < stacks.size()) {
            return stacks.get(slot);
        }
        return ItemStack.EMPTY;
    }

    public void setStack(int slot, ItemStack stack) {
        if (slot >= 0 && slot < stacks.size()) {
            stacks.set(slot, stack != null ? stack : ItemStack.EMPTY);
        }
    }

    public boolean isEmpty() {
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public List<ItemStack> getStacks() {
        return new ArrayList<>(stacks);
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        WandSpellInventory other = (WandSpellInventory) obj;
        if (this.stacks.size() != other.stacks.size()) return false;
        for (int i = 0; i < this.stacks.size(); i++) {
            if (!ItemStack.isSameItemSameComponents(this.stacks.get(i), other.stacks.get(i))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        int hash = 1;
        for (ItemStack stack : stacks) {
            hash = 31 * hash + (stack.isEmpty() ? 0 : ItemStack.hashItemAndComponents(stack));
        }
        return hash;
    }
}
