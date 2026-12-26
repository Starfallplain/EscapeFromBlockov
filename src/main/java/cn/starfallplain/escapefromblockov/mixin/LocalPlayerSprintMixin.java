package cn.starfallplain.escapefromblockov.mixin;

import cn.starfallplain.escapefromblockov.health.HealthAttachments;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 骨折时禁止开始奔跑（按住疾跑键、双击前进等方式都会被拦截）。
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerSprintMixin {
    @Inject(method = "canStartSprinting", at = @At("HEAD"), cancellable = true)
    private void escapefromblockov$blockSprintWhenFractured(CallbackInfoReturnable<Boolean> cir) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (self.getData(HealthAttachments.PLAYER_HEALTH.get()).blocksSprint()) {
            cir.setReturnValue(false);
        }
    }
}
