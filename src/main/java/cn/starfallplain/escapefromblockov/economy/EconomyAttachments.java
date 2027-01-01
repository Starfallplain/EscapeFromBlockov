package cn.starfallplain.escapefromblockov.economy;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Player currency attachment, persisted and synchronized by NeoForge. */
public final class EconomyAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EscapeFromBlockov.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerWallet>> PLAYER_WALLET =
            ATTACHMENT_TYPES.register("player_wallet",
                    () -> AttachmentType.<CompoundTag, PlayerWallet>serializable(() -> new PlayerWallet())
                            .copyOnDeath()
                            .sync(PlayerWallet.STREAM_CODEC)
                            .build());

    private EconomyAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
