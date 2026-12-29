package net.cloudysmp.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;

// wings, hat and halo made of small particles that only you can see
public final class Cosmetics {
    private static int ticks;

    // one wing: {out from the back, up}
    private static final double[][] WING = {
        {0.15, 0.15}, {0.3, 0.35}, {0.45, 0.5}, {0.65, 0.62}, {0.85, 0.68}, {1.05, 0.68},
        {1.0, 0.48}, {0.9, 0.3}, {0.75, 0.28}, {0.7, 0.08}, {0.52, 0.08}, {0.45, -0.14},
        {0.28, -0.1}, {0.15, -0.05}, {0.4, 0.2}, {0.6, 0.36}, {0.8, 0.5}
    };

    public static void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null || ++ticks < 0) return;
        if (mc.options.getCameraType().isFirstPerson() || mc.player.isInvisible()) return;
        var p = mc.player;
        double top = p.getY() + p.getBbHeight();
        if (Settings.on("Halo")) ring(mc.level, p.getX(), top + 0.35, p.getZ(), 0.33, 18, 0xFFE45C);
        if (Settings.on("China Hat")) {
            ring(mc.level, p.getX(), top - 0.02, p.getZ(), 0.65, 26, 0xA46BFF);
            ring(mc.level, p.getX(), top + 0.09, p.getZ(), 0.44, 18, 0xB57BFF);
            ring(mc.level, p.getX(), top + 0.2, p.getZ(), 0.22, 10, 0xD0A8FF);
            dot(mc.level, p.getX(), top + 0.3, p.getZ(), 0xFFFFFF);
        }
        if (Settings.on("Wings")) {
            double yaw = Math.toRadians(p.yBodyRot);
            double fx = -Math.sin(yaw), fz = Math.cos(yaw);
            double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
            double flap = 0.3 + 0.18 * Math.sin(ticks / 5.0);
            for (int side = -1; side <= 1; side += 2) {
                for (double[] point : WING) {
                    double out = point[0] * 1.3 * side;
                    double back = 0.25 + point[0] * flap;
                    dot(mc.level, p.getX() + rx * out - fx * back, p.getY() + p.getBbHeight() * 0.65 + point[1] * 1.3,
                            p.getZ() + rz * out - fz * back, point[0] > 0.7 ? 0x4DB8FF : 0xFFFFFF);
                }
            }
        }
    }

    private static void ring(ClientLevel level, double x, double y, double z, double radius, int count, int color) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2 * i / count;
            dot(level, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, color);
        }
    }

    private static void dot(ClientLevel level, double x, double y, double z, int color) {
        // "always visible" also shows with particles set to Minimal
        level.addAlwaysVisibleParticle(new DustParticleOptions(color, 0.7F), true, x, y, z, 0.0, 0.0, 0.0);
    }
}
