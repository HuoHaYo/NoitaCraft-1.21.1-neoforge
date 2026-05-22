package com.noitacraft.noiracraftmod.data;

import com.mojang.serialization.Codec;
import com.noitacraft.noiracraftmod.NoitaCraft;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

/**
 * Data attachments for persistent player/world data.
 * These are saved with the world and persist across game restarts.
 */
public class ModAttachments {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
        DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, NoitaCraft.MODID);

    /**
     * Tracks whether a player has received their starter gift pack.
     * This is persisted per-world, so players get one gift per save file.
     */
    public static final Supplier<AttachmentType<Boolean>> RECEIVED_STARTER_GIFT =
        ATTACHMENT_TYPES.register(
            "received_starter_gift",
            () -> AttachmentType.builder(() -> Boolean.FALSE)
                .serialize(Codec.BOOL)
                .build()
        );

    public static void register(IEventBus eventBus) {
        ATTACHMENT_TYPES.register(eventBus);
    }
}