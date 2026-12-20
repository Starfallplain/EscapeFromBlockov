package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.health.BodyPart;
import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import cn.starfallplain.escapefromblockov.item.medical.MedicalRequest;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = EscapeFromBlockov.MODID, value = Dist.CLIENT)
public final class MedicalHands {
    private MedicalHands() {}

    public static ItemUseApi.Session active(Player player) {
        var use = ItemUseApi.current(player);
        return use != null && use.stack().getItem() instanceof MedicalItem ? use : null;
    }

    public static HumanoidArm side(Player player, ItemUseApi.Session use) {
        return use.slot() == Inventory.SLOT_OFFHAND ? player.getMainArm().getOpposite() : player.getMainArm();
    }

    @SubscribeEvent
    public static void cancel(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null && mc.player != null && event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT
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
        if (mc.player == null || mc.options.hideGui || mc.screen != null) return;
        var use = active(mc.player);
        if (use == null) return;
        int center = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() - 69;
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
        var player = mc.player;
        if (player == null) return;
        var use = active(player);
        if (use == null) return;
        event.setCanceled(true);
        if (event.getHand() != InteractionHand.MAIN_HAND) return;

        float t = use.progress(player, event.getPartialTick());
        float lift = lift(t);
        float work = work(t);
        String model = ((MedicalItem) use.stack().getItem()).spec.model();
        boolean injector = model.equals("injector");
        boolean wrap = model.equals("wrap") || model.equals("strap");
        boolean left = side(player, use) == HumanoidArm.LEFT;
        float sign = left ? -1 : 1;
        float pulse = (float) Math.sin(t * 30.0F) * work;
        float phase = (t - .25F) * (float) (Math.PI * 2.0 * (model.equals("strap") ? 3.0 : 2.5));
        float x;
        float y;
        if (injector) {
            x = sign * (.19F - .18F * work);
            y = -.24F - .50F * (1 - lift) + .085F - .060F * work + .0025F * pulse;
        } else if (wrap) {
            x = sign * (.08F + .070F * (float) Math.sin(phase) * work);
            y = -.19F - .50F * (1 - lift) + .015F * (float) Math.cos(phase) * work;
        } else {
            x = sign * (.19F - .11F * work);
            y = -.24F - .52F * (1 - lift);
        }
        var poses = event.getPoseStack();
        if (!player.isInvisible()) {
            if (injector) {
                arm(event, player, left, x + sign * .030F, y + .085F, -.69F, 28 + work * 10);
                arm(event, player, !left, sign * .015F, y - .035F, -.70F, 40 + work * 20);
            } else if (wrap) {
                arm(event, player, left, x + sign * .030F, y + .045F, -.69F,
                        30 + 10 * (float) Math.sin(phase) * work);
                arm(event, player, !left, sign * .010F, y - .045F, -.70F, 42 + work * 20);
            } else {
                arm(event, player, left, x + sign * .19F, y + .07F, -.68F, 23 + work * 8);
                arm(event, player, !left, -sign * (.255F - .14F * work), y + .095F, -.72F, 39 + work * 18);
            }
        }
        poses.pushPose();
        poses.translate(x, y, -.76f);
        if (injector) {
            poses.mulPose(Axis.ZP.rotationDegrees(sign * -30F * lift));
            poses.mulPose(Axis.XP.rotationDegrees(6F + pulse * 1.5F));
        } else if (wrap) {
            poses.mulPose(Axis.ZP.rotationDegrees(sign * (30F + 22F * (float) Math.sin(phase) * work)));
            poses.mulPose(Axis.XP.rotationDegrees(8F));
        } else {
            poses.mulPose(Axis.ZP.rotationDegrees(sign * 6F * lift));
            poses.mulPose(Axis.XP.rotationDegrees(16F));
            if (model.equals("blister")) poses.translate(0, -.018F * work, 0);
            else if (model.equals("salve")) {
                poses.translate(0, .010F * work, 0);
                poses.mulPose(Axis.YP.rotationDegrees(sign * 18F * work));
            } else if (model.equals("splint")) poses.mulPose(Axis.ZP.rotationDegrees(sign * -8F * work));
            else poses.translate(0, .006F * (float) Math.sin(t * 22.0F) * work, 0);
        }
        float scale = injector ? 1.05f : wrap ? .66f : .84f;
        poses.scale(scale, scale, scale);
        mc.gameRenderer.itemInHandRenderer.renderItem(player, use.stack(), left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, left, poses, event.getMultiBufferSource(), event.getPackedLight());
        poses.popPose();
    }

    @SubscribeEvent
    public static void cameraAngles(ViewportEvent.ComputeCameraAngles event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        var use = active(mc.player);
        if (use == null) return;
        float t = use.progress(mc.player, (float) event.getPartialTick());
        float lift = lift(t);
        float work = work(t);
        String model = ((MedicalItem) use.stack().getItem()).spec.model();
        float sign = side(mc.player, use) == HumanoidArm.LEFT ? -1 : 1;
        boolean injector = model.equals("injector");
        boolean wrap = model.equals("wrap") || model.equals("strap");
        event.setPitch(event.getPitch() + (injector ? 2.8F : wrap ? 4.0F : 3.4F) * lift
                + (injector ? .9F : wrap ? 1.1F : .4F) * work);
        event.setYaw(event.getYaw() + sign * (injector ? -2.2F : wrap ? -1.3F : .7F) * work);
        event.setRoll(event.getRoll() + sign * (injector ? 3.2F : wrap ? 4.4F : 2.2F) * work);
    }

    @SubscribeEvent
    public static void cameraFov(ViewportEvent.ComputeFov event) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || !mc.options.getCameraType().isFirstPerson()) return;
        var use = active(mc.player);
        if (use == null) return;
        float work = work(use.progress(mc.player, (float) event.getPartialTick()));
        String model = ((MedicalItem) use.stack().getItem()).spec.model();
        double zoom = model.equals("injector") ? 2.2 : model.equals("wrap") || model.equals("strap") ? 2.8 : 1.8;
        event.setFOV(event.getFOV() - zoom * work);
    }

    public static float lift(float t) {
        return smooth(t / .18f) * smooth((1 - t) / .16f);
    }

    public static float work(float t) {
        return smooth((t - .28f) / .18f) * smooth((.86f - t) / .14f);
    }

    private static float smooth(float value) {
        float t = Math.clamp(value, 0f, 1f);
        return t * t * (3 - 2 * t);
    }

    private static void arm(RenderHandEvent event, AbstractClientPlayer player, boolean left,
                            float x, float y, float z, float angle) {
        var mc = Minecraft.getInstance();
        if (!(mc.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        var poses = event.getPoseStack();
        float sign = left ? -1 : 1;
        poses.pushPose();
        // Pivot the player's skin at the wrist. The forearm extends toward the camera.
        poses.translate(x, y, z);
        poses.mulPose(Axis.YP.rotationDegrees(sign * angle));
        poses.mulPose(Axis.XP.rotationDegrees(-68));
        poses.scale(.80f, .80f, .80f);
        poses.translate(sign * .375f, -.70f, 0);
        if (left) renderer.renderLeftHand(poses, event.getMultiBufferSource(), event.getPackedLight(), player);
        else renderer.renderRightHand(poses, event.getMultiBufferSource(), event.getPackedLight(), player);
        poses.popPose();
    }
}
