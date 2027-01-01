package cn.starfallplain.escapefromblockov.client.debug;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.client.DebugCapture;
import cn.starfallplain.escapefromblockov.ui.ClientUiContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

/** Client keyboard hook for the debug menu. */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class DebugClientEvents {
    private static boolean altVDown;
    private static int pendingCaptureTicks = -1;

    private DebugClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (pendingCaptureTicks >= 0) {
            pendingCaptureTicks--;
            if (pendingCaptureTicks <= 0) {
                pendingCaptureTicks = -1;
                DebugCapture.captureUi(minecraft);
            }
        }
        if (minecraft.getWindow() == null) return;

        long window = minecraft.getWindow().getWindow();
        boolean down = isAltDown(window) && GLFW.glfwGetKey(window, GLFW.GLFW_KEY_V) == GLFW.GLFW_PRESS;
        if (down && !altVDown && (minecraft.screen instanceof DebugMenuScreen
                || minecraft.screen instanceof RaidAdminScreen)) {
            minecraft.screen.onClose();
        } else if (down && !altVDown && minecraft.screen instanceof ChatScreen) {
            // Do not steal Alt+V while the chat input is active.
        } else if (down && !altVDown && ClientUiContext.isGameplaySession(minecraft)) {
            minecraft.setScreen(new DebugMenuScreen(minecraft.screen));
        }
        altVDown = down;
    }

    private static boolean isAltDown(long window) {
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_ALT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_ALT) == GLFW.GLFW_PRESS;
    }

    /** Schedules a screenshot after the debug menu has closed and the underlying UI is visible. */
    public static void scheduleScreenshot(int ticks) {
        pendingCaptureTicks = Math.max(1, ticks);
    }

    public static void cancelPendingScreenshot() {
        pendingCaptureTicks = -1;
    }
}
