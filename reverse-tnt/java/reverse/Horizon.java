package reverse;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.TntRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

public final class Horizon {
    public static class State extends TntRenderState {
        public boolean reverse;
    }

    private static final RenderType MATERIAL = RenderTypes.entityCutout(Identifier.withDefaultNamespace("textures/block/white_concrete.png"));
    private static final int SEGMENTS = 48;
    private static final float[] X = new float[SEGMENTS + 1];
    private static final float[] Y = new float[SEGMENTS + 1];

    static {
        for (int i = 0; i <= SEGMENTS; i++) {
            X[i] = (float) Math.cos(i * Math.TAU / SEGMENTS);
            Y[i] = (float) Math.sin(i * Math.TAU / SEGMENTS);
        }
    }

    public static void submit(TntRenderState state, PoseStack poses, SubmitNodeCollector collector, CameraRenderState camera) {
        float time = state.ageInTicks;
        float remaining = state.fuseRemainingInTicks;
        float grow = Math.clamp(time / 10, 0, 1);
        float collapse = Math.clamp(remaining / 6, 0, 1);
        float size = (0.22F + 0.95F * grow * (2 - grow) + 0.055F * (float) Math.sin(time * 0.34F))
            * collapse * collapse;
        poses.pushPose();
        poses.translate(0, 0.5F, 0);
        poses.rotate(camera.orientation);
        poses.scale(size, size, size);
        poses.rotateDegrees(com.mojang.math.Axis.ZP, time * 1.3F - 22);
        collector.submitCustomGeometry(poses, MATERIAL, Horizon::disk);
        poses.rotateDegrees(com.mojang.math.Axis.ZP, time * 8 + time * time * 0.08F);
        collector.submitCustomGeometry(poses, MATERIAL, Horizon::spiral);
        poses.popPose();
    }

    private static void disk(PoseStack.Pose pose, VertexConsumer out) {
        // A foreshortened accretion disc behind the camera-facing event horizon.
        band(pose, out, 0, 1.35F, 0.27F, 0, 0xFFD57CFF, 0xFF441186);
        band(pose, out, 1.35F, 1.54F, 0.27F, 0, 0xFFF3B3FF, 0xFF8527EB);
        band(pose, out, 0, 0.58F, 1, 0.01F, 0xFF000000, 0xFF03010B);
        band(pose, out, 0.58F, 0.62F, 1, 0.01F, 0xFFFFFFFF, 0xFFBAFAFF);
        band(pose, out, 0.62F, 0.79F, 1, 0.01F, 0xFFB480FF, 0xFF390A73);
    }

    private static void band(PoseStack.Pose pose, VertexConsumer out, float inner, float outer,
            float tilt, float z, int inside, int outside) {
        for (int i = 0; i < SEGMENTS; i++) {
            vertex(pose, out, i, inner, tilt, z, inside);
            vertex(pose, out, i, outer, tilt, z, outside);
            vertex(pose, out, i + 1, outer, tilt, z, outside);
            vertex(pose, out, i + 1, inner, tilt, z, inside);
        }
    }

    private static void spiral(PoseStack.Pose pose, VertexConsumer out) {
        for (int arm = 0; arm < 3; arm++) {
            for (int i = 0; i < 15; i++) {
                int angle = arm * 16 + i;
                float radius = 0.65F + i * 0.047F;
                float width = (15 - i) * 0.006F;
                int color = i < 5 ? 0xFFA1FFFF : 0xFFD288FF;
                vertex(pose, out, angle, radius, 1, 0.02F, color);
                vertex(pose, out, angle, radius + width, 1, 0.02F, color);
                vertex(pose, out, angle + 1, radius + width + 0.041F, 1, 0.02F, color);
                vertex(pose, out, angle + 1, radius + 0.047F, 1, 0.02F, color);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer out, int i, float radius, float tilt, float z, int color) {
        out.addVertex(pose, X[i] * radius, Y[i] * radius * tilt, z).setColor(color)
            .setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(pose, 0, 0, 1);
    }
}
