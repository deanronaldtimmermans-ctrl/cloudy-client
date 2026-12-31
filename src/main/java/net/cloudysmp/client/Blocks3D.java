package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

// boxes wearing real Minecraft block textures, one texture pixel for every 1/16 block
final class Blocks3D {
    private record Quad(Vec3[] corners, float u, float v, Vec3 normal) {}

    private final Map<String, List<Quad>> quads = new LinkedHashMap<>();
    private final double px;

    Blocks3D(double px) {
        this.px = px;
    }

    // middle, three half sides, and the block texture it wears
    void box(Vec3 c, Vec3 x, Vec3 y, Vec3 z, String texture) {
        face(texture, c.add(x), x, z, y);
        face(texture, c.subtract(x), x.scale(-1), z.scale(-1), y);
        face(texture, c.add(z), z, x.scale(-1), y);
        face(texture, c.subtract(z), z.scale(-1), x, y);
        face(texture, c.add(y), y, x, z);
        face(texture, c.subtract(y), y.scale(-1), x, z.scale(-1));
    }

    // cut into tiles of one block, so the texture repeats instead of stretching
    private void face(String texture, Vec3 middle, Vec3 out, Vec3 a, Vec3 b) {
        double width = 2 * length(a) / px, height = 2 * length(b) / px;
        if (width < 0.01 || height < 0.01) return;
        Vec3 stepA = a.scale(px / length(a)), stepB = b.scale(px / length(b));
        Vec3 corner = middle.subtract(a).add(b); // top left of the picture
        Vec3 normal = out.scale(1 / length(out));
        List<Quad> list = quads.computeIfAbsent(texture, k -> new ArrayList<>());
        for (double i = 0; i < width - 0.01; i += 16) {
            for (double j = 0; j < height - 0.01; j += 16) {
                double w = Math.min(16, width - i), h = Math.min(16, height - j);
                Vec3 from = corner.add(stepA.scale(i)).subtract(stepB.scale(j));
                list.add(new Quad(new Vec3[] {from, from.subtract(stepB.scale(h)),
                    from.add(stepA.scale(w)).subtract(stepB.scale(h)), from.add(stepA.scale(w))},
                        (float) (w / 16), (float) (h / 16), normal));
            }
        }
    }

    private static double length(Vec3 v) {
        return Math.sqrt(v.x * v.x + v.y * v.y + v.z * v.z);
    }

    void submit(LevelRenderContext context, float fade) {
        int tint = Opt.fade(0xFFFFFFFF, Math.max(0, Math.min(1, fade)));
        quads.forEach((texture, list) -> context.submitNodeCollector().submitCustomGeometry(context.poseStack(),
                RenderTypes.entityTranslucent(Identifier.withDefaultNamespace("textures/block/" + texture + ".png")),
                (matrix, out) -> {
            for (Quad quad : list) {
                for (int i = 0; i < 4; i++) {
                    vertex(matrix, out, quad.corners()[i], i < 2 ? 0 : quad.u(), i == 1 || i == 2 ? quad.v() : 0,
                            quad.normal(), tint);
                }
            }
        }));
    }

    private static void vertex(PoseStack.Pose matrix, VertexConsumer out, Vec3 p, float u, float v, Vec3 n,
            int tint) {
        out.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z).setColor(tint).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(matrix, (float) n.x, (float) n.y, (float) n.z);
    }
}
