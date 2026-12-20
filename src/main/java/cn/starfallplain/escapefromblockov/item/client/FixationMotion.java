package cn.starfallplain.escapefromblockov.item.client;

import org.joml.Vector3f;

import static cn.starfallplain.escapefromblockov.item.client.MedicalMotion.DEG;
import static cn.starfallplain.escapefromblockov.item.client.MedicalMotion.ease;
import static cn.starfallplain.escapefromblockov.item.client.MedicalMotion.point;

/** Grip points follow the tail, spindle and clasp in the two-second GeckoLib clips. */
final class FixationMotion {
    private FixationMotion() {}

    static void apply(MedicalMotion f) {
        if (f.model.equals("strap")) tourniquet(f);
        else splint(f);
    }

    private static void tourniquet(MedicalMotion f) {
        float t = f.t;
        float loose = 1 - ease(t, .07f, .23f);
        float draw = ease(t, .22f, .405f) - ease(t, .405f, .48f);
        float lever = ease(t, .397f, .47f) - ease(t, .78f, .85f);
        float regrip = ease(t, .565f, .643f);
        float turn = ease(t, .432f, .56f) - regrip + ease(t, .643f, .78f);
        float lift = 4 * regrip * (1 - regrip);
        float lock = ease(t, .785f, .837f) - ease(t, .84f, .91f);
        float reach = f.id.equals("esmarch") ? 1.25f : 1;

        // Seat the buckle across the sleeve, then brace against the pull and each half turn.
        f.forearm.translate(-.034f * draw * reach, -.012f * lock, -.024f * draw)
                .rotateX((12 * loose - 9 * draw * reach + 7 * turn + 4 * lock) * DEG);
        f.cuff(-.04f, .084f, ease(t, .16f, .39f));
        f.item.set(f.forearm).translate(-.04f + .115f * loose, f.height + .002f + .064f * loose, .062f * loose)
                .rotateY((-90 + 27 * loose) * DEG).scale(.0195f).translate(0, -4, 0);

        // The free end folds down before it pulls straight. The hand catches the spindle
        // on its near side, clears it on the return and finally tucks the free end flat.
        float fold = ease(t, .14f, .245f) - ease(t, .25f, .4f);
        float length = 2.7f + 3.4f * ease(t, .14f, .30f) + 1.3f * ease(t, .30f, .405f)
                - 3.3f * ease(t, .405f, .46f) - 1.4f * ease(t, .815f, .875f);
        float angle = (-53 * fold - 12 * ease(t, .26f, .395f) + 12 * ease(t, .78f, .835f)) * DEG;
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);
        Vector3f hand = point(f.item, 5 + length * cos + sin, 7.9f + length * sin - cos, -.45f);
        float sweep = (float) Math.sin(Math.PI * turn);
        Vector3f rod = point(f.item, 4.8f - 6.5f * turn, 11.5f + 2.5f * lift, -1 - 3.4f * sweep);
        float away = ease(t, .862f, .982f);
        hand.lerp(rod, lever).add(.016f + .025f * lever + .17f * away, .008f - .07f * away, .008f + .08f * away);
        f.grip(hand, 49 - 14 * draw + 9 * sweep, 22 + 13 * lever - 5 * draw,
                -24 * fold + 14 * draw + lever * (33 - 69 * turn) - 15 * lock);
    }

    private static void splint(MedicalMotion f) {
        float t = f.t;
        float open = ease(t, .137f, .225f) - ease(t, .48f, .62f);
        float loose = 1 - ease(t, .226f, .412f);
        float edge = ease(t, .202f, .337f) - ease(t, .45f, .594f);
        float snap = ease(t, .554f, .645f) - ease(t, .65f, .704f);
        float raise = ease(t, .697f, .754f) - ease(t, .754f, .799f);
        float tap = ease(t, .76f, .8f) - ease(t, .8f, .84f);
        float away = ease(t, .848f, .982f);
        float tilt = switch (f.id) {
            case "alu_splint" -> 32;
            case "tigzresq" -> 14;
            default -> 22;
        };

        // The plate slides lengthwise onto the camera-facing side of the arm.
        f.forearm.translate(-.022f * edge, -.011f * snap, -.018f * tap - .014f * snap)
                .rotateX((-12 + tilt * loose - 6 * edge + 5 * snap) * DEG);
        f.item.set(f.forearm).translate(-.038f + .085f * loose, .068f * loose, f.depth + .025f + .08f * loose)
                .rotateX(-tilt * loose * DEG).rotateZ(-18 * loose * DEG)
                .rotateY(180 * DEG).scale(.022f).translate(0, -8, 0);
        f.cuff(-.134f, .041f, ease(t, .35f, .506f));
        f.cuff(.058f, .041f, ease(t, .46f, .64f));

        // Open the clasp, guide the wrist end down, snap shut and check it with one short tap.
        Vector3f hand = point(f.item, -1.55f, 12.4f + 1.1f * open - .25f * tap, -1.7f);
        hand.lerp(point(f.item, -6.6f, 8.9f, -.95f), edge)
                .add(.011f + .045f * raise + .18f * away, .042f * raise - .085f * away, .058f * raise + .09f * away);
        f.grip(hand, 44 + 11 * edge - 9 * open, 26 - 11 * edge + 6 * snap,
                -16 + 37 * open + 13 * edge - 9 * snap + 12 * raise);
    }
}
