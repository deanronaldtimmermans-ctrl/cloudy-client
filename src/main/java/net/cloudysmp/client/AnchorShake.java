package net.cloudysmp.client;

import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

// when a charged respawn anchor near you blows up, your view and the ground shake
public final class AnchorShake {
    private static final int RANGE = 11;
    private static final long SHOW = 1100;
    private static final Set<BlockPos> ANCHORS = new HashSet<>();
    private static Object world;
    private static Vec3 boom;
    private static long started;
    private static double strength;
    private static int ticks;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            var p = mc.player;
            var level = mc.level;
            if (p == null || level == null || level != world) {
                ANCHORS.clear();
                world = level;
                boom = null;
                return;
            }
            if (!Settings.on("Anchor Shake")) {
                ANCHORS.clear();
                return;
            }
            BlockPos me = p.blockPosition();
            ANCHORS.removeIf(pos -> {
                if (level.getBlockState(pos).is(Blocks.RESPAWN_ANCHOR)) return false;
                double x = pos.getX() + 0.5, y = pos.getY(), z = pos.getZ() + 0.5;
                double far = Math.sqrt((x - p.getX()) * (x - p.getX()) + (y - p.getY()) * (y - p.getY())
                        + (z - p.getZ()) * (z - p.getZ()));
                if (far <= RANGE + 2) {
                    boom = new Vec3(x, y, z);
                    strength = Math.max(0.35, 1 - far / 16);
                    started = System.currentTimeMillis();
                }
                return true;
            });
            if ((ticks++ & 1) == 1) return;
            BlockPos.MutableBlockPos spot = new BlockPos.MutableBlockPos();
            for (int x = -RANGE; x <= RANGE; x++) {
                for (int y = -5; y <= 5; y++) {
                    for (int z = -RANGE; z <= RANGE; z++) {
                        spot.set(me.getX() + x, me.getY() + y, me.getZ() + z);
                        var state = level.getBlockState(spot);
                        if (!state.is(Blocks.RESPAWN_ANCHOR)) continue;
                        BlockPos found = new BlockPos(spot.getX(), spot.getY(), spot.getZ());
                        // an empty anchor can't explode
                        if (String.valueOf(state).contains("charges=0")) ANCHORS.remove(found);
                        else ANCHORS.add(found);
                    }
                }
            }
        });
    }

    // how many degrees the camera is off right now; wave picks left/right or up/down
    public static float shake(int wave) {
        if (boom == null || !Settings.on("Anchor Shake")) return 0;
        long age = System.currentTimeMillis() - started;
        if (age > SHOW) return 0;
        double left = 1 - age / (double) SHOW;
        double speed = wave == 0 ? 0.071 : 0.093;
        return (float) (Math.sin(age * speed + wave * 1.7) * 3.2 * left * left * strength
                * Opt.factor("Anchor Shake", "size"));
    }

    static void render(LevelRenderContext context) {
        if (boom == null || !Settings.on("Anchor Shake")) return;
        double age = (System.currentTimeMillis() - started) / (double) SHOW;
        if (age > 1) return;
        float fade = (float) (1 - age) * Opt.factor("Anchor Shake", "opacity");
        Vec3 at = boom.subtract(context.levelState().cameraRenderState.pos);
        int ring = Opt.color("Anchor Shake", 0xFFB44CF0) & 0xFFFFFF;
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            // two rings running over the ground
            for (int wave = 0; wave < 2; wave++) {
                double t = age * 2.2 - wave * 0.25;
                if (t <= 0 || t >= 1) continue;
                double radius = t * RANGE;
                int color = (int) (220 * (1 - t)) << 24 | (wave == 0 ? 0xFFFFFF : ring);
                for (int i = 0; i < 64; i++) {
                    double a = Math.PI * 2 * i / 64, b = Math.PI * 2 * (i + 1) / 64;
                    double[][] corners = {{a, radius - 0.45}, {a, radius}, {b, radius}, {b, radius - 0.45}};
                    for (double[] c : corners) {
                        double r = Math.max(0, c[1]);
                        out.addVertex(matrix, (float) (at.x + Math.cos(c[0]) * r), (float) (at.y + 0.04),
                                (float) (at.z + Math.sin(c[0]) * r)).setColor(color);
                    }
                }
            }
            // bits of the ground jumping up all around
            for (int i = 0; i < 140; i++) {
                double around = i * 2.39996, far = Math.sqrt((i + 0.5) / 140) * RANGE;
                double hop = Math.abs(Math.sin(age * 16 - far * 0.9 + i)) * 0.45 * (1 - age);
                double x = at.x + Math.cos(around) * far, y = at.y + 0.05 + hop, z = at.z + Math.sin(around) * far;
                double half = 0.07 + i % 4 * 0.025;
                int color = (int) (230 * fade) << 24 | (i % 3 == 0 ? 0x8A8A8A : i % 3 == 1 ? 0x5E5E66 : ring);
                double[][] quad = {{-half, -half}, {-half, half}, {half, half}, {half, -half}};
                for (double[] q : quad) {
                    out.addVertex(matrix, (float) (x + q[0]), (float) (y + q[1]), (float) z).setColor(color);
                }
                for (double[] q : quad) {
                    out.addVertex(matrix, (float) x, (float) (y + q[1]), (float) (z + q[0])).setColor(color);
                }
            }
        });
    }
}
