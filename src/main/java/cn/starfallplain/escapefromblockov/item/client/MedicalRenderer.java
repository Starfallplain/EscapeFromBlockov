package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class MedicalRenderer extends GeoModel<MedicalItem> {
    /** Custom hand poses already include the view transform and model scale. */
    static void draw(RenderHandEvent event, ItemStack stack, MedicalMotion motion, boolean left) {
        if (!(GeoRenderProvider.of(stack).getGeoItemRenderer() instanceof MedicalItemRenderer renderer)) return;
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        try {
            renderer.motion = motion;
            renderer.camera = new PoseStack();
            renderer.camera.mulPose(poses.last().pose());
            poses.mulPose(motion.item);
            poses.scale(16, 16, 16);
            // Undo GeoItemRenderer.preRender's block-centering offset.
            poses.translate(-.5f, -.51f, -.5f);
            renderer.renderByItem(stack, left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                            : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                    poses, event.getMultiBufferSource(), event.getPackedLight(), OverlayTexture.NO_OVERLAY);
        } finally {
            renderer.motion = null;
            renderer.camera = null;
            poses.popPose();
        }
    }

    public static final class Provider implements GeoRenderProvider {
        private GeoItemRenderer<MedicalItem> renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
            if (renderer == null) renderer = new MedicalItemRenderer(new MedicalRenderer());
            return renderer;
        }
    }

    /**
     * Hand/third-person views use the animated GeckoLib model. Inventory and creative tabs use
     * a flat, high-contrast 32px pixel icon so small slots stay readable.
     */
    private static final class MedicalItemRenderer extends GeoItemRenderer<MedicalItem> {
        private MedicalMotion motion;
        private PoseStack camera;

        private MedicalItemRenderer(GeoModel<MedicalItem> model) {
            super(model);
        }

        @Override
        public void renderRecursively(PoseStack poses, MedicalItem item, GeoBone bone, RenderType type,
                                      MultiBufferSource buffers, VertexConsumer vertices, boolean reRender,
                                      float partial, int light, int overlay, int color) {
            if (motion != null) {
                // The strip in the third-person model is replaced by continuous gauze.
                if (bone.getName().equals("strip")) return;
                var placement = motion.props.get(bone.getName());
                if (bone.getName().equals("handle") && motion.id.equals("calok_b")) {
                    // A pressure dressing stays planted instead of spinning like the roll.
                    placement = motion.item;
                }
                if (placement != null) {
                    // Detach only this parent from the bag. Keep the GeckoLib animation
                    // of the moving jaws, and never mutate shared cached GeoBones.
                    camera.pushPose();
                    camera.mulPose(placement);
                    camera.scale(16, 16, 16);
                    renderCubesOfBone(camera, bone, vertices, light, overlay, color);
                    renderChildBones(camera, item, bone, type, buffers, vertices, reRender, partial, light, overlay, color);
                    camera.popPose();
                    return;
                }
            }
            super.renderRecursively(poses, item, bone, type, buffers, vertices, reRender, partial, light, overlay, color);
        }

        @Override
        public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poses,
                                 MultiBufferSource buffer, int light, int overlay) {
            if (context == ItemDisplayContext.GUI && stack.getItem() instanceof MedicalItem item) {
                ResourceLocation icon = ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID,
                        "textures/medical/icons/" + item.spec.id() + ".png");
                VertexConsumer vertices = buffer.getBuffer(RenderType.entityCutoutNoCull(icon));
                PoseStack.Pose pose = poses.last();
                vertices.addVertex(pose, 0.0F, 1.0F, 0.5F).setColor(255, 255, 255, 255)
                        .setUv(0.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
                vertices.addVertex(pose, 1.0F, 1.0F, 0.5F).setColor(255, 255, 255, 255)
                        .setUv(1.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
                vertices.addVertex(pose, 1.0F, 0.0F, 0.5F).setColor(255, 255, 255, 255)
                        .setUv(1.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
                vertices.addVertex(pose, 0.0F, 0.0F, 0.5F).setColor(255, 255, 255, 255)
                        .setUv(0.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 0.0F, 1.0F);
                return;
            }
            super.renderByItem(stack, context, poses, buffer, light, overlay);
        }
    }

    private ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, path);
    }

    @Override
    public ResourceLocation getModelResource(MedicalItem item) {
        return asset("geo/medical/" + item.spec.model() + ".geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(MedicalItem item) {
        return asset("textures/medical/" + item.spec.id() + ".png");
    }

    @Override
    public ResourceLocation getAnimationResource(MedicalItem item) {
        return asset("animations/medical/" + item.spec.model() + ".animation.json");
    }
}
