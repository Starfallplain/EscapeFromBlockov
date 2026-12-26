package cn.starfallplain.escapefromblockov.item.client;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static cn.starfallplain.escapefromblockov.item.client.MedicalMotion.*;

/** Hand-offs from the open kit to the foreground use the actual kit bones. */
final class DressingMotion {
    private DressingMotion() {}

    static void apply(MedicalMotion f) {
        float t = f.t;
        if (f.model.equals("wrap")) {
            if (f.id.equals("calok_b")) {
                compress(f);
            } else {
                wind(f, t, false, 1);
            }
            return;
        }

        boolean surgery = f.model.equals("surgery");
        float tool = surgery ? window(t, .177f, .258f, .477f, .553f) : 0;
        float dressing = surgery ? window(t, .58f, .645f, .848f, .905f)
                : window(t, .335f, .49f, .69f, .79f);
        float working = tool + dressing;
        float torque = surgery ? dressing * (beat(t, .683f) - beat(t, .772f)) : 0;
        f.forearm.rotateX((8 * torque - 5 * tool) * DEG);
        // Lower the bag beneath the forearm while working, lift it for the tool change.
        float open = surgery ? window(t, .065f, .142f, .865f, .946f)
                : window(t, .12f, .265f, .8f, .922f);
        f.item.translation(-.025f - .195f * working, -.155f - .61f * working, -.75f + .045f * working)
                .rotateZ((-6 + 9 * open - 11 * working) * DEG)
                .rotateX((12 + 13 * open) * DEG).rotateY(166 * DEG).scale(.024f).translate(0, -8, 0);
        // Let go of the kit as it drops. Keep the extracted tool and both hands
        // on the rising reach instead of dragging them down with the bag.
        Matrix4f reach = new Matrix4f(f.item).translateLocal(.195f * working, .61f * working, 0);
        Vector3f left = point(reach, 6.6f, 6, -.8f);
        f.support(left, 41, 26, 0);
        f.supporting = blend(f.supporting, new Matrix4f(f.forearm).translate(WRIST, 0, 0), working, 0, 0, 0);

        Vector3f hand = point(reach, -6 + open, 10 + 2 * open, -3 + 3 * open);
        if (surgery && t < .558f) {
            forceps(f, hand, reach, tool);
        } else if (surgery) {
            float draw = window(t, .56f, .604f, .877f, .92f);
            Matrix4f inBag = reach.translate(0, 6 * draw, 0);
            Matrix4f roll = wind(f, (t - .598f) / .27f, true, dressing);
            Matrix4f held = blend(inBag, roll, dressing, 0, 7.5f, 0);
            f.prop("bandage", held);
            Vector3f pickup = point(inBag, -1.6f, 9.8f, 0);
            if (dressing < 1) {
                Matrix4f grip = f.operating;
                f.grip(hand.lerp(pickup, draw), 40, 23, -8);
                f.operating = blend(f.operating, grip, dressing, 0, 0, 0);
            }
        } else {
            float draw = window(t, .268f, .385f, .733f, .81f);
            Matrix4f inBag = reach.translate(0, 6 * draw, 0);
            float pressure = window(t, .474f, .543f, .564f, .6f)
                    + window(t, .596f, .638f, .665f, .71f);
            Matrix4f pad = new Matrix4f(f.forearm).translate(.048f - .093f * ease(t, .48f, .69f),
                    f.height + .065f - .04f * pressure, .015f)
                    .rotateX(-90 * DEG).rotateZ(-9 * DEG).scale(.028f).translate(0, -7.5f, 0);
            Matrix4f held = blend(inBag, pad, dressing, 0, 7.5f, 0);
            f.prop("supply", held);
            hand.lerp(point(held, -1.4f, 9.9f, 0), draw)
                    .lerp(point(f.forearm, .074f, f.height + .131f - .043f * pressure, .028f), dressing);
            f.grip(hand, 39 + 10 * dressing, 23 - 15 * dressing, -17 * pressure);
        }
    }

