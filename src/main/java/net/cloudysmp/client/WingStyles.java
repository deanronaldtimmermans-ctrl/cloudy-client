package net.cloudysmp.client;

// the other wing shapes, angel wings live in Cosmetics
final class WingStyles {
    static final String[] NAMES = {"Angel", "Demon", "Butterfly", "Crystal", "Fire"};

    static void draw(Cosmetics.Wing wing, int style, double time) {
        switch (style) {
            case 1 -> demon(wing);
            case 2 -> butterfly(wing);
            case 3 -> crystal(wing, time);
            default -> fire(wing, time);
        }
    }

    private static double[] p(double x, double y) {
        return new double[] {x, y};
    }

    private static void triangle(Cosmetics.Wing wing, double[] a, double[] b, double[] c, double depth, int ca,
            int cb, int cc) {
        wing.quad(a, b, c, c, depth, ca, cb, cc, cc);
    }

    // a thin bar from one point to another
    private static void line(Cosmetics.Wing wing, double[] a, double[] b, double wide, double depth, int color) {
        double length = Math.max(1.0E-5, Math.hypot(b[0] - a[0], b[1] - a[1]));
        double nx = -(b[1] - a[1]) / length * wide, ny = (b[0] - a[0]) / length * wide;
        wing.quad(p(a[0] + nx, a[1] + ny), p(b[0] + nx * 0.4, b[1] + ny * 0.4), p(b[0] - nx * 0.4, b[1] - ny * 0.4),
                p(a[0] - nx, a[1] - ny), depth, color, color, color, color);
    }

    // dark leathery skin stretched between finger bones
    private static void demon(Cosmetics.Wing wing) {
        double[] root = p(0, 0), elbow = p(0.65, 0.62), wrist = p(1.0, 0.75);
        double[][] tips = {p(1.95, 0.9), p(1.75, 0.02), p(1.2, -0.45), p(0.6, -0.6), p(0.08, -0.45)};
        int dark = 0xF21A0508, red = 0xF27A0F1C;
        for (int i = 0; i + 1 < tips.length; i++) {
            double[] a = tips[i], b = tips[i + 1];
            // the edge between two tips curves inward
            double[] dip = p((a[0] + b[0]) / 2 * 0.84 + wrist[0] * 0.16, (a[1] + b[1]) / 2 * 0.84 + wrist[1] * 0.16);
            triangle(wing, wrist, a, dip, 0.01, dark, red, red);
            triangle(wing, wrist, dip, b, 0.01, dark, red, red);
        }
        triangle(wing, root, elbow, wrist, 0.01, dark, dark, dark);
        triangle(wing, root, wrist, tips[4], 0.01, dark, dark, red);
        int bone = 0xFF3A0A12;
        for (double depth : new double[] {-0.004, 0.024}) {
            line(wing, root, elbow, 0.055, depth, bone);
            line(wing, elbow, wrist, 0.045, depth, bone);
            for (double[] tip : tips) {
                if (tip != tips[4]) line(wing, wrist, tip, 0.028, depth, bone);
            }
            line(wing, wrist, p(1.1, 1.02), 0.03, depth, 0xFFE8D9C0); // claw
        }
    }

    private static void butterfly(Cosmetics.Wing wing) {
        lobe(wing, 0.72, 0.38, 0.78, 0.5, 0.55, 0xF5FF8A1F, 0xF5FFD23F, 0.012);
        lobe(wing, 0.5, -0.42, 0.52, 0.36, -0.7, 0xF5C026D3, 0xF5FF6FB5, 0.02);
    }

    // one rounded wing part with a dark rim and light dots
    private static void lobe(Cosmetics.Wing wing, double cx, double cy, double longR, double shortR, double turn,
            int inner, int outer, double depth) {
        int parts = 28;
        double[] middle = p(cx, cy);
        for (int i = 0; i < parts; i++) {
            double[] a = oval(cx, cy, longR, shortR, turn, i, parts), b = oval(cx, cy, longR, shortR, turn, i + 1, parts);
            triangle(wing, middle, a, b, depth, inner, outer, outer);
            line(wing, a, b, 0.035, depth - 0.003, 0xFF14090F);
            line(wing, a, b, 0.035, depth + 0.003, 0xFF14090F);
            if (i % 4 == 0) {
                double[] dot = p(cx + (a[0] - cx) * 0.78, cy + (a[1] - cy) * 0.78);
                for (double d : new double[] {depth - 0.004, depth + 0.004}) {
                    wing.quad(p(dot[0] - 0.035, dot[1]), p(dot[0], dot[1] + 0.035), p(dot[0] + 0.035, dot[1]),
                            p(dot[0], dot[1] - 0.035), d, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF);
                }
            }
        }
    }

    private static double[] oval(double cx, double cy, double longR, double shortR, double turn, int i, int parts) {
        double a = Math.PI * 2 * i / parts;
        double x = Math.cos(a) * longR, y = Math.sin(a) * shortR;
        return p(Math.max(0.02, cx + x * Math.cos(turn) - y * Math.sin(turn)),
                cy + x * Math.sin(turn) + y * Math.cos(turn));
    }

    // floating ice blue shards
    private static void crystal(Cosmetics.Wing wing, double time) {
        for (int i = 0; i < 7; i++) {
            double angle = 0.95 - i * 0.27;
            double bob = Math.sin(time * 2.4 + i * 0.8) * 0.035;
            double near = 0.28, far = 1.65 - Math.abs(i - 1.5) * 0.14;
            double dx = Math.cos(angle), dy = Math.sin(angle);
            double[] a = p(dx * near, dy * near + bob), tip = p(dx * far, dy * far + bob);
            double mid = near + (far - near) * 0.3;
            double[] up = p(dx * mid - dy * 0.11, dy * mid + dx * 0.11 + bob);
            double[] down = p(dx * mid + dy * 0.11, dy * mid - dx * 0.11 + bob);
            double depth = i * 0.006;
            wing.quad(a, up, tip, tip, depth, 0xE05B7CFA, 0xE0BDEBFF, 0xF0FFFFFF, 0xF0FFFFFF);
            wing.quad(a, tip, down, down, depth, 0xE05B7CFA, 0xF0FFFFFF, 0xE03FB6E8, 0xE03FB6E8);
        }
    }

    // flames that flicker
    private static void fire(Cosmetics.Wing wing, double time) {
        for (int i = 0; i < 13; i++) {
            double t = i / 12.0;
            double[] root = p(0.05 + 1.55 * t, 0.75 * Math.sin(t * 2.2));
            double length = (0.95 - 0.35 * t) * (0.85 + 0.2 * Math.sin(time * 9 + i * 2.1));
            double angle = 0.15 + 1.25 * t + 0.12 * Math.sin(time * 6 + i);
            double[] tip = p(root[0] + Math.sin(angle) * length, root[1] - Math.cos(angle) * length);
            double depth = i * 0.003;
            triangle(wing, p(root[0] - 0.14, root[1]), p(root[0] + 0.14, root[1] + 0.05), tip, depth,
                    0xF0FFF2A0, 0xF0FFB020, 0x20FF2A00);
        }
    }
}
