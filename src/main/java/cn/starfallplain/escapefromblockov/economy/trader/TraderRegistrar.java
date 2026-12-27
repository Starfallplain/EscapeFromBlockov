package cn.starfallplain.escapefromblockov.economy.trader;

import net.neoforged.bus.api.IEventBus;

/**
 * 独立注册入口，避免改动 EscapeFromBlockov.java。
 */
public final class TraderRegistrar {
    private TraderRegistrar() {}

    public static void register(IEventBus modEventBus) {
        TraderAttachments.register(modEventBus);
    }
}