    private static void forceps(MedicalMotion f, Vector3f hand, Matrix4f from, float out) {
        float t = f.t;
        float lift = window(t, .135f, .196f, .521f, .556f);
        // Close, lift under tension, release. The three contact beats match the jaw keys.
        float pinch = window(t, .26f, .297f, .31f, .343f)
                + window(t, .345f, .375f, .39f, .416f)
                + window(t, .418f, .45f, .465f, .498f);
        float pull = window(t, .301f, .337f, .345f, .37f)
                + window(t, .38f, .409f, .419f, .449f);
        float along = -.04f + .042f * ease(t, .315f, .361f) + .038f * ease(t, .394f, .44f);
        Vector3f tip = point(f.forearm, along, f.height + .044f - .048f * pinch + .022f * pull, .036f);
        Matrix4f tool = new Matrix4f().translation(tip).rotateZ((-37 + 12 * pinch - 8 * pull) * DEG)
                .rotateX(9 * DEG).rotateY((166 - 14 * pull) * DEG).scale(.039f).translate(0, -3.2f, -1.75f);
        Matrix4f pickup = from.translate(0, 7 * lift, 0);
        Matrix4f held = blend(pickup, tool, out, 0, 6, 1.75f);
        f.prop("tool", held);
        float reach = window(t, .107f, .15f, .519f, .555f);
        hand.lerp(point(held, -1.25f, 9, 1.75f), reach);
        f.grip(hand, 38 + 14 * out, 23 - 12 * out, 7 * pinch - 12 * pull);
    }

    private static Matrix4f wind(MedicalMotion f, float t, boolean surgery, float out) {
        // Two passes with a small tug between them. The roll leads the laid edge
        // by a short free span so the strip stays visible around the wrist.
        float turns = 1.07f * ease(t, .164f, .524f) + 1.08f * ease(t, .466f, .82f);
        float start = .067f;
        float pitch = -.068f;
        float angle = turns * (float) (Math.PI * 2);
        float approach = ease(t, .045f, .189f);
        float tear = ease(t, .795f, .88f);
        float press = window(t, .832f, .902f, .931f, .997f);
        float radius = .2f + .068f * (1 - approach) + .023f * window(t, .46f, .5f, .53f, .56f);
        float y = (float) Math.cos(angle);
        float z = (float) Math.sin(angle);
        Vector3f center = new Vector3f(start + pitch * turns + .073f * (1 - approach) + .17f * tear,
                y * radius - z * .125f + .043f * tear, z * radius + y * .125f);
        center.lerp(new Vector3f(-.036f, f.height + .055f, .093f), press);
        if (out > 0 && t > .074f) {
            float free = ease(t, .074f, .16f) * (1 - ease(t, .824f, .875f));
            Vector3f tail = free > 0 ? new Vector3f(center).lerp(new Vector3f(start + pitch * turns,
                    f.height, 0), 1 - free) : null;
            f.bands.add(new Band(start, .111f, pitch, turns, tail));
        }

        Matrix4f roll = new Matrix4f(f.forearm).translate(center).rotateZ(-90 * DEG);
        if (surgery) {
            roll.rotateY(angle * 2).scale(.025f, .023f, .043f);
        } else {
            roll.scale(.0138f);
        }
        roll.translate(0, -7.5f, 0);
        Vector3f hand = point(f.forearm, center.x + .075f, center.y, center.z);
        f.grip(hand, 57 - 9 * z, 21 + 12 * y - 10 * press, -15 * z + 12 * press);
        if (!surgery) f.item.set(roll);
        return roll;
    }

    private static void compress(MedicalMotion f) {
        float t = f.t;
        float settle = window(t, .18f, .37f, .75f, .88f);
        float push = window(t, .35f, .45f, .51f, .59f) + window(t, .59f, .665f, .735f, .805f);
        f.item.set(f.forearm).translate(.125f * (1 - settle), f.height + .17f - .11f * settle - .017f * push, 0)
                .rotateY(166 * DEG).rotateX((16 * (1 - settle)) * DEG).scale(.0108f).translate(0, -7.5f, 0);
        f.grip(point(f.item, -5, 12, -1).add(.028f, .015f, -.008f), 44 + 9 * settle, 22 - 12 * push, -10 * push);
    }

    private static float window(float t, float a, float b, float c, float d) {
        return ease(t, a, b) * (1 - ease(t, c, d));
    }

    private static float beat(float t, float center) {
        return 1 - ease(Math.abs(t - center), 0, .044f);
    }

    // Interpolate at a fixed grip point. Matrix element interpolation would squash the tool.
    private static Matrix4f blend(Matrix4f a, Matrix4f b, float t, float x, float y, float z) {
        if (t == 0) return a;
        if (t == 1) return b;
        Vector3f pivot = point(a, x, y, z).lerp(point(b, x, y, z), t);
        Quaternionf rotation = a.getUnnormalizedRotation(new Quaternionf())
                .slerp(b.getUnnormalizedRotation(new Quaternionf()), t);
        Vector3f scale = a.getScale(new Vector3f()).lerp(b.getScale(new Vector3f()), t);
        return new Matrix4f().translationRotateScale(pivot, rotation, scale).translate(-x, -y, -z);
    }
}
