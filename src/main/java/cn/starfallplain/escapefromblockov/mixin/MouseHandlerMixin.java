package cn.starfallplain.escapefromblockov.mixin;

import cn.starfallplain.escapefromblockov.camera.FreeLookHandler;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Redirects mouse-look deltas into the free-look camera while the middle mouse button is held.
 * Vanilla accumulates the delta once per rendered frame in turnPlayer, so this is the only
 * place where the full frame delta is still available.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @Inject(method = "turnPlayer", at = @At("HEAD"), cancellable = true)
    private void escapefromblockov$freeLookTurn(double movementTime, CallbackInfo ci) {
        if (FreeLookHandler.handleMouseTurn()) {
            ci.cancel();
        }
    }
}
