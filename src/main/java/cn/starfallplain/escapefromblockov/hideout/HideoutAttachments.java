package cn.starfallplain.escapefromblockov.hideout;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** 玩家藏身处附件，随玩家持久化。 */
public final class HideoutAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EscapeFromBlockov.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerHideout>> PLAYER_HIDEOUT =
            ATTACHMENT_TYPES.register("player_hideout",
                    () -> AttachmentType.<CompoundTag, PlayerHideout>serializable(PlayerHideout::new).copyOnDeath().build());

    private HideoutAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
