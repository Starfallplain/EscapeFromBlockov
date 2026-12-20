package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class MedicalRenderer extends GeoModel<MedicalItem> {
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
        private MedicalItemRenderer(GeoModel<MedicalItem> model) {
            super(model);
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
