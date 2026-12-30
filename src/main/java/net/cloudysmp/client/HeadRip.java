package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

// Their skin stands up, a copy of you (in your skin) pulls the head off and holds it up. Only you see it.
final class HeadRip {
    static final long SHOW = 6900;
    private static final float RIP = 4800; // how long the pull itself takes, the anvil comes after
    private static final float HIT = 0.95F; // when the anvil reaches the body, in parts of RIP

    private static long screamed; // start time of the last kill that screamed
    private static long clanged; // and of the last one the anvil landed on

    record Skin(Identifier texture, boolean slim) {}

    private static final Vec3 UP = new Vec3(0, 1, 0);

    // the real skin of a player, or Steve for anything else
    static Skin skin(LivingEntity entity) {
        if (entity instanceof AbstractClientPlayer player) {
            var skin = player.getSkin();
            return new Skin(skin.body().texturePath(), String.valueOf(skin.model()).toUpperCase().contains("SLIM"));
        }
        return new Skin(Identifier.withDefaultNamespace("textures/entity/player/wide/steve.png"), false);
    }

    // a goat scream and later the anvil, once for every kill
    static void sound(long start, long now) {
        float age = (now - start) / RIP;
        if (start != screamed && age >= 0.28F && age <= 0.45F) {
            screamed = start;
            play(SimpleSoundInstance.forUI(SoundEvents.GOAT_SCREAMING_AMBIENT, 1.0F));
        }
        if (start != clanged && age >= HIT) {
            clanged = start;
            play(SimpleSoundInstance.forUI(SoundEvents.ANVIL_LAND, 0.9F));
            play(SimpleSoundInstance.forUI(SoundEvents.GENERIC_EXPLODE, 1.0F));
        }
    }

    private static void play(SimpleSoundInstance sound) {
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    // one of the two characters: where the feet are, which way it faces, and how far it is still lying down
    private record Frame(Vec3 feet, Vec3 front, Vec3 right, double px, double tilt) {
        static Frame of(Vec3 feet, Vec3 front, double px, double tilt) {
            return new Frame(feet, front, new Vec3(-front.z, 0, front.x), px, tilt);
        }

        // a direction given as (forward, up), tipped over backwards while lying down
        Vec3 turn(double forward, double up) {
            double cos = Math.cos(tilt), sin = Math.sin(tilt);
            return front.scale(forward * cos - up * sin).add(UP.scale(forward * sin + up * cos));
        }

        Vec3 at(double forward, double up, double side) {
            return feet.add(turn(forward * px, up * px)).add(right.scale(side * px));
        }
    }

    static void render(LevelRenderContext context, Vec3 at, float part, Vec3 sideways, Skin theirs) {
        var me = Minecraft.getInstance().player;
        if (me == null || part >= 1) return;
        float end = SHOW / RIP;
        float age = part * (SHOW / RIP); // 1 is the moment the pull is over
        Skin mine = skin(me);
        double size = Opt.factor("Kill Head Rip", "size");
        double px = 0.9375 / 16 * size; // one skin pixel in blocks
        float fade = Math.max(0, Math.min(1, Math.min(age * 14, (end - age) * 6)))
                * Opt.factor("Kill Head Rip", "opacity");
        int tint = Opt.fade(0xFFFFFFFF, fade);

        double rise = ease(age / 0.17), reach = ease((age - 0.17) / 0.11), yank = ease((age - 0.45) / 0.31);
        boolean screaming = age > 0.28F && age < 0.45F;
        double fall = Math.max(0, Math.min(1, (age - 0.83) / (HIT - 0.83)));
        double drop = ease((age - HIT) / 0.03); // the anvil goes through to the ground
        double walk = yank > 0 && yank < 1 ? Math.sin(yank * Math.PI * 4) * 0.55 : 0;
        double shake = screaming ? Math.sin(age * 420) * 0.6 : 0;
        Frame them = Frame.of(at, sideways.scale(-1), px, Math.toRadians(88) * (1 - rise));
        // your copy walks backwards while pulling, so the cheese gets long
        Frame you = Frame.of(at.subtract(sideways.scale((10 + 16 * yank) * px)), sideways, px,
                0.17 * Math.sin(yank * Math.PI * 0.85)); // leans back while pulling
        double angle = Math.toRadians(115 * reach + 30 * yank);

        // their head: on the neck until the pull, then in your hands
        Vec3 neck = them.at(shake, 28, 0);
        Vec3 held = you.at(10 * Math.sin(angle) + 0.9, 23.8 - 10 * Math.cos(angle), 0);
        Vec3 head = yank > 0 ? held : neck;
        double length = Math.max(0.001, Math.hypot(head.x, head.z)); // the camera is at 0, 0, 0
        Vec3 look = yank > 0 ? new Vec3(-head.x / length, 0, -head.z / length) : them.front;
        Vec3 lookUp = yank > 0 ? UP : them.turn(0, 1);
        Vec3 lookRight = new Vec3(-look.z, 0, look.x);

        Vec3 myHead = you.at(shake * 0.5, 28, 0);
        double far = Math.max(0.001, Math.hypot(myHead.x, myHead.z));
        Vec3 headFront = screaming ? new Vec3(-myHead.x / far, 0, -myHead.z / far) : you.front; // looks at you
        Vec3 headRight = new Vec3(-headFront.z, 0, headFront.x);

        context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
                RenderTypes.entityTranslucent(theirs.texture()), (matrix, out) -> {
            if (age < HIT) body(matrix, out, them, theirs.slim(), 0, 0, tint);
            else pieces(matrix, out, them, theirs.slim(), (age - HIT) * RIP / 1000, tint);
            for (int layer = 0; layer < 2; layer++) {
                double half = (4 + layer * 0.4) * px;
                box(matrix, out, head, look.scale(half), lookUp.scale(half), lookRight.scale(half),
                        layer * 32, 0, 8, 8, 8, tint);
            }
        });
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
                RenderTypes.entityTranslucent(mine.texture()), (matrix, out) -> {
            body(matrix, out, you, mine.slim(), angle, walk, tint);
            for (int layer = 0; layer < 2; layer++) {
                double half = (4 + layer * 0.4) * px;
                box(matrix, out, myHead, headFront.scale(half), UP.scale(half), headRight.scale(half),
                        layer * 32, 0, 8, 8, 8, tint);
            }
        });

