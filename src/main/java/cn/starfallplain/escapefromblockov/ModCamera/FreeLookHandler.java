package cn.starfallplain.escapefromblockov.ModCamera;

import cn.starfallplain.escapefromblockov.Config;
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

@EventBusSubscriber(
        modid = cn.starfallplain.escapefromblockov.EscapeFromBlockov.MODID,
        value = Dist.CLIENT
)
public class FreeLookHandler {

    private static boolean holding = false;
    private static float freeYaw = 0f;
    private static float freePitch = 0f;

    private static float bodyYaw = 0f;
    private static float bodyPitch = 0f;

    private static float prevFreeYaw = 0f;
    private static float prevFreePitch = 0f;

    private static final float MAX_YAW_OFFSET = 100f;
    private static final float MAX_PITCH_OFFSET = 60f;

    public static boolean isHolding() {
        return holding;
    }

    @SubscribeEvent
    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != GLFW.GLFW_MOUSE_BUTTON_MIDDLE) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        if (event.getAction() == GLFW.GLFW_PRESS) {
            holding = true;
            bodyYaw = mc.player.getYRot();
            bodyPitch = mc.player.getXRot();
            freeYaw = bodyYaw;
            freePitch = bodyPitch;
            prevFreeYaw = freeYaw;
            prevFreePitch = freePitch;

            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            event.setCanceled(true);
        } else if (event.getAction() == GLFW.GLFW_RELEASE) {
            prevFreeYaw = freeYaw;
            prevFreePitch = freePitch;
            holding = false;

            mc.options.setCameraType(CameraType.FIRST_PERSON);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!holding) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        float partial = (float) event.getPartialTick();
        float yaw = Mth.lerp(partial, prevFreeYaw, freeYaw);
        float pitch = Mth.lerp(partial, prevFreePitch, freePitch);

        event.setYaw(yaw);
        event.setPitch(pitch);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        double freeLookSens;
        try {
            freeLookSens = Config.FREE_LOOK_SENSITIVITY.get();
        } catch (IllegalStateException e) {
            freeLookSens = 0.5D;
        }
        prevFreeYaw = freeYaw;
        prevFreePitch = freePitch;
        if (!holding) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            holding = false;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            return;
        }

        // 锁身体朝向，不让身体跟镜头转
        mc.player.setYRot(bodyYaw);
        mc.player.setXRot(bodyPitch);
        mc.player.setYHeadRot(bodyYaw);

        double dx = mc.mouseHandler.getXVelocity();
        double dy = mc.mouseHandler.getYVelocity();

        double sens = mc.options.sensitivity().get() * 0.6 + 0.2;

        float targetYaw = freeYaw + (float) (dx * sens * freeLookSens);
        float targetPitch = freePitch + (float) (dy * sens * freeLookSens);

        float yawOffset = Mth.wrapDegrees(targetYaw - bodyYaw);
        yawOffset = Mth.clamp(yawOffset, -MAX_YAW_OFFSET, MAX_YAW_OFFSET);
        freeYaw = bodyYaw + yawOffset;

        float pitchOffset = targetPitch - bodyPitch;
        pitchOffset = Mth.clamp(pitchOffset, -MAX_PITCH_OFFSET, MAX_PITCH_OFFSET);
        freePitch = Mth.clamp(bodyPitch + pitchOffset, -90f, 90f);
    }
}