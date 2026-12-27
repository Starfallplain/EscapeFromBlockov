package cn.starfallplain.escapefromblockov.compat.tacz;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartingEvent;

/**
 * Event bridge between this mod and TACZ. It only fires after the optional mod is known to be
 * loaded, and is a no-op otherwise, so startup is unaffected without TACZ.
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID)
public final class TaczCompatEvents {
    private TaczCompatEvents() {}

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        TaczCompat.wireTacticalRules();
    }
}
