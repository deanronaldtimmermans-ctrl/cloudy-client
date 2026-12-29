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
    static final String[] NAMES = {"Kill Lightning", "Kill Burst", "Kill Soul"};
    private static final long WINDOW = 5000; // a death this soon after your hit counts

    private record Kill(Vec3 at, long start) {}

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
                KILLS.add(new Kill(target.getPosition(1.0F), now));
                return true;
            });
            KILLS.removeIf(kill -> now - kill.start() > 1600);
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
                float age = Math.min(1.0F, (now - kill.start()) / 1600.0F);
                if (Settings.on("Kill Lightning")) lightning(matrix, out, at, age, kill.start());
                if (Settings.on("Kill Burst")) burst(matrix, out, at, age);
                if (Settings.on("Kill Soul")) soul(matrix, out, at, age);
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

    private static void lightning(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age, long seed) {
        if (age > 0.45F) return;
        double size = Opt.factor("Kill Lightning", "size");
        java.util.Random random = new java.util.Random(seed + (long) (age * 14)); // flickers
        double[] from = {at.x, at.y, at.z};
        for (int i = 1; i <= 9; i++) {
            double[] to = {at.x + (random.nextDouble() - 0.5) * 1.1 * size, at.y + i * 0.9,
                at.z + (random.nextDouble() - 0.5) * 1.1 * size};
            float fade = 1 - age / 0.45F;
            beam(matrix, out, from, to, 0.16 * size, color("Kill Lightning", 0xFF9B5CFF, fade * 0.55F));
            beam(matrix, out, from, to, 0.05 * size, color("Kill Lightning", 0xFFFFFFFF, fade));
            from = to;
        }
    }

    private static void burst(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age) {
        double size = Opt.factor("Kill Burst", "size");
        int sparks = 60;
        for (int i = 0; i < sparks; i++) {
            // spread the directions evenly over a ball
            double up = 1 - 2 * (i + 0.5) / sparks, around = i * 2.39996;
            double flat = Math.sqrt(1 - up * up);
            double far = (1 - (1 - age) * (1 - age)) * 2.6 * size, near = far * 0.75;
            double dx = Math.cos(around) * flat, dy = up, dz = Math.sin(around) * flat;
            double drop = age * age * 1.2;
            beam(matrix, out, new double[] {at.x + dx * near, at.y + 1 + dy * near - drop, at.z + dz * near},
                    new double[] {at.x + dx * far, at.y + 1 + dy * far - drop, at.z + dz * far}, 0.035 * size,
                    color("Kill Burst", i % 3 == 0 ? 0xFFFFE9A8 : 0xFFFF5CB8, 1 - age));
        }
    }

    // a ghostly column with rings floating up
    private static void soul(PoseStack.Pose matrix, VertexConsumer out, Vec3 at, float age) {
        double size = Opt.factor("Kill Soul", "size");
        int parts = 24;
        for (int ring = 0; ring < 4; ring++) {
            double y = at.y + age * 3.5 + ring * 0.35;
            double radius = (0.55 - ring * 0.1) * size;
            int color = color("Kill Soul", 0xFF7DF9FF, (1 - age) * (1 - ring * 0.18F));
            for (int i = 0; i < parts; i++) {
                double a = Math.PI * 2 * i / parts, b = Math.PI * 2 * (i + 1) / parts;
                point(matrix, out, at.x + Math.cos(a) * radius, y, at.z + Math.sin(a) * radius, color);
                point(matrix, out, at.x + Math.cos(b) * radius, y, at.z + Math.sin(b) * radius, color);
                point(matrix, out, at.x + Math.cos(b) * radius, y + 0.1, at.z + Math.sin(b) * radius, color);
                point(matrix, out, at.x + Math.cos(a) * radius, y + 0.1, at.z + Math.sin(a) * radius, color);
            }
        }
    }
}
