package cn.starfallplain.escapefromblockov.mixin;

import cn.starfallplain.escapefromblockov.ModCamera.FreeLookHandler;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
public abstract class CameraMixin {

    @Inject(method = "getMaxZoom", at = @At("HEAD"), cancellable = true)
    private void ef_cameraZoom(float maxZoom, CallbackInfoReturnable<Float> cir) {
        if (FreeLookHandler.isHolding()) {
            cir.setReturnValue(-0.45f);
        }
    }
}