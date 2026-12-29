package net.cloudysmp.client;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// draws the server's picture as a 24x24 square
public final class ServerIcon {
    private static final int SIZE = 24;
    private static byte[] last;
    private static int[] pixels;

    public static void draw(GuiGraphicsExtractor g, Font font, int x, int y, boolean hidden) {
        var server = Minecraft.getInstance().getCurrentServer();
        byte[] data = server == null || hidden ? null : server.getIconBytes();
        if (data != last) {
            last = data;
            pixels = read(data);
        }
        if (data == null || pixels == null) {
            Theme.fill(g, x, y, x + SIZE, y + SIZE, 0xFF861ACB);
            Theme.text(g, font, "B", x + 9, y + 8, 0xFFFFFFFF);
            return;
        }
        for (int py = 0; py < SIZE; py++) {
            for (int px = 0; px < SIZE; px++) {
                int color = pixels[py * SIZE + px];
                if ((color >>> 24) != 0) Theme.fill(g, x + px, y + py, x + px + 1, y + py + 1, color);
            }
        }
    }

    private static int[] read(byte[] data) {
        if (data == null) return null;
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            if (image == null) return null;
            int[] out = new int[SIZE * SIZE];
            for (int y = 0; y < SIZE; y++) {
                for (int x = 0; x < SIZE; x++) {
                    out[y * SIZE + x] = image.getRGB(x * image.getWidth() / SIZE, y * image.getHeight() / SIZE);
                }
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }
}
