package cn.starfallplain.escapefromblockov.hideout;

import net.neoforged.bus.api.IEventBus;

/**
 * 独立注册入口，避免改动 EscapeFromBlockov.java。
 */
public final class HideoutRegistrar {
    private HideoutRegistrar() {}

    public static void register(IEventBus modEventBus) {
        HideoutAttachments.register(modEventBus);
    }
}
