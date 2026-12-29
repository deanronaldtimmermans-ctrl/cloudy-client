package net.cloudysmp.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private static final int ROW = 24;
    private static final int STEP = 26;
    private static final int TOP = 60;

    private String query = "";
    private static int scroll; // rows

    public MenuScreen() {
        super(Component.literal("BlxnK Client"));
    }

    // the menu is a square in the middle of the screen
    private int size() {
        return Math.max(150, Math.min(230, Math.min(width, height) - 12));
    }

    private int left() {
        return (width - size()) / 2;
    }

    private int top() {
        return (height - size()) / 2;
    }

    private int rows() {
        return Math.max(1, (size() - TOP - 4) / STEP);
    }

    @Override
    protected void init() {
        EditBox search = new EditBox(font, left() + 16, top() + 42, size() - 32, 12,
                Component.literal("Search"));
        search.setBordered(false);
        search.setHint(Component.literal("Type to search..."));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            scroll = 0;
        });
        addRenderableWidget(search);
        setInitialFocus(search);
    }

    // feature names, with "#Category" in front of each group
    private List<String> entries() {
        List<String> list = new ArrayList<>();
        for (Map.Entry<String, String[]> group : Settings.CATEGORIES.entrySet()) {
            boolean header = false;
            for (String name : group.getValue()) {
                if (!name.toLowerCase().contains(query.toLowerCase())) continue;
                if (!header) list.add("#" + group.getKey());
                header = true;
                list.add(name);
            }
        }
        return list;
    }

    private int maxScroll() {
        return Math.max(0, entries().size() - rows());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int x = left(), y = top(), size = size();
        round(g, x, y, size, size, 0xF5080809, 0xF5080809);

        var server = Minecraft.getInstance().getCurrentServer();
        boolean hide = Settings.on("Anti-Leak");
        ServerIcon.draw(g, font, x + 8, y + 8, hide);
        g.text(font, "\u00a7lBlxnK Client", x + 38, y + 10, 0xFFFFFFFF);
        String ip = server == null ? "Singleplayer" : hide ? "IP hidden" : server.ip;
        g.text(font, font.plainSubstrByWidth(ip, size - 46), x + 38, y + 22, 0xFFB57BFF);
        round(g, x + 8, y + 37, size - 16, 18, 0xFF171718, 0xFF171718);

        List<String> list = entries();
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
        for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
            String name = list.get(i);
            int ry = y + TOP + (i - scroll) * STEP;
            if (name.startsWith("#")) {
                g.text(font, "\u00a7l" + name.substring(1), x + 10, ry + 12, 0xFFB57BFF);
                g.fill(x + 10, ry + 22, x + size - 14, ry + 23, 0xFF2A2346);
                continue;
            }
            boolean active = Settings.on(name);
            boolean hover = inside(mouseX, mouseY, x + 8, ry, size - 20, ROW);
            if (active) {
                round(g, x + 8, ry, size - 20, ROW, 0xFFB44CF0, 0xFF861ACB);
            } else {
                int color = hover ? 0xFF222227 : 0xFF151517;
                round(g, x + 8, ry, size - 20, ROW, color, color);
            }
            g.text(font, name, x + 14, ry + 3, 0xFFFFFFFF);
            g.text(font, font.plainSubstrByWidth(Descriptions.TEXT.get(name), size - 58), x + 14, ry + 14,
                    active ? 0xFFEBD6FF : 0xFF8E8E96);
            g.text(font, active ? "ON" : "OFF", x + size - 36, ry + 8, active ? 0xFFFFFFFF : 0xFF66666E);
        }

        // scroll bar
        if (maxScroll() > 0) {
            int track = rows() * STEP - 2;
            int bar = Math.max(12, track * rows() / list.size());
            int by = y + TOP + (track - bar) * scroll / maxScroll();
            g.fill(x + size - 8, by, x + size - 5, by + bar, 0xFF861ACB);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    // rounded box with a top to bottom fade
    private static void round(GuiGraphicsExtractor g, int x, int y, int w, int h, int top, int bottom) {
        int[] corner = {4, 2, 1, 1};
        for (int row = 0; row < h; row++) {
            int edge = Math.min(row, h - 1 - row);
            int inset = edge < corner.length ? corner[edge] : 0;
            float t = h < 2 ? 0 : (float) row / (h - 1);
            g.fill(x + inset, y + row, x + w - inset, y + row + 1, mix(top, bottom, t));
        }
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift <= 24; shift += 8) {
            int from = (a >>> shift) & 0xFF;
            int to = (b >>> shift) & 0xFF;
            out |= (int) (from + (to - from) * t) << shift;
        }
        return out;
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        List<String> list = entries();
        for (int i = scroll; i < Math.min(list.size(), scroll + rows()); i++) {
            String name = list.get(i);
            int ry = top() + TOP + (i - scroll) * STEP;
            if (name.startsWith("#") || !inside(event.x(), event.y(), left() + 8, ry, size() - 20, ROW)) continue;
            Settings.toggle(name);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - 2 * (int) Math.signum(scrollY)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
