package cn.starfallplain.escapefromblockov.mixin;

import cn.starfallplain.escapefromblockov.item.client.MedicalHands;
import cn.starfallplain.escapefromblockov.item.client.ThirdPersonMedicalMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class MedicalHeldItemMixin {
    @Shadow @Final private ItemInHandRenderer itemInHandRenderer;

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void escapefromblockov$showMedicalItem(PoseStack poses, MultiBufferSource buffer, int light, LivingEntity entity,
                                                    float swing, float amount, float partial, float age, float yaw, float pitch,
                                                    CallbackInfo ci) {
        if (!(entity instanceof Player player)) return;
        var use = MedicalHands.active(player);
        if (use == null) return;
        var model = ((ItemInHandLayer<?, ?>)(Object) this).getParentModel();
        var motion = ThirdPersonMedicalMotion.sample(player, use, partial);
        poses.pushPose();
        boolean left = motion.attach(model, poses) == HumanoidArm.LEFT;
        itemInHandRenderer.renderItem(player, use.stack(),
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                left, poses, buffer, light);
        poses.popPose();
        ci.cancel();
    }
}
