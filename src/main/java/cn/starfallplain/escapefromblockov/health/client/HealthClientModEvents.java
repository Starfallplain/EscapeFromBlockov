package cn.starfallplain.escapefromblockov.health.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * 客户端 mod 总线事件：注册按键和 HUD 图层，并隐藏原版血条与饥饿条。
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class HealthClientModEvents {
    private static final ResourceLocation HEALTH_HUD_LAYER =
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "health_hud");
    private static final ResourceLocation WOUND_OVERLAY_LAYER =
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "wound_overlay");
    private static final ResourceLocation STAMINA_HUD_LAYER =
            ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "stamina_hud");
    private static final LayeredDraw.Layer EMPTY_LAYER = (guiGraphics, deltaTracker) -> {};

    private HealthClientModEvents() {}

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(HealthKeybinds.TOGGLE_HUD);
        event.register(HealthKeybinds.CAPTURE_UI);
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(HEALTH_HUD_LAYER, HealthHudLayer::render);
        event.registerAboveAll(STAMINA_HUD_LAYER, StaminaHudLayer::render);
        // 创口流血屏幕特效放在健康 HUD 下方
        event.registerBelow(HEALTH_HUD_LAYER, WOUND_OVERLAY_LAYER, WoundOverlayLayer::render);
        // 用空图层替换原版生命值、饥饿值图层，彻底隐藏原版血条和饥饿条
        event.replaceLayer(VanillaGuiLayers.PLAYER_HEALTH, EMPTY_LAYER);
        event.replaceLayer(VanillaGuiLayers.FOOD_LEVEL, EMPTY_LAYER);
    }
}
