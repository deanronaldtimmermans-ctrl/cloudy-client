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
    // feather layers, long ones first: {count, length, width}
    private static final double[][] LAYERS = {{22, 1.0, 0.17}, {19, 0.66, 0.16}, {16, 0.36, 0.14}};
    private static final int[] COLORS = {0xE0CD8CF5, 0xE0DAB2FA, 0xEBF0E4FF};
    private static final int EDGE = 0xD8FFFFFF;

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
        double flap = 0.28 + 0.16 * Math.sin(time * 2.6);
        for (int side = -1; side <= 1; side += 2) {
            Wing wing = new Wing(matrix, out, feet.x, feet.y + (sneaking ? 0.95 : 1.15), feet.z,
                    yaw, side, flap, sneaking ? 0.3 : 0.16);
            for (int layer = 0; layer < LAYERS.length; layer++) {
                int count = (int) LAYERS[layer][0];
                for (int i = 0; i < count; i++) {
                    feather(wing, i / (count - 1.0), LAYERS[layer][1], LAYERS[layer][2],
                            layer * 0.014 + i * 0.0005, COLORS[layer]);
                }
            }
        }
    }

    // one pointed feather hanging from the curved top bone, t goes from the back (0) to the tip (1)
    private static void feather(Wing wing, double t, double size, double width, double depth, int color) {
        double r = 1 - t;
        double x = r * r * 0.05 + 2 * r * t * 0.55 + t * t * 1.75;
        double y = r * r * 0.08 + 2 * r * t * 0.85 + t * t * 0.70;
        double angle = Math.toRadians(4 + 84 * Math.pow(t, 1.4));
        double length = (0.78 + 0.22 * Math.sin(t * Math.PI) - 0.38 * t * t) * size;
        double dx = Math.sin(angle), dy = -Math.cos(angle);
        double px = -dy * width / 2, py = dx * width / 2;
        double mx = x + dx * length * 0.72, my = y + dy * length * 0.72;
        double[] a = {x + px, y + py}, b = {mx + px, my + py}, tip = {x + dx * length, y + dy * length};
        double[] c = {mx - px, my - py}, d = {x - px, y - py};

        wing.quad(a, b, c, d, depth, color);
        wing.quad(b, tip, tip, c, depth, color);
        for (double lift : new double[] {0.002, -0.002}) { // white outline, seen from both sides
            wing.edge(a, b, depth + lift);
            wing.edge(b, tip, depth + lift);
            wing.edge(tip, c, depth + lift);
        }
    }

    private record Wing(PoseStack.Pose matrix, VertexConsumer out, double x, double y, double z,
            double yaw, int side, double flap, double behind) {
        void vertex(double[] point, double depth, int color) {
            double sideways = side * (0.06 + point[0] * Math.cos(flap));
            double back = behind + point[0] * Math.sin(flap) + depth;
            double px = x - Math.cos(yaw) * sideways + Math.sin(yaw) * back;
            double pz = z - Math.sin(yaw) * sideways - Math.cos(yaw) * back;
            out.addVertex(matrix, (float) px, (float) (y + point[1]), (float) pz).setColor(color);
        }

        void quad(double[] a, double[] b, double[] c, double[] d, double depth, int color) {
            vertex(a, depth, color);
            vertex(b, depth, color);
            vertex(c, depth, color);
            vertex(d, depth, color);
        }

        void edge(double[] from, double[] to, double depth) {
            double dx = to[0] - from[0], dy = to[1] - from[1];
            double long_ = Math.max(1.0E-4, Math.sqrt(dx * dx + dy * dy));
            double[] side1 = {from[0] - dy / long_ * 0.008, from[1] + dx / long_ * 0.008};
            double[] side2 = {to[0] - dy / long_ * 0.008, to[1] + dx / long_ * 0.008};
            quad(from, to, side2, side1, depth, EDGE);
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
