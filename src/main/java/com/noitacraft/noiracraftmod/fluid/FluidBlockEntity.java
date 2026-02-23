package com.noitacraft.noiracraftmod.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class FluidBlockEntity extends BlockEntity {
    private FluidData fluidData = new FluidData("", 0);
    private FluidType fluidType = null;
    private int tickCounter = 0;

    public FluidBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_BLOCK_ENTITY.get(), pos, state);
    }

    public FluidData getFluidData() {
        return fluidData;
    }

    public void setFluidData(FluidData data) {
        this.fluidData = data;
        if (data != null && !data.isEmpty()) {
            this.fluidType = ModFluids.getFluidType(data.fluidType());
        }
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public FluidType getFluidType() {
        return fluidType;
    }

    public void setFluidType(FluidType type) {
        this.fluidType = type;
        if (type != null && fluidData.isEmpty()) {
            this.fluidData = new FluidData(type.id(), FluidData.MAX_VOLUME);
        }
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public int getTickCounter() {
        return tickCounter;
    }

    public void resetTickCounter() {
        this.tickCounter = 0;
    }

    public void incrementTickCounter() {
        this.tickCounter++;
    }

    public boolean shouldUpdate() {
        if (fluidType == null) return false;
        return tickCounter >= fluidType.tickRate();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        saveFluidData(tag);
    }

    private void saveFluidData(CompoundTag tag) {
        if (fluidData != null && !fluidData.isEmpty()) {
            tag.putString("FluidType", fluidData.fluidType());
            tag.putInt("Volume", fluidData.volume());
        }
        tag.putInt("TickCounter", tickCounter);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        loadFluidData(tag);
    }

    private void loadFluidData(CompoundTag tag) {
        if (tag.contains("FluidType")) {
            String typeId = tag.getString("FluidType");
            int volume = tag.getInt("Volume");
            this.fluidData = new FluidData(typeId, volume);
            this.fluidType = ModFluids.getFluidType(typeId);
        } else {
            this.fluidData = new FluidData("", 0);
            this.fluidType = null;
        }
        this.tickCounter = tag.getInt("TickCounter");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveFluidData(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.handleUpdateTag(tag, registries);
        loadFluidData(tag);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
