package cn.starfallplain.escapefromblockov.health;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * 把 {@link PlayerHealth} 作为 NeoForge Attachment 挂到玩家实体上：
 * 自动随玩家存档持久化，并通过 Attachment 自带的同步机制下发给客户端。
 * 未设置 copyOnDeath：玩家死亡重生后旧数据不会复制，新玩家实体得到默认满血数据。
 */
public final class HealthAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EscapeFromBlockov.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerHealth>> PLAYER_HEALTH =
            ATTACHMENT_TYPES.register("player_health", () -> AttachmentType.<CompoundTag, PlayerHealth>serializable(PlayerHealth::new)
                    .sync(PlayerHealth.STREAM_CODEC)
                    .build());

    private HealthAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