        int cheese = Opt.colorIndex("Kill Head Rip") == 0 ? 0xFFE0182D : Opt.color("Kill Head Rip", 0xFFE0182D);
        int yellow = Opt.fade(0xFF000000 | cheese, fade);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            shadow(matrix, out, you.feet(), 7 * px, fade);
            shadow(matrix, out, at, (7 + 4 * fall) * px, fade);
            if (screaming) scream(matrix, out, you, headFront, age, fade);
            if (age > 0.45F && age < HIT) cheese(matrix, out, them, head, age, yellow);
            if (age > 0.83F) anvil(matrix, out, at, sideways, px, fall, drop, age, fade);
            if (age >= HIT) explosion(matrix, out, at, px, (age - HIT) * RIP / 1000, fade);
        });
    }

    // a wide open mouth and "AAAH!" above your copy
    private static void scream(PoseStack.Pose matrix, VertexConsumer out, Frame you, Vec3 front, float age,
            float fade) {
        double px = you.px();
        Vec3 right = new Vec3(-front.z, 0, front.x);
        double open = 1.5 + 0.5 * Math.abs(Math.sin(age * 300));
        Vec3 mouth = you.at(0, 26.2, 0).add(front.scale(4.6 * px));
        plain(matrix, out, mouth, right.scale(1.8 * px), UP.scale(open * px), Opt.fade(0xFF2A0508, fade));
        double length = Math.max(0.001, Math.hypot(mouth.x, mouth.z));
        Vec3 side = new Vec3(-mouth.z / length, 0, mouth.x / length); // to the right on your screen
        double pixel = 1.3 * px * (1 + 0.15 * Math.sin(age * 240));
        Vec3 start = you.at(0, 42, 0);
        for (int letter = 0; letter < WORD.length; letter++) {
            for (int row = 0; row < 5; row++) {
                for (int col = 0; col < 3; col++) {
                    if (WORD[letter][row].charAt(col) != '#') continue;
                    double x = (letter * 4 + col - 9.5) * pixel;
                    double y = (2 - row) * pixel + Math.sin(age * 200 + letter) * px;
                    plain(matrix, out, start.add(side.scale(x)).add(UP.scale(y)), side.scale(pixel / 2),
                            UP.scale(pixel / 2), Opt.fade(0xFFFFFFFF, fade));
                }
            }
        }
    }

    private static final String[] A = {".#.", "#.#", "###", "#.#", "#.#"};
    private static final String[][] WORD = {A, A, A, {"#.#", "#.#", "###", "#.#", "#.#"},
        {".#.", ".#.", ".#.", "...", ".#."}};

    // stringy cheese between the neck and the head; it gets thinner, then snaps and dangles
    private static void cheese(PoseStack.Pose matrix, VertexConsumer out, Frame them, Vec3 head, float age,
            int color) {
        double px = them.px();
        double stretch = ease((age - 0.45) / 0.3), snapped = ease((age - 0.76) / 0.1);
        // the melted top of the neck
        plain(matrix, out, them.at(0, 24.3, 0), them.front().scale(2.2 * px), them.right().scale(3.2 * px), color);
        double[][] spots = {{0, 0}, {1.4, 2}, {-1.4, 1.2}, {1, -2.2}, {-1, -1.6}, {0.2, 3}};
        for (int i = 0; i < spots.length; i++) {
            Vec3 bottom = them.at(spots[i][0], 24.2, spots[i][1]);
            Vec3 top = head.add(them.front().scale(spots[i][0] * px)).add(them.right().scale(spots[i][1] * px))
                    .subtract(UP.scale(4 * px));
            double width = (1.1 - 0.75 * stretch) * px * (i == 0 ? 1.8 : 1);
            double sag = (2 + i % 3 * 2.5) * stretch * px;
            Vec3 last = bottom;
            for (int part = 1; part <= 10; part++) {
                double t = part / 10.0, curve = 4 * t * (1 - t);
                Vec3 next = bottom.add(top.subtract(bottom).scale(t)).subtract(UP.scale(curve * sag));
                double mid = (part - 0.5) / 10.0;
                if (snapped == 0 || Math.abs(mid - 0.5) > snapped * 0.3) {
                    double thick = width * (1 + Math.abs(mid - 0.5) * 1.6); // fatter at both ends
                    ribbon(matrix, out, last, next, them, thick, color);
                }
                last = next;
            }
            if (i % 2 == 0) { // a drip
                Vec3 drip = them.at(spots[i][0] * 1.5, 24 - 5 * stretch - i * 0.4, spots[i][1] * 1.3);
                ribbon(matrix, out, them.at(spots[i][0] * 1.5, 24, spots[i][1] * 1.3), drip, them, 0.6 * px, color);
            }
        }
    }

    private static void ribbon(PoseStack.Pose matrix, VertexConsumer out, Vec3 from, Vec3 to, Frame f, double width,
            int color) {
        Vec3 half = to.subtract(from).scale(0.55), middle = from.add(to).scale(0.5);
        plain(matrix, out, middle, f.front().scale(width), half, color);
        plain(matrix, out, middle, f.right().scale(width), half, color);
    }

    // body, legs and arms in the skin's own layout; angle lifts the arms forward and up
    private static void body(PoseStack.Pose matrix, VertexConsumer out, Frame f, boolean slim, double angle,
            double walk, int tint) {
        double px = f.px();
        int wide = slim ? 3 : 4;
        for (int layer = 0; layer < 2; layer++) {
            double grow = layer * 0.25;
            Vec3 front = f.turn(1, 0), up = f.turn(0, 1);
            box(matrix, out, f.at(0, 18, 0), front.scale((2 + grow) * px), up.scale((6 + grow) * px),
                    f.right().scale((4 + grow) * px), 16, 16 + layer * 16, 8, 12, 4, tint);
            // right leg, then left leg; they swing while walking
            for (int leg = 1; leg >= -1; leg -= 2) {
                double swing = leg * walk;
                Vec3 down = f.turn(Math.sin(swing), -Math.cos(swing));
                Vec3 ahead = f.turn(Math.cos(swing), Math.sin(swing));
                int u = leg == 1 || layer == 1 ? 0 : 16;
                int v = leg == 1 ? 16 + layer * 16 : 48;
                box(matrix, out, f.at(0, 12, leg * 2).add(down.scale(6 * px)), ahead.scale((2 + grow) * px),
                        down.scale(-(6 + grow) * px), f.right().scale((2 + grow) * px), u, v, 4, 12, 4, tint);
            }
            Vec3 along = f.turn(Math.sin(angle), -Math.cos(angle));
            Vec3 across = f.turn(Math.cos(angle), Math.sin(angle));
            for (int arm = 1; arm >= -1; arm -= 2) {
                Vec3 shoulder = f.at(0, 22, arm * (4 + wide / 2.0));
                int u = arm == 1 ? 40 : layer == 0 ? 32 : 48;
                int v = arm == 1 ? 16 + layer * 16 : 48;
                box(matrix, out, shoulder.add(along.scale(4 * px)), across.scale((2 + grow) * px),
                        along.scale(-(6 + grow) * px), f.right().scale((wide / 2.0 + grow) * px), u, v,
                        wide, 12, 4, tint);
            }
        }
    }

    // one skin box: front, up and right are half sizes, (u, v) is its corner on the skin, w h d in pixels
    private static void box(PoseStack.Pose matrix, VertexConsumer out, Vec3 c, Vec3 front, Vec3 up, Vec3 right,
            int u, int v, int w, int h, int d, int tint) {
        Vec3 back = front.scale(-1), down = up.scale(-1), left = right.scale(-1);
        side(matrix, out, c, front, right, up, u + d, v + d, w, h, tint);
        side(matrix, out, c, back, left, up, u + d + w + d, v + d, w, h, tint);
        side(matrix, out, c, right, back, up, u, v + d, d, h, tint);
        side(matrix, out, c, left, front, up, u + d + w, v + d, d, h, tint);
        side(matrix, out, c, up, right, back, u + d, v, w, d, tint);
        side(matrix, out, c, down, right, front, u + d + w, v, w, d, tint);
    }

    // one face; "start" points to the left edge of the picture and "top" to its upper edge
    private static void side(PoseStack.Pose matrix, VertexConsumer out, Vec3 c, Vec3 normal, Vec3 start, Vec3 top,
            int u, int v, int w, int h, int tint) {
        Vec3 middle = c.add(normal);
        double length = Math.max(1.0E-6, Math.sqrt(normal.x * normal.x + normal.y * normal.y
                + normal.z * normal.z));
        Vec3 n = normal.scale(1 / length);
        float u0 = u / 64.0F, u1 = (u + w) / 64.0F, v0 = v / 64.0F, v1 = (v + h) / 64.0F;
        vertex(matrix, out, middle.add(start).add(top), u0, v0, n, tint);
        vertex(matrix, out, middle.add(start).subtract(top), u0, v1, n, tint);
        vertex(matrix, out, middle.subtract(start).subtract(top), u1, v1, n, tint);
        vertex(matrix, out, middle.subtract(start).add(top), u1, v0, n, tint);
    }

    private static void vertex(PoseStack.Pose matrix, VertexConsumer out, Vec3 p, float u, float v, Vec3 n,
            int tint) {
        out.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(tint).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(matrix, (float) n.x, (float) n.y, (float) n.z);
    }

    private static void plain(PoseStack.Pose matrix, VertexConsumer out, Vec3 c, Vec3 a, Vec3 b, int color) {
        for (Vec3 p : new Vec3[] {c.subtract(a).subtract(b), c.add(a).subtract(b), c.add(a).add(b),
                c.subtract(a).add(b)}) {
            out.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(color);
        }
    }

    private static void shadow(PoseStack.Pose matrix, VertexConsumer out, Vec3 feet, double half, float fade) {
        for (int ring = 0; ring < 3; ring++) {
            double size = half * (1 - ring * 0.25);
            plain(matrix, out, feet.add(UP.scale(0.012 + ring * 0.002)), new Vec3(size, 0, 0), new Vec3(0, 0, size),
                    Opt.fade(0x38000000, fade));
        }
    }

    // a real anvil shape that drops on the body and kicks up dust
    private static void anvil(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, Vec3 front, double px,
            double fall, double drop, float age, float fade) {
        double bottom = fall < 1 ? 80 - 56 * fall * fall : 24 * (1 - drop);
        double bounce = age > HIT + 0.035F && age < HIT + 0.09F
                ? Math.sin((age - HIT - 0.035) / 0.055 * Math.PI) * 2.5 : 0;
        Vec3 right = new Vec3(-front.z, 0, front.x);
        // from, to, half width, half length in anvil pixels
        double[][] parts = {{0, 4, 6, 6}, {4, 5, 4, 5}, {5, 10, 2, 4}, {10, 16, 5, 8}};
        List<Face> faces = new ArrayList<>();
        for (double[] part : parts) {
            Vec3 c = at.add(UP.scale((bottom + bounce + (part[0] + part[1]) / 2) * px));
            Vec3 x = front.scale(part[3] * px), y = UP.scale((part[1] - part[0]) / 2 * px),
                    z = right.scale(part[2] * px);
            faces.add(new Face(c.add(x), y, z, 0xFF3A3A3E));
            faces.add(new Face(c.subtract(x), y, z, 0xFF3A3A3E));
            faces.add(new Face(c.add(z), x, y, 0xFF47474C));
            faces.add(new Face(c.subtract(z), x, y, 0xFF303034));
            faces.add(new Face(c.add(y), x, z, part[1] == 16 ? 0xFF6A6A70 : 0xFF525258));
            faces.add(new Face(c.subtract(y), x, z, 0xFF222226));
        }
        faces.sort((a, b) -> Double.compare(length(b.middle()), length(a.middle()))); // far ones first
        for (Face face : faces) {
            plain(matrix, out, face.middle(), face.a(), face.b(), Opt.fade(face.color(), fade));
        }
    }

    // the body bursts into its blocky parts, which tumble away and land flat
    private static void pieces(PoseStack.Pose matrix, VertexConsumer out, Frame f, boolean slim, double seconds,
            int tint) {
        double px = f.px();
        int wide = slim ? 3 : 4;
        // middle up, middle side, width, skin u, v, overlay u, v, speed forward, up, side
        double[][] parts = {
            {18, 0, 8, 16, 16, 16, 32, 14, 70, 8},
            {18, 4 + wide / 2.0, wide, 40, 16, 40, 32, -8, 62, 34},
            {18, -4 - wide / 2.0, wide, 32, 48, 48, 48, 6, 66, -36},
            {6, 2, 4, 0, 16, 0, 32, 30, 48, 20},
            {6, -2, 4, 16, 48, 0, 48, -26, 52, -18}};
        for (int i = 0; i < parts.length; i++) {
            double[] p = parts[i];
            double gravity = 130, floor = 2;
            double landing = (p[8] + Math.sqrt(p[8] * p[8] + 2 * gravity * (p[0] - floor))) / gravity;
            double t = Math.min(seconds, landing);
            double height = Math.max(floor, p[0] + p[8] * t - gravity * t * t / 2);
            Vec3 middle = f.at(p[7] * t, height, p[1] + p[9] * t);
            // a few turns in the air, ending on its side
            double spin = (Math.PI / 2 + (i % 2 == 0 ? 2 : -2) * Math.PI) * t / landing;
            Vec3 up = UP.scale(Math.cos(spin)).add(f.right().scale(Math.sin(spin)));
            Vec3 right = f.right().scale(Math.cos(spin)).subtract(UP.scale(Math.sin(spin)));
            for (int layer = 0; layer < 2; layer++) {
                double grow = layer * 0.25;
                box(matrix, out, middle, f.front().scale((2 + grow) * px), up.scale((6 + grow) * px),
                        right.scale((p[2] / 2 + grow) * px), (int) p[3 + layer * 2], (int) p[4 + layer * 2],
                        (int) p[2], 12, 4, tint);
            }
        }
    }

    // a flash, a fire ball and then smoke
    private static void explosion(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, double px, double seconds,
            float fade) {
        if (seconds > 1.4) return;
        for (int i = 0; i < 44; i++) {
            double up = 1 - 2 * (i + 0.5) / 44, around = i * 2.39996, flat = Math.sqrt(1 - up * up);
            double far = (5 + 24 * (1 - Math.pow(1 - Math.min(1, seconds / 0.5), 3)) * (0.6 + i % 4 * 0.15)) * px;
            Vec3 c = at.add(new Vec3(Math.cos(around) * flat * far, 14 * px + Math.abs(up) * far * 0.8
                    + seconds * 9 * px, Math.sin(around) * flat * far));
            boolean fire = seconds < 0.25 + (i % 3) * 0.06;
            double half = (fire ? 3.2 - seconds * 5 : 2 + seconds * 2.2) * px;
            if (half <= 0) continue;
            int color = fire
                    ? (i % 3 == 0 ? 0xFFFFF3B0 : i % 3 == 1 ? 0xFFFFA726 : 0xFFFF5A1F)
                    : (i % 2 == 0 ? 0xB0777777 : 0xB0B5B5B5);
            float left = fire ? 1 : (float) Math.max(0, 1 - seconds / 1.4);
            int shown = Opt.fade(color, left * fade);
            plain(matrix, out, c, new Vec3(half, 0, 0), UP.scale(half), shown);
            plain(matrix, out, c, new Vec3(0, 0, half), UP.scale(half), shown);
        }
    }

    private record Face(Vec3 middle, Vec3 a, Vec3 b, int color) {}

    private static double length(Vec3 v) {
        return v.x * v.x + v.y * v.y + v.z * v.z;
    }

    private static double ease(double t) {
        double x = Math.max(0, Math.min(1, t));
        return x * x * (3 - 2 * x);
    }
}
