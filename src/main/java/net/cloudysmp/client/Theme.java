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

    // rounded box
    public static void box(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        int[] corner = {4, 2, 1, 1};
        for (int row = 0; row < Math.min(corner.length, h / 2); row++) {
            g.fill(x + corner[row], y + row, x + w - corner[row], y + row + 1, color);
            g.fill(x + corner[row], y + h - row - 1, x + w - corner[row], y + h - row, color);
        }
        int edge = Math.min(corner.length, h / 2);
        g.fill(x, y + edge, x + w, y + h - edge, color);
    }
}
