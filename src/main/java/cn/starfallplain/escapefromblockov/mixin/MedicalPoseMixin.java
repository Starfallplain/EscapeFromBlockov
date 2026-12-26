package cn.starfallplain.escapefromblockov.mixin;

import cn.starfallplain.escapefromblockov.item.client.MedicalHands;
import cn.starfallplain.escapefromblockov.item.client.ThirdPersonMedicalMotion;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class MedicalPoseMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void escapefromblockov$medicalPose(LivingEntity entity, float swing, float amount, float age,
                                               float yaw, float pitch, CallbackInfo ci) {
        // PlayerRenderer also calls setupAnim with age zero for first-person skin rendering.
        if (!(entity instanceof Player player) || age == 0) return;
        var use = MedicalHands.active(player);
        if (use == null) return;
        float partial = Math.clamp(age - player.tickCount, 0f, 1f);
        ThirdPersonMedicalMotion.sample(player, use, partial).pose((HumanoidModel<?>)(Object) this);
    }
}
