package com.noitacraft.noiracraftmod.spell.material;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Stores material-specific spell state: which block to place, fluid flag, and tint color.
 * Lives as a separate DataComponent on the ItemStack alongside {@link SpellData}.
 */
public record MaterialSpellData(
    String blockId,
    boolean isFluid,
    int tintColor
) {
    public static final MaterialSpellData EMPTY = new MaterialSpellData("", false, 0xFFFFFFFF);

    public static final Codec<MaterialSpellData> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            Codec.STRING.fieldOf("blockId").forGetter(MaterialSpellData::blockId),
            Codec.BOOL.fieldOf("isFluid").forGetter(MaterialSpellData::isFluid),
            Codec.INT.fieldOf("tintColor").forGetter(MaterialSpellData::tintColor)
        ).apply(instance, MaterialSpellData::new)
    );

    public static final StreamCodec<ByteBuf, MaterialSpellData> STREAM_CODEC = StreamCodec.of(
        (buf, data) -> {
            ByteBufCodecs.STRING_UTF8.encode(buf, data.blockId);
            buf.writeBoolean(data.isFluid);
            buf.writeInt(data.tintColor);
        },
        buf -> new MaterialSpellData(
            ByteBufCodecs.STRING_UTF8.decode(buf),
            buf.readBoolean(),
            buf.readInt()
        )
    );

    public boolean isBlank() {
        return blockId.isEmpty();
    }

    public BlockState getBlockState() {
        if (blockId.isEmpty()) return Blocks.AIR.defaultBlockState();
        Block block = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(blockId));
        return block.defaultBlockState();
    }

    public static MaterialSpellData fromBlock(BlockState state, int tintColor) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        return new MaterialSpellData(id, false, tintColor);
    }

    public static MaterialSpellData fromBlockId(String blockId, boolean isFluid, int tintColor) {
        return new MaterialSpellData(blockId, isFluid, tintColor);
    }

    public MaterialSpellData withBlock(String newBlockId, int newTintColor) {
        return new MaterialSpellData(newBlockId, this.isFluid, newTintColor);
    }
}
