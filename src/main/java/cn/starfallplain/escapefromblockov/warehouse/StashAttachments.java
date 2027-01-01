package cn.starfallplain.escapefromblockov.warehouse;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Player stash attachment, persisted with the player and kept server-authoritative. */
public final class StashAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EscapeFromBlockov.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerStash>> PLAYER_STASH =
            ATTACHMENT_TYPES.register("player_stash",
                    () -> AttachmentType.<CompoundTag, PlayerStash>serializable(PlayerStash::new).copyOnDeath().build());

    private StashAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
