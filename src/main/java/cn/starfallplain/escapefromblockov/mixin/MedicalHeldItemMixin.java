package cn.starfallplain.escapefromblockov.mixin;

import cn.starfallplain.escapefromblockov.item.client.MedicalHands;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class MedicalHeldItemMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void escapefromblockov$showMedicalItem(PoseStack poses, MultiBufferSource buffer, int light, LivingEntity entity,
                                                    float swing, float amount, float partial, float age, float yaw, float pitch,
                                                    CallbackInfo ci) {
        if (!(entity instanceof Player player)) return;
        var use = MedicalHands.active(player);
        if (use == null) return;
        HumanoidArm arm = MedicalHands.side(player, use);
        boolean left = arm == HumanoidArm.LEFT;
        float t = use.progress(player, partial);
        float work = MedicalHands.work(t);
        String model = ((MedicalItem) use.stack().getItem()).spec.model();
        float phase = (t - .25F) * (float) (Math.PI * 2.0 * (model.equals("strap") ? 3.0 : 2.5));
        float bob = (float) Math.sin(t * 22.0F) * work;
        poses.pushPose();
        // The player model is already in entity space here. Put the item at chest height,
        // between the raised arms, instead of inheriting the hand's large swing rotation.
        float sway = (model.equals("wrap") || model.equals("strap"))
                ? .055F * (float) Math.sin(phase) * work : 0.0F;
        // Humanoid model space is Y-inverted here and the item model extends upward
        // from its origin, so a small negative offset centers it on the chest.
        poses.translate(sway, .02F + .008F * bob, -.50F);
        poses.mulPose(Axis.YP.rotationDegrees(left ? 8.0F : -8.0F));
        if (model.equals("injector")) {
            poses.mulPose(Axis.ZP.rotationDegrees(-16.0F * work));
            poses.mulPose(Axis.XP.rotationDegrees(-6.0F * work));
        } else if (model.equals("wrap") || model.equals("strap")) {
            poses.mulPose(Axis.ZP.rotationDegrees(12.0F * (float) Math.sin(phase) * work));
            poses.mulPose(Axis.XP.rotationDegrees(16.0F * work));
        } else {
            poses.mulPose(Axis.ZP.rotationDegrees(5.0F * bob));
        }
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, use.stack(),
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
                left, poses, buffer, light);
        poses.popPose();
        ci.cancel();
    }
}
