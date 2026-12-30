package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.phys.Vec3;

// your own capes and cloaks, only you can see them
final class Capes {
    static final String[] STYLES = {"BlxnK", "Galaxy", "Flame", "Stripes", "My picture"};
    private static final int COLS = 20, ROWS = 32;
    // put your own cape.png here
    private static final Path PICTURE = FabricLoader.getInstance().getConfigDir().resolve("blxnk").resolve("cape.png");

    private static int[] picture;
    private static long loadedStamp, checked;

    private static final String[] LOGO = {"####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."};

    // the folder is made on start so it is easy to find
    static void makeFolder() {
        try {
            Files.createDirectories(PICTURE.getParent());
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // looks at the file every two seconds, so you can swap it while playing
    private static void load() {
        long now = System.currentTimeMillis();
        if (now - checked < 2000) return;
        checked = now;
        try {
            if (!Files.exists(PICTURE)) {
                picture = null;
                loadedStamp = 0;
                return;
            }
            long stamp = Files.getLastModifiedTime(PICTURE).toMillis();
            if (stamp == loadedStamp) return;
            loadedStamp = stamp;
            BufferedImage image = ImageIO.read(PICTURE.toFile());
            if (image == null) return;
            // a normal Minecraft cape file is twice as wide as high, use its back side
            if (image.getWidth() == image.getHeight() * 2 && image.getWidth() >= 64) {
                int s = image.getWidth() / 64;
                image = image.getSubimage(s, s, 10 * s, 16 * s);
            }
            int[] out = new int[COLS * ROWS];
            for (int y = 0; y < ROWS; y++) {
                for (int x = 0; x < COLS; x++) {
                    out[y * COLS + x] = image.getRGB(x * image.getWidth() / COLS, y * image.getHeight() / ROWS);
                }
            }
            picture = out;
        } catch (Exception e) {
            picture = null;
        }
    }

    private static int mix(int a, int b, double t) {
        int out = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            int from = (a >> shift) & 255, to = (b >> shift) & 255;
            out |= (int) (from + (to - from) * t) << shift;
        }
        return out;
    }

    private static int design(int style, int col, int row, int main, double time) {
        double down = row / (double) ROWS;
        switch (style) {
            case 1: { // galaxy
                int noise = Math.floorMod((col * 73 + row * 151) * (col + 11), 97);
                if (noise < 4) return 0xFFFFFFFF;
                return mix(mix(0x1B0B3A, main & 0xFFFFFF, 0.5 + 0.5 * Math.sin(col * 0.4 + row * 0.25)), 0x050314, down * 0.6);
            }
            case 2: { // flame, moving
                double flame = 0.55 + 0.2 * Math.sin(col * 0.9 + time * 5) + 0.12 * Math.sin(col * 2.3 - time * 7);
                if (down < flame) return mix(0x150404, 0x3A0A05, down);
                return mix(0xD9260B, 0xFFE35A, (down - flame) / Math.max(0.01, 1 - flame));
            }
            case 3:
                return ((col + row) / 4) % 2 == 0 ? main : 0xFFF2F2F7;
            case 4:
                if (picture != null) return picture[row * COLS + col];
                return (col / 4 + row / 4) % 2 == 0 ? 0xFF55555E : 0xFF2E2E36; // no picture yet
            default: { // a big B
                int lx = (col - 5) / 2, ly = (row - 8) / 2;
                if (col >= 5 && row >= 8 && ly < LOGO.length && lx < 5 && LOGO[ly].charAt(lx) == '#') return 0xFFFFFFFF;
                if (col == 0 || col == COLS - 1 || row == ROWS - 1) return 0xFFFFFFFF;
                return mix(main & 0xFFFFFF, 0x14101C, down * 0.85);
            }
        }
    }

    // a point on the cloth: across is -0.5 to 0.5, down is 0 to 1
    private record Cloth(PoseStack.Pose matrix, VertexConsumer out, Vec3 feet, double yaw, double top, double lean,
            double length, double width, double flare, double wrap, double time) {
        void vertex(double across, double down, int color) {
            double side = across * width * (1 + flare * down);
            double ripple = Math.sin(time * 3 + down * 4 + across * 3) * 0.025 * down;
            double back = 0.15 + Math.sin(lean) * length * down + ripple - wrap * across * across;
            double y = feet.y + top - Math.cos(lean) * length * down;
            double x = feet.x - Math.cos(yaw) * side + Math.sin(yaw) * back;
            double z = feet.z - Math.sin(yaw) * side - Math.cos(yaw) * back;
            out.addVertex(matrix, Mini.x(x), Mini.y(y), Mini.z(z)).setColor(color);
        }

        void cell(double a, double b, double high, double low, int color) {
            vertex(a, high, color);
            vertex(b, high, color);
            vertex(b, low, color);
            vertex(a, low, color);
        }
    }

    static void cape(PoseStack.Pose matrix, VertexConsumer out, Vec3 feet, double yaw, boolean sneaking,
            double speed, double time) {
        load();
        int style = Opt.get("Cape", "style");
        double size = Opt.factor("Cape", "size");
        float opacity = Opt.factor("Cape", "opacity");
        int main = Opt.color("Cape", 0xFF7B2FD0);
        double lean = 0.1 + Math.min(1.0, speed / 6) * 0.95 + (sneaking ? 0.4 : 0) + Math.sin(time * 1.7) * 0.02;
        Cloth cloth = new Cloth(matrix, out, feet, yaw, sneaking ? 1.2 : 1.4, lean, 0.95 * size, 0.6 * size, 0.08,
                0.05, time);
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                int color = design(style, col, row, main, time);
                if ((color >>> 24) < 8) continue;
                cloth.cell(col / (double) COLS - 0.5, (col + 1) / (double) COLS - 0.5, row / (double) ROWS,
                        (row + 1) / (double) ROWS, Opt.fade(color, opacity));
            }
        }
    }

    // long and wide, wraps around your shoulders
    static void cloak(PoseStack.Pose matrix, VertexConsumer out, Vec3 feet, double yaw, boolean sneaking,
            double speed, double time) {
        double size = Opt.factor("Cloak", "size");
        float opacity = Opt.factor("Cloak", "opacity");
        int main = Opt.color("Cloak", 0xFF241433) & 0xFFFFFF;
        double lean = 0.07 + Math.min(1.0, speed / 6) * 0.7 + (sneaking ? 0.4 : 0);
        Cloth cloth = new Cloth(matrix, out, feet, yaw, sneaking ? 1.24 : 1.45, lean, 1.3 * size, 0.72 * size, 0.45,
                0.95, time);
        int cols = 14, rows = 20;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                double fold = 0.12 + 0.12 * Math.sin(col * 1.8);
                int color = mix(mix(main, 0x000000, row / (double) rows * 0.5), 0xFFFFFF, Math.max(0, fold - 0.12));
                // trim along the sides and the bottom
                if (col == 0 || col == cols - 1 || row == rows - 1) color = 0xFFB57BFF;
                cloth.cell(col / (double) cols - 0.5, (col + 1) / (double) cols - 0.5, row / (double) rows,
                        (row + 1) / (double) rows, Opt.fade(color, opacity));
            }
        }
    }
}
