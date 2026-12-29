package net.cloudysmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

// drag widgets with the left button, right click one to change it
public class HudEditScreen extends Screen {
    private Hud.Widget held;
    private Hud.Widget options;
    private int grabX, grabY, panelX, panelY;

    public HudEditScreen() {
        super(Component.literal("Edit HUD"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (held != null) held.moveTo(mouseX - grabX, mouseY - grabY, width, height);
        Hud.draw(g, Minecraft.getInstance(), true);
        String help = "Drag to move  |  Right click to change  |  Esc to go back";
        int w = font.width(help) + 12;
        Theme.box(g, (width - w) / 2, height / 2 - 8, w, 16, 0xD0080809);
        g.text(font, help, (width - w) / 2 + 6, height / 2 - 4, 0xFFFFFFFF);

        if (options != null) {
            String[] rows = {
                "Color: " + Hud.COLOR_NAMES[options.colorIndex()],
                "Background: " + (Settings.get("w." + options.id + ".bg", "true").equals("true") ? "on" : "off"),
                "Shown: " + (options.hidden() ? "no" : "yes"),
                "Reset"
            };
            Theme.box(g, panelX, panelY, 120, 82, 0xF5080809);
            g.text(font, "\u00a7l" + options.title, panelX + 7, panelY + 5, Theme.light());
            for (int i = 0; i < rows.length; i++) {
                int ry = panelY + 17 + i * 16;
                boolean hover = mouseX >= panelX + 4 && mouseX < panelX + 116 && mouseY >= ry && mouseY < ry + 14;
                Theme.box(g, panelX + 4, ry, 112, 14, hover ? 0xFF2A2A30 : 0xFF151517);
                g.text(font, rows[i], panelX + 9, ry + 3, 0xFFFFFFFF);
            }
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (options != null) {
            if (mx >= panelX && mx < panelX + 120 && my >= panelY && my < panelY + 82) {
                int row = (int) ((my - panelY - 17) / 16);
                String key = "w." + options.id + ".";
                if (row == 0) {
                    Settings.set(key + "color", String.valueOf((options.colorIndex() + 1) % Hud.COLOR_NAMES.length));
                } else if (row == 1) {
                    boolean on = Settings.get(key + "bg", "true").equals("true");
                    Settings.set(key + "bg", String.valueOf(!on));
                } else if (row == 2) {
                    Settings.set(key + "hidden", String.valueOf(!options.hidden()));
                } else if (row == 3) {
                    options.reset();
                }
                return true;
            }
            options = null;
        }
        for (int i = Hud.WIDGETS.size() - 1; i >= 0; i--) {
            Hud.Widget widget = Hud.WIDGETS.get(i);
            if (mx < widget.x || mx >= widget.x + widget.w || my < widget.y || my >= widget.y + widget.h) continue;
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                options = widget;
                panelX = (int) Math.max(2, Math.min(width - 122, mx));
                panelY = (int) Math.max(2, Math.min(height - 84, my));
            } else {
                held = widget;
                grabX = (int) mx - widget.x;
                grabY = (int) my - widget.y;
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        held = null;
        return super.mouseReleased(event);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(new MenuScreen());
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
