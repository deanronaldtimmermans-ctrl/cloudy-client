package net.cloudysmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

// the small window that opens when you right click something
final class OptionPanel {
    private static final int W = 176;
    private boolean listening; // waiting for the new freelook key
    final String name;
    private final boolean canToggle;
    private final Runnable extraReset;
    private final List<Opt.Setting> settings;
    private int x, y;
    private Opt.Setting held;

    OptionPanel(String name, int mouseX, int mouseY, int screenW, int screenH, Runnable extraReset) {
        this.name = name;
        this.canToggle = Settings.ON.containsKey(name);
        this.extraReset = extraReset;
        this.settings = Opt.list(name);
        this.x = Math.max(4, Math.min(screenW - W - 4, mouseX));
        this.y = Math.max(4, Math.min(screenH - height() - 4, mouseY));
    }

    private int height() {
        int h = 22;
        if (canToggle) h += 18;
        h += settings.size() * 24;
        if (name.equals("Freelook")) h += 22;
        if (Opt.hasColor(name)) h += 28;
        if (settings.isEmpty() && !Opt.hasColor(name)) h += 14;
        return h + 22;
    }

    void draw(GuiGraphics g, Font font, int mouseX, int mouseY) {
        if (held != null) slide(mouseX);
        int h = height();
        // its own layer, so no text from the menu behind it shines through
        g.nextStratum();
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x66000000);
        Theme.box(g, x - 1, y - 1, W + 2, h + 2, 0xFF3A2D5C);
        Theme.box(g, x, y, W, h, 0xFF14111D);
        g.fill(x + 8, y + 18, x + W - 8, y + 19, 0xFF2B2440);
        g.drawString(font, font.plainSubstrByWidth("\u00a7l" + name, W - 24), x + 8, y + 7, 0xFFFFFFFF);
        g.drawString(font, "x", x + W - 13, y + 7, 0xFF9A9AA2);
        int row = y + 22;
        if (canToggle) {
            boolean on = Settings.on(name);
            g.drawString(font, on ? "On" : "Off", x + 8, row + 3, on ? Theme.light() : 0xFF9A9AA2);
            Theme.box(g, x + W - 34, row + 1, 26, 12, on ? Theme.light() : 0xFF29292E);
            Theme.box(g, on ? x + W - 19 : x + W - 33, row + 2, 10, 10, 0xFFF0F0F4);
            row += 18;
        }
        for (Opt.Setting s : settings) {
            int value = Opt.get(name, s.key());
            String shown = value + s.unit();
            if (s.key().equals("style")) shown = Opt.styles(name)[value];
            g.drawString(font, s.label(), x + 8, row, 0xFFC8C8D0);
            g.drawString(font, shown, x + W - 8 - font.width(shown), row, 0xFFFFFFFF);
            int bar = W - 16;
            int fill = bar * (value - s.min()) / Math.max(1, s.max() - s.min());
            Theme.box(g, x + 8, row + 12, bar, 4, 0xFF2A2440);
            g.fill(x + 9, row + 12, x + 8 + fill, row + 16, Theme.light());
            Theme.box(g, x + 5 + fill, row + 10, 7, 9, 0xFFF0F0F4);
            row += 24;
        }
        if (name.equals("Freelook")) {
            if (listening) listen();
            Theme.box(g, x + 8, row, W - 16, 17, listening ? Theme.dark() : 0xFF221D33);
            String label = listening ? "Press a key..." : "Key: " + Freelook.keyName(Freelook.key()) + "  (change)";
            g.drawString(font, label, x + W / 2 - font.width(label) / 2, row + 5, 0xFFFFFFFF);
            row += 22;
        }
        if (Opt.hasColor(name)) {
            int chosen = Opt.colorIndex(name);
            g.drawString(font, "Color: " + Opt.COLOR_NAMES[chosen], x + 8, row, 0xFFC8C8D0);
            for (int i = 0; i < Opt.COLOR_NAMES.length; i++) {
                int sx = x + 8 + i * 19;
                if (i == chosen) Theme.box(g, sx - 1, row + 11, 16, 14, 0xFFFFFFFF);
                Theme.box(g, sx, row + 12, 14, 12, i == 0 ? 0xFF55555E : Opt.palette(i, 0xFFFFFFFF));
                if (i == 0) g.drawString(font, "-", sx + 5, row + 14, 0xFFFFFFFF);
            }
            row += 28;
        }
        if (settings.isEmpty() && !Opt.hasColor(name)) {
            g.drawString(font, "Only on or off", x + 8, row, 0xFF77777F);
            row += 14;
        }
        boolean hover = mouseX >= x + 8 && mouseX < x + W - 8 && mouseY >= row + 2 && mouseY < row + 17;
        Theme.box(g, x + 8, row + 2, W - 16, 15, hover ? Theme.dark() : 0xFF221D33);
        g.drawString(font, "Reset", x + W / 2 - font.width("Reset") / 2, row + 6, 0xFFFFFFFF);
    }

    private void listen() {
        if (KeyState.down(256)) { // Escape
            listening = false;
            return;
        }
        for (int code = 32; code <= 348; code++) {
            if (!KeyState.real(code) || !KeyState.down(code)) continue;
            Settings.set("freelook.key", String.valueOf(code));
            listening = false;
            return;
        }
    }

    private void slide(double mouseX) {
        double part = Math.max(0, Math.min(1, (mouseX - x - 8) / (W - 16.0)));
        int steps = (int) Math.round(part * (held.max() - held.min()) / held.step());
        int value = Math.min(held.max(), held.min() + steps * held.step());
        if (value != Opt.get(name, held.key())) {
            Settings.set("o." + name + "." + held.key(), String.valueOf(value));
        }
    }

    // false means the click was outside, so the panel should close
    boolean click(double mx, double my) {
        if (mx < x || mx >= x + W || my < y || my >= y + height()) return false;
        if (my < y + 20) return mx < x + W - 20; // the x in the corner closes it
        int row = y + 22;
        if (canToggle) {
            if (my >= row && my < row + 16) Settings.toggle(name);
            row += 18;
        }
        for (Opt.Setting s : settings) {
            if (my >= row && my < row + 22) {
                held = s;
                slide(mx);
            }
            row += 24;
        }
        if (name.equals("Freelook")) {
            if (my >= row && my < row + 17) listening = true;
            row += 22;
        }
        if (Opt.hasColor(name)) {
            if (my >= row + 10 && my < row + 26) {
                int i = (int) ((mx - x - 7) / 19);
                if (i >= 0 && i < Opt.COLOR_NAMES.length) {
                    Settings.set("o." + name + ".color", String.valueOf(i));
                }
            }
            row += 28;
        }
        if (settings.isEmpty() && !Opt.hasColor(name)) row += 14;
        if (my >= row + 2 && my < row + 17) {
            Opt.reset(name);
            if (extraReset != null) extraReset.run();
        }
        return true;
    }

    void release() {
        held = null;
    }
}
