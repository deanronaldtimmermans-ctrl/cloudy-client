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
    private OptionPanel panel;
    private int grabX, grabY;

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
        if (panel != null) panel.draw(g, font, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (panel != null) {
            if (panel.click(mx, my)) return true;
            panel = null;
        }
        for (int i = Hud.WIDGETS.size() - 1; i >= 0; i--) {
            Hud.Widget widget = Hud.WIDGETS.get(i);
            if (mx < widget.x || mx >= widget.x + widget.shownW()
                    || my < widget.y || my >= widget.y + widget.shownH()) continue;
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
                panel = new OptionPanel(widget.title, (int) mx, (int) my, width, height, widget::resetPosition);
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
        if (panel != null) panel.release();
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
