package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

// solid wings, hat and halo drawn on your own player, only you can see them
public final class Cosmetics {
    // feather layers, long ones first: {count, length, width}
    private static final double[][] LAYERS = {{11, 1.0, 0.25}, {9, 0.62, 0.25}, {8, 0.34, 0.23}};
    // color at the root and at the tip of each layer
    private static final int[][] COLORS = {{0xF5B48AEE, 0xF5D2B6F8}, {0xFAD3BCF9, 0xFAE9DCFF}, {0xFFEFE6FF, 0xFFFFFFFF}};
    private static final int EDGE = 0xFFFFFFFF;

    public static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        boolean wings = Settings.on("Wings"), hat = Settings.on("China Hat"), halo = Settings.on("Halo");
        boolean horns = Settings.on("Demon Horns");
        if (p != null) {
            Sky.render(context);
            SkyLyrics.render(context, p);
            KillFx.render(context);
            JumpCircle.render(context);
            SwingBlock.swing(context);
        }
        if (p == null || p.isInvisible() || p.isSpectator()) return;
        Effects3D.render(context, p);
        boolean cape = Settings.on("Cape"), cloak = Settings.on("Cloak");
        if (!(wings || hat || halo || horns || cape || cloak)) return;
        boolean swimming = p.isSwimming(), flying = p.isFallFlying() || swimming; // body lies flat
        if (mc.options.getCameraType().isFirstPerson() || p.isSleeping()) return;
        if (flying && !wings) return;

        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        Vec3 feet = p.getPosition(partial).subtract(camera);
        double bodyYaw = Math.toRadians(Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
        double headYaw = Math.toRadians(p.getViewYRot(partial));
        double pitch = Math.toRadians(p.getViewXRot(partial));
        boolean sneaking = p.isShiftKeyDown();
        double speed = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo) * 20;
        double time = System.currentTimeMillis() / 1000.0;
        double wingSize = Opt.factor("Wings", "size"), wingUp = Opt.get("Wings", "height") / 100.0;
        double flapTime = time * Opt.factor("Wings", "speed");
        Style wingStyle = Style.of("Wings"), hatStyle = Style.of("China Hat"), haloStyle = Style.of("Halo");
        Style hornStyle = Style.of("Demon Horns");

        Mini.anchor(feet.x, feet.y, feet.z);
        // gliding lays your body flat (and head down when you dive), the wings turn with it
        double tilt = flying ? Math.PI / 2 + pitch : 0;

