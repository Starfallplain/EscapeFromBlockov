package cn.starfallplain.escapefromblockov.client.shortcut;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionRequest;
import cn.starfallplain.escapefromblockov.shortcut.QuickActionType;
import cn.starfallplain.escapefromblockov.ui.ClientUiContext;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * Sends quick-action intents to the server. No gameplay effect happens on the client; the server
 * validates and executes, so these keybindings only provide an input/network entry point.
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class QuickActionClientEvents {
    private QuickActionClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientUiContext.isGameplaySession(minecraft)) return;
        while (QuickActionKeybinds.OPEN_TACTICAL.consumeClick()) {
            send(QuickActionType.OPEN_TACTICAL);
        }
        while (QuickActionKeybinds.USE_MEDICAL.consumeClick()) {
            // V remains the medical shortcut. Alt+V is reserved for the client debug menu.
            if (!isAltDown(minecraft)) send(QuickActionType.USE_MEDICAL);
        }
        while (QuickActionKeybinds.OPEN_STASH.consumeClick()) {
            send(QuickActionType.OPEN_STASH);
        }
    }

    private static void send(QuickActionType action) {
        PacketDistributor.sendToServer(new QuickActionRequest(action.id()));
    }

    private static boolean isAltDown(Minecraft minecraft) {
        long window = minecraft.getWindow().getWindow();
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS;
    }
}
