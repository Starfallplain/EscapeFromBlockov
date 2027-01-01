package cn.starfallplain.escapefromblockov.economy.trader;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** 玩家商人忠诚度附件，随玩家持久化。 */
public final class TraderAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EscapeFromBlockov.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerTraderState>> PLAYER_TRADER_STATE =
            ATTACHMENT_TYPES.register("player_trader_state",
                    () -> AttachmentType.<CompoundTag, PlayerTraderState>serializable(PlayerTraderState::new).copyOnDeath().build());

    private TraderAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
