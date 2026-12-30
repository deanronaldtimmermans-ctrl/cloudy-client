package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;

// a painted dome around the camera, drawn behind the world
final class Sky {
    static final String[] STYLES = {"Galaxy", "Sunset", "Aurora", "Purple Night", "Blood Red", "Candy"};
    // bottom, middle and top color of every style
    private static final int[][] COLORS = {
        {0x1A1040, 0x0B0824, 0x02020A}, {0xFF8A3D, 0xD9467A, 0x2B1C66}, {0x0C2A3A, 0x07162C, 0x020713},
        {0x7A3FC0, 0x2E1466, 0x0A0422}, {0xB3261E, 0x5A0A12, 0x160106}, {0xFFC2E2, 0xA9C8FF, 0x6D7CFF}
    };
    private static final double[][] STARS = new double[420][4];

    static {
        java.util.Random random = new java.util.Random(7);
        for (double[] star : STARS) {
            star[0] = random.nextDouble() * Math.PI * 2;
            star[1] = Math.asin(random.nextDouble());
            star[2] = 0.0008 + random.nextDouble() * random.nextDouble() * 0.0022;
            star[3] = random.nextDouble() * 6;
        }
    }

    // a point on the dome, around and up are angles
    private record Dome(PoseStack.Pose matrix, VertexConsumer out, double radius) {
        void point(double around, double up, int color) {
            out.addVertex(matrix, (float) (Math.cos(up) * Math.cos(around) * radius),
                    (float) (Math.sin(up) * radius), (float) (Math.cos(up) * Math.sin(around) * radius))
                    .setColor(color);
        }

        // both windings, so it shows from the inside
        void patch(double a, double b, double low, double high, int lowA, int lowB, int highA, int highB) {
            point(a, low, lowA);
            point(b, low, lowB);
            point(b, high, highB);
            point(a, high, highA);
            point(a, high, highA);
            point(b, high, highB);
            point(b, low, lowB);
            point(a, low, lowA);
        }
    }

    static void render(LevelRenderContext context) {
        if (!Settings.on("Custom Sky")) return;
        Minecraft mc = Minecraft.getInstance();
        int style = Opt.get("Custom Sky", "style");
        float opacity = Opt.factor("Custom Sky", "opacity");
        float stars = Opt.factor("Custom Sky", "stars");
        // just past the farthest chunks you can see
        double radius = Math.max(96, mc.options.renderDistance().get() * 16 * 1.6);
        double time = (System.currentTimeMillis() % 3_600_000L) / 1000.0;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            paint(new Dome(matrix, out, radius), style, opacity);
            Dome near = new Dome(matrix, out, radius * 0.98);
            if (style == 2) aurora(near, opacity, time);
            if (style != 1 && style != 5) stars(near, opacity, stars, time);
            if (style == 0) milkyWay(near, opacity);
        });
    }

    private static int argb(int rgb, float alpha) {
        return Opt.fade(0xFF000000 | rgb, alpha);
    }

    private static int blend(int a, int b, double t) {
        int out = 0;
        for (int shift = 0; shift < 24; shift += 8) {
            int from = (a >> shift) & 255, to = (b >> shift) & 255;
            out |= (int) (from + (to - from) * t) << shift;
        }
        return out;
    }

    private static int shade(int style, double up) {
        int[] c = COLORS[style];
        double t = Math.max(0, up) / (Math.PI / 2);
        return t < 0.35 ? blend(c[0], c[1], t / 0.35) : blend(c[1], c[2], (t - 0.35) / 0.65);
    }

    // many thin rows with blended colors, so there are no stripes
    private static void paint(Dome dome, int style, float opacity) {
        int parts = 32, rows = 28;
        for (int row = 0; row < rows; row++) {
            double low = height(row / (double) rows), high = height((row + 1) / (double) rows);
            int below = argb(shade(style, low), opacity), above = argb(shade(style, high), opacity);
            for (int i = 0; i < parts; i++) {
                double a = Math.PI * 2 * i / parts, b = Math.PI * 2 * (i + 1) / parts;
                dome.patch(a, b, low, high, below, below, above, above);
            }
        }
    }

    // more rows close to the horizon, where you look most
    private static double height(double t) {
        double s = t * 2 - 1;
        return Math.signum(s) * Math.pow(Math.abs(s), 1.6) * Math.PI / 2;
    }

    private static void stars(Dome dome, float opacity, float amount, double time) {
        int count = Math.min(STARS.length, (int) (STARS.length * 0.3 * amount));
        for (int i = 0; i < count; i++) {
            double[] s = STARS[i];
            float twinkle = 0.75F + 0.25F * (float) Math.sin(time * 2 + s[3]);
            int color = argb(i % 9 == 0 ? 0xBFD4FF : 0xFFFFFF, opacity * twinkle);
            double wide = s[2] / Math.max(0.2, Math.cos(s[1]));
            dome.patch(s[0] - wide, s[0] + wide, s[1] - s[2], s[1] + s[2], color, color, color, color);
        }
    }

    // soft colored clouds in a tilted band
    private static void milkyWay(Dome dome, float opacity) {
        int parts = 60;
        for (int i = 0; i < parts; i++) {
            double a = Math.PI * 2 * i / parts, b = Math.PI * 2 * (i + 1) / parts;
            double ha = 0.75 + 0.45 * Math.sin(a), hb = 0.75 + 0.45 * Math.sin(b);
            double wa = 0.2 + 0.07 * Math.sin(a * 5), wb = 0.2 + 0.07 * Math.sin(b * 5);
            int ca = argb(blend(0x6A3FD0, 0x2FA7D9, 0.5 + 0.5 * Math.sin(a * 3)), opacity * 0.22F);
            int cb = argb(blend(0x6A3FD0, 0x2FA7D9, 0.5 + 0.5 * Math.sin(b * 3)), opacity * 0.22F);
            dome.patch(a, b, ha - wa, ha, argb(0x6A3FD0, 0), argb(0x6A3FD0, 0), ca, cb);
            dome.patch(a, b, ha, ha + wb, ca, cb, argb(0x6A3FD0, 0), argb(0x6A3FD0, 0));
        }
    }

    private static void aurora(Dome dome, float opacity, double time) {
        int parts = 60;
        for (int curtain = 0; curtain < 3; curtain++) {
            int rgb = curtain == 0 ? 0x3DFF9A : curtain == 1 ? 0x37D6FF : 0xA86BFF;
            for (int i = 0; i < parts; i++) {
                double a = Math.PI * 2 * i / parts, b = Math.PI * 2 * (i + 1) / parts;
                double ha = 0.3 + curtain * 0.18 + 0.09 * Math.sin(a * 4 + time * 0.4 + curtain);
                double hb = 0.3 + curtain * 0.18 + 0.09 * Math.sin(b * 4 + time * 0.4 + curtain);
                int ca = argb(rgb, opacity * (float) (0.2 + 0.16 * Math.sin(a * 7 + time + curtain * 2)));
                int cb = argb(rgb, opacity * (float) (0.2 + 0.16 * Math.sin(b * 7 + time + curtain * 2)));
                int clear = argb(rgb, 0);
                dome.patch(a, b, ha, (ha + hb) / 2 + 0.26, ca, cb, clear, clear);
            }
        }
    }
}
