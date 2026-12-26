package cn.starfallplain.escapefromblockov.stamina;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** 玩家体力附件：随玩家存档持久化，并由 NeoForge 附件同步机制下发客户端。 */
public final class StaminaAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EscapeFromBlockov.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerStamina>> PLAYER_STAMINA =
            ATTACHMENT_TYPES.register("player_stamina",
                    () -> AttachmentType.<CompoundTag, PlayerStamina>serializable(holder -> new PlayerStamina())
                            .sync(PlayerStamina.STREAM_CODEC)
                            .build());

    private StaminaAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
