package net.cloudysmp.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

/*
 * Collects the corners of your cosmetics, then draws them. Solid ones are drawn before the water,
 * so you can still see them through it. Faded ones (low Opacity) stay see-through.
 */
final class Solid {
    private record Corner(float x, float y, float z, int color) {}

    private static final List<Corner> CORNERS = new ArrayList<>();

    static void add(float x, float y, float z, int color) {
        CORNERS.add(new Corner(x, y, z, color));
    }

    static void submit(LevelRenderContext context) {
        List<Corner> solid = new ArrayList<>(), faded = new ArrayList<>();
        for (int i = 0; i + 3 < CORNERS.size(); i += 4) {
            List<Corner> quad = CORNERS.subList(i, i + 4);
            ((quad.get(0).color() >>> 24) >= 0xC8 ? solid : faded).addAll(quad);
        }
        CORNERS.clear();
        if (!solid.isEmpty()) {
            Identifier white = Identifier.fromNamespaceAndPath("cloudyclient", "textures/white.png");
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.entitySolid(white),
                    (matrix, out) -> {
                for (int i = 0; i < solid.size(); i += 4) {
                    // both ways round, so each side of a wing can be seen
                    for (int k = 0; k < 4; k++) vertex(matrix, out, solid.get(i + k));
                    for (int k = 3; k >= 0; k--) vertex(matrix, out, solid.get(i + k));
                }
            });
        }
        if (!faded.isEmpty()) {
            context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugQuads(),
                    (matrix, out) -> {
                for (Corner c : faded) out.addVertex(matrix, c.x(), c.y(), c.z()).setColor(c.color());
            });
        }
    }

    private static void vertex(PoseStack.Pose matrix, VertexConsumer out, Corner c) {
        out.addVertex(matrix, c.x(), c.y(), c.z()).setColor(c.color() | 0xFF000000).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(matrix, 0, 1, 0);
    }
}
