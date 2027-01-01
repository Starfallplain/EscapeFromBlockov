package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import cn.starfallplain.escapefromblockov.item.medical.MedicalRequest;
import cn.starfallplain.escapefromblockov.ui.ClientUiContext;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import static cn.starfallplain.escapefromblockov.item.client.MedicalMotion.ease;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class MedicalHands {
    private MedicalHands() {}

    public static ItemUseApi.Session active(Player player) {
        var use = ItemUseApi.current(player);
        return use != null && use.stack().getItem() instanceof MedicalItem ? use : null;
    }

    public static HumanoidArm side(Player player, ItemUseApi.Session use) {
        BodyPart target = BodyPart.byId(use.plan().target());
        if (target == BodyPart.LEFT_ARM) return HumanoidArm.RIGHT;
        if (target == BodyPart.RIGHT_ARM) return HumanoidArm.LEFT;
        return use.slot() == Inventory.SLOT_OFFHAND ? player.getMainArm().getOpposite() : player.getMainArm();
    }

    @SubscribeEvent
    public static void cancel(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientUiContext.isUnobstructedGameplay(mc) && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT
                && event.getAction() == GLFW.GLFW_PRESS && active(mc.player) != null) {
            event.setCanceled(true);
            PacketDistributor.sendToServer(new MedicalRequest(-1, "", ""));
        }
    }

    @SubscribeEvent
    public static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "medical_progress"),
                MedicalHands::progress);
    }

    private static void progress(GuiGraphics graphics, DeltaTracker delta) {
        var mc = Minecraft.getInstance();
        if (!ClientUiContext.canRenderGameplayHud(mc)) return;
        var use = active(mc.player);
        if (use == null) return;
        int center = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - 43;
        var title = use.stack().getHoverName().copy();
        BodyPart target = BodyPart.byId(use.plan().target());
        if (target != null) title.append(" · ").append(Component.translatable(target.getTranslationKey()));
        graphics.drawCenteredString(mc.font, title, center, y - 11, 0xFFFFFF);
        graphics.fill(center - 50, y, center + 50, y + 3, 0xCC1A2327);
        graphics.fill(center - 50, y, center - 50 + (int) (100 * use.progress(mc.player, delta.getGameTimeDeltaPartialTick(false))), y + 3, 0xFF8AD8AC);
    }

    @SubscribeEvent
    public static void render(RenderHandEvent event) {
        var mc = Minecraft.getInstance();
        if (!ClientUiContext.isGameplaySession(mc)) return;
        var player = mc.player;
        var use = active(player);
        if (use == null) return;
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;

        float t = use.progress(player, event.getPartialTick());
        var spec = ((MedicalItem) use.stack().getItem()).spec;
        boolean left = side(player, use) == HumanoidArm.LEFT;
        boolean slim = player.getSkin().model() == PlayerSkin.Model.SLIM;
        var motion = new MedicalMotion(spec.model(), spec.id(), t, slim, sleeve(player, !left));
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        try {
            if (left) poses.scale(-1, 1, 1);
            float down = 1 - (spec.model().equals("surgery")
                    ? ease(t, 0, .07f) * (1 - ease(t, .93f, 1)) : lift(t));
            poses.translate(.09f * down, -.81f * down, .05f * down);
            poses.mulPose(Axis.ZP.rotationDegrees(-12 * down));
            if (!player.isInvisible() && mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
                arm(event, player, renderer, motion.supporting, !left, false, slim);
                arm(event, player, renderer, motion.operating, left, true, slim);
            }
            MedicalBand.draw(event, motion);
            MedicalRenderer.draw(event, use.stack(), motion, left);
        } finally {
            poses.popPose();
        }
    }

    private static boolean sleeve(AbstractClientPlayer player, boolean left) {
        return player.isModelPartShown(left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE);
    }

    /** The end of the vanilla arm is at local Y=10. Remove the shoulder offset and
     * idle bob so the skin, sleeve and the laid strip all share the same surface. */
    private static void arm(RenderHandEvent event, AbstractClientPlayer player, PlayerRenderer renderer,
                            Matrix4f transform, boolean left, boolean operating, boolean slim) {
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        poses.mulPose(transform);
        poses.mulPose(Axis.ZP.rotationDegrees(operating ? 90 : -90));
        if (operating == left) poses.scale(-1, 1, 1); // unmirror the skin, keep the correct handedness
        float scale = MedicalMotion.ARM_SCALE;
        // Extend the sleeve behind the bottom/side edge even on a horizontal reach.
        // Only its length changes. The wrist and the cross-section stay fixed.
        poses.scale(scale, scale * 1.6f, scale);
        poses.translate((left ? -1 : 1) * (slim ? .5f : 1) / 16, -10f / 16, 0);
        var model = renderer.getModel();
        var skin = player.getSkin().texture();
        drawPart(event, left ? model.leftArm : model.rightArm, RenderType.entitySolid(skin));
        if (sleeve(player, left)) {
            drawPart(event, left ? model.leftSleeve : model.rightSleeve, RenderType.entityTranslucent(skin));
        }
        poses.popPose();
    }

    private static void drawPart(RenderHandEvent event, ModelPart arm, RenderType type) {
        var pose = arm.storePose();
        boolean visible = arm.visible;
        float x = arm.xScale, y = arm.yScale, z = arm.zScale;
        try {
            arm.loadPose(PartPose.ZERO);
            arm.visible = true;
            arm.render(event.getPoseStack(), event.getMultiBufferSource().getBuffer(type),
                    event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        } finally {
            arm.loadPose(pose);
            arm.xScale = x;
            arm.yScale = y;
            arm.zScale = z;
            arm.visible = visible;
        }
    }

    @SubscribeEvent
    public static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        if (!ClientUiContext.isGameplaySession(mc) || !mc.options.getCameraType().isFirstPerson()) return;
        var use = active(mc.player);
        if (use == null) return;
        float t = use.progress(mc.player, (float) event.getPartialTick());
        var spec = ((MedicalItem) use.stack().getItem()).spec;
        float sign = side(mc.player, use) == HumanoidArm.LEFT ? -1 : 1;
        float focus = work(t);
        float pitch = 2.4f * lift(t) + 1.1f * focus;
        float yaw = -1.1f * focus;
        float roll = 1.25f * focus;
        switch (spec.model()) {
            case "surgery" -> {
                pitch += .62f * (beat(t, .302f, .036f) + beat(t, .382f, .034f) + beat(t, .456f, .03f));
                yaw += .7f * beat(t, .551f, .075f);
                roll += .8f * beat(t, .735f, .105f);
            }
            case "wrap" -> roll += spec.id().equals("calok_b") ? 0
                    : .6f * (beat(t, .34f, .16f) - beat(t, .66f, .16f));
            case "injector" -> pitch += .68f * beat(t, .428f, .062f) - .32f * beat(t, .81f, .08f);
            case "strap" -> yaw -= .78f * beat(t, .407f, .088f);
            case "splint" -> pitch += .55f * beat(t, .65f, .08f);
            case "blister", "salve" -> {
                float swallow = beat(t, spec.model().equals("blister") ? .76f : .65f, .2f);
                pitch -= 5.2f * swallow;
                roll -= .95f * swallow;
            }
            default -> pitch += .48f * beat(t, .55f, .09f);
        }
        event.setPitch(event.getPitch() + pitch);
        event.setYaw(event.getYaw() + sign * yaw);
        event.setRoll(event.getRoll() + sign * roll);
    }

    @SubscribeEvent
    public static void cameraFov(ViewportEvent.ComputeFov event) {
        var mc = Minecraft.getInstance();
        if (!ClientUiContext.isGameplaySession(mc) || !mc.options.getCameraType().isFirstPerson()
                || !event.usedConfiguredFov()) return;
        var use = active(mc.player);
        if (use == null) return;
        float t = use.progress(mc.player, (float) event.getPartialTick());
        event.setFOV(event.getFOV() - 1.65 * work(t));
    }

    public static float lift(float t) {
        return ease(t, 0, .125f) * (1 - ease(t, .9f, 1));
    }

    public static float work(float t) {
        return ease(t, .095f, .32f) * (1 - ease(t, .757f, .925f));
    }

    private static float beat(float t, float center, float radius) {
        return 1 - ease(Math.abs(t - center), 0, radius);
    }
}
