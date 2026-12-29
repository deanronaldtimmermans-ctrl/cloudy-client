package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

// solid wings, hat and halo drawn on your own player, only you can see them
public final class Cosmetics {
    // wing shapes in blocks: {out, up} for four corners, then top and bottom color
    private static final double[][][] WING = {
        {{0.02, 0.05}, {0.35, 0.42}, {0.42, 0.30}, {0.06, -0.08}},
        {{0.35, 0.42}, {0.80, 0.62}, {0.82, 0.46}, {0.42, 0.30}},
        {{0.80, 0.62}, {1.25, 0.60}, {1.10, 0.46}, {0.82, 0.46}},
        {{1.10, 0.47}, {1.25, 0.60}, {1.22, 0.14}, {1.08, 0.24}},
        {{0.91, 0.47}, {1.09, 0.48}, {0.99, -0.02}, {0.88, 0.12}},
        {{0.72, 0.44}, {0.90, 0.48}, {0.76, -0.14}, {0.67, 0.02}},
        {{0.53, 0.35}, {0.72, 0.45}, {0.53, -0.22}, {0.45, -0.04}},
        {{0.32, 0.22}, {0.53, 0.36}, {0.31, -0.26}, {0.25, -0.08}},
        {{0.10, 0.06}, {0.33, 0.23}, {0.13, -0.25}, {0.07, -0.10}}
    };

    public static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        boolean wings = Settings.on("Wings"), hat = Settings.on("China Hat"), halo = Settings.on("Halo");
        if (p == null || !(wings || hat || halo)) return;
        if (mc.options.getCameraType().isFirstPerson() || p.isInvisible() || p.isSpectator()
                || p.isSleeping() || p.isSwimming() || p.isFallFlying()) return;

        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        Vec3 feet = p.getPosition(partial).subtract(camera);
        double bodyYaw = Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
        double headYaw = Math.toRadians(p.getViewYRot(partial));
        double pitch = Math.toRadians(p.getViewXRot(partial));
        boolean sneaking = p.isShiftKeyDown();
        double time = System.currentTimeMillis() / 1000.0;

        PoseStack pose = context.poseStack();
        context.submitNodeCollector().submitCustomGeometry(pose, RenderTypes.debugQuads(), (matrix, out) -> {
            if (wings) wings(matrix, out, feet, bodyYaw, sneaking, time);
            double neck = sneaking ? 1.17 : 1.41;
            Head head = new Head(feet.x, feet.y + neck, feet.z, headYaw, pitch);
            if (hat) hat(matrix, out, head);
            if (halo) halo(matrix, out, head, (hat ? 0.95 : 0.66) + Math.sin(time * 2) * 0.02);
        });
    }

    private static void wings(PoseStack.Pose matrix, VertexConsumer out, Vec3 feet, double yaw,
            boolean sneaking, double time) {
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        double flap = 0.5 + 0.28 * Math.sin(time * 3.2);
        double height = sneaking ? 0.98 : 1.18;
        double depth = sneaking ? 0.3 : 0.16;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < WING.length; i++) {
                for (int c = 0; c < 4; c++) {
                    double u = WING[i][c][0], v = WING[i][c][1];
                    double sideways = side * (0.04 + u * Math.cos(flap));
                    double back = depth + u * Math.sin(flap) + i * 0.002;
                    int color = v > 0.3 ? 0xF5FFFFFF : v > 0.05 ? 0xF0D9C2FF : 0xE8A45CF5;
                    out.addVertex(matrix, (float) (feet.x + rx * sideways - fx * back), (float) (feet.y + height + v),
                            (float) (feet.z + rz * sideways - fz * back)).setColor(color);
                }
            }
        }
    }

    // turns a point measured from the neck the same way the head turns
    private record Head(double x, double y, double z, double yaw, double pitch) {
        void vertex(PoseStack.Pose matrix, VertexConsumer out, double right, double up, double front, int color) {
            double u = up * Math.cos(pitch) - front * Math.sin(pitch);
            double f = front * Math.cos(pitch) + up * Math.sin(pitch);
            double px = x - Math.cos(yaw) * right - Math.sin(yaw) * f;
            double pz = z - Math.sin(yaw) * right + Math.cos(yaw) * f;
            out.addVertex(matrix, (float) px, (float) (y + u), (float) pz).setColor(color);
        }
    }

    private static void hat(PoseStack.Pose matrix, VertexConsumer out, Head head) {
        int sides = 40;
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides, b = Math.PI * 2 * (i + 1) / sides;
            int shade = i % 2 == 0 ? 0xE08A2BD9 : 0xE09C3BEA;
            head.vertex(matrix, out, Math.cos(a) * 0.55, 0.44, Math.sin(a) * 0.55, shade);
            head.vertex(matrix, out, Math.cos(b) * 0.55, 0.44, Math.sin(b) * 0.55, shade);
            head.vertex(matrix, out, 0, 0.74, 0, 0xF0D9B3FF);
            head.vertex(matrix, out, 0, 0.74, 0, 0xF0D9B3FF);
        }
        ring(matrix, out, head, 0.442, 0.53, 0.57, 0xFFE8D0FF);
    }

    private static void halo(PoseStack.Pose matrix, VertexConsumer out, Head head, double up) {
        ring(matrix, out, head, up, 0.22, 0.31, 0xFFFFE45C);
        ring(matrix, out, head, up + 0.03, 0.23, 0.30, 0xFFFFF3A8);
    }

    private static void ring(PoseStack.Pose matrix, VertexConsumer out, Head head, double up,
            double inner, double outer, int color) {
        int sides = 32;
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides, b = Math.PI * 2 * (i + 1) / sides;
            head.vertex(matrix, out, Math.cos(a) * inner, up, Math.sin(a) * inner, color);
            head.vertex(matrix, out, Math.cos(a) * outer, up, Math.sin(a) * outer, color);
            head.vertex(matrix, out, Math.cos(b) * outer, up, Math.sin(b) * outer, color);
            head.vertex(matrix, out, Math.cos(b) * inner, up, Math.sin(b) * inner, color);
        }
    }
}
