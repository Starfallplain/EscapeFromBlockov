package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.item.api.ItemUseApi;
import cn.starfallplain.escapefromblockov.item.medical.MedicalItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;

import static cn.starfallplain.escapefromblockov.item.client.MedicalMotion.ease;

/** Both render passes sample the same normalized two-second use clip. Angles are in degrees. */
public final class ThirdPersonMedicalMotion {
    // The support hand cradles a container while the other hand operates its contents.
    private enum Grip {
        NEEDLE(false, 8, 0, 0, 1), ROLL(false, 7.5f, 1.6f, 0, .56f),
        KIT(true, 6, 3.3f, -.5f, .66f), TABLETS(true, 3, 2, 1.3f, .57f),
        TIN(true, 4, 1.8f, 1, .55f), STRAP(true, 4, 1, 1.7f, .51f),
        SPLINT(true, 8, 1, 0, .6f);

        final boolean support;
        final float pivot, inward, up, scale;

        Grip(boolean support, float pivot, float inward, float up, float scale) {
            this.support = support;
            this.pivot = pivot;
            this.inward = inward;
            this.up = up;
            this.scale = scale;
        }
    }

    private record Frame(Grip grip, float raise, float reach, float brace, float braceReach, float roll, float look) {}

    private final HumanoidArm operating;
    private final float lift;
    private final Frame frame;

    private ThirdPersonMedicalMotion(HumanoidArm operating, float lift, Frame frame) {
        this.operating = operating;
        this.lift = lift;
        this.frame = frame;
    }

    public static ThirdPersonMedicalMotion sample(Player player, ItemUseApi.Session use, float partial) {
        var spec = ((MedicalItem) use.stack().getItem()).spec;
        float t = use.progress(player, partial);
        boolean surgery = spec.model().equals("surgery");
        float lift = surgery ? hold(t, 0, .075f, .925f, 1) : hold(t, 0, .14f, .865f, 1);
        Frame frame = switch (spec.model()) {
            case "injector" -> {
                float cap = hold(t, .1f, .16f, .21f, .31f);
                float pull = hold(t, .16f, .26f, .29f, .35f);
                float jab = hold(t, .32f, .42f, .74f, .85f);
                float push = hold(t, .45f, .70f, .74f, .8f);
                yield new Frame(Grip.NEEDLE, 67 + 12 * pull + 21 * jab - 2 * push,
                        21 - 10 * pull + 7 * jab, 47 - 12 * pull + 9 * jab, 29 + 12 * cap - 5 * jab,
                        -18 + 10 * cap - 39 * jab, 21 + 7 * jab);
            }
            case "blister" -> {
                float pop = hold(t, .31f, .425f, .47f, .535f);
                float swallow = hold(t, .55f, .65f, .73f, .82f);
                yield new Frame(Grip.TABLETS, 73 - 13 * pop + 47 * swallow, 34 + 6 * pop + 4 * swallow,
                        52 - 4 * pop - 17 * swallow, 22 - 9 * swallow, 9 - 18 * pop, 25 - 39 * swallow);
            }
            case "salve" -> {
                float twist = hold(t, .14f, .32f, .39f, .48f) - hold(t, .74f, .8f, .84f, .92f);
                float dip = hold(t, .415f, .48f, .51f, .555f);
                float rub = hold(t, .54f, .59f, .69f, .755f);
                yield new Frame(Grip.TIN, 76 + 7 * twist - 9 * dip + 41 * rub,
                        32 - 13 * twist + 6 * dip + rub * (1 + 11 * ease(t, .59f, .68f)),
                        51 - 8 * rub, 22 - 5 * twist, -6 * twist, 21 - 24 * rub);
            }
            case "strap" -> {
                float tug = hold(t, .21f, .405f, .414f, .475f);
                float turn = hold(t, .43f, .56f, .575f, .64f) + hold(t, .645f, .78f, .79f, .845f);
                yield new Frame(Grip.STRAP, 76 - 21 * tug - 9 * turn, 38 - 24 * tug - 9 * turn,
                        50 - 6 * tug + 3 * turn, 21 - 6 * tug, 12 * tug - 7 * turn, 27 + 5 * turn);
            }
            case "splint" -> {
                float seat = ease(t, .22f, .4f);
                float snap = hold(t, .55f, .645f, .655f, .71f) + hold(t, .75f, .8f, .81f, .86f);
                yield new Frame(Grip.SPLINT, 62 + 15 * seat - 12 * snap, 25 + 13 * seat + 4 * snap,
                        50 - 3 * snap, 23, -27 + 23 * seat - 5 * snap, 27 + 4 * snap);
            }
            case "wrap" -> {
                if (spec.id().equals("calok_b")) {
                    float press = hold(t, .35f, .45f, .51f, .59f) + hold(t, .59f, .665f, .735f, .805f);
                    yield new Frame(Grip.ROLL, 80 - 15 * press, 31 + 5 * press, 49 - 4 * press,
                            22, -18 + 12 * press, 26 + 4 * press);
                }
                float angle = turns(t, .16f, .5f, .82f);
                yield new Frame(Grip.ROLL, 73 + 15 * Mth.cos(angle), 31 + 8 * Mth.sin(angle),
                        50 - 4 * Mth.cos(angle), 22, -32 + 23 * Mth.sin(angle), 26 + 4 * Mth.sin(angle));
            }
            default -> kit(t, surgery);
        };
        return new ThirdPersonMedicalMotion(MedicalHands.side(player, use), lift, frame);
    }

