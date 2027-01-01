package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/*
 * Nametags with the player's face. Only for players the game already shows a nametag for and that you
 * can really see: behind walls, sneaking and invisible players stay exactly like normal.
 */
public final class Nametags {
    private record Tag(Component name, Component below, long seen) {}

    private static final Map<Player, Tag> TAGS = new WeakHashMap<>();
    private static float yaw = Float.NaN, pitch;

    static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(Nametags::render);
    }

    public static float seenYaw(float value) {
        yaw = value;
        return value;
    }

    public static float seenPitch(float value) {
        pitch = value;
        return value;
    }

    // called while the game prepares each player; takes over the normal nametag
    public static void remember(Object entity, Object state) {
        if (!(entity instanceof Player other)) return;
        Minecraft mc = Minecraft.getInstance();
        if (!Settings.on("Player Nametags") || mc.player == null || other == mc.player) return;
        try {
            var nameField = state.getClass().getField("nameTag");
            Object name = nameField.get(state);
            if (name == null || other.isCrouching() || other.isInvisible() || !mc.player.hasLineOfSight(other)) {
                TAGS.remove(other);
                return;
            }
            var belowField = state.getClass().getField("scoreText");
            TAGS.put(other, new Tag((Component) name, (Component) belowField.get(state), System.currentTimeMillis()));
            nameField.set(state, null);
            belowField.set(state, null);
        } catch (ReflectiveOperationException | ClassCastException missing) {
            // keep the normal nametag
        }
    }

    // drawn in the world itself, so a tag stays right above its head however you move or look
    private static void render(LevelRenderContext context) {
        Minecraft mc = Minecraft.getInstance();
        if (!Settings.on("Player Nametags") || mc.player == null || TAGS.isEmpty()) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double y = Math.toRadians(Float.isNaN(yaw) ? mc.player.getViewYRot(partial) : yaw);
        double p = Math.toRadians(Float.isNaN(yaw) ? mc.player.getViewXRot(partial) : pitch);
        Vec3 camera = context.levelState().cameraRenderState.pos;
        Vec3 right = new Vec3(-Math.cos(y), 0, -Math.sin(y));
        Vec3 up = new Vec3(-Math.sin(y) * Math.sin(p), Math.cos(p), Math.cos(y) * Math.sin(p));
        Vec3 back = new Vec3(Math.sin(y) * Math.cos(p), Math.sin(p), -Math.cos(y) * Math.cos(p));
        long now = System.currentTimeMillis();
        for (var entry : TAGS.entrySet()) {
            Tag tag = entry.getValue();
            if (now - tag.seen() > 150) continue;
            Player other = entry.getKey();
            Vec3 above = other.getPosition(partial).subtract(camera);
            above = new Vec3(above.x, above.y + (other.getEyeY() - other.getY()) + 0.5, above.z);
            double far = Math.sqrt(above.x * above.x + above.y * above.y + above.z * above.z);
            // one tag pixel in blocks; far tags grow a little so you can still read them
            double px = 0.021 * Math.max(1, far / 10) * Opt.factor("Player Nametags", "size");
            card(context, other, tag, new Board(above, right.scale(px), up.scale(px), back.scale(px)));
        }
    }

    // a flat sheet above a head that always faces you; x goes right, y goes up, in tag pixels
    private record Board(Vec3 origin, Vec3 right, Vec3 up, Vec3 back) {
        Vec3 at(double x, double y, double layer) {
            return origin.add(right.scale(x)).add(up.scale(y)).add(back.scale(layer * 0.15));
        }
    }

    private static void rect(PoseStack.Pose matrix, VertexConsumer out, Board b, double x0, double y0, double x1,
            double y1, double layer, int color) {
        for (Vec3 v : new Vec3[] {b.at(x0, y0, layer), b.at(x1, y0, layer), b.at(x1, y1, layer),
            b.at(x0, y1, layer)}) {
            out.addVertex(matrix, (float) v.x, (float) v.y, (float) v.z).setColor(color);
        }
    }

    private record Word(String text, int color) {}

    // face, name | health, the line under the name (money on many servers) and a health bar
    private static void card(LevelRenderContext context, Player other, Tag tag, Board board) {
        int hearts = (int) Math.ceil(other.getHealth());
        List<Word> first = new ArrayList<>();
        tag.name().visit((style, text) -> {
            var color = style.getColor();
            first.add(new Word(text, color == null ? 0xFFFFFFFF : 0xFF000000 | color.getValue()));
            return Optional.empty();
        }, Style.EMPTY);
        first.add(new Word(" | " + hearts, hearts <= 8 ? 0xFFFF5555 : 0xFF6BFF7A));
        Component below = tag.below();
        Word second = below == null ? new Word("\u2764 " + hearts, 0xFFFF6B81)
                : new Word(below.getString(), 0xFF4DF08A);

        double top = 0;
        for (Word word : first) top += picture(word.text()).width() * LETTER;
        double w = Math.max(top, picture(second.text()).width() * LETTER) + 31, h = 25, left = -w / 2;
        double health = Math.max(0, Math.min(1, other.getHealth() / Math.max(1.0F, other.getMaxHealth())));

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            rect(matrix, out, board, left, 1, left + w, h - 1, 0, 0xD0100E18);
            rect(matrix, out, board, left + 1, 0, left + w - 1, 1, 0, 0xD0100E18);
            rect(matrix, out, board, left + 1, h - 1, left + w - 1, h, 0, 0xD0100E18);
            rect(matrix, out, board, left + 3, 1.5, left + w - 3, 2.7, 1, 0xFF2A2440);
            rect(matrix, out, board, left + 3, 1.5, left + 3 + (w - 6) * health, 2.7, 2, Theme.light());
            double x = left + 26;
            for (Word word : first) x += write(matrix, out, board, word, x, h - 3);
            write(matrix, out, board, second, left + 26, h - 13);
        });
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
                RenderTypes.entityTranslucent(HeadRip.skin(other).texture()), (matrix, out) -> {
            for (int hat = 0; hat < 2; hat++) { // the face and the hat layer over it
                float u = (hat == 0 ? 8 : 40) / 64.0F, v = 8 / 64.0F, size = 8 / 64.0F;
                double x0 = left + 3, y0 = 4.5, side = 18.5, layer = 1 + hat;
                face(matrix, out, board.at(x0, y0 + side, layer), u, v, board);
                face(matrix, out, board.at(x0, y0, layer), u, v + size, board);
                face(matrix, out, board.at(x0 + side, y0, layer), u + size, v + size, board);
                face(matrix, out, board.at(x0 + side, y0 + side, layer), u + size, v, board);
            }
        });
    }

    private static void face(PoseStack.Pose matrix, VertexConsumer out, Vec3 p, float u, float v, Board b) {
        double length = Math.sqrt(b.back().x * b.back().x + b.back().y * b.back().y + b.back().z * b.back().z);
        Vec3 n = b.back().scale(1 / length);
        out.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(0xFFFFFFFF).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(matrix, (float) n.x, (float) n.y, (float) n.z);
    }

    private static final double LETTER = 0.36; // tag pixels per painted pixel
    private static final Font FONT = new Font("Segoe UI", Font.BOLD, 24);

    private record Run(int x, int y, int length) {}

    private record Picture(List<Run> runs, int width) {}

    private static final Map<String, Picture> PICTURES = new java.util.HashMap<>();

    // a line of text turned into little stripes, once per text
    private static Picture picture(String raw) {
        Picture ready = PICTURES.get(raw);
        if (ready != null) return ready;
        if (PICTURES.size() > 300) PICTURES.clear();
        StringBuilder clean = new StringBuilder();
        raw.replaceAll("\u00a7.", "").codePoints().filter(FONT::canDisplay)
                .filter(c -> c < 0xE000 || c > 0xF8FF).forEach(clean::appendCodePoint);
        List<Run> runs = new ArrayList<>();
        int width = 0;
        if (clean.length() > 0) {
            Graphics2D measure = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
            var metrics = measure.getFontMetrics(FONT);
            width = Math.max(1, metrics.stringWidth(clean.toString()));
            int height = metrics.getAscent() + metrics.getDescent();
            measure.dispose();
            BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            g.setFont(FONT);
            g.setColor(java.awt.Color.WHITE);
            g.drawString(clean.toString(), 0, metrics.getAscent());
            g.dispose();
            for (int y = 0; y < height; y++) {
                int start = -1;
                for (int x = 0; x <= width; x++) {
                    boolean ink = x < width && (image.getRGB(x, y) >>> 24) > 110;
                    if (ink && start < 0) start = x;
                    if (!ink && start >= 0) {
                        runs.add(new Run(start, y, x - start));
                        start = -1;
                    }
                }
            }
        }
        Picture painted = new Picture(runs, width);
        PICTURES.put(raw, painted);
        return painted;
    }

    // writes from its top left corner and returns how wide it was
    private static double write(PoseStack.Pose matrix, VertexConsumer out, Board b, Word word, double x,
            double top) {
        Picture picture = picture(word.text());
        for (Run run : picture.runs()) {
            double x0 = x + run.x() * LETTER, y0 = top - (run.y() + 1) * LETTER;
            rect(matrix, out, b, x0, y0, x0 + run.length() * LETTER, y0 + LETTER, 1, word.color());
        }
        return picture.width() * LETTER;
    }
}
