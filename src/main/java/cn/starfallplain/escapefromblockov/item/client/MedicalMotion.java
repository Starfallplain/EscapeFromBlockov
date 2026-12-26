package cn.starfallplain.escapefromblockov.item.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * One pose in camera space. Choreograph a right-handed action once, then mirror the
 * whole scene for the other hand. Item transforms take Blockbench pixels, arm
 * transforms take world units. The support arm's local X axis runs toward its fingertips.
 */
final class MedicalMotion {
    static final float ARM_SCALE = .75f;
    static final float WRIST = .21f;
    static final float DEG = (float) (Math.PI / 180);
    final String model;
    final String id;
    final float t;
    final float height;
    final float depth;
    final Matrix4f forearm = new Matrix4f().translation(-.068f, -.175f, -.71f)
            .rotateY(36 * DEG).rotateZ(18 * DEG).rotateX(14 * DEG);
    final Matrix4f item = new Matrix4f();
    final Map<String, Matrix4f> props = new HashMap<>();
    final List<Band> bands = new ArrayList<>(2);
    Matrix4f operating;
    Matrix4f supporting;

    MedicalMotion(String model, String id, float t, boolean slim, boolean sleeve) {
        this.model = model;
        this.id = id;
        this.t = t;
        float padding = sleeve ? .25f : 0;
        height = ((slim ? 1.5f : 2) + padding) * ARM_SCALE / 16;
        depth = (2 + padding) * ARM_SCALE / 16;
        switch (model) {
            case "injector", "blister", "salve" -> DoseMotion.apply(this);
            case "strap", "splint" -> FixationMotion.apply(this);
            case "wrap", "surgery", "pouch" -> DressingMotion.apply(this);
            default -> throw new IllegalArgumentException("Missing medical motion: " + model);
        }
        if (supporting == null) supporting = new Matrix4f(forearm).translate(WRIST, 0, 0);
    }

    static float ease(float t, float from, float to) {
        float x = Math.clamp((t - from) / (to - from), 0f, 1f);
        return x * x * (3 - 2 * x);
    }

    static Vector3f point(Matrix4f matrix, float x, float y, float z) {
        return matrix.transformPosition(new Vector3f(x, y, z));
    }

    void grip(Vector3f end, float yaw, float down, float roll) {
        // A player fist is a full cuboid. Put its near edge on the grip to keep
        // the tool visible between the two arms, even with an outer skin layer.
        operating = new Matrix4f().translation(end.x + .023f, end.y, end.z - .068f).rotateY((yaw - 81) * DEG)
                .rotateZ(-down * DEG).rotateX(roll * DEG);
    }

    void support(Vector3f end, float yaw, float down, float roll) {
        supporting = new Matrix4f().translation(end).rotateY((90 - yaw) * DEG)
                .rotateZ(down * DEG).rotateX(roll * DEG);
    }

    void prop(String name, Matrix4f placement) {
        props.put(name, placement);
    }

    void cuff(float centerX, float width, float fraction) {
        if (fraction > 0) bands.add(new Band(centerX, width, 0, Math.min(1, fraction), null));
    }

    /** Pitch is the axial advance per turn. A null tail indicates a sealed band. */
    record Band(float start, float width, float pitch, float turns, Vector3f tail) {}
}
