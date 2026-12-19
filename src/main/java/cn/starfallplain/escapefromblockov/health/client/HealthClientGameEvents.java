package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;

/**
 * 客户端游戏总线事件：处理 HUD 开关按键，以及在物品栏左侧渲染详细健康面板。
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

    @SubscribeEvent
    public static void onContainerScreenRender(ContainerScreenEvent.Render.Foreground event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        if (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen) {
            HealthHudLayer.renderInventoryPanel(event.getGuiGraphics(), screen);
        }
    }
}
