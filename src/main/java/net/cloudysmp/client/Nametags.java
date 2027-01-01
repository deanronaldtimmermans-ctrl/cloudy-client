package net.cloudysmp.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/*
 * Nametags with the player's face. Only for players the game already shows a nametag for and that you
 * can really see: behind walls, sneaking and invisible players stay exactly like normal.
 */
public final class Nametags {
    private record Tag(Component name, Component below, long seen) {}

    private static final Map<Player, Tag> TAGS = new WeakHashMap<>();
    private static Vec3 camera;
    private static float yaw = Float.NaN, pitch;

    static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> camera = context.levelState().cameraRenderState.pos);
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

    static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!Settings.on("Player Nametags") || mc.player == null || camera == null || TAGS.isEmpty()) return;
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        double y = Math.toRadians(Float.isNaN(yaw) ? mc.player.getViewYRot(partial) : yaw);
        double p = Math.toRadians(Float.isNaN(yaw) ? mc.player.getViewXRot(partial) : pitch);
        double half = Math.tan(Math.toRadians(fieldOfView(mc)) / 2);
        double fx = -Math.sin(y) * Math.cos(p), fy = -Math.sin(p), fz = Math.cos(y) * Math.cos(p);
        double rx = -Math.cos(y), rz = -Math.sin(y);
        double ux = -Math.sin(y) * Math.sin(p), uy = Math.cos(p), uz = Math.cos(y) * Math.sin(p);

        List<Object[]> shown = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (var entry : TAGS.entrySet()) {
            if (now - entry.getValue().seen() > 150) continue;
            Vec3 at = entry.getKey().getPosition(partial);
            double dx = at.x - camera.x, dy = at.y + 2.25 - camera.y, dz = at.z - camera.z;
            double depth = dx * fx + dy * fy + dz * fz;
            if (depth < 0.2) continue;
            double scale = (g.guiHeight() / 2.0) / (depth * half);
            int sx = (int) Math.round(g.guiWidth() / 2.0 + (dx * rx + dz * rz) * scale);
            int sy = (int) Math.round(g.guiHeight() / 2.0 - (dx * ux + dy * uy + dz * uz) * scale);
            shown.add(new Object[] {entry.getKey(), entry.getValue(), sx, sy, depth});
        }
        shown.sort((a, b) -> Double.compare((Double) b[4], (Double) a[4])); // far ones first
        for (Object[] tag : shown) {
            one(g, mc, (Player) tag[0], (Tag) tag[1], (Integer) tag[2], (Integer) tag[3], (Double) tag[4]);
        }
    }

    // face, name | health, the line under the name (money on many servers) and a health bar
    private static void one(GuiGraphicsExtractor g, Minecraft mc, Player other, Tag tag, int x, int y,
            double depth) {
        var font = mc.font;
        int hearts = (int) Math.ceil(other.getHealth());
        String health = " | " + hearts;
        Component below = tag.below();
        String second = below == null ? "\u2764 " + hearts : below.getString();
        int nameWidth = font.width(tag.name().getString());
        int w = Math.max(nameWidth + font.width(health), font.width(second)) + 32, h = 25;
        float scale = (float) Math.max(0.55, Math.min(1.0, 9 / depth)) * Opt.factor("Player Nametags", "size");
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(scale, scale);
        int left = -w / 2, top = -h;
        Theme.box(g, left, top, w, h, 0xD0100E18);
        var skin = HeadRip.skin(other).texture();
        g.pose().pushMatrix();
        g.pose().translate((float) (left + 4), (float) (top + 3));
        g.pose().scale(2.25F, 2.25F); // 8 pixels of face, drawn 18 wide
        g.blit(RenderPipelines.GUI_TEXTURED, skin, 0, 0, 8.0F, 8.0F, 8, 8, 64, 64);
        g.blit(RenderPipelines.GUI_TEXTURED, skin, 0, 0, 40.0F, 8.0F, 8, 8, 64, 64); // the hat layer
        g.pose().popMatrix();
        g.text(font, tag.name(), left + 27, top + 4, 0xFFFFFFFF);
        g.text(font, health, left + 27 + nameWidth, top + 4, hearts <= 8 ? 0xFFFF5555 : 0xFF6BFF7A);
        g.text(font, second, left + 27, top + 14, below == null ? 0xFFFF6B81 : 0xFF4DF08A);
        double part = Math.max(0, Math.min(1, other.getHealth() / Math.max(1.0F, other.getMaxHealth())));
        g.fill(left + 4, top + h - 2, left + w - 4, top + h - 1, 0xFF2A2440);
        g.fill(left + 4, top + h - 2, left + 4 + (int) ((w - 8) * part), top + h - 1, Theme.light());
        g.pose().popMatrix();
    }

    private static double fieldOfView(Minecraft mc) {
        try {
            Object option = mc.options.getClass().getMethod("fov").invoke(mc.options);
            return ((Number) option.getClass().getMethod("get").invoke(option)).doubleValue();
        } catch (ReflectiveOperationException missing) {
            return 70;
        }
    }
}