        PoseStack pose = context.poseStack();
        PoseStack.Pose matrix = null; // the corners are collected first and drawn by Solid
        VertexConsumer out = null;
        if (flying) {
            // a swimming body is drawn about a block lower than a gliding one
            Vec3 base = swimming ? feet.add(new Vec3(0, -0.7, 0)) : feet;
            wings(matrix, out, base, bodyYaw, false, flapTime, wingSize, wingUp, wingStyle, tilt);
        } else {
            if (cloak) Capes.cloak(matrix, out, feet, bodyYaw, sneaking, speed, time);
            else if (cape) Capes.cape(matrix, out, feet, bodyYaw, sneaking, speed, time);
            if (wings) wings(matrix, out, feet, bodyYaw, sneaking, flapTime, wingSize, wingUp, wingStyle, 0);
            double neck = sneaking ? 1.17 : 1.41;
            Head head = new Head(feet.x, feet.y + neck, feet.z, headYaw, pitch);
            if (hat) hat(matrix, out, head, hatStyle);
            if (horns) horns(matrix, out, head, hornStyle);
            if (halo) halo(matrix, out, head, (hat ? 0.95 : 0.66) + Math.sin(time * 2) * 0.02, haloStyle);
        }
        Solid.submit(context);
    }

    private static void wings(PoseStack.Pose matrix, VertexConsumer out, Vec3 feet, double yaw,
            boolean sneaking, double time, double size, double up, Style style, double tilt) {
        double flap = 0.28 + 0.16 * Math.sin(time * 2.6);
        for (int side = -1; side <= 1; side += 2) {
            Wing wing = new Wing(matrix, out, feet.x, feet.y + (sneaking ? 0.95 : 1.15) + up, feet.z,
                    yaw, side, flap, sneaking ? 0.3 : 0.16, size, style, feet.y, tilt);
            int shape = Opt.get("Wings", "style");
            if (shape != 0) {
                WingStyles.draw(wing, shape, time);
                continue;
            }
            for (int layer = 0; layer < LAYERS.length; layer++) {
                int count = (int) LAYERS[layer][0];
                for (int i = 0; i < count; i++) {
                    feather(wing, i / (count - 1.0), LAYERS[layer][1], LAYERS[layer][2],
                            layer * 0.014 + i * 0.0006, COLORS[layer]);
                }
            }
            bone(wing);
        }
    }

    // a point on the curved top bone, t goes from the back (0) to the tip (1)
    private static double[] curve(double t) {
        double r = 1 - t;
        return new double[] {r * r * 0.05 + 2 * r * t * 0.55 + t * t * 1.75,
            r * r * 0.08 + 2 * r * t * 0.85 + t * t * 0.70};
    }

    // one smooth feather with a rounded point, hanging from the bone
    private static void feather(Wing wing, double t, double size, double width, double depth, int[] color) {
        double[] root = curve(t);
        double angle = Math.toRadians(4 + 84 * Math.pow(t, 1.4));
        double length = (0.78 + 0.22 * Math.sin(t * Math.PI) - 0.38 * t * t) * size;
        double dx = Math.sin(angle), dy = -Math.cos(angle);
        double px = -dy * width / 2, py = dx * width / 2;
        double[] a = along(root, dx, dy, 0, px * 0.6, py * 0.6), b = along(root, dx, dy, length * 0.6, px, py);
        double[] c = along(root, dx, dy, length * 0.6, -px, -py), d = along(root, dx, dy, 0, -px * 0.6, -py * 0.6);
        double[] e = along(root, dx, dy, length * 0.9, px * 0.6, py * 0.6), f = along(root, dx, dy, length * 0.9, -px * 0.6, -py * 0.6);
        double[] tip = along(root, dx, dy, length, 0, 0);
        int middle = blend(color[0], color[1], 0.6);
        wing.quad(a, b, c, d, depth, color[0], middle, middle, color[0]);
        wing.quad(b, e, f, c, depth, middle, color[1], color[1], middle);
        wing.quad(e, tip, tip, f, depth, color[1], color[1], color[1], color[1]);
    }

    private static double[] along(double[] from, double dx, double dy, double far, double px, double py) {
        return new double[] {from[0] + dx * far + px, from[1] + dy * far + py};
    }

    private static int blend(int a, int b, double t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = (a >>> shift) & 255, to = (b >>> shift) & 255;
            out |= (int) Math.round(from + (to - from) * t) << shift;
        }
        return out;
    }

    // smooth white arm along the top, thick at the back and thin at the tip
    private static void bone(Wing wing) {
        int parts = 18;
        for (int i = 0; i < parts; i++) {
            double t = i / (double) parts, u = (i + 1) / (double) parts;
            double[] from = curve(t), to = curve(u);
            double thickFrom = 0.05 * (1 - t) + 0.01, thickTo = 0.05 * (1 - u) + 0.01;
            for (double depth : new double[] {-0.006, 0.05}) {
                wing.quad(new double[] {from[0], from[1] + thickFrom}, new double[] {to[0], to[1] + thickTo},
                        new double[] {to[0], to[1] - thickTo}, new double[] {from[0], from[1] - thickFrom},
                        depth, EDGE, EDGE, EDGE, EDGE);
            }
        }
    }

    record Wing(PoseStack.Pose matrix, VertexConsumer out, double x, double y, double z,
            double yaw, int side, double flap, double behind, double size, Style style, double floor, double tilt) {
        void vertex(double[] point, double depth, int color) {
            double sideways = side * (0.06 + point[0] * size * Math.cos(flap));
            double back = behind + point[0] * size * Math.sin(flap) + depth;
            double high = y - floor + point[1] * size;
            double turned = back * Math.cos(tilt) - high * Math.sin(tilt);
            double raised = back * Math.sin(tilt) + high * Math.cos(tilt);
            double px = x - Math.cos(yaw) * sideways + Math.sin(yaw) * turned;
            double pz = z - Math.sin(yaw) * sideways - Math.cos(yaw) * turned;
            Solid.add(Mini.x(px), Mini.y(floor + raised), Mini.z(pz), style.apply(color));
        }

        void quad(double[] a, double[] b, double[] c, double[] d, double depth, int ca, int cb, int cc, int cd) {
            vertex(a, depth, ca);
            vertex(b, depth, cb);
            vertex(c, depth, cc);
            vertex(d, depth, cd);
        }
    }

    // turns a point measured from the neck the same way the head turns
    private record Head(double x, double y, double z, double yaw, double pitch) {
        void vertex(PoseStack.Pose matrix, VertexConsumer out, double right, double up, double front, int color) {
            double u = up * Math.cos(pitch) - front * Math.sin(pitch);
            double f = front * Math.cos(pitch) + up * Math.sin(pitch);
            double px = x - Math.cos(yaw) * right - Math.sin(yaw) * f;
            double pz = z - Math.sin(yaw) * right + Math.cos(yaw) * f;
            Solid.add(Mini.x(px), Mini.y(y + u), Mini.z(pz), color);
        }
    }

    // color and opacity picked for one cosmetic, white edges stay white
    private record Style(String name, float opacity, double size, double up) {
        static Style of(String name) {
            return new Style(name, Opt.factor(name, "opacity"), Opt.factor(name, "size"),
                    Opt.get(name, "height") / 100.0);
        }

        int apply(int color) {
            int picked = Opt.colorIndex(name) == 0 || color == EDGE ? color
                    : (color & 0xFF000000) | (Opt.color(name, color) & 0xFFFFFF);
            return Opt.fade(picked, opacity);
        }
    }

    private static void hat(PoseStack.Pose matrix, VertexConsumer out, Head head, Style style) {
        int sides = 40;
        double s = style.size(), base = 0.44 + style.up(), top = base + 0.30 * s;
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides, b = Math.PI * 2 * (i + 1) / sides;
            int shade = style.apply(i % 2 == 0 ? 0xE08A2BD9 : 0xE09C3BEA);
            head.vertex(matrix, out, Math.cos(a) * 0.55 * s, base, Math.sin(a) * 0.55 * s, shade);
            head.vertex(matrix, out, Math.cos(b) * 0.55 * s, base, Math.sin(b) * 0.55 * s, shade);
            head.vertex(matrix, out, 0, top, 0, style.apply(0xF0D9B3FF));
            head.vertex(matrix, out, 0, top, 0, style.apply(0xF0D9B3FF));
        }
        ring(matrix, out, head, base + 0.002, 0.53 * s, 0.57 * s, style.apply(0xFFE8D0FF));
    }

    private static void halo(PoseStack.Pose matrix, VertexConsumer out, Head head, double up, Style style) {
        double s = style.size(), y = up + style.up();
        ring(matrix, out, head, y, 0.22 * s, 0.31 * s, style.apply(0xFFFFE45C));
        ring(matrix, out, head, y + 0.03, 0.23 * s, 0.30 * s, style.apply(0xFFFFF3A8));
    }

    // two curved horns that get thinner towards the tip
    private static void horns(PoseStack.Pose matrix, VertexConsumer out, Head head, Style style) {
        double s = style.size(), base = 0.43 + style.up();
        int parts = 8;
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < parts; i++) {
                double[] a = horn(side, i / (double) parts, s, base), b = horn(side, (i + 1.0) / parts, s, base);
                int color = blend(0xFF2A0508, 0xFFE0182D, i / (parts - 1.0));
                double[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
                for (int face = 0; face < 4; face++) {
                    double[] p = corners[face], q = corners[(face + 1) % 4];
                    int shade = style.apply(face % 2 == 0 ? color : blend(color, 0xFF000000, 0.3));
                    head.vertex(matrix, out, a[0] + p[0] * a[3], a[1], a[2] + p[1] * a[3], shade);
                    head.vertex(matrix, out, a[0] + q[0] * a[3], a[1], a[2] + q[1] * a[3], shade);
                    head.vertex(matrix, out, b[0] + q[0] * b[3], b[1], b[2] + q[1] * b[3], shade);
                    head.vertex(matrix, out, b[0] + p[0] * b[3], b[1], b[2] + p[1] * b[3], shade);
                }
            }
        }
    }

    // {right, up, front, thickness} of a horn, t goes from the root to the tip
    private static double[] horn(int side, double t, double size, double base) {
        return new double[] {side * (0.14 + (0.2 * Math.sin(t * Math.PI * 0.6) - 0.03 * t) * size),
            base + 0.34 * Math.pow(t, 1.3) * size, 0.08 + (0.1 * t * t - 0.06 * t) * size,
            (0.062 * (1 - t) + 0.004) * size};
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
