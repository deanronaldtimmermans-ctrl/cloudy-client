package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

// big effects around your own player, only you can see them
final class Effects3D {
    private static final String[] NAMES = {"Black Hole", "Tornado", "Orbit Orbs", "Energy Rings", "Galaxy"};

    // one effect's settings plus where to draw
    private record Fx(PoseStack.Pose matrix, VertexConsumer out, String name, double size, double time,
            float opacity) {
        int color(int fallback) {
            int picked = Opt.colorIndex(name) == 0 ? fallback
                    : (fallback & 0xFF000000) | (Opt.color(name, fallback) & 0xFFFFFF);
            return Opt.fade(picked, opacity);
        }

        void point(double x, double y, double z, int color) {
            out.addVertex(matrix, (float) x, (float) y, (float) z).setColor(color);
        }

        void quad(double[] a, double[] b, double[] c, double[] d, int near, int far) {
            point(a[0], a[1], a[2], near);
            point(b[0], b[1], b[2], near);
            point(c[0], c[1], c[2], far);
            point(d[0], d[1], d[2], far);
        }

        // small diamond made of two crossed squares
        void spark(double x, double y, double z, double r, int color) {
            quad(new double[] {x - r, y, z}, new double[] {x, y + r, z}, new double[] {x + r, y, z},
                    new double[] {x, y - r, z}, color, color);
            quad(new double[] {x, y, z - r}, new double[] {x, y + r, z}, new double[] {x, y, z + r},
                    new double[] {x, y - r, z}, color, color);
            quad(new double[] {x - r, y, z}, new double[] {x, y, z - r}, new double[] {x + r, y, z},
                    new double[] {x, y, z + r}, color, color);
        }
    }

