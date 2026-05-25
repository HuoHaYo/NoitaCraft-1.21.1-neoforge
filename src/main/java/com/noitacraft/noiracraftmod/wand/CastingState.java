package com.noitacraft.noiracraftmod.wand;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Persistent casting state stored on the wand ItemStack.
 * Carries the remaining spell queue and the recall pool across right-clicks.
 *
 * <p>When {@code spellQueue} is empty, the wand recharges: both lists are rebuilt
 * from the wand's spell inventory on the next cast.</p>
 */
public record CastingState(List<ItemStack> spellQueue, List<ItemStack> castedPool) {

    public static final CastingState EMPTY = new CastingState(List.of(), List.of());

    public static final Codec<CastingState> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            ItemStack.CODEC.listOf().fieldOf("spellQueue").forGetter(CastingState::spellQueue),
            ItemStack.CODEC.listOf().fieldOf("castedPool").forGetter(CastingState::castedPool)
        ).apply(instance, CastingState::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CastingState> STREAM_CODEC =
        StreamCodec.of(
            (buf, state) -> {
                buf.writeInt(state.spellQueue.size());
                for (ItemStack stack : state.spellQueue) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
                }
                buf.writeInt(state.castedPool.size());
                for (ItemStack stack : state.castedPool) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, stack);
                }
            },
            buf -> {
                int qSize = buf.readInt();
                List<ItemStack> queue = new ArrayList<>(qSize);
                for (int i = 0; i < qSize; i++) {
                    queue.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                }
                int pSize = buf.readInt();
                List<ItemStack> pool = new ArrayList<>(pSize);
                for (int i = 0; i < pSize; i++) {
                    pool.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                }
                return new CastingState(queue, pool);
            }
        );

    public boolean needsRecharge() {
        return spellQueue.isEmpty();
    }
}
