package cn.starfallplain.escapefromblockov.item.client;

import cn.starfallplain.escapefromblockov.EscapeFromBlockov;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.joml.Vector3f;

/** Lay a strip over the four sleeve faces, then join its moving edge to the roll. */
final class MedicalBand {
    private static final int STEPS = 8;
    private static final int[] Y = {1, 1, 0, -1, -1, -1, 0, 1};
    private static final int[] Z = {0, 1, 1, 1, 0, -1, -1, -1};

    private MedicalBand() {}

    static void draw(RenderHandEvent event, MedicalMotion motion) {
        if (motion.bands.isEmpty()) return;
        boolean strap = motion.model.equals("strap") || motion.model.equals("splint");
        String texture = switch (motion.model) {
            case "wrap", "strap" -> motion.id;
            case "splint" -> "cat";
            default -> "sterile_bandage";
        };
        var path = ResourceLocation.fromNamespaceAndPath(EscapeFromBlockov.MODID, "textures/medical/" + texture + ".png");
        var buffer = event.getMultiBufferSource().getBuffer(RenderType.entityCutoutNoCull(path));
        PoseStack poses = event.getPoseStack();
        poses.pushPose();
        poses.mulPose(motion.forearm);
        for (var band : motion.bands) {
            float stop = band.turns() * STEPS;
            Vector3f edge = edge(motion, band, 0);
            for (int i = 0; i < stop; i++) {
                float fraction = Math.min(1, stop - i);
                Vector3f next = edge(motion, band, i + 1);
                if (fraction < 1) next = new Vector3f(edge).lerp(next, fraction);
                span(buffer, poses.last(), event.getPackedLight(), edge, next, band.width(), strap, i, fraction);
                edge = next;
            }
            if (band.tail() != null) {
                span(buffer, poses.last(), event.getPackedLight(), edge, band.tail(), band.width(), false, 0, 2);
            }
        }
        poses.popPose();
    }

    private static Vector3f edge(MedicalMotion f, MedicalMotion.Band band, int i) {
        // A little extra clearance per lap prevents overlapping layers fighting for depth.
        float lap = (float) i / STEPS;
        float offset = .003f + .004f * lap;
        return new Vector3f(band.start() + band.pitch() * lap,
                Y[i % STEPS] * (f.height + offset), Z[i % STEPS] * (f.depth + offset));
    }

    private static void span(VertexConsumer out, PoseStack.Pose pose, int light, Vector3f a, Vector3f b,
                             float width, boolean strap, int segment, float fraction) {
        float dy = b.y - a.y;
        float dz = b.z - a.z;
        float length = (float) Math.sqrt(dy * dy + dz * dz);
        if (length < .00001f) return;
        float ny = dz / length;
        float nz = -dy / length;
        float half = width * .5f;
        // The woven strip occupies rows 24..29. Repeat its motif once per face.
        float u = 1 + (segment % 2) * 4;
        float end = u + fraction * 4;
        float top = strap ? .1f : 24.1f;
        float bottom = strap ? 5.9f : 29.9f;
        vertex(out, pose, light, a, -half, u, top, ny, nz);
        vertex(out, pose, light, b, -half, end, top, ny, nz);
        vertex(out, pose, light, b, half, end, bottom, ny, nz);
        vertex(out, pose, light, a, half, u, bottom, ny, nz);
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, int light, Vector3f p, float dx,
                               float u, float v, float ny, float nz) {
        out.addVertex(pose, p.x + dx, p.y, p.z).setColor(255, 255, 255, 255).setUv(u / 64, v / 64)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, ny, nz);
    }
}
