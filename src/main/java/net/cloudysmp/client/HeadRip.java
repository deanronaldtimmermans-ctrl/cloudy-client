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
    private static final long GUN = 2000; // the AK-47 goes first
    static final long SHOW = 10800 - 720 + GUN;
    private static final float RIP = 4800; // how long the pull itself takes, the anvil comes after
    private static final float HIT = 0.95F; // when the anvil reaches the body, in parts of RIP
    private static final float GATHER = 1.3F; // the parts fly back together
    private static final float TRAIN = 1.73F; // the train reaches the body

    private static long screamed; // start time of the last kill that screamed
    private static long clanged; // and of the last one the anvil landed on
    private static long rolled; // the train was heard
    private static long crashed; // and it hit
    private static long firing; // the last kill that was shot at
    private static int fired; // and how many shots you heard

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
        shots(start, now - start);
        if (now - start < GUN) return;
        float age = (now - start - GUN) / RIP + 0.15F;
        trainSound(start, age);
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

    private static void shots(long start, long ms) {
        if (start != firing) {
            firing = start;
            fired = 0;
        }
        if (ms >= 500 && ms < 1700 && fired <= (ms - 500) / 100) {
            fired = (int) ((ms - 500) / 100) + 1;
            play(SimpleSoundInstance.forUI(SoundEvents.GENERIC_EXPLODE, 1.9F));
        }
    }

    private static void trainSound(long start, float age) {
        if (start != rolled && age >= 1.55F) {
            rolled = start;
            play(SimpleSoundInstance.forUI(SoundEvents.MINECART_RIDING, 1.0F));
        }
        if (start != crashed && age >= TRAIN) {
            crashed = start;
            play(SimpleSoundInstance.forUI(SoundEvents.GENERIC_EXPLODE, 1.2F));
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
        float end = (SHOW - GUN) / RIP + 0.15F;
        float ms = part * SHOW;
        float age = (ms - GUN) / RIP + 0.15F; // 1 is the moment the pull is over
        Skin mine = skin(me);
        double size = Opt.factor("Kill Head Rip", "size");
        double px = 0.9375 / 16 * size; // one skin pixel in blocks
        float fade = Math.max(0, Math.min(1, Math.min(ms / 340, (end - age) * 6)))
                * Opt.factor("Kill Head Rip", "opacity");
        int tint = Opt.fade(0xFFFFFFFF, fade);
        if (ms < GUN) {
            shooting(context, at, sideways, theirs, mine, px, fade, ms);
            return;
        }

        double rise = 1, reach = ease((age - 0.17) / 0.11), yank = ease((age - 0.45) / 0.31);
        boolean screaming = age > 0.28F && age < 0.45F;
        double fall = Math.max(0, Math.min(1, (age - 0.83) / (HIT - 0.83)));
        double drop = ease((age - HIT) / 0.03); // the anvil goes through to the ground
        double aside = ease((age - GATHER) / 0.2); // your copy steps off the track
        double walk = yank > 0 && yank < 1 ? Math.sin(yank * Math.PI * 4) * 0.55
                : aside > 0 && aside < 1 ? Math.sin(aside * Math.PI * 4) * 0.55 : 0;
        // away from you, level with the ground; the camera is at 0, 0, 0
        Vec3 across = new Vec3(-sideways.z, 0, sideways.x);
        Vec3 depth = across.x * at.x + across.z * at.z < 0 ? across.scale(-1) : across;
        double shake = screaming ? Math.sin(age * 420) * 0.6 : 0;
        Frame them = Frame.of(at, sideways.scale(-1), px, Math.toRadians(88) * (1 - rise));
        // your copy walks backwards while pulling, so the cheese gets long
        Frame you = Frame.of(at.subtract(sideways.scale((10 + 16 * yank) * px)).add(depth.scale(34 * aside * px)), sideways, px,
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
            else pieces(matrix, out, them, theirs.slim(), age, depth, sideways, tint);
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

        if (age > 0.83F && age < GATHER) { // the anvil
            float solid = fade * (float) Math.min(1, (GATHER - age) * 8);
            // a big anvil; while it falls, faded copies trail above it (motion blur)
            for (int ghost = fall < 1 ? 4 : 0; ghost >= 0; ghost--) {
                double earlier = fall - ghost * 0.055;
                if (earlier < 0) continue;
                Blocks3D anvil = new Blocks3D(px * 1.5);
                anvil(anvil, at, sideways, px * 1.5, earlier, drop, age);
                anvil.submit(context, ghost == 0 ? solid : solid * 0.3F / ghost);
            }
        }
        if (age > GATHER) {
            Blocks3D track = new Blocks3D(px);
            rails(track, at, sideways, depth, px * 1.25);
            track.submit(context, fade * (float) Math.min(1, (age - GATHER) * 8));
        }
        if (age > 1.55F) train(context, at, sideways, depth, px * 1.25, age, fade);
        if (age >= HIT && age < GATHER) rubble(context, at, px, (age - HIT) * RIP / 1000, fade);

        int cheese = Opt.colorIndex("Kill Head Rip") == 0 ? 0xFFE0182D : Opt.color("Kill Head Rip", 0xFFE0182D);
        int yellow = Opt.fade(0xFF000000 | cheese, fade);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            shadow(matrix, out, you.feet(), 7 * px, fade);
            shadow(matrix, out, at, (7 + 4 * fall) * px, fade);
            pool(matrix, out, at, px, 9 + Math.max(0, age - 0.45) * 22, fade * (age < GATHER ? 1 : 0.6F));
            if (age > 0.45F && age < HIT) {
                spray(matrix, out, them.at(0, 24.5, 0), UP, px, age * 9, 70, fade);
            }
            if (age >= HIT && age < HIT + 0.2F) {
                for (int side = -1; side <= 1; side++) {
                    spray(matrix, out, at.add(UP.scale(4 * px)), sideways.scale(side), px, (age - HIT) * 5 + side, 90, fade);
                }
            }
            if (screaming) scream(matrix, out, you, headFront, age, fade);
            if (age > 0.45F && age < HIT) cheese(matrix, out, them, head, age, yellow);
            if (age > TRAIN) chunks(matrix, out, at, sideways, depth, px, (age - TRAIN) * RIP / 1000, fade);
            if (age >= HIT && age < GATHER) {
                impact(matrix, out, at, px, (age - HIT) * RIP / 1000, fade);
                explosion(matrix, out, at, px, (age - HIT) * RIP / 1000, fade);
            }
        });
    }

    // your copy walks up with an AK-47 and empties it into their skin
    private static void shooting(LevelRenderContext context, Vec3 at, Vec3 sideways, Skin theirs, Skin mine,
            double px, float fade, float ms) {
        int tint = Opt.fade(0xFFFFFFFF, fade);
        double up = ease(ms / 450.0); // their skin gets up
        double walk = ease((ms - 1700) / 300.0); // then you step in for the head
        boolean firing = ms >= 500 && ms < 1700;
        int shot = firing ? (int) ((ms - 500) / 100) : ms < 500 ? -1 : 11;
        double kick = firing ? Math.max(0, 1 - ((ms - 500) % 100) / 70.0) : 0;
        Frame them = Frame.of(at.add(sideways.scale(kick * 1.6 * px)), sideways.scale(-1), px,
                Math.toRadians(88) * (1 - up) + kick * 0.16);
        Frame you = Frame.of(at.subtract(sideways.scale((40 - 30 * walk) * px)), sideways, px, -kick * 0.05);
        double aim = Math.toRadians(90) * Math.min(1, ms / 350.0) * (1 - walk);
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
                RenderTypes.entityTranslucent(theirs.texture()), (matrix, out) -> {
            body(matrix, out, them, theirs.slim(), 0, 0, tint);
            head(matrix, out, them.at(0, 28, 0), them.front(), them.turn(0, 1), px, tint);
        });
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
                RenderTypes.entityTranslucent(mine.texture()), (matrix, out) -> {
            body(matrix, out, you, mine.slim(), aim, walk > 0 && walk < 1 ? Math.sin(walk * Math.PI * 4) * 0.55 : 0,
                    tint);
            head(matrix, out, you.at(0, 28, 0), you.front(), UP, px, tint);
        });

        Vec3 forward = you.front(), side = you.right();
        double back = -kick * 1.2;
        if (walk < 0.4) { // the AK-47: along, up, half length, half height, half width
            Blocks3D gun = new Blocks3D(px);
            double[][] parts = {{7, 20.2, 3.5, 1.7, 0.9}, {14, 21.6, 5, 1.4, 1.1}, {20.5, 21.3, 2.8, 1.2, 1.2},
                {27.5, 21.9, 4.5, 0.45, 0.45}, {24, 23, 3.5, 0.35, 0.35}, {31, 23, 0.4, 1.1, 0.3},
                {15, 18.6, 1.3, 2, 0.8}, {16.2, 16.2, 1.4, 1.4, 0.8}, {17.8, 14.4, 1.4, 1, 0.8},
                {10.5, 19, 0.9, 1.6, 0.7}};
            String[] looks = {"spruce_planks", "black_concrete", "spruce_planks", "iron_block", "iron_block",
                "black_concrete", "black_concrete", "black_concrete", "black_concrete", "spruce_planks"};
            for (int i = 0; i < parts.length; i++) {
                double[] p = parts[i];
                gun.box(you.at(p[0] + back, p[1], 1), forward.scale(p[2] * px), UP.scale(p[3] * px),
                        side.scale(p[4] * px), looks[i]);
            }
            if (firing) { // empty shells flying out
                for (int i = 0; i <= shot; i++) {
                    double t = (ms - 500 - i * 100) / 1000.0;
                    if (t > 0.45) continue;
                    gun.box(you.at(14 - 12 * t, 23 + 45 * t - 150 * t * t, 2 + 40 * t),
                            forward.scale(0.9 * px), UP.scale(0.45 * px), side.scale(0.45 * px), "gold_block");
                }
            }
            gun.submit(context, fade);
        }
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            shadow(matrix, out, you.feet(), 7 * px, fade);
            shadow(matrix, out, at, 7 * px, fade);
            if (shot < 0) return;
            Vec3 muzzle = you.at(32.5 + back, 21.9, 1);
            if (kick > 0.45) { // muzzle flash
                for (int ray = 0; ray < 8; ray++) {
                    double a = ray * Math.PI / 4 + shot;
                    Vec3 out1 = UP.scale(Math.cos(a)).add(side.scale(Math.sin(a)));
                    plain(matrix, out, muzzle.add(forward.scale(2.5 * px)).add(out1.scale(2 * px)),
                            out1.scale(2.2 * px), forward.scale(0.9 * px),
                            Opt.fade(ray % 2 == 0 ? 0xFFFFF2A8 : 0xFFFF9A1F, fade));
                }
                Vec3 end = them.at(2.2, 12 + shot * 5 % 13, shot * 7 % 7 - 3);
                Vec3 half = end.subtract(muzzle).scale(0.5);
                plain(matrix, out, muzzle.add(half), half, UP.scale(0.22 * px), Opt.fade(0xFFFFE066, fade));
            }
            for (int i = 0; i <= Math.min(shot, 11); i++) {
                double height = 12 + i * 5 % 13, sideAt = i * 7 % 7 - 3;
                Vec3 hole = them.at(2.45, height, sideAt); // on the front of their body
                plain(matrix, out, hole, them.right().scale(0.9 * px), them.turn(0, 0.9 * px),
                        Opt.fade(0xFF8A0A12, fade));
                plain(matrix, out, hole.add(them.front().scale(0.05 * px)), them.right().scale(0.4 * px),
                        them.turn(0, 0.4 * px), Opt.fade(0xFF1A0204, fade));
                double t = (ms - 500 - i * 100) / 1000.0;
                if (t >= 0 && t < 0.6) {
                    spray(matrix, out, them.at(-2.5, height, sideAt), sideways, px, t * 1.6 + i, 30, fade);
                }
            }
            pool(matrix, out, at, px, Math.min(9, Math.max(0, ms - 600) / 110.0), fade);
        });
    }

    private static void head(PoseStack.Pose matrix, VertexConsumer out, Vec3 c, Vec3 front, Vec3 up, double px,
            int tint) {
        Vec3 right = new Vec3(-front.z, 0, front.x);
        for (int layer = 0; layer < 2; layer++) {
            double half = (4 + layer * 0.4) * px;
            box(matrix, out, c, front.scale(half), up.scale(half), right.scale(half), layer * 32, 0, 8, 8, 8, tint);
        }
    }

    // square red bits bursting out of a spot, like block particles; "time" keeps counting up
    private static void spray(PoseStack.Pose matrix, VertexConsumer out, Vec3 from, Vec3 way, double px,
            double time, int count, float fade) {
        Vec3 across = new Vec3(-way.z, 0, way.x);
        if (length(across) < 0.01) across = new Vec3(1, 0, 0);
        Vec3 other = new Vec3(-across.z, 0, across.x);
        for (int i = 0; i < count; i++) {
            double life = ((time + i * 0.618) % 1 + 1) % 1;
            double a = i * 2.39996, wide = (2 + i % 7) * life;
            Vec3 c = from.add(way.scale((18 + i % 5 * 4) * life * px))
                    .add(across.scale(Math.cos(a) * wide * px))
                    .add(other.scale(Math.sin(a) * wide * px))
                    .add(UP.scale((Math.sin(a) * 4 * life - 16 * life * life) * px));
            double half = (0.35 + i % 3 * 0.3) * px * (1 - life * 0.5);
            int color = Opt.fade(i % 3 == 0 ? 0xFF6E0710 : 0xFFD1101E, fade * (float) (1 - life * life));
            plain(matrix, out, c, new Vec3(half, 0, 0), UP.scale(half), color);
            plain(matrix, out, c, new Vec3(0, 0, half), UP.scale(half), color);
        }
    }

    // a red puddle that grows under them
    private static void pool(PoseStack.Pose matrix, VertexConsumer out, Vec3 feet, double px, double size,
            float fade) {
        if (size <= 0) return;
        for (int i = 0; i < 26; i++) {
            double a = i * 2.39996, far = Math.sqrt(i / 26.0) * Math.min(size, 24);
            double half = (2 + i % 4) * Math.min(1, size / 9) * px;
            plain(matrix, out, feet.add(new Vec3(Math.cos(a) * far * px, 0.02 + i * 0.0002, Math.sin(a) * far * px)),
                    new Vec3(half, 0, 0), new Vec3(0, 0, half), Opt.fade(0xD87A0812, fade));
        }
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

    // a real anvil with the real anvil textures, dropping on the body
    private static void anvil(Blocks3D blocks, Vec3 at, Vec3 front, double px, double fall, double drop,
            float age) {
        double bottom = fall < 1 ? 60 - 44 * fall * fall : 16 * (1 - drop); // in anvil pixels, the body is 16 high
        double bounce = age > HIT + 0.035F && age < HIT + 0.09F
                ? Math.sin((age - HIT - 0.035) / 0.055 * Math.PI) * 2.5 : 0;
        Vec3 right = new Vec3(-front.z, 0, front.x);
        // from, to, half width, half length in anvil pixels
        double[][] parts = {{0, 4, 6, 6}, {4, 5, 4, 5}, {5, 10, 2, 4}, {10, 15.9, 5, 8}};
        for (double[] part : parts) {
            Vec3 c = at.add(UP.scale((bottom + bounce + (part[0] + part[1]) / 2) * px));
            blocks.box(c, front.scale(part[3] * px), UP.scale((part[1] - part[0]) / 2 * px),
                    right.scale(part[2] * px), "anvil");
        }
        // the worn top plate
        blocks.box(at.add(UP.scale((bottom + bounce + 15.95) * px)), front.scale(8 * px), UP.scale(0.05 * px),
                right.scale(5 * px), "anvil_top");
    }

    // the body bursts, flies back together on the track, and bursts again when the train hits it
    private static void pieces(PoseStack.Pose matrix, VertexConsumer out, Frame f, boolean slim, float age,
            Vec3 depth, Vec3 along, int tint) {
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
            double t = Math.min((Math.min(age, GATHER) - HIT) * RIP / 1000, landing);
            double height = Math.max(floor, p[0] + p[8] * t - gravity * t * t / 2);
            Vec3 middle = f.at(p[7] * t, height, p[1] + p[9] * t);
            // a few turns in the air, ending on its side
            double spin = (Math.PI / 2 + (i % 2 == 0 ? 2 : -2) * Math.PI) * t / landing;
            Vec3 up = UP.scale(Math.cos(spin)).add(f.right().scale(Math.sin(spin)));
            Vec3 front = f.front();
            // lying on its back across the rails
            Vec3 bed = f.feet().add(depth.scale((p[0] - 12) * px)).add(along.scale(p[1] * px))
                    .add(UP.scale(3 * px));
            if (age >= GATHER) {
                double k = ease((age - GATHER) / 0.2);
                middle = mix(middle, bed, k).add(UP.scale(Math.sin(k * Math.PI) * 16 * px));
                up = unit(mix(up, depth, k), depth);
                front = unit(mix(front, UP, k), UP);
            }
            if (age >= TRAIN) {
                double s = (age - TRAIN) * RIP / 1000;
                double rise = 70 + i * 11;
                double stop = (rise + Math.sqrt(rise * rise + 2 * gravity)) / gravity;
                double q = Math.min(s, stop);
                middle = bed.add(along.scale((30 + i * 9) * q * px))
                        .add(depth.scale((i % 2 == 0 ? 1 : -1) * (14 + i * 8) * q * px))
                        .add(UP.scale(Math.max(-1, rise * q - gravity * q * q / 2) * px));
                double turn = (i % 2 == 0 ? 4 : -4) * Math.PI * q / stop;
                up = depth.scale(Math.cos(turn)).add(UP.scale(Math.sin(turn)));
                front = UP.scale(Math.cos(turn)).subtract(depth.scale(Math.sin(turn)));
            }
            Vec3 right = unit(cross(front, up), f.right());
            for (int layer = 0; layer < 2; layer++) {
                double grow = layer * 0.25;
                box(matrix, out, middle, front.scale((2 + grow) * px), up.scale((6 + grow) * px),
                        right.scale((p[2] / 2 + grow) * px), (int) p[3 + layer * 2], (int) p[4 + layer * 2],
                        (int) p[2], 12, 4, tint);
            }
        }
    }

    private static Vec3 mix(Vec3 a, Vec3 b, double k) {
        return a.add(b.subtract(a).scale(k));
    }

    private static Vec3 unit(Vec3 v, Vec3 fallback) {
        double long_ = Math.sqrt(length(v));
        return long_ < 1.0E-4 ? fallback : v.scale(1 / long_);
    }

    private static Vec3 cross(Vec3 a, Vec3 b) {
        return new Vec3(a.y * b.z - a.z * b.y, a.z * b.x - a.x * b.z, a.x * b.y - a.y * b.x);
    }

    // a box of one colour, a bit lighter on top and darker on the sides
    private static void solid(List<Face> faces, Vec3 c, Vec3 x, Vec3 y, Vec3 z, int color) {
        faces.add(new Face(c.add(x), y, z, darker(color, 0.75)));
        faces.add(new Face(c.subtract(x), y, z, darker(color, 0.75)));
        faces.add(new Face(c.add(z), x, y, darker(color, 0.9)));
        faces.add(new Face(c.subtract(z), x, y, darker(color, 0.65)));
        faces.add(new Face(c.add(y), x, z, color));
        faces.add(new Face(c.subtract(y), x, z, darker(color, 0.5)));
    }

    private static int darker(int color, double by) {
        int red = (int) ((color >> 16 & 255) * by), green = (int) ((color >> 8 & 255) * by);
        return color & 0xFF000000 | red << 16 | green << 8 | (int) ((color & 255) * by);
    }

    private static void draw(PoseStack.Pose matrix, VertexConsumer out, List<Face> faces, float fade) {
        faces.sort((a, b) -> Double.compare(length(b.middle()), length(a.middle()))); // far ones first
        for (Face face : faces) {
            plain(matrix, out, face.middle(), face.a(), face.b(), Opt.fade(face.color(), fade));
        }
    }

    private static void rails(Blocks3D blocks, Vec3 at, Vec3 along, Vec3 depth, double px) {
        for (int i = -10; i <= 10; i++) { // wooden sleepers
            blocks.box(at.add(along.scale(i * 12 * px)).add(UP.scale(0.4 * px)), along.scale(2.5 * px),
                    UP.scale(0.4 * px), depth.scale(13 * px), "spruce_planks");
        }
        for (int side = -1; side <= 1; side += 2) {
            blocks.box(at.add(depth.scale(side * 8 * px)).add(UP.scale(1.5 * px)), along.scale(125 * px),
                    UP.scale(0.8 * px), depth.scale(0.9 * px), "iron_block");
        }
    }

    // a steam locomotive with two wagons, a head light, sparks and motion blur
    private static void train(LevelRenderContext context, Vec3 at, Vec3 along, Vec3 depth, double px, float age,
            float fade) {
        double nose = -150 + (age - 1.55) * 800; // where the front of the train is, in pixels
        if (nose > 260) return;
        float shown = fade * (float) Math.max(0, Math.min(1, (230 - nose) / 60));
        for (int ghost = 3; ghost >= 0; ghost--) { // faded copies behind it: motion blur
            double n = nose - ghost * 9;
            Blocks3D blocks = new Blocks3D(px);
            Vec3 zero = at.add(along.scale(n * px));
            // behind the front, height, side, half length, half height, half width
            part(blocks, zero, along, depth, px, 30, 8, 0, 29, 1.5, 9, "black_concrete"); // frame
            part(blocks, zero, along, depth, px, 1.5, 9, 0, 1.5, 3, 11, "red_concrete"); // buffer beam
            for (int bar = -2; bar <= 2; bar++) { // cow catcher
                part(blocks, zero, along, depth, px, -1.5, 4, bar * 4.5, 2, 3, 0.8, "iron_block");
            }
            for (int turn = 0; turn < 4; turn++) { // round boiler out of four turned boxes
                double angle = Math.PI / 8 * turn * 2;
                Vec3 y = UP.scale(Math.cos(angle)).add(depth.scale(Math.sin(angle)));
                Vec3 z = depth.scale(Math.cos(angle)).subtract(UP.scale(Math.sin(angle)));
                Vec3 middle = zero.add(along.scale(-19 * px)).add(UP.scale(18.5 * px));
                blocks.box(middle, along.scale((15 - turn * 0.02) * px), y.scale(9 * px), z.scale(3.8 * px),
                        "polished_blackstone");
                for (double band : new double[] {5, 19, 32}) {
                    blocks.box(zero.add(along.scale(-band * px)).add(UP.scale(18.5 * px)), along.scale((1 - turn * 0.02) * px),
                            y.scale(9.5 * px), z.scale(4 * px), "gold_block");
                }
            }
            part(blocks, zero, along, depth, px, 3, 18.5, 0, 0.8, 4, 4, "iron_block"); // front door
            part(blocks, zero, along, depth, px, 6, 29, 0, 2, 2.5, 2, "yellow_concrete"); // lamp
            part(blocks, zero, along, depth, px, 14, 31, 0, 3, 5, 3, "black_concrete"); // chimney
            part(blocks, zero, along, depth, px, 14, 37, 0, 4.5, 1.5, 4.5, "black_concrete");
            part(blocks, zero, along, depth, px, 25, 29, 0, 3, 2.5, 3, "gold_block"); // steam dome
            part(blocks, zero, along, depth, px, 43, 15, 0, 9, 7, 11, "red_concrete"); // cab
            for (int side = -1; side <= 1; side += 2) {
                for (double post : new double[] {35, 51}) {
                    part(blocks, zero, along, depth, px, post, 27, side * 10, 1, 5, 1, "red_concrete");
                }
                part(blocks, zero, along, depth, px, 43, 27, side * 10, 7, 5, 0.3, "light_blue_concrete");
            }
            part(blocks, zero, along, depth, px, 43, 33.5, 0, 11, 1.5, 13, "black_concrete"); // roof
            part(blocks, zero, along, depth, px, 57, 8, 0, 3, 1, 2, "iron_block"); // coupling
            part(blocks, zero, along, depth, px, 84, 8, 0, 25, 1.5, 9, "black_concrete"); // wagon
            part(blocks, zero, along, depth, px, 84, 11, 0, 25, 1.5, 11, "spruce_planks");
            for (int side = -1; side <= 1; side += 2) {
                part(blocks, zero, along, depth, px, 84, 18, side * 10, 25, 6, 1, "oak_planks");
                part(blocks, zero, along, depth, px, 84 + side * 24, 18, 0, 1, 6, 9, "oak_planks");
            }
            part(blocks, zero, along, depth, px, 84, 16, 0, 23, 5, 9, "coal_block");
            double roll = n / 5.5;
            for (double wheel : new double[] {10, 24, 42, 68, 100}) {
                for (int side = -1; side <= 1; side += 2) {
                    Vec3 middle = zero.add(along.scale(-wheel * px)).add(UP.scale(5.5 * px))
                            .add(depth.scale(side * 10.5 * px));
                    for (int turn = 0; turn < 3; turn++) { // three turned squares make a round wheel
                        double angle = roll + Math.PI / 6 * turn;
                        Vec3 x = along.scale(Math.cos(angle)).add(UP.scale(Math.sin(angle)));
                        Vec3 y = UP.scale(Math.cos(angle)).subtract(along.scale(Math.sin(angle)));
                        blocks.box(middle, x.scale(3.9 * px), y.scale(3.9 * px), depth.scale((1 - turn * 0.05) * px),
                                "polished_blackstone");
                    }
                    blocks.box(middle.add(depth.scale(side * 1.1 * px)), along.scale(1.2 * px), UP.scale(1.2 * px),
                            depth.scale(0.4 * px), "iron_block");
                }
            }
            for (int side = -1; side <= 1; side += 2) { // the rod that drives the wheels
                double x = 17 - Math.cos(roll) * 2, y = 5.5 + Math.sin(roll) * 2;
                part(blocks, zero, along, depth, px, x + 8, y, side * 12.3, 17, 0.7, 0.4, "iron_block");
            }
            // a second wagon with windows
            part(blocks, zero, along, depth, px, 140, 8, 0, 27, 1.5, 9, "black_concrete");
            part(blocks, zero, along, depth, px, 112, 8, 0, 4, 0.8, 1.5, "iron_block");
            part(blocks, zero, along, depth, px, 140, 14, 0, 26, 5, 10.5, "dark_oak_planks");
            part(blocks, zero, along, depth, px, 140, 22, 0, 25, 3, 10, "light_blue_concrete");
            part(blocks, zero, along, depth, px, 140, 27, 0, 28, 2, 12, "red_concrete");
            for (int post = -2; post <= 2; post++) {
                part(blocks, zero, along, depth, px, 140 + post * 12.5, 22, 0, 1.2, 3.1, 10.6, "dark_oak_planks");
            }
            for (double wheel : new double[] {122, 134, 150, 162}) {
                for (int side = -1; side <= 1; side += 2) {
                    part(blocks, zero, along, depth, px, wheel, 5.5, side * 10.5, 3.5, 3.5, 1, "polished_blackstone");
                }
            }
            blocks.submit(context, ghost == 0 ? shown : shown * 0.28F / ghost);
        }
        Vec3 zero = at.add(along.scale(nose * px));
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            for (int puff = 0; puff < 14; puff++) { // chimney smoke
                double grown = puff + (age * 30 % 1);
                double half = (2.5 + grown * 0.6) * px;
                Vec3 c = zero.add(along.scale(-(14 + grown * 9) * px))
                        .add(UP.scale((41 + grown * 2.6 + Math.sin(puff * 2.4) * 2) * px))
                        .add(depth.scale(Math.cos(puff * 2.4) * 3 * px));
                int color = Opt.fade(0xFFD6D6D6, shown * (float) (0.5 * (1 - grown / 15)));
                plain(matrix, out, c, along.scale(half), UP.scale(half), color);
                plain(matrix, out, c, depth.scale(half), UP.scale(half), color);
                plain(matrix, out, c, along.scale(half), depth.scale(half), color);
            }
            // the head light
            Vec3 lamp = zero.add(along.scale(-3 * px)).add(UP.scale(29 * px));
            for (int layer = 1; layer <= 3; layer++) {
                Vec3 far = lamp.add(along.scale(layer * 24 * px)).subtract(UP.scale(layer * 5 * px));
                int glow = Opt.fade(0xFFFFE9A0, shown * 0.16F);
                for (Vec3 spread : new Vec3[] {UP.scale(layer * 5 * px), depth.scale(layer * 6 * px)}) {
                    for (Vec3 corner : new Vec3[] {lamp, far.add(spread), far.subtract(spread), lamp}) {
                        out.addVertex(matrix, (float) corner.x, (float) corner.y, (float) corner.z).setColor(glow);
                    }
                }
            }
            // sparks off the rails and lines of speed
            for (int i = 0; i < 40; i++) {
                double life = (age * 22 + i * 0.137) % 1;
                double wheel = new double[] {10, 24, 42, 68, 100}[i % 5];
                Vec3 c = zero.add(along.scale(-(wheel + 4 + life * 16) * px))
                        .add(UP.scale((1.5 + life * 7 * (i % 3 + 1) / 2.0) * px))
                        .add(depth.scale((i % 2 == 0 ? 1 : -1) * (11 + life * 4) * px));
                plain(matrix, out, c, along.scale(1.6 * px), UP.scale(0.35 * px),
                        Opt.fade(i % 3 == 0 ? 0xFFFFFFFF : 0xFFFFB428, shown * (float) (1 - life)));
            }
            for (int i = 0; i < 14; i++) {
                double life = (age * 9 + i * 0.21) % 1;
                Vec3 c = zero.add(along.scale(-(40 + i * 11 + life * 60) * px))
                        .add(UP.scale((6 + i * 7 % 30) * px)).add(depth.scale((i % 2 == 0 ? 13 : -13) * px));
                plain(matrix, out, c, along.scale(16 * px), UP.scale(0.25 * px),
                        Opt.fade(0xFFFFFFFF, shown * (float) (0.55 * (1 - life))));
            }
        });
    }

    private static void part(Blocks3D blocks, Vec3 zero, Vec3 along, Vec3 depth, double px, double back,
            double height, double side, double halfLong, double halfHigh, double halfWide, String texture) {
        blocks.box(zero.add(along.scale(-back * px)).add(UP.scale(height * px)).add(depth.scale(side * px)),
                along.scale(halfLong * px), UP.scale(halfHigh * px), depth.scale(halfWide * px), texture);
    }

    // little red and dark blocks that fly off when the train hits
    private static void chunks(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, Vec3 along, Vec3 depth,
            double px, double seconds, float fade) {
        List<Face> faces = new ArrayList<>();
        for (int i = 0; i < 34; i++) {
            double rise = 45 + i * 37 % 60, gravity = 130;
            double q = Math.min(seconds, 2 * rise / gravity);
            Vec3 c = at.add(along.scale((i * 23 % 70 - 15) * q * px)).add(depth.scale((i * 41 % 60 - 30) * q * px))
                    .add(UP.scale((2 + rise * q - gravity * q * q / 2) * px));
            double turn = q * (5 + i % 4), size = (1.3 + i % 3 * 0.5) * px;
            Vec3 x = along.scale(Math.cos(turn)).add(UP.scale(Math.sin(turn)));
            Vec3 y = UP.scale(Math.cos(turn)).subtract(along.scale(Math.sin(turn)));
            solid(faces, c, x.scale(size), y.scale(size), depth.scale(size),
                    i % 4 == 0 ? 0xFF5A1015 : i % 7 == 0 ? 0xFFD9D4C4 : 0xFFB0171F);
        }
        draw(matrix, out, faces, fade);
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

    // a shock ring and cracks in the ground where the anvil lands
    private static void impact(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, double px, double seconds,
            float fade) {
        float left = (float) Math.max(0, 1 - seconds / 1.6) * fade;
        for (int i = 0; i < 11; i++) {
            double angle = i * 0.58 + 0.2;
            Vec3 last = at.add(UP.scale(0.03));
            for (int part = 1; part <= 4; part++) {
                double bend = angle + (part % 2 == 0 ? 0.22 : -0.18);
                double far = part * (5 + i % 3 * 1.5) * px;
                Vec3 next = at.add(new Vec3(Math.cos(bend) * far, 0.03, Math.sin(bend) * far));
                Vec3 half = next.subtract(last).scale(0.5);
                double thick = (1.1 - part * 0.2) * px;
                Vec3 across = new Vec3(-Math.sin(bend) * thick, 0, Math.cos(bend) * thick);
                plain(matrix, out, last.add(half), half, across, Opt.fade(0xFF101010, left));
                last = next;
            }
        }
        double ring = seconds / 0.45;
        if (ring >= 1) return;
        double radius = (8 + ring * 70) * px;
        for (int i = 0; i < 48; i++) {
            double angle = Math.PI * 2 * i / 48;
            Vec3 c = at.add(new Vec3(Math.cos(angle) * radius, 0.06, Math.sin(angle) * radius));
            Vec3 out1 = new Vec3(Math.cos(angle) * 3 * px, 0, Math.sin(angle) * 3 * px);
            Vec3 round = new Vec3(-Math.sin(angle) * radius * 0.066, 0, Math.cos(angle) * radius * 0.066);
            plain(matrix, out, c, out1, round, Opt.fade(0xFFFFFFFF, (float) (1 - ring) * fade));
        }
    }

    // lumps of stone thrown up by the anvil
    private static void rubble(LevelRenderContext context, Vec3 at, double px, double seconds, float fade) {
        Blocks3D blocks = new Blocks3D(px);
        for (int i = 0; i < 18; i++) {
            double around = i * 2.39996, speed = 18 + i % 5 * 6, rise = 40 + i * 29 % 45, gravity = 130;
            double q = Math.min(seconds, 2 * rise / gravity);
            double far = (10 + speed * q) * px;
            Vec3 c = at.add(new Vec3(Math.cos(around) * far, (1.5 + rise * q - gravity * q * q / 2) * px,
                    Math.sin(around) * far));
            double turn = q * (6 + i % 4), half = (1.2 + i % 3 * 0.7) * px;
            Vec3 x = new Vec3(Math.cos(turn) * half, Math.sin(turn) * half, 0);
            Vec3 y = new Vec3(-Math.sin(turn) * half, Math.cos(turn) * half, 0);
            blocks.box(c, x, y, new Vec3(0, 0, half), i % 2 == 0 ? "cobblestone" : "stone");
        }
        blocks.submit(context, fade * (float) Math.max(0, Math.min(1, (2 - seconds) * 2)));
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
