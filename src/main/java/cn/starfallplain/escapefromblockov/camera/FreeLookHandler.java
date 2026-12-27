package cn.starfallplain.escapefromblockov.camera;

import cn.starfallplain.escapefromblockov.Config;
import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.lwjgl.glfw.GLFW;

/**
 * Hold the middle mouse button to free-look: the camera turns with the mouse while the body
 * keeps its original facing.
 *
 * <p>Mouse deltas are consumed in {@code MouseHandler#turnPlayer}, because vanilla clears the
 * accumulated delta every rendered frame; reading it from a tick event would lose most of the
 * motion at high frame rates.</p>
 */
@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class FreeLookHandler {

    private static final float MAX_YAW_OFFSET = 100f;
    private static final float MAX_PITCH_OFFSET = 60f;
    private static final double DEFAULT_SENSITIVITY = 0.5D;

    private static boolean holding = false;
    private static float freeYaw = 0f;
    private static float freePitch = 0f;
    private static float bodyYaw = 0f;
    private static float bodyPitch = 0f;
    private static CameraType savedCameraType = CameraType.FIRST_PERSON;

    private FreeLookHandler() {}

    public static boolean isHolding() {
        return holding;
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_MIDDLE) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        if (event.getAction() == GLFW.GLFW_PRESS) {
            if (holding || mc.player.isSpectator()) return;
            holding = true;
            bodyYaw = mc.player.getYRot();
            bodyPitch = mc.player.getXRot();
            freeYaw = bodyYaw;
            freePitch = bodyPitch;
            savedCameraType = mc.options.getCameraType();
            // Third person hides the first-person hand while CameraMixin keeps the camera at
            // the eye instead of pulling it back behind the player.
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            event.setCanceled(true);
        } else if (event.getAction() == GLFW.GLFW_RELEASE) {
            if (!holding) return;
            stop(mc);
            event.setCanceled(true);
        }
    }

    /**
     * Called by MouseHandlerMixin at the head of MouseHandler#turnPlayer.
     *
     * @return true when the mouse delta was applied to the free-look camera and vanilla body
     *         turning must be skipped.
     */
    public static boolean handleMouseTurn() {
        if (!holding) return false;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            stop(mc);
            return false;
        }

        double dx = mc.mouseHandler.getXVelocity();
        double dy = mc.mouseHandler.getYVelocity();
        double sensitivity = mc.options.sensitivity().get() * 0.6D + 0.2D;
        double factor = sensitivity * sensitivity * sensitivity * 8.0D * 0.15D * freeLookSensitivity();
        double invert = mc.options.invertYMouse().get() ? -1.0D : 1.0D;

        float targetYaw = freeYaw + (float) (dx * factor);
        float yawOffset = Mth.clamp(Mth.wrapDegrees(targetYaw - bodyYaw), -MAX_YAW_OFFSET, MAX_YAW_OFFSET);
        freeYaw = bodyYaw + yawOffset;

        float targetPitch = freePitch + (float) (dy * factor * invert);
        float pitchOffset = Mth.clamp(targetPitch - bodyPitch, -MAX_PITCH_OFFSET, MAX_PITCH_OFFSET);
        freePitch = Mth.clamp(bodyPitch + pitchOffset, -90f, 90f);

        return true;
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!holding) return;
        event.setYaw(freeYaw);
        event.setPitch(freePitch);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!holding) return;

        Minecraft mc = Minecraft.getInstance();
        boolean released = mc.getWindow() == null
                || GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_MIDDLE) != GLFW.GLFW_PRESS;
        if (mc.player == null || mc.screen != null || released) {
            stop(mc);
            return;
        }

        // Keep the body facing where it was when free look started.
        mc.player.setYRot(bodyYaw);
        mc.player.setXRot(bodyPitch);
        mc.player.setYHeadRot(bodyYaw);
    }

    private static void stop(Minecraft mc) {
        if (!holding) return;
        holding = false;
        mc.options.setCameraType(savedCameraType);
    }

    private static double freeLookSensitivity() {
        try {
            return Config.FREE_LOOK_SENSITIVITY.get();
        } catch (IllegalStateException e) {
            return DEFAULT_SENSITIVITY;
        }
    }
}
