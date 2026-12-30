package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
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
    static final long SHOW = 4800;

    private static long screamed; // start time of the last kill that screamed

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

    // a goat scream, once for every kill
    static void sound(long start, long now) {
        float age = (now - start) / (float) SHOW;
        if (start == screamed || age < 0.28F || age > 0.45F) return;
        screamed = start;
        Minecraft.getInstance().getSoundManager()
                .play(SimpleSoundInstance.forUI(SoundEvents.GOAT_SCREAMING_AMBIENT, 1.0F));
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

    static void render(LevelRenderContext context, Vec3 at, float age, Vec3 sideways, Skin theirs) {
        var me = Minecraft.getInstance().player;
        if (me == null || age >= 1) return;
        Skin mine = skin(me);
        double size = Opt.factor("Kill Head Rip", "size");
        double px = 0.9375 / 16 * size; // one skin pixel in blocks
        float fade = Math.max(0, Math.min(1, Math.min(age * 14, (1 - age) * 6)))
                * Opt.factor("Kill Head Rip", "opacity");
        int tint = Opt.fade(0xFFFFFFFF, fade);

        double rise = ease(age / 0.17), reach = ease((age - 0.17) / 0.11), yank = ease((age - 0.45) / 0.31);
        boolean screaming = age > 0.28F && age < 0.45F;
        double shake = screaming ? Math.sin(age * 420) * 0.6 : 0;
        Frame them = Frame.of(at, sideways.scale(-1), px, Math.toRadians(88) * (1 - rise));
        // your copy walks backwards while pulling, so the cheese gets long
        Frame you = Frame.of(at.subtract(sideways.scale((10 + 16 * yank) * px)), sideways, px, 0);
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
            body(matrix, out, them, theirs.slim(), 0, tint);
            for (int layer = 0; layer < 2; layer++) {
                double half = (4 + layer * 0.4) * px;
                box(matrix, out, head, look.scale(half), lookUp.scale(half), lookRight.scale(half),
                        layer * 32, 0, 8, 8, 8, tint);
            }
        });
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
                RenderTypes.entityTranslucent(mine.texture()), (matrix, out) -> {
            body(matrix, out, you, mine.slim(), angle, tint);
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
            if (screaming) scream(matrix, out, you, headFront, age, fade);
            if (age > 0.45F) cheese(matrix, out, them, head, age, yellow);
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
            int tint) {
        double px = f.px();
        int wide = slim ? 3 : 4;
        for (int layer = 0; layer < 2; layer++) {
            double grow = layer * 0.25;
            Vec3 front = f.turn(1, 0), up = f.turn(0, 1);
            box(matrix, out, f.at(0, 18, 0), front.scale((2 + grow) * px), up.scale((6 + grow) * px),
                    f.right().scale((4 + grow) * px), 16, 16 + layer * 16, 8, 12, 4, tint);
            // right leg, then left leg
            box(matrix, out, f.at(0, 6, 2), front.scale((2 + grow) * px), up.scale((6 + grow) * px),
                    f.right().scale((2 + grow) * px), 0, 16 + layer * 16, 4, 12, 4, tint);
            box(matrix, out, f.at(0, 6, -2), front.scale((2 + grow) * px), up.scale((6 + grow) * px),
                    f.right().scale((2 + grow) * px), layer == 0 ? 16 : 0, 48, 4, 12, 4, tint);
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

    private static double ease(double t) {
        double x = Math.max(0, Math.min(1, t));
        return x * x * (3 - 2 * x);
    }
}
