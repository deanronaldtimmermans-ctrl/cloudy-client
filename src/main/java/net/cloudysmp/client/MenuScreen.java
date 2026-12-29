package net.cloudysmp.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private static final int CARD = 34;
    private static final int STEP = 40;
    private static final int TOP = 46;

    private static String category; // null = home
    private String query = "";
    private int scroll; // rows
    private EditBox search;

    public MenuScreen() {
        super(Component.literal("BlxnK Client"));
    }

    private int panelWidth() {
        return Math.min(380, width - 12);
    }

    private int left() {
        return (width - panelWidth()) / 2;
    }

    private int rows() {
        return Math.max(1, (height - TOP - 12) / STEP);
    }

    @Override
    protected void init() {
        int searchWidth = panelWidth() * 2 / 5;
        search = new EditBox(font, left() + panelWidth() - searchWidth + 2, 20, searchWidth - 16, 12,
                Component.literal("Search"));
        search.setBordered(false);
        search.setHint(Component.literal("Search..."));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            scroll = 0;
        });
        addRenderableWidget(search);
        setInitialFocus(search);
    }

    private List<String> entries() {
        List<String> list = new ArrayList<>();
        if (!query.isEmpty()) {
            for (String name : Settings.ON.keySet()) {
                if (name.toLowerCase().contains(query.toLowerCase())) list.add(name);
            }
        } else if (category != null) {
            list.addAll(List.of(Settings.CATEGORIES.get(category)));
        } else {
            list.addAll(Settings.CATEGORIES.keySet());
        }
        return list;
    }

    private boolean home() {
        return query.isEmpty() && category == null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        int x = left();
        int w = panelWidth();
        round(g, x - 6, 4, w + 12, height - 8, 0xF2080809, 0xF2080809);

        if (!home()) g.text(font, "<", x + 4, 20, 0xFFB8B8BE);
        String title = !query.isEmpty() ? "Search" : category == null ? "BlxnK Client" : category;
        String below = !query.isEmpty() ? "All features"
                : category == null ? "Pick a category" : Descriptions.TEXT.get(category);
        g.text(font, "\u00a7l" + title, x + 18, 14, 0xFFFFFFFF);
        g.text(font, below, x + 18, 27, 0xFF8E8E96);

        int searchWidth = w * 2 / 5;
        round(g, x + w - searchWidth - 8, 13, searchWidth + 8, 24, 0xFF171718, 0xFF171718);

        List<String> list = entries();
        int cardWidth = (w - 6) / 2;
        for (int i = scroll * 2; i < Math.min(list.size(), (scroll + rows()) * 2); i++) {
            String name = list.get(i);
            int slot = i - scroll * 2;
            int cx = x + (slot % 2) * (cardWidth + 6);
            int cy = TOP + (slot / 2) * STEP;
            boolean active = !home() && Settings.on(name);
            boolean hover = inside(mouseX, mouseY, cx, cy, cardWidth, CARD);
            if (active) {
                round(g, cx, cy, cardWidth, CARD, 0xFFB44CF0, 0xFF861ACB);
            } else {
                int color = hover ? 0xFF1F1F23 : 0xFF151517;
                round(g, cx, cy, cardWidth, CARD, color, color);
            }
            g.text(font, font.plainSubstrByWidth("\u00a7l" + name, cardWidth - 14), cx + 8, cy + 7, 0xFFFFFFFF);
            g.text(font, font.plainSubstrByWidth(Descriptions.TEXT.get(name), cardWidth - 14), cx + 8, cy + 20,
                    active ? 0xFFEBD6FF : 0xFF8E8E96);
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
        double mx = event.x();
        double my = event.y();
        if (!home() && inside(mx, my, left() - 4, 10, 20, 28)) {
            category = null;
            scroll = 0;
            search.setValue("");
            return true;
        }
        List<String> list = entries();
        int cardWidth = (panelWidth() - 6) / 2;
        for (int i = scroll * 2; i < Math.min(list.size(), (scroll + rows()) * 2); i++) {
            int slot = i - scroll * 2;
            int cx = left() + (slot % 2) * (cardWidth + 6);
            int cy = TOP + (slot / 2) * STEP;
            if (!inside(mx, my, cx, cy, cardWidth, CARD)) continue;
            if (home()) {
                category = list.get(i);
                scroll = 0;
            } else {
                Settings.toggle(list.get(i));
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = Math.max(0, (entries().size() + 1) / 2 - rows());
        scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(scrollY)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