    static void render(LevelRenderContext context, LocalPlayer p) {
        boolean any = false;
        for (String name : NAMES) any |= Settings.on(name);
        if (!any) return;

        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 feet = p.getPosition(partial).subtract(context.levelState().cameraRenderState.pos);
        double yaw = Math.toRadians(p.getViewYRot(partial));
        double seconds = (System.currentTimeMillis() % 3_600_000L) / 1000.0;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            for (String name : NAMES) {
                if (!Settings.on(name)) continue;
                Fx fx = new Fx(matrix, out, name, Opt.factor(name, "size"),
                        seconds * Opt.factor(name, "speed"), Opt.factor(name, "opacity"));
                switch (name) {
                    case "Black Hole" -> blackHole(fx, feet, yaw);
                    case "Tornado" -> tornado(fx, feet);
                    case "Orbit Orbs" -> orbs(fx, feet);
                    case "Energy Rings" -> rings(fx, feet);
                    default -> galaxy(fx, feet);
                }
            }
        });
    }

    private static void tornado(Fx fx, Vec3 feet) {
        int layers = 22, parts = 12;
        for (int i = 0; i < layers; i++) {
            double up = i / (double) layers;
            double radius = (0.3 + up * up * 1.5 + up * 0.3) * fx.size();
            double y = feet.y + up * 2.8 * fx.size();
            double spin = fx.time() * (5 - up * 2) + i * 1.7;
            double sway = Math.sin(fx.time() * 1.3 + i * 0.35) * 0.12 * up;
            for (int j = 0; j < parts; j++) {
                double a = spin + j * 0.3, b = a + 0.3;
                // thin and faint at both ends of each streak
                int from = fx.color((int) (170 * Math.sin(Math.PI * j / parts)) << 24 | 0xC9CCE6);
                int to = fx.color((int) (170 * Math.sin(Math.PI * (j + 1) / parts)) << 24 | 0xC9CCE6);
                double ha = 0.07 * Math.sin(Math.PI * j / parts), hb = 0.07 * Math.sin(Math.PI * (j + 1) / parts);
                double[] a0 = {feet.x + sway + Math.cos(a) * radius, y - ha, feet.z + Math.sin(a) * radius};
                double[] a1 = {a0[0], y + ha + 0.01, a0[2]};
                double[] b0 = {feet.x + sway + Math.cos(b) * radius, y - hb, feet.z + Math.sin(b) * radius};
                double[] b1 = {b0[0], y + hb + 0.01, b0[2]};
                fx.point(a0[0], a0[1], a0[2], from);
                fx.point(a1[0], a1[1], a1[2], from);
                fx.point(b1[0], b1[1], b1[2], to);
                fx.point(b0[0], b0[1], b0[2], to);
            }
        }
    }

    private static void blackHole(Fx fx, Vec3 feet, double yaw) {
        double s = fx.size();
        // above and a bit behind your head
        double cx = feet.x + Math.sin(yaw) * 1.6, cz = feet.z - Math.cos(yaw) * 1.6;
        double cy = feet.y + 2.9 + Opt.get("Black Hole", "height") / 100.0;
        double core = 0.34 * s;

        // the black ball
        int black = Opt.fade(0xFF000000, fx.opacity());
        int rows = 10, sides = 16;
        for (int i = 0; i < rows; i++) {
            double a = Math.PI * i / rows - Math.PI / 2, b = Math.PI * (i + 1) / rows - Math.PI / 2;
            for (int j = 0; j < sides; j++) {
                double u = Math.PI * 2 * j / sides, v = Math.PI * 2 * (j + 1) / sides;
                fx.quad(ball(cx, cy, cz, core, a, u), ball(cx, cy, cz, core, a, v),
                        ball(cx, cy, cz, core, b, v), ball(cx, cy, cz, core, b, u), black, black);
            }
        }

        // glowing tilted disk
        int parts = 48;
        for (int j = 0; j < parts; j++) {
            double u = Math.PI * 2 * j / parts, v = Math.PI * 2 * (j + 1) / parts;
            double wave = 0.75 + 0.25 * Math.sin(u * 3 - fx.time() * 6);
            int hot = fx.color((int) (245 * wave) << 24 | 0xFFD9A0);
            int warm = fx.color((int) (200 * wave) << 24 | 0xFF7A33);
            int far = fx.color(0x008B3DFF);
            fx.quad(disk(cx, cy, cz, core * 1.25, u), disk(cx, cy, cz, core * 1.25, v),
                    disk(cx, cy, cz, core * 2.0, v), disk(cx, cy, cz, core * 2.0, u), hot, warm);
            fx.quad(disk(cx, cy, cz, core * 2.0, u), disk(cx, cy, cz, core * 2.0, v),
                    disk(cx, cy, cz, core * 3.3, v), disk(cx, cy, cz, core * 3.3, u), warm, far);
        }

        // bits falling in
        for (int i = 0; i < 40; i++) {
            double fall = ((i * 0.137 + fx.time() * 0.25) % 1.0);
            double radius = core * (4.2 - fall * 3.0);
            double angle = i * 2.4 + fall * fall * 9;
            double[] at = disk(cx, cy, cz, radius, angle);
            fx.spark(at[0], at[1] + Math.sin(i) * 0.12 * (1 - fall), at[2], 0.025 * s,
                    fx.color((int) (255 * fall) << 24 | 0xE7C6FF));
        }
    }

    private static double[] ball(double x, double y, double z, double r, double up, double around) {
        return new double[] {x + r * Math.cos(up) * Math.cos(around), y + r * Math.sin(up),
            z + r * Math.cos(up) * Math.sin(around)};
    }

    private static double[] disk(double x, double y, double z, double r, double angle) {
        return new double[] {x + Math.cos(angle) * r, y + Math.cos(angle) * r * 0.3, z + Math.sin(angle) * r};
    }

    private static void orbs(Fx fx, Vec3 feet) {
        int count = 5;
        for (int i = 0; i < count; i++) {
            for (int trail = 0; trail < 12; trail++) {
                double angle = fx.time() * 1.8 + i * Math.PI * 2 / count - trail * 0.09;
                double y = feet.y + 1.0 + Math.sin(angle * 2 + i) * 0.45;
                double radius = 1.0 * fx.size();
                int alpha = trail == 0 ? 255 : 170 - trail * 14;
                fx.spark(feet.x + Math.cos(angle) * radius, y, feet.z + Math.sin(angle) * radius,
                        (0.09 - trail * 0.0065) * fx.size(), fx.color(alpha << 24 | (trail == 0 ? 0xF4E6FF : 0xA855F7)));
            }
        }
    }

    private static void rings(Fx fx, Vec3 feet) {
        int parts = 40;
        for (int i = 0; i < 3; i++) {
            double y = feet.y + 1.0 + Math.sin(fx.time() * 2 + i * 2.1) * 0.95;
            double radius = 0.8 * fx.size();
            int bright = fx.color(0xE04DE1FF), faint = fx.color(0x004DE1FF);
            for (int j = 0; j < parts; j++) {
                double u = Math.PI * 2 * j / parts, v = Math.PI * 2 * (j + 1) / parts;
                double[] a = {feet.x + Math.cos(u) * radius, y, feet.z + Math.sin(u) * radius};
                double[] b = {feet.x + Math.cos(v) * radius, y, feet.z + Math.sin(v) * radius};
                fx.quad(a, b, new double[] {b[0], y + 0.14, b[2]}, new double[] {a[0], y + 0.14, a[2]}, bright, faint);
            }
        }
    }

    private static void galaxy(Fx fx, Vec3 feet) {
        for (int arm = 0; arm < 3; arm++) {
            for (int i = 0; i < 46; i++) {
                double out = i / 46.0;
                double angle = arm * Math.PI * 2 / 3 + out * 4.2 - fx.time() * 0.9;
                double radius = (0.25 + out * 1.9) * fx.size() + Math.sin(i * 7.3 + arm) * 0.07;
                int alpha = (int) (250 * (1 - out * 0.8));
                fx.spark(feet.x + Math.cos(angle) * radius, feet.y + 0.06 + Math.sin(i * 3.1 + fx.time()) * 0.03,
                        feet.z + Math.sin(angle) * radius, (0.055 - out * 0.03) * fx.size(),
                        fx.color(alpha << 24 | (i % 7 == 0 ? 0xFFFFFF : out < 0.45 ? 0xE0A6FF : 0x6D8CFF)));
            }
        }
    }
}
