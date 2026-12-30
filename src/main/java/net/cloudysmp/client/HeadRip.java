package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

// Their skin stands up, a copy of you (in your skin) pulls the head off and holds it up. Only you see it.
final class HeadRip {
    static final long SHOW = 3500;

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

        double rise = ease(age / 0.22), reach = ease((age - 0.22) / 0.16), yank = ease((age - 0.52) / 0.13);
        double shake = age > 0.38 && age < 0.52 ? Math.sin(age * 420) * 0.6 : 0;
        Frame them = Frame.of(at, sideways.scale(-1), px, Math.toRadians(88) * (1 - rise));
        Frame you = Frame.of(at.subtract(sideways.scale(10 * px)), sideways, px, 0);
        double angle = Math.toRadians(115 * reach + 60 * yank);

        // their head: on the neck until the pull, then in your hands
        Vec3 neck = them.at(shake, 28, 0);
        Vec3 held = you.at(1, 36, 0);
        Vec3 head = neck.add(held.subtract(neck).scale(yank));
        double length = Math.max(0.001, Math.hypot(head.x, head.z)); // the camera is at 0, 0, 0
        Vec3 look = yank > 0 ? new Vec3(-head.x / length, 0, -head.z / length) : them.front;
        Vec3 lookUp = yank > 0 ? UP : them.turn(0, 1);
        Vec3 lookRight = new Vec3(-look.z, 0, look.x);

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
                box(matrix, out, you.at(0, 28, 0), you.front.scale(half), UP.scale(half), you.right.scale(half),
                        layer * 32, 0, 8, 8, 8, tint);
            }
        });

        if (age <= 0.52F) return;
        int red = Opt.fade(0xFFE0182D, fade);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            // a red square on the neck and a few red pixels popping out of it
            plain(matrix, out, them.at(0, 24.6, 0), them.front.scale(2 * px), them.right.scale(2 * px), red);
            if (age > 0.85F) return;
            double t = (age - 0.52) / 0.33;
            for (int i = 0; i < 16; i++) {
                double around = i * 2.39996, far = t * (6 + (i % 4) * 2);
                Vec3 bit = them.at(Math.cos(around) * far, 25 + t * (20 + (i % 3) * 5) - t * t * 30,
                        Math.sin(around) * far);
                int color = Opt.fade(red, (float) (1 - t));
                plain(matrix, out, bit, them.right.scale(0.7 * px), UP.scale(0.7 * px), color);
                plain(matrix, out, bit, them.front.scale(0.7 * px), UP.scale(0.7 * px), color);
            }
        });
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
