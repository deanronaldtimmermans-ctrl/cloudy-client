package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

// the song words as big floating letters in the world
final class SkyLyrics {
    // one stripe in picture pixels: 1 is the letter, 2 the bright glow, 3 the soft glow
    private record Run(int x, int y, int length, int kind) {}

    private record Picture(List<Run> runs, int width, int height) {}

    private static final Map<String, Picture> CACHE = new ConcurrentHashMap<>();
    private static final ExecutorService PAINTER = Executors.newSingleThreadExecutor(job -> {
        Thread thread = new Thread(job, "BlxnK lyrics");
        thread.setDaemon(true);
        return thread;
    });

    private static double facing = Double.NaN;
    private static boolean turning;
    private static long lastFrame;

    // letters are turned into stripes once per line, away from the game thread
    private static Picture picture(String text) {
        Picture ready = CACHE.get(text);
        if (ready != null) return ready.width() == 0 ? null : ready;
        if (CACHE.size() > 200) CACHE.clear();
        CACHE.put(text, new Picture(List.of(), 0, 0));
        PAINTER.execute(() -> CACHE.put(text, paint(text)));
        return null;
    }

    // a handwritten font that comes with Windows, or slanted letters elsewhere
    private static Font font() {
        Font hand = new Font("Segoe Print", Font.BOLD, 26);
        if (hand.getFamily().startsWith("Segoe")) return hand;
        return new Font(Font.SANS_SERIF, Font.BOLD | Font.ITALIC, 28);
    }

    private static Picture paint(String text) {
        Font font = font();
        Graphics2D measure = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        var metrics = measure.getFontMetrics(font);
        int width = metrics.stringWidth(text) + 16, height = metrics.getHeight() + 10;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setFont(font);
        g.setColor(java.awt.Color.WHITE);
        g.drawString(text, 8, metrics.getAscent() + 5);
        g.dispose();
        measure.dispose();

        boolean[][] letter = new boolean[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) letter[y][x] = (image.getRGB(x, y) >>> 24) > 100;
        }
        List<Run> runs = new ArrayList<>();
        for (int y = 0; y < height; y++) {
            int start = 0, kind = 0;
            for (int x = 0; x <= width; x++) {
                int now = x == width ? 0 : letter[y][x] ? 1 : near(letter, x, y, 2) ? 2 : near(letter, x, y, 5) ? 3 : 0;
                // short pieces, so a word can bend along the curve
                if (now == kind && x - start < 12) continue;
                if (kind != 0) runs.add(new Run(start, y, x - start, kind));
                start = x;
                kind = now;
            }
        }
        return new Picture(runs, width, height);
    }

    private static boolean near(boolean[][] letter, int x, int y, int far) {
        for (int dy = -far; dy <= far; dy++) {
            for (int dx = -far; dx <= far; dx++) {
                if (dx * dx + dy * dy > far * far) continue;
                int px = x + dx, py = y + dy;
                if (py >= 0 && py < letter.length && px >= 0 && px < letter[0].length && letter[py][px]) return true;
            }
        }
        return false;
    }

    // the words stay put, and only glide along when you look well away
    private static double direction(double yaw) {
        long now = System.currentTimeMillis();
        double seconds = Math.min(0.1, (now - lastFrame) / 1000.0);
        if (Double.isNaN(facing) || now - lastFrame > 1000) facing = yaw;
        lastFrame = now;
        double off = Math.IEEEremainder(yaw - facing, Math.PI * 2);
        if (Math.abs(off) > Math.toRadians(40)) turning = true;
        if (turning) {
            facing += off * Math.min(1.0, seconds * 4);
            if (Math.abs(off) < Math.toRadians(4)) turning = false;
        }
        return facing;
    }

    static void render(LevelRenderContext context, LocalPlayer p) {
        if (!Settings.on("Sky Lyrics")) return;
        Spotify.Now now = Spotify.now();
        if (now.current().isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Vec3 at = p.getPosition(partial).subtract(context.levelState().cameraRenderState.pos);
        double eye = at.y + (p.getEyeY() - p.getY());
        double yaw = direction(Math.toRadians(p.getViewYRot(partial)));
        double distance = Opt.get("Sky Lyrics", "distance");
        double cy = eye + Opt.get("Sky Lyrics", "height");
        // further away is drawn bigger, so it always reads the same
        double unit = distance / 14.0 * Opt.factor("Sky Lyrics", "size") * 0.05;
        float opacity = Opt.factor("Sky Lyrics", "opacity");
        int pink = Opt.color("Sky Lyrics", 0xFFFF4FB8) & 0xFFFFFF;
        double time = System.currentTimeMillis() / 1000.0;

        String[] words = now.current().toUpperCase().trim().split("\\s+");
        Picture[] pictures = new Picture[words.length];
        double[] sizes = new double[words.length];
        double total = 0;
        for (int i = 0; i < words.length; i++) {
            pictures[i] = picture(words[i]);
            if (pictures[i] == null) continue; // still being drawn, a few milliseconds
            sizes[i] = i % 3 == 1 ? 0.8 : i % 3 == 2 ? 1.12 : 1.0;
            total += (pictures[i].width() - 6) * sizes[i];
        }
        for (Picture picture : pictures) {
            if (picture == null) return;
        }
        // long lines shrink so they fit on screen
        double fit = Math.min(1.0, distance * 1.5 / Math.max(0.001, total * unit));
        double all = total * unit * fit;

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            double along = -all / 2;
            for (int i = 0; i < pictures.length; i++) {
                Picture picture = pictures[i];
                double scale = unit * fit * sizes[i];
                double wide = (picture.width() - 6) * scale;
                double middle = along + wide / 2;
                along += wide;
                // words show up one by one as they are sung
                boolean shown = !now.synced() || i <= now.progress() * 1.3 * pictures.length || now.age() > i * 450;
                if (!shown) continue;
                double curve = middle / Math.max(1.0, all / 2);
                double lift = (1 - curve * curve) * unit * fit * 14 + Math.sin(time * 1.6 + i * 1.3) * unit * 2;
                double tilt = -curve * 0.12;
                for (Run run : picture.runs()) {
                    int color = run.kind() == 1 ? Opt.fade(0xFFFFEAF7, opacity)
                            : run.kind() == 2 ? Opt.fade(0xFF000000 | pink, opacity * 0.9F)
                            : Opt.fade(0xFF000000 | pink, opacity * 0.28F);
                    double left = (run.x() - picture.width() / 2.0) * scale;
                    double right = left + run.length() * scale;
                    double top = cy + lift + (picture.height() / 2.0 - run.y()) * scale;
                    corner(matrix, out, at, yaw, distance, middle + left, top - scale + left * tilt, color);
                    corner(matrix, out, at, yaw, distance, middle + right, top - scale + right * tilt, color);
                    corner(matrix, out, at, yaw, distance, middle + right, top + right * tilt, color);
                    corner(matrix, out, at, yaw, distance, middle + left, top + left * tilt, color);
                }
            }
        });
    }

    // a point on a big circle around you, so the line curves
    private static void corner(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, double yaw, double radius,
            double along, double height, int color) {
        double angle = yaw + along / radius;
        out.addVertex(matrix, (float) (at.x - Math.sin(angle) * radius), (float) height,
                (float) (at.z + Math.cos(angle) * radius)).setColor(color);
    }
}
