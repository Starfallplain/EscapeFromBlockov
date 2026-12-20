package cn.starfallplain.escapefromblockov.mixin;

import cn.starfallplain.escapefromblockov.item.client.MedicalHands;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
public abstract class MedicalPoseMixin {
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightArm;

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void escapefromblockov$medicalPose(LivingEntity entity, float swing, float amount, float age,
                                               float yaw, float pitch, CallbackInfo ci) {
        if (!(entity instanceof Player player) || age == 0) return;
        var use = MedicalHands.active(player);
        if (use == null) return;
        float t = use.progress(player, age - (float) Math.floor(age));
        float lift = Math.min(1, Math.min(t, 1 - t) * 6);
        float work = (float) Math.sin(t * Math.PI);
        float side = MedicalHands.side(player, use) == HumanoidArm.RIGHT ? 1 : -1;
        leftArm.xRot -= lift * (1.00f - side * .14f);
        rightArm.xRot -= lift * (1.00f + side * .14f);
        leftArm.yRot = .22f * work;
        rightArm.yRot = -.22f * work;
    }
}
