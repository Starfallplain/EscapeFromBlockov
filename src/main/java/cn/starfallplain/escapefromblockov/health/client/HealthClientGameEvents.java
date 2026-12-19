package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * 客户端游戏总线事件：处理 HUD 开关按键。
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class HealthClientGameEvents {
    private HealthClientGameEvents() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        while (HealthKeybinds.TOGGLE_HUD.consumeClick()) {
            HealthClientState.toggleHud();
        }
    }
}
