package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

// a pink ribbon of light that follows behind you
final class Trail {
    private record Point(Vec3 at, double height, long time) {}

    private static final ArrayDeque<Point> POINTS = new ArrayDeque<>();
    private static Object world;

    static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(Trail::render);
    }

    private static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || !Settings.on("Pink Trail") || mc.level != world) {
            POINTS.clear();
            world = mc.level;
            return;
        }
        long now = System.currentTimeMillis();
        long life = (long) (900 / Math.max(0.2, Opt.factor("Pink Trail", "speed")));
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 here = p.getPosition(partial);
        Point last = POINTS.peekLast();
        double moved = last == null ? 1 : distance(last.at(), here);
        if (moved > 8) POINTS.clear(); // teleported
        if (moved > 0.08) POINTS.addLast(new Point(here, p.isFallFlying() ? 0.5 : 1.3, now));
        while (!POINTS.isEmpty() && now - POINTS.peekFirst().time() > life) POINTS.removeFirst();
        if (POINTS.size() < 2) return;

        Vec3 camera = context.levelState().cameraRenderState.pos;
        boolean first = mc.options.getCameraType().isFirstPerson();
        double size = Opt.factor("Pink Trail", "size");
        float opacity = Opt.factor("Pink Trail", "opacity");
        int rgb = Opt.color("Pink Trail", 0xFFFF4FB8) & 0xFFFFFF;
        List<Point> points = new ArrayList<>(POINTS);
        points.add(new Point(here, points.get(points.size() - 1).height(), now));

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            for (int i = 1; i < points.size(); i++) {
                Point a = points.get(i - 1), b = points.get(i);
                // in first person, keep the part right at your eyes clear
                if (first && distance(b.at(), here) < 1.2) continue;
                double ka = Math.max(0, 1 - (now - a.time()) / (double) life);
                double kb = Math.max(0, 1 - (now - b.time()) / (double) life);
                Vec3 va = a.at().subtract(camera), vb = b.at().subtract(camera);
                // a soft wide ribbon with a bright thin line through the middle
                band(matrix, out, va, vb, a.height(), b.height(), ka, kb, size, rgb, (int) (170 * opacity));
                band(matrix, out, va, vb, a.height(), b.height(), ka, kb, size * 0.18, 0xFFD6EE,
                        (int) (230 * opacity));
            }
        });
    }

    private static double distance(Vec3 a, Vec3 b) {
        double x = a.x - b.x, y = a.y - b.y, z = a.z - b.z;
        return Math.sqrt(x * x + y * y + z * z);
    }

    // two halves that are solid in the middle and fade out to the top and bottom, seen from both sides
    private static void band(PoseStack.Pose matrix, VertexConsumer out, Vec3 a, Vec3 b, double heightA,
            double heightB, double ka, double kb, double size, int rgb, int alpha) {
        double midA = heightA * 0.62, midB = heightB * 0.62;
        double halfA = heightA * 0.5 * size * ka, halfB = heightB * 0.5 * size * kb;
        int ca = (int) (alpha * ka) << 24 | rgb, cb = (int) (alpha * kb) << 24 | rgb;
        for (int side = -1; side <= 1; side += 2) {
            point(matrix, out, a, midA, ca);
            point(matrix, out, b, midB, cb);
            point(matrix, out, b, midB + side * halfB, rgb);
            point(matrix, out, a, midA + side * halfA, rgb);
            point(matrix, out, a, midA + side * halfA, rgb);
            point(matrix, out, b, midB + side * halfB, rgb);
            point(matrix, out, b, midB, cb);
            point(matrix, out, a, midA, ca);
        }
    }

    private static void point(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, double up, int color) {
        out.addVertex(matrix, (float) at.x, (float) (at.y + up), (float) at.z).setColor(color);
    }
}
