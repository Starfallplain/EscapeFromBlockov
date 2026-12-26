package cn.starfallplain.escapefromblockov.item.client;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import static cn.starfallplain.escapefromblockov.item.client.MedicalMotion.*;

/** Hand contacts for the two-second injector, blister and salve clips. */
final class DoseMotion {
    private DoseMotion() {}

    static void apply(MedicalMotion f) {
        switch (f.model) {
            case "injector" -> inject(f);
            case "blister" -> tablet(f);
            case "salve" -> balm(f);
        }
    }

    private static void inject(MedicalMotion f) {
        float t = f.t;
        float pull = ease(t, .14f, .238f);
        float turn = ease(t, .245f, .391f);
        float aim = ease(t, .257f, .382f);
        float pin = ease(t, .376f, .432f) - ease(t, .737f, .809f);
        float push = ease(t, .45f, .695f);
        float away = ease(t, .794f, .936f);
        boolean manual = f.id.equals("morphine");
        float click = manual ? 0 : ease(t, .428f, .458f) - ease(t, .458f, .52f);

        // The needle tip is pixel (0,1,0). Seat it on the sleeve and let the arm
        // yield under pressure without sliding the tip along the skin.
        f.forearm.translation(-.055f - .12f * away, -.239f - .012f * pin - .009f * click - .06f * away, -.707f)
                .rotateY(36 * DEG).rotateZ(14 * DEG).rotateX(16 * DEG);
        Vector3f tip = new Vector3f(.014f + .062f * pull, -.18f + .074f * pull, -.655f)
                .lerp(point(f.forearm, -.039f, f.height, .026f), aim)
                .add(.344f * away, -.106f * away, -.046f * away);
        float tilt = 26 + 14 * pull - (manual ? 10 : 18) * aim + 22 * away;
        f.item.translation(tip).rotateZ(-tilt * DEG).rotateX((6 + 7 * aim) * DEG)
                .rotateY((165 + 15 * pull - 12 * away) * DEG)
                .translate(0, .097f * aim - .113f * pin, 0).scale(.0225f).translate(0, -1, 0);
        f.grip(point(f.item, -1.6f, (manual ? 10.9f : 9.7f) - .8f * push, -.69f),
                54 + 6 * aim, tilt + 5, -13 + 21 * pull - 14 * aim + 9 * push);

        // Pull off the cap before rolling the same hand palm-up for the injection.
        if (turn < 1) {
            Vector3f cap = point(f.item, .95f + 2.3f * ease(t, .23f, .307f), 2.5f - 3.7f * pull, -.48f);
            f.support(cap.lerp(point(f.forearm, WRIST, 0, 0), turn),
                    40 + 14 * turn, 29 - 15 * turn, -19 + 35 * turn);
        }
    }

    private static void tablet(MedicalMotion f) {
        float t = f.t;
        float brace = ease(t, .097f, .31f);
        float press = ease(t, .317f, .432f) - ease(t, .432f, .51f);
        float clear = ease(t, .534f, .722f);
        float mouth = ease(t, .561f, .778f) - ease(t, .824f, .97f);
        float arc = 4 * mouth * (1 - mouth);
        float lower = ease(t, .827f, .97f);
        Vector3f catchAt = new Vector3f(-.041f, -.19f, -.638f);
        f.item.translation(catchAt).translate(.115f * (1 - brace) + .171f * clear,
                        .054f * (1 - brace) - .015f * press - .061f * clear, -.06f * clear)
                .rotateZ((-9 + 9 * brace - 11 * press + 24 * clear) * DEG)
                .rotateX((32 - 24 * brace + 27 * clear) * DEG).rotateY(180 * DEG)
                .scale(.022f).translate(-3, -.45f, 2);
        f.grip(point(f.item, -4.7f, 2.85f, -.6f), 43 + 12 * brace, 21 - 9 * press, 13 - 24 * press + 26 * clear);

        Vector3f palm = catchAt.add(-.145f * (1 - brace) - .053f * arc + .037f * mouth - .108f * lower,
                -.07f * (1 - brace) + .026f * mouth + .025f * arc - .063f * lower, .476f * mouth);
        f.forearm.translation(palm).rotateY((43 + 10 * mouth) * DEG)
                .rotateZ((4 + 22 * mouth) * DEG).rotateX((6 + 23 * mouth) * DEG)
                .translate(-.121f, -f.height - .01f, 0);

        // The clip presses just one pocket through the foil. Take over that same
        // cube below the sheet and keep it on the palm until it passes the lips.
        if (t >= .47f) {
            Vector3f pill = point(f.item, 3, 1.9f, -2).lerp(palm, ease(t, .47f, .532f));
            f.prop("press", new Matrix4f().translation(pill).rotateX((8 + 37 * mouth) * DEG)
                    .rotateY(180 * DEG).scale(.022f * (1 - .999f * ease(t, .764f, .8f))).translate(-3, -3.5f, 2));
        }
    }

    private static void balm(MedicalMotion f) {
        float t = f.t;
        float twist = ease(t, .17f, .292f) - ease(t, .84f, .923f);
        float tight = f.id.equals("golden_star_balm") ? ease(t, .105f, .16f) - ease(t, .16f, .217f) : 0;
        float slide = ease(t, .36f, .424f) - ease(t, .742f, .8f);
        float park = ease(t, .402f, .463f) - ease(t, .692f, .749f);
        float dip = ease(t, .445f, .505f) - ease(t, .696f, .745f);
        float wipe = ease(t, .531f, .625f) - ease(t, .685f, .735f);
        float across = ease(t, .615f, .671f);

        f.forearm.translation(-.085f - .057f * wipe, -.275f - .055f * wipe - .012f * tight, -.674f)
                .rotateY(24 * DEG).rotateZ((7 - 5 * tight) * DEG).rotateX((17 + 7 * twist) * DEG);
        f.item.set(f.forearm).translate(-.024f, f.height, 0).rotateY(180 * DEG).scale(.021f).translate(0, -2, 0);

        // Leave the cap on the supporting fingertips, freeing the other hand to
        // scoop and swipe. Hand it back at the matching heights of the lid clip.
        float lift = .9f * ease(t, .185f, .295f) + 2.7f * ease(t, .295f, .36f)
                - .9f * ease(t, .69f, .8f) - 2 * ease(t, .8f, .855f) - .7f * ease(t, .855f, .925f);
        float lidY = 7 + lift - (5 + lift) * park;
        if (t >= .36f && t <= .80f) {
            f.prop("lid", new Matrix4f(f.item).translate(-8.7f * slide, lidY, 0)
                    .rotateY((-92 + 9 * ease(t, .71f, .8f)) * DEG).translate(0, -7, 0));
        }
        Vector3f hand = point(f.item, -3.6f - 8.7f * slide, lidY + 1.6f, -1);
        hand.lerp(point(f.item, 1.6f - 3.2f * ease(t, .49f, .55f), 7 + f.height / .021f, -.65f), dip)
                .lerp(new Vector3f(.054f - .105f * across, -.168f, -.197f), wipe);
        f.grip(hand, 47 + 13 * twist + 13 * dip, 21 - 18 * dip + 11 * wipe,
                21 * tight - 47 * twist + 32 * dip + 23 * wipe);
    }
}
