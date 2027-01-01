package net.cloudysmp.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;

// colors and shapes shared by the menu and the HUD
public final class Theme {
    public static final String[] NAMES = {"Purple", "Blue", "Pink", "Green", "Red"};
    private static final int[] LIGHT = {0xFFB44CF0, 0xFF4DA3FF, 0xFFFF6FB5, 0xFF3FD97A, 0xFFFF5C5C};
    private static final int[] DARK = {0xFF861ACB, 0xFF1D63C9, 0xFFC9227A, 0xFF148A45, 0xFFB31E1E};

    private static int index() {
        for (int i = 0; i < NAMES.length; i++) {
            if (NAMES[i].equals(Settings.get("theme", "Purple"))) return i;
        }
        return 0;
    }

    public static int light() {
        return LIGHT[index()];
    }

    public static int dark() {
        return DARK[index()];
    }

    public static int light(int i) {
        return LIGHT[i];
    }

    // set while a HUD widget draws, so its opacity applies to everything
    static float opacity = 1.0F;

    static void fill(GuiGraphicsExtractor g, int x1, int y1, int x2, int y2, int color) {
        g.fill(x1, y1, x2, y2, Opt.fade(color, opacity));
    }

    static void text(GuiGraphicsExtractor g, net.minecraft.client.gui.Font font, String text, int x, int y,
            int color) {
        g.text(font, text, x, y, Opt.fade(color, opacity));
    }

    // see-through pane with a bright rim, like glass
    static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, int tint, int rim) {
        int[] corner = {5, 3, 2, 1, 1};
        int shine = 0x0CFFFFFF;
        g.fill(x, y + 5, x + w, y + h - 5, tint);
        g.fill(x + 1, y + 5, x + w - 1, y + Math.max(5, h * 2 / 5), shine);
        g.fill(x, y + 5, x + 1, y + h - 5, rim);
        g.fill(x + w - 1, y + 5, x + w, y + h - 5, rim);
        for (int row = 0; row < 5; row++) {
            int in = corner[row], before = row == 0 ? w / 2 : corner[row - 1];
            for (int side = 0; side < 2; side++) {
                int ry = side == 0 ? y + row : y + h - 1 - row;
                g.fill(x + in, ry, x + w - in, ry + 1, tint);
                if (row == 0) {
                    g.fill(x + in, ry, x + w - in, ry + 1, side == 0 ? rim : Opt.fade(rim, 0.6F));
                } else {
                    int step = Math.max(1, before - in);
                    g.fill(x + in, ry, x + in + step, ry + 1, rim);
                    g.fill(x + w - in - step, ry, x + w - in, ry + 1, rim);
                }
            }
        }
    }

    // rounded box
    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        int[] corner = {4, 2, 1, 1};
        for (int row = 0; row < Math.min(corner.length, h / 2); row++) {
            fill(g, x + corner[row], y + row, x + w - corner[row], y + row + 1, color);
            fill(g, x + corner[row], y + h - row - 1, x + w - corner[row], y + h - row, color);
        }
        int edge = Math.min(corner.length, h / 2);
        fill(g, x, y + edge, x + w, y + h - edge, color);
    }
}