    private static Frame kit(float t, boolean surgery) {
        float draw = surgery ? hold(t, .15f, .24f, .49f, .55f) : hold(t, .33f, .49f, .69f, .79f);
        float press = surgery ? hold(t, .263f, .30f, .31f, .34f) + hold(t, .35f, .38f, .39f, .42f)
                + hold(t, .426f, .455f, .465f, .5f)
                : hold(t, .485f, .54f, .565f, .6f) + hold(t, .6f, .64f, .665f, .71f);
        float wind = surgery ? hold(t, .58f, .64f, .83f, .89f) : 0;
        float angle = turns(t, .64f, .75f, .83f);
        return new Frame(Grip.KIT, 69 + 18 * draw - 10 * press + wind * (6 + 12 * Mth.cos(angle)),
                25 + 12 * draw + wind * (9 + 8 * Mth.sin(angle)), 48 - 6 * (draw + wind) - 2 * press,
                16 + 4 * press, -5 + 8 * draw + 5 * wind * Mth.sin(angle), 26 + 6 * press);
    }

    private static float hold(float t, float a, float b, float c, float d) {
        return ease(t, a, b) - ease(t, c, d);
    }

    private static float turns(float t, float start, float middle, float end) {
        return Mth.TWO_PI * (ease(t, start, middle) + ease(t, middle, end));
    }

    public void pose(HumanoidModel<?> model) {
        boolean right = operating == HumanoidArm.RIGHT;
        float side = right ? 1 : -1;
        arm(right ? model.rightArm : model.leftArm, frame.raise, -side * frame.reach);
        arm(right ? model.leftArm : model.rightArm, frame.brace, side * frame.braceReach);
        model.head.xRot = Mth.lerp(.75f * lift, model.head.xRot, frame.look * Mth.DEG_TO_RAD);
        model.head.yRot *= 1 - .65f * lift;
        model.hat.copyFrom(model.head);
    }

    private void arm(ModelPart arm, float raise, float yaw) {
        arm.xRot = Mth.lerp(lift, arm.xRot, -raise * Mth.DEG_TO_RAD);
        arm.yRot = Mth.lerp(lift, arm.yRot, yaw * Mth.DEG_TO_RAD);
        arm.zRot *= 1 - lift;
    }

    public HumanoidArm attach(ArmedModel model, PoseStack poses) {
        Grip grip = frame.grip;
        HumanoidArm hand = grip.support ? operating.getOpposite() : operating;
        float side = hand == HumanoidArm.RIGHT ? 1 : -1;
        // Start with the vanilla transform, including the slim-player shoulder adjustment.
        model.translateToHand(hand, poses);
        poses.mulPose(Axis.XP.rotationDegrees(-90));
        poses.mulPose(Axis.YP.rotationDegrees(180));
        poses.translate(side / 16, .125f * (1 - lift), -.625f + .125f * lift);
        // Keep the grip on the palm while allowing a level kit or an angled needle.
        float pitch = grip.support ? frame.brace : frame.raise;
        float yaw = grip.support ? frame.braceReach : frame.reach;
        poses.mulPose(Axis.XP.rotationDegrees((90 - pitch) * lift));
        poses.mulPose(Axis.YP.rotationDegrees(-side * yaw * lift));
        poses.translate(-side * grip.inward * lift / 16, grip.up * lift / 16, 0);
        poses.mulPose(Axis.ZP.rotationDegrees(side * frame.roll * lift));
        float scale = Mth.lerp(lift, 1, grip.scale);
        // Mirror the bone travel as well as the arms. The tin lid departs on the opposite edge.
        boolean mirror = grip == Grip.TIN ? operating == HumanoidArm.RIGHT : operating == HumanoidArm.LEFT;
        poses.scale(mirror ? -scale : scale, scale, scale);
        // Counter the third-person display transforms in medical_injector and medical_pack.
        float displayScale = grip == Grip.NEEDLE ? .78f : .8f;
        poses.translate(0, -(grip.pivot / 16 + .01f) * displayScale * lift, 0);
        if (grip == Grip.NEEDLE) poses.mulPose(Axis.ZP.rotationDegrees(-side * 12 * lift));
        return hand;
    }
}
