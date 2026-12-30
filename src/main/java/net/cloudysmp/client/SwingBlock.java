package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// the streak when you swing, and your own block outline
final class SwingBlock {
    static final String[] STYLES = {"Slash", "Cross", "Claw", "Circle"};
    private static final long LENGTH = 260;

    private static long started;
    private static boolean wasDown;
    private static boolean flip;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean down = mc.player != null && mc.gui.screen() == null && mc.options.keyAttack.isDown();
            long now = System.currentTimeMillis();
            // every click, and again now and then while mining
            if (down && (!wasDown || now - started > 320)) {
                started = now;
                flip = !flip;
            }
            wasDown = down;
        });
    }

    // where the streak floats: just in front of your eyes
    private record View(PoseStack.Pose matrix, VertexConsumer out, Vec3 eye, double yaw, double pitch) {
        void point(double right, double up, int color) {
            double front = 0.6;
            double x = eye.x - Math.sin(yaw) * Math.cos(pitch) * front - Math.cos(yaw) * right
                    - Math.sin(yaw) * Math.sin(pitch) * up;
            double y = eye.y - Math.sin(pitch) * front + Math.cos(pitch) * up;
            double z = eye.z + Math.cos(yaw) * Math.cos(pitch) * front - Math.sin(yaw) * right
                    + Math.cos(yaw) * Math.sin(pitch) * up;
            out.addVertex(matrix, (float) x, (float) y, (float) z).setColor(color);
        }
    }

    static void swing(LevelRenderContext context) {
        if (!Settings.on("Swing Effect")) return;
        long age = System.currentTimeMillis() - started;
        if (age > LENGTH) return;
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 at = p.getPosition(partial).subtract(context.levelState().cameraRenderState.pos);
        Vec3 eye = new Vec3(at.x, at.y + (p.getEyeY() - p.getY()), at.z);
        double yaw = Math.toRadians(p.getViewYRot(partial));
        double pitch = Math.toRadians(p.getViewXRot(partial));

        double progress = age / (double) LENGTH;
        int style = Opt.get("Swing Effect", "style");
        double size = Opt.factor("Swing Effect", "size");
        double thick = 0.022 * Opt.factor("Swing Effect", "thick");
        double fade = Opt.factor("Swing Effect", "opacity") * (progress < 0.6 ? 1 : (1 - progress) / 0.4);
        int rgb = Opt.color("Swing Effect", 0xFFFF2D2D) & 0xFFFFFF;
        double side = flip ? 1 : -1;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            View view = new View(matrix, out, eye, yaw, pitch);
            if (style == 3) {
                streak(view, rgb, fade, progress, size, thick, side, 0, true);
            } else if (style == 2) {
                for (int claw = -1; claw <= 1; claw++) {
                    streak(view, rgb, fade, progress, size, thick * 0.6, side, claw * 0.07, false);
                }
            } else {
                streak(view, rgb, fade, progress, size, thick, side, 0, false);
                if (style == 1) streak(view, rgb, fade, progress, size, thick, -side, 0, false);
            }
        });
    }

    private static double[] path(double t, double size, double side, double shift, boolean circle) {
        if (circle) {
            double angle = Math.PI * 0.5 + side * t * Math.PI * 2;
            return new double[] {Math.cos(angle) * 0.17 * size, Math.sin(angle) * 0.17 * size};
        }
        double right = side * (0.34 - 0.68 * t) * size;
        double up = (0.17 - 0.34 * t + 0.11 * Math.sin(Math.PI * t)) * size + shift;
        return new double[] {right, up};
    }

    // a tapered ribbon that chases its own tip
    private static void streak(View view, int rgb, double fade, double progress, double size, double thick,
            double side, double shift, boolean circle) {
        double head = Math.min(1.0, progress * 1.7);
        double tail = Math.max(0.0, progress * 1.7 - 0.7);
        int parts = 24;
        for (int i = 0; i < parts; i++) {
            double k = i / (double) parts, m = (i + 1) / (double) parts;
            double[] a = path(tail + (head - tail) * k, size, side, shift, circle);
            double[] b = path(tail + (head - tail) * m, size, side, shift, circle);
            double wa = thick * Math.sin(Math.PI * Math.min(0.95, k)) * size;
            double wb = thick * Math.sin(Math.PI * Math.min(0.95, m)) * size;
            double length = Math.max(1.0E-5, Math.hypot(b[0] - a[0], b[1] - a[1]));
            double nx = -(b[1] - a[1]) / length, ny = (b[0] - a[0]) / length;
            int color = (int) (235 * fade * (0.35 + 0.65 * m)) << 24 | rgb;
            view.point(a[0] + nx * wa, a[1] + ny * wa, color);
            view.point(b[0] + nx * wb, b[1] + ny * wb, color);
            view.point(b[0] - nx * wb, b[1] - ny * wb, color);
            view.point(a[0] - nx * wa, a[1] - ny * wa, color);
        }
    }

    // returns false to hide the normal outline
    static boolean outline(LevelRenderContext context, BlockOutlineRenderState state) {
        if (!Settings.on("Block Outline") || state.shape().isEmpty()) return true;
        AABB shape = state.shape().bounds();
        BlockPos pos = state.pos();
        Vec3 camera = context.levelState().cameraRenderState.pos;
        double grow = 0.003;
        double x0 = pos.getX() + shape.minX - camera.x - grow, x1 = pos.getX() + shape.maxX - camera.x + grow;
        double y0 = pos.getY() + shape.minY - camera.y - grow, y1 = pos.getY() + shape.maxY - camera.y + grow;
        double z0 = pos.getZ() + shape.minZ - camera.z - grow, z1 = pos.getZ() + shape.maxZ - camera.z + grow;
        double r = 0.004 * Opt.get("Block Outline", "thick");
        int rgb = Opt.color("Block Outline", Theme.light()) & 0xFFFFFF;
        int line = (int) (255 * Opt.factor("Block Outline", "opacity")) << 24 | rgb;
        int fill = (int) (255 * Opt.factor("Block Outline", "fill")) << 24 | rgb;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            if ((fill >>> 24) > 0) box(matrix, out, x0, y0, z0, x1, y1, z1, fill);
            for (double y : new double[] {y0, y1}) {
                for (double z : new double[] {z0, z1}) box(matrix, out, x0 - r, y - r, z - r, x1 + r, y + r, z + r, line);
            }
            for (double x : new double[] {x0, x1}) {
                for (double z : new double[] {z0, z1}) box(matrix, out, x - r, y0 + r, z - r, x + r, y1 - r, z + r, line);
                for (double y : new double[] {y0, y1}) box(matrix, out, x - r, y - r, z0 + r, x + r, y + r, z1 - r, line);
            }
        });
        return false;
    }

    private static void box(PoseStack.Pose matrix, VertexConsumer out, double x0, double y0, double z0,
            double x1, double y1, double z1, int color) {
        double[][] corners = {{x0, y0, z0}, {x1, y0, z0}, {x1, y1, z0}, {x0, y1, z0},
            {x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}};
        int[][] faces = {{0, 1, 2, 3}, {5, 4, 7, 6}, {4, 0, 3, 7}, {1, 5, 6, 2}, {3, 2, 6, 7}, {4, 5, 1, 0}};
        for (int[] face : faces) {
            for (int index : face) {
                double[] c = corners[index];
                out.addVertex(matrix, (float) c[0], (float) c[1], (float) c[2]).setColor(color);
            }
        }
    }
}
