package net.cloudysmp.client;

// shrinks you (and what you wear) towards your feet
public final class Mini {
    private static double x, y, z, factor = 1;

    public static float factor() {
        return Settings.on("Minion Mode") ? Opt.factor("Minion Mode", "size") : 1.0F;
    }

    static void anchor(double feetX, double feetY, double feetZ) {
        x = feetX;
        y = feetY;
        z = feetZ;
        factor = factor();
    }

    static float x(double value) {
        return (float) (x + (value - x) * factor);
    }

    static float y(double value) {
        return (float) (y + (value - y) * factor);
    }

    static float z(double value) {
        return (float) (z + (value - z) * factor);
    }
}
