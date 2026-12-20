package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class MedicalRenderer extends GeoModel<MedicalItem> {
    public static final class Provider implements GeoRenderProvider {
        private GeoItemRenderer<MedicalItem> renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
            if (renderer == null) renderer = new GeoItemRenderer<>(new MedicalRenderer());
            return renderer;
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
