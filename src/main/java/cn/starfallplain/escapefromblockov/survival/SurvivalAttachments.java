package cn.starfallplain.escapefromblockov.survival;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Player hydration attachment persisted and synchronized by NeoForge. */
public final class SurvivalAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, EscapeFromBlockov.MODID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlayerSurvival>> PLAYER_SURVIVAL =
            ATTACHMENT_TYPES.register("player_survival",
                    () -> AttachmentType.<CompoundTag, PlayerSurvival>serializable(holder -> new PlayerSurvival())
                            .sync(PlayerSurvival.STREAM_CODEC)
                            .build());

    private SurvivalAttachments() {}

    public static void register(IEventBus modEventBus) {
        ATTACHMENT_TYPES.register(modEventBus);
    }
}
