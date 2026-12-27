package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.HealthAttachments;
import cn.starfallplain.escapefromblockov.stamina.StaminaApi;
import cn.starfallplain.escapefromblockov.ui.ClientUiContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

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
        while (HealthKeybinds.CAPTURE_UI.consumeClick()) {
            DebugCapture.captureUi(Minecraft.getInstance());
        }
    }

    /** 伤情禁跑或体力耗尽时关闭冲刺状态，配合 Mixin 阻止重新起跑。 */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof LocalPlayer player
                && player.isSprinting()
                && (player.getData(HealthAttachments.PLAYER_HEALTH.get()).blocksSprint()
                        || StaminaApi.isDepleted(player))) {
            player.setSprinting(false);
        }
    }

    @SubscribeEvent
    public static void onContainerScreenRender(ContainerScreenEvent.Render.Foreground event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        if ((screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen)
                && ClientUiContext.isGameplaySession(Minecraft.getInstance())) {
            HealthHudLayer.renderInventoryPanel(event.getGuiGraphics(), screen);
        }
    }
}
