package net.cloudysmp.client;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

// a pink circle on the ground where you jump
final class JumpCircle {
    private static final long SHOW = 900;

    private record Jump(Vec3 at, long start) {}

    private static final List<Jump> JUMPS = new ArrayList<>();
    private static boolean grounded;
    private static Vec3 ground;

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            var p = mc.player;
            if (p == null) {
                JUMPS.clear();
                grounded = false;
                return;
            }
            boolean now = p.onGround();
            if (grounded && !now && p.getDeltaMovement().y > 0 && Settings.on("Jump Circle")) {
                JUMPS.add(new Jump(ground, System.currentTimeMillis()));
            }
            grounded = now;
            if (now) ground = p.getPosition(1.0F);
            JUMPS.removeIf(jump -> System.currentTimeMillis() - jump.start() > SHOW);
        });
    }

    static void render(LevelRenderContext context) {
        if (JUMPS.isEmpty() || !Settings.on("Jump Circle")) return;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        int picked = Opt.colorIndex("Jump Circle") == 0 ? 0xFFFF4FC3 : Opt.color("Jump Circle", 0xFFFF4FC3);
        double size = Opt.factor("Jump Circle", "size"), speed = Opt.factor("Jump Circle", "speed");
        float opacity = Opt.factor("Jump Circle", "opacity");
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                (matrix, out) -> {
            for (Jump jump : JUMPS) {
                double t = (System.currentTimeMillis() - jump.start()) / (double) SHOW;
                double grown = 1 - Math.pow(1 - Math.min(1, t * speed), 3);
                double radius = (0.25 + grown * 0.9) * size;
                float fade = (float) Math.max(0, 1 - t) * opacity;
                Vec3 at = jump.at().subtract(camera);
                // a bright rim with a soft glow inside and outside
                double[][] bands = {{radius - 0.22, radius - 0.05, 0, 0.55}, {radius - 0.05, radius, 1, 1},
                    {radius, radius + 0.1, 0.55, 0}};
                for (double[] band : bands) {
                    for (int i = 0; i < 48; i++) {
                        double a = Math.PI * 2 * i / 48, b = Math.PI * 2 * (i + 1) / 48;
                        double[][] corners = {{a, band[0], band[2]}, {a, band[1], band[3]},
                            {b, band[1], band[3]}, {b, band[0], band[2]}};
                        for (double[] c : corners) {
                            double r = Math.max(0, c[1]);
                            out.addVertex(matrix, (float) (at.x + Math.cos(c[0]) * r), (float) (at.y + 0.03),
                                    (float) (at.z + Math.sin(c[0]) * r))
                                    .setColor(Opt.fade(0xFF000000 | picked, fade * (float) c[2]));
                        }
                    }
                }
            }
        });
    }
}
