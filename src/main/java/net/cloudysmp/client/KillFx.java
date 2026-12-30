package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

// a show where something you hit dies, only you can see it
final class KillFx {
    static final String[] NAMES = {"Kill Lightning", "Kill Burst", "Kill Soul", "Kill Shockwave", "Kill Vortex",
        "Kill Firework", "Kill Skull", "Kill Head Rip"};
    private static final long SHOW = 2200;
    private static final long WINDOW = 5000; // a death this soon after your hit counts

    private record Kill(Vec3 at, long start, Vec3 side) {}

    // the direction that looks sideways to you, so you see the Head Rip from the side
    private static Vec3 side(Vec3 at, Vec3 from) {
        double dx = at.x - from.x, dz = at.z - from.z, long_ = Math.hypot(dx, dz);
        return long_ < 0.001 ? new Vec3(1, 0, 0) : new Vec3(-dz / long_, 0, dx / long_);
    }

    private static final Map<LivingEntity, Long> HIT = new HashMap<>();
    private static final List<Kill> KILLS = new ArrayList<>();

    static void register() {
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide()) remember(entity);
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.level == null) {
                HIT.clear();
                KILLS.clear();
                return;
            }
            long now = System.currentTimeMillis();
            HIT.entrySet().removeIf(entry -> {
                LivingEntity target = entry.getKey();
                if (now - entry.getValue() > WINDOW) return true;
                if (!target.isDeadOrDying()) return false;
                Vec3 spot = target.getPosition(1.0F);
                Vec3 me = mc.player == null ? spot : mc.player.getPosition(1.0F);
                KILLS.add(new Kill(spot, now, side(spot, me)));
                return true;
            });
            KILLS.removeIf(kill -> now - kill.start() > SHOW);
            preview(mc, now);
        });
    }

    private static void remember(Entity entity) {
        long now = System.currentTimeMillis();
        if (entity instanceof LivingEntity living) {
            if (!living.isDeadOrDying()) HIT.put(living, now);
            return;
        }
        // hitting an end crystal: watch the players standing close to it
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null) return;
        for (Player other : mc.level.players()) {
            if (other != mc.player && !other.isDeadOrDying() && other.distanceTo(entity) < 8) HIT.put(other, now);
        }
    }

    static void render(LevelRenderContext context) {
        if (KILLS.isEmpty()) return;
        boolean any = false;
        for (String name : NAMES) any |= Settings.on(name);
        if (!any) return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        long now = System.currentTimeMillis();
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            for (Kill kill : KILLS) {
                Vec3 at = kill.at().subtract(camera);
                float age = Math.min(1.0F, (now - kill.start()) / (float) SHOW);
                if (Settings.on("Kill Lightning")) lightning(matrix, out, at, age, kill.start());
                if (Settings.on("Kill Burst")) burst(matrix, out, at, age);
                if (Settings.on("Kill Soul")) soul(matrix, out, at, age);
                if (Settings.on("Kill Shockwave")) shockwave(matrix, out, at, age);
                if (Settings.on("Kill Vortex")) vortex(matrix, out, at, age);
                if (Settings.on("Kill Firework")) firework(matrix, out, at, age);
                if (Settings.on("Kill Skull")) skull(matrix, out, at, age);
                if (Settings.on("Kill Head Rip")) headRip(matrix, out, at, age, kill.side());
            }
        });
    }

    private static int color(String name, int fallback, float fade) {
        int picked = Opt.colorIndex(name) == 0 ? fallback : Opt.color(name, fallback);
        return Opt.fade(0xFF000000 | picked, Math.max(0, fade) * Opt.factor(name, "opacity"));
    }

    // two crossed flat strips between two points
    private static void beam(PoseStack.Pose matrix, VertexConsumer out, double[] a, double[] b, double width,
            int color) {
        for (int turn = 0; turn < 2; turn++) {
            double wx = turn == 0 ? width : 0, wz = turn == 0 ? 0 : width;
            point(matrix, out, a[0] - wx, a[1], a[2] - wz, color);
            point(matrix, out, a[0] + wx, a[1], a[2] + wz, color);
            point(matrix, out, b[0] + wx, b[1], b[2] + wz, color);
            point(matrix, out, b[0] - wx, b[1], b[2] - wz, color);
        }
    }

    private static void point(PoseStack.Pose matrix, VertexConsumer out, double x, double y, double z, int color) {
        out.addVertex(matrix, (float) x, (float) y, (float) z).setColor(color);
    }

    private static int enabled;
    private static boolean pending;

    // plays the effects once after you switch a new one on, so you can see it
    private static void preview(net.minecraft.client.Minecraft mc, long now) {
        int current = 0;
        for (int i = 0; i < NAMES.length; i++) {
            if (Settings.on(NAMES[i])) current |= 1 << i;
        }
        if (mc.gui.screen() == null) {
            if (pending && current != 0 && mc.player != null) {
                Vec3 feet = mc.player.getPosition(1.0F);
                double yaw = Math.toRadians(mc.player.getViewYRot(1.0F));
                Vec3 spot = new Vec3(feet.x - Math.sin(yaw) * 4, feet.y, feet.z + Math.cos(yaw) * 4);
                KILLS.add(new Kill(spot, now, side(spot, feet)));
            }
            pending = false;
            enabled = current;
        } else if ((current & ~enabled) != 0) {
            pending = true;
        }
    }

    // flat ring on the ground, fading towards the inside
    private static void ring(PoseStack.Pose matrix, VertexConsumer out, double x, double y, double z,
            double radius, double width, int edge, int inner) {
        int parts = 40;
        double small = Math.max(0, radius - width);
        for (int i = 0; i < parts; i++) {
            double a = Math.PI * 2 * i / parts, b = Math.PI * 2 * (i + 1) / parts;
            point(matrix, out, x + Math.cos(a) * radius, y, z + Math.sin(a) * radius, edge);
            point(matrix, out, x + Math.cos(b) * radius, y, z + Math.sin(b) * radius, edge);
            point(matrix, out, x + Math.cos(b) * small, y, z + Math.sin(b) * small, inner);
            point(matrix, out, x + Math.cos(a) * small, y, z + Math.sin(a) * small, inner);
        }
    }

    // a glowing diamond, seen from every side
    private static void spark(PoseStack.Pose matrix, VertexConsumer out, double x, double y, double z, double r,
            int color) {
        for (int plane = 0; plane < 3; plane++) {
            double ax = plane == 1 ? 0 : r, az = plane == 1 ? r : 0;
            double bz = plane == 2 ? r : 0, by = plane == 2 ? 0 : r;
            point(matrix, out, x - ax, y, z - az, color);
            point(matrix, out, x, y + by, z + bz, color);
            point(matrix, out, x + ax, y, z + az, color);
            point(matrix, out, x, y - by, z - bz, color);
        }
    }

    private static void lightning(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age, long seed) {
        double size = Opt.factor("Kill Lightning", "size");
        if (age < 0.6F) {
            float fade = 1 - age / 0.6F;
            ring(matrix, out, at.x, at.y + 0.05, at.z, (0.3 + age * 4) * size, 0.7 * size,
                    color("Kill Lightning", 0xFFB58CFF, fade * 0.8F), color("Kill Lightning", 0xFF9B5CFF, 0));
        } else {
            return;
        }
        java.util.Random random = new java.util.Random(seed + (long) (age * 22)); // flickers
        double[] from = {at.x, at.y, at.z};
        float fade = 1 - age / 0.6F;
        for (int i = 1; i <= 14; i++) {
            double[] to = {at.x + (random.nextDouble() - 0.5) * 1.2 * size, at.y + i * 0.75,
                at.z + (random.nextDouble() - 0.5) * 1.2 * size};
            beam(matrix, out, from, to, 0.22 * size, color("Kill Lightning", 0xFF7C3CFF, fade * 0.35F));
            beam(matrix, out, from, to, 0.11 * size, color("Kill Lightning", 0xFFB58CFF, fade * 0.7F));
            beam(matrix, out, from, to, 0.04 * size, color("Kill Lightning", 0xFFFFFFFF, fade));
            if (i % 3 == 0) { // a side branch
                double[] end = {to[0] + (random.nextDouble() - 0.5) * 2.4 * size, to[1] - 0.9,
                    to[2] + (random.nextDouble() - 0.5) * 2.4 * size};
                beam(matrix, out, to, end, 0.035 * size, color("Kill Lightning", 0xFFD9C2FF, fade * 0.8F));
            }
            from = to;
        }
    }

    private static void burst(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age) {
        double size = Opt.factor("Kill Burst", "size");
        int sparks = 110;
        double eased = 1 - Math.pow(1 - age, 3);
        for (int i = 0; i < sparks; i++) {
            // spread the directions evenly over a ball
            double up = 1 - 2 * (i + 0.5) / sparks, around = i * 2.39996;
            double flat = Math.sqrt(1 - up * up);
            double speed = 2.2 + (i % 5) * 0.35;
            double far = eased * speed * size, near = far * (0.6 + 0.35 * age);
            double dx = Math.cos(around) * flat, dy = up, dz = Math.sin(around) * flat;
            double drop = age * age * 1.8;
            double[] head = {at.x + dx * far, at.y + 1 + dy * far - drop, at.z + dz * far};
            int color = color("Kill Burst", i % 4 == 0 ? 0xFFFFE9A8 : i % 4 == 1 ? 0xFFFF9B3D : 0xFFFF4FB0, 1 - age);
            beam(matrix, out, new double[] {at.x + dx * near, at.y + 1 + dy * near - drop, at.z + dz * near},
                    head, 0.025 * size, color);
            spark(matrix, out, head[0], head[1], head[2], 0.07 * (1 - age) * size, color);
        }
    }

    // a ghostly double spiral rising up
    private static void soul(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age) {
        double size = Opt.factor("Kill Soul", "size");
        for (int strand = 0; strand < 2; strand++) {
            for (int i = 0; i < 40; i++) {
                double t = age * 1.5 - i * 0.012;
                if (t < 0) continue;
                double angle = t * 11 + strand * Math.PI;
                double radius = (0.7 - t * 0.25) * size;
                spark(matrix, out, at.x + Math.cos(angle) * radius, at.y + t * 3.2,
                        at.z + Math.sin(angle) * radius, (0.11 - i * 0.0022) * size,
                        color("Kill Soul", 0xFF7DF9FF, (1 - age) * (1 - i / 45.0F)));
            }
        }
        ring(matrix, out, at.x, at.y + age * 3.2 + 0.3, at.z, 0.45 * size, 0.12 * size,
                color("Kill Soul", 0xFFE0FFFF, 1 - age), color("Kill Soul", 0xFF7DF9FF, 0));
    }

    private static void shockwave(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age) {
        double size = Opt.factor("Kill Shockwave", "size");
        for (int wave = 0; wave < 3; wave++) {
            float t = age * 1.4F - wave * 0.18F;
            if (t <= 0 || t >= 1) continue;
            double radius = (1 - Math.pow(1 - t, 3)) * 5 * size;
            ring(matrix, out, at.x, at.y + 0.06 + wave * 0.02, at.z, radius, 1.1 * size * (1 - t * 0.5),
                    color("Kill Shockwave", 0xFF5CD6FF, 1 - t), color("Kill Shockwave", 0xFF5CD6FF, 0));
        }
    }

    // everything gets sucked into one point, then pops
    private static void vortex(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age) {
        double size = Opt.factor("Kill Vortex", "size");
        double cy = at.y + 1.1;
        if (age < 0.65F) {
            double t = age / 0.65;
            for (int i = 0; i < 90; i++) {
                double up = 1 - 2 * (i + 0.5) / 90, angle = i * 2.39996 + t * t * 9;
                double radius = 2.4 * size * (1 - t) * (0.6 + (i % 7) * 0.08) + 0.12;
                double flat = Math.sqrt(1 - up * up);
                spark(matrix, out, at.x + Math.cos(angle) * flat * radius, cy + up * radius * 0.6,
                        at.z + Math.sin(angle) * flat * radius, 0.055 * size,
                        color("Kill Vortex", i % 3 == 0 ? 0xFFFFFFFF : 0xFFA855F7, (float) (0.35 + t * 0.65)));
            }
            spark(matrix, out, at.x, cy, at.z, 0.35 * t * size, color("Kill Vortex", 0xFF2A0A45, 1));
        } else {
            float t = (age - 0.65F) / 0.35F;
            ring(matrix, out, at.x, cy, at.z, t * 3.5 * size, 0.6 * size, color("Kill Vortex", 0xFFE9D5FF, 1 - t),
                    color("Kill Vortex", 0xFFA855F7, 0));
            spark(matrix, out, at.x, cy, at.z, (0.5 + t) * size, color("Kill Vortex", 0xFFFFFFFF, (1 - t) * 0.7F));
        }
    }

    private static void firework(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age) {
        double size = Opt.factor("Kill Firework", "size");
        int[] shades = {0xFFFF4F6D, 0xFF5CD6FF, 0xFFFFD84D};
        for (int shot = 0; shot < 3; shot++) {
            float t = age * 1.5F - shot * 0.22F;
            if (t <= 0 || t >= 1) continue;
            double x = at.x + (shot - 1) * 1.3 * size, z = at.z + (shot == 1 ? 0.8 : -0.4) * size;
            double top = at.y + 3.2 + shot * 0.5;
            if (t < 0.3F) { // on the way up
                double y = at.y + (top - at.y) * (t / 0.3);
                beam(matrix, out, new double[] {x, y - 0.6, z}, new double[] {x, y, z}, 0.035,
                        color("Kill Firework", shades[shot], 1));
                continue;
            }
            float open = (t - 0.3F) / 0.7F;
            double radius = (1 - Math.pow(1 - open, 3)) * 1.7 * size;
            for (int i = 0; i < 55; i++) {
                double up = 1 - 2 * (i + 0.5) / 55, angle = i * 2.39996, flat = Math.sqrt(1 - up * up);
                spark(matrix, out, x + Math.cos(angle) * flat * radius, top + up * radius - open * open * 0.9,
                        z + Math.sin(angle) * flat * radius, 0.07 * size * (1 - open * 0.6),
                        color("Kill Firework", shades[shot], 1 - open));
            }
        }
    }

    private static final String[] SKULL = {
        "..#####..", ".#######.", "#########", "#..###..#", "#..###..#", "####.####", ".#######.", "..#.#.#..",
        "..#.#.#.."
    };

    // a pixel skull that floats up and always faces you
    private static void skull(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age) {
        double size = Opt.factor("Kill Skull", "size");
        double flat = Math.max(0.001, Math.hypot(at.x, at.z));
        double rx = -at.z / flat, rz = at.x / flat; // sideways as seen from the camera
        double pixel = 0.11 * size, base = at.y + 1.4 + age * 2.0;
        int color = color("Kill Skull", 0xFFF4F4FF, Math.min(1, (1 - age) * 1.6F));
        for (int row = 0; row < SKULL.length; row++) {
            for (int col = 0; col < SKULL[row].length(); col++) {
                if (SKULL[row].charAt(col) != '#') continue;
                double from = (col - 4.5) * pixel, to = from + pixel;
                double top = base + (4.5 - row) * pixel, low = top - pixel;
                point(matrix, out, at.x + rx * from, low, at.z + rz * from, color);
                point(matrix, out, at.x + rx * to, low, at.z + rz * to, color);
                point(matrix, out, at.x + rx * to, top, at.z + rz * to, color);
                point(matrix, out, at.x + rx * from, top, at.z + rz * from, color);
            }
        }
    }

    // a blocky copy of you grabs their head, pulls it off and holds it up (cartoon pixels, client side only)
    private static final String[] FACE = {
        "hhhhhhhh", "hhhhhhhh", "hsssssSh", "ssssssss", "sweSSews", "sssnnsss", "ssmssmss", "ssmmmmss"
    };

    private static void headRip(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age, Vec3 f) {
        double size = Opt.factor("Kill Head Rip", "size");
        float fade = Math.min(1, Math.min(age * 10, (1 - age) * 5));
        Vec3 up = new Vec3(0, 1, 0), r = new Vec3(-f.z, 0, f.x);
        Vec3 base = at.subtract(f.scale(0.75 * size)); // where your copy stands
        double reach = ease(age / 0.25), yank = ease((age - 0.42) / 0.16);
        double angle = Math.toRadians(115 * reach + 60 * yank);
        double shake = age > 0.25 && age < 0.42 ? Math.sin(age * 260) * 0.04 : 0;
        int shirt = color("Kill Head Rip", 0xFF2F6BFF, fade);
        int skin = shade(0xFFD9A47C, fade), pants = shade(0xFF2B2F4A, fade), hair = shade(0xFF23160E, fade);
        List<Quad> quads = new ArrayList<>();
        for (int leg = -1; leg <= 1; leg += 2) {
            cube(quads, local(base, f, r, 0, 0.375, leg * 0.125, size), f.scale(0.125 * size),
                    up.scale(0.375 * size), r.scale(0.12 * size), pants);
        }
        cube(quads, local(base, f, r, 0, 1.125, 0, size), f.scale(0.125 * size), up.scale(0.375 * size),
                r.scale(0.25 * size), shirt);
        cube(quads, local(base, f, r, 0, 1.75, 0, size), f.scale(0.25 * size), up.scale(0.25 * size),
                r.scale(0.25 * size), skin);
        cube(quads, local(base, f, r, -0.02, 1.99, 0, size), f.scale(0.27 * size), up.scale(0.05 * size),
                r.scale(0.27 * size), hair);
        Vec3 along = f.scale(Math.sin(angle)).add(up.scale(-Math.cos(angle)));
        Vec3 across = f.scale(Math.cos(angle)).add(up.scale(Math.sin(angle)));
        for (int arm = -1; arm <= 1; arm += 2) {
            Vec3 shoulder = local(base, f, r, 0, 1.375, arm * 0.36, size);
            cube(quads, shoulder.add(along.scale(0.25 * size)), along.scale(0.25 * size),
                    across.scale(0.11 * size), r.scale(0.11 * size), shirt);
            cube(quads, shoulder.add(along.scale(0.625 * size)), along.scale(0.125 * size),
                    across.scale(0.11 * size), r.scale(0.11 * size), skin);
        }
        // their head: on their neck until the pull, then in your hands
        Vec3 neck = local(base, f, r, 0.75, 1.75, shake, size);
        Vec3 held = local(base, f, r, 0.07, 2.38, 0, size);
        Vec3 head = neck.add(held.subtract(neck).scale(yank));
        theirHead(quads, head, size, fade);
        if (age > 0.42F && age < 0.75F) { // red pixels pop out of the neck
            double t = (age - 0.42) / 0.33;
            for (int i = 0; i < 16; i++) {
                double around = i * 2.39996, far = t * (0.35 + (i % 4) * 0.12);
                Vec3 bit = local(base, f, r, 0.75 + Math.cos(around) * far,
                        1.55 + t * (1.1 + (i % 3) * 0.3) - t * t * 1.6, Math.sin(around) * far, size);
                cube(quads, bit, f.scale(0.04 * size), up.scale(0.04 * size), r.scale(0.04 * size),
                        shade(0xFFE0182D, fade * (float) (1 - t)));
            }
        }
        // far things first, so near things cover them
        quads.sort((a, b) -> Double.compare(b.distance(), a.distance()));
        for (Quad quad : quads) {
            for (Vec3 corner : quad.corners()) point(matrix, out, corner.x, corner.y, corner.z, quad.color());
        }
    }

    // a head with a pixel face that looks at you
    private static void theirHead(List<Quad> quads, Vec3 at, double size, float fade) {
        double half = 0.26 * size;
        double long_ = Math.max(0.001, Math.hypot(at.x, at.z));
        Vec3 front = new Vec3(-at.x / long_, 0, -at.z / long_); // the camera is at 0, 0, 0
        Vec3 right = new Vec3(front.z, 0, -front.x), up = new Vec3(0, 1, 0);
        Vec3 x = right.scale(half), y = up.scale(half), z = front.scale(half);
        Vec3 back = at.subtract(z);
        face(quads, back, x, y, shade(0xFF23160E, fade));
        face(quads, at.add(x), z, y, shade(0xFF3B2618, fade));
        face(quads, at.subtract(x), z, y, shade(0xFF3B2618, fade));
        face(quads, at.add(y), x, z, shade(0xFF23160E, fade));
        face(quads, at.subtract(y), x, z, shade(0xFFE0182D, fade));
        double pixel = half / 4;
        Vec3 px = right.scale(pixel / 2), py = up.scale(pixel / 2);
        for (int row = 0; row < 8; row++) {
            for (int col = 0; col < 8; col++) {
                int color = switch (FACE[row].charAt(col)) {
                    case 'h' -> 0xFF2F1E12;
                    case 'w' -> 0xFFFFFFFF;
                    case 'e' -> 0xFF3A3AA8;
                    case 'n' -> 0xFF8A4F38;
                    case 'm' -> 0xFF4A2618;
                    case 'S' -> 0xFFC48E68;
                    default -> 0xFFD9A47C;
                };
                Vec3 middle = at.add(z).add(right.scale((col - 3.5) * pixel)).add(up.scale((3.5 - row) * pixel));
                face(quads, middle, px, py, shade(color, fade));
            }
        }
    }

    private record Quad(Vec3[] corners, int color) {
        double distance() {
            double x = 0, y = 0, z = 0;
            for (Vec3 corner : corners) {
                x += corner.x / 4;
                y += corner.y / 4;
                z += corner.z / 4;
            }
            return x * x + y * y + z * z;
        }
    }

    private static void face(List<Quad> quads, Vec3 middle, Vec3 a, Vec3 b, int color) {
        quads.add(new Quad(new Vec3[] {middle.subtract(a).subtract(b), middle.add(a).subtract(b),
            middle.add(a).add(b), middle.subtract(a).add(b)}, color));
    }

    // a box from its middle and three half sides, each side a little darker or lighter
    private static void cube(List<Quad> quads, Vec3 c, Vec3 a, Vec3 b, Vec3 d, int color) {
        face(quads, c.add(a), b, d, darker(color, 0.8));
        face(quads, c.subtract(a), b, d, darker(color, 0.8));
        face(quads, c.add(b), a, d, color);
        face(quads, c.subtract(b), a, d, darker(color, 0.55));
        face(quads, c.add(d), a, b, darker(color, 0.9));
        face(quads, c.subtract(d), a, b, darker(color, 0.7));
    }

    private static Vec3 local(Vec3 base, Vec3 f, Vec3 r, double forward, double high, double side, double size) {
        return base.add(f.scale(forward * size)).add(new Vec3(0, high * size, 0)).add(r.scale(side * size));
    }

    private static double ease(double t) {
        double x = Math.max(0, Math.min(1, t));
        return x * x * (3 - 2 * x);
    }

    private static int shade(int color, float fade) {
        return Opt.fade(color, Math.max(0, fade) * Opt.factor("Kill Head Rip", "opacity"));
    }

    private static int darker(int color, double by) {
        int red = (int) ((color >> 16 & 255) * by), green = (int) ((color >> 8 & 255) * by);
        return color & 0xFF000000 | red << 16 | green << 8 | (int) ((color & 255) * by);
    }
}
