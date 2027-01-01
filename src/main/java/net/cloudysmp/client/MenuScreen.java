package net.cloudysmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private static final int TOP = 42;
    private static final int SIDE = 84;
    private static final int STEP = 38;

    private enum Page { HOME, VISUALS, MODELS, SETTINGS, THEMES }

    private static final String[] TILE_NAMES = {"Visuals", "3D Models", "Settings", "Themes"};

    private static Page page = Page.HOME;
    private static int tab;
    private static int scroll;
    private String query = "";
    private EditBox search;
    private OptionPanel panel;

    public MenuScreen() {
        super(Component.literal("BlxnK Client"));
    }

    private int panelW() {
        return page == Page.HOME ? Math.min(280, width - 12) : Math.min(460, width - 12);
    }

    private int panelH() {
        return page == Page.HOME ? Math.min(240, height - 12) : Math.min(260, height - 12);
    }

    private int left() {
        return (width - panelW()) / 2;
    }

    private int top() {
        return (height - panelH()) / 2;
    }

    private int rowsShown() {
        return Math.max(1, (panelH() - TOP - 16) / STEP);
    }

    private int cardW() {
        return (panelW() - SIDE - 16) / 2;
    }

    private String[] tabs() {
        return switch (page) {
            case VISUALS -> new String[] {"CPvP", "Swing", "Sky", "Kill Effects", "Effects", "World", "Crosshair"};
            case MODELS -> new String[] {"Cosmetics", "Cool FX"};
            case SETTINGS -> new String[] {"HUD", "Spotify", "Info", "Gear", "Items", "Style"};
            case THEMES -> new String[] {"Colors"};
            default -> new String[0];
        };
    }

    @Override
    protected void init() {
        search = new EditBox(font, 0, 0, 90, 12, Component.literal("Search"));
        search.setBordered(false);
        search.setHint(Component.literal("Search..."));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            scroll = 0;
        });
        addRenderableWidget(search);
        layoutSearch();
    }

    private void layoutSearch() {
        search.setX(left() + panelW() - 104);
        search.setY(top() + 17);
        search.visible = page == Page.VISUALS || page == Page.SETTINGS || page == Page.MODELS;
    }

    private void open(Page next) {
        page = next;
        openedAt = System.currentTimeMillis();
        tab = 0;
        scroll = 0;
        panel = null;
        search.setValue("");
        layoutSearch();
    }

    private List<String> category(String name) {
        if (name.equals("Colors")) return List.of(Theme.NAMES);
        if (name.equals("Cosmetics")) return List.of("Minion Mode", "Wings", "Cape", "Cloak", "China Hat", "Halo", "Demon Horns", "Armor HUD");
        List<String> out = new ArrayList<>(List.of(Settings.CATEGORIES.get(name)));
        if (name.equals("HUD")) out.add("Armor HUD");
        return out;
    }

    // what the cards show: one tab, or every tab while searching
    private List<String> cards() {
        String[] tabs = tabs();
        if (tabs.length == 0) return List.of();
        if (query.isEmpty()) return category(tabs[Math.min(tab, tabs.length - 1)]);
        List<String> out = new ArrayList<>();
        for (String t : tabs) {
            for (String name : category(t)) {
                if (name.toLowerCase().contains(query.toLowerCase()) && !out.contains(name)) out.add(name);
            }
        }
        return out;
    }

    private int maxScroll() {
        return Math.max(0, (cards().size() + 1) / 2 - rowsShown());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        layoutSearch();
        int hoverX = panel == null ? mouseX : -1, hoverY = panel == null ? mouseY : -1;
        if (page == Page.HOME) home(g, hoverX, hoverY);
        else list(g, hoverX, hoverY);
        super.extractRenderState(g, mouseX, mouseY, delta);
        if (panel != null) panel.draw(g, font, mouseX, mouseY);
    }

    private int tileW() {
        return (panelW() - 8) / 2;
    }

    private int tileH() {
        return (panelH() - 8) / 2;
    }

    private static final String[][] ICONS = {
        { // star
            ".....#.....", "....###....", "....###....", "###########", ".#########.", "..#######..",
            "...#####...", "..#######..", "..###.###..", ".##.....##.", "..........."},
        { // cube
            "....#######", "...##....##", "..##....###", "#######.#.#", "#.....#.#.#", "#.....#.#.#",
            "#.....#.#.#", "#.....#.###", "#.....#.##.", "#.....###..", "#######...."},
        { // gear
            "....###....", ".##.###.##.", ".#########.", "..##...##..", "###.....###", "###.....###",
            "###.....###", "..##...##..", ".#########.", ".##.###.##.", "....###...."},
        { // brush
            "........###", ".......####", "......####.", ".....####..", "....####...", "..#.###....",
            "..##.#.....", ".####......", ".####......", "####.......", "##........."}
    };

    private final float[] glow = new float[4];
    private long openedAt = System.currentTimeMillis();
    private long lastFrame = openedAt;

    private int homeTileW() {
        return Math.min(80, (width - 48) / 4);
    }

    private int homeX(int i) {
        return width / 2 - (4 * homeTileW() + 24) / 2 + i * (homeTileW() + 8);
    }

    private int homeY() {
        return height / 2 - 28;
    }

    private void home(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        long now = System.currentTimeMillis();
        float step = Math.min(1.0F, (now - lastFrame) / 110.0F);
        lastFrame = now;
        int accent = Theme.light();
        float open = ease((now - openedAt) / 300.0F);
        int w = 4 * homeTileW() + 24 + 24, x = width / 2 - w / 2, y = homeY() - 62;

        g.fill(0, 0, width, height, (int) (0x30 * open) << 24);
        int rise = Math.round((1 - open) * 14);
        Theme.box(g, x - 1, y - 1 + rise, w + 2, 174, 0xFF34284F);
        Theme.box(g, x, y + rise, w, 172, 0xF0121019);

        // title
        g.pose().pushMatrix();
        g.pose().translate(width / 2.0F, y + 14 + rise);
        g.pose().scale(2.2F, 2.2F);
        int half = font.width("\u00a7lBlxnK") / 2;
        g.text(font, "\u00a7lB", -half, 0, accent);
        g.text(font, "\u00a7llxnK", -half + font.width("\u00a7lB"), 0, 0xFFFFFFFF);
        g.pose().popMatrix();
        var player = Minecraft.getInstance().player;
        String name = player == null ? "Player" : player.getName().getString();
        centered(g, "Welcome, " + name, width / 2, y + 40 + rise, 0xFFD0D0DA);

        for (int i = 0; i < 4; i++) {
            float in = ease((now - openedAt - 60 - i * 55) / 260.0F);
            boolean hover = inside(mouseX, mouseY, homeX(i), homeY(), homeTileW(), 90);
            glow[i] = Math.max(0, Math.min(1, glow[i] + (hover ? step : -step)));
            int tx = homeX(i), ty = homeY() + Math.round((1 - in) * 22 - glow[i] * 4) + rise;
            if (in <= 0) continue;
            Theme.box(g, tx, ty, homeTileW(), 90, mix(0xFF1D1929, (Theme.dark() & 0xFFFFFF) | 0xFF000000, glow[i] * 0.55F));
            int scale = homeTileW() >= 60 ? 3 : 2;
            icon(g, ICONS[i], tx + homeTileW() / 2 - 11 * scale / 2, ty + 18, scale,
                    mix(0xFFEDE8F5, mix(accent, 0xFFFFFFFF, 0.55F), glow[i]));
            centered(g, TILE_NAMES[i], tx + homeTileW() / 2, ty + 68, 0xFFFFFFFF);
            int line = Math.round(glow[i] * (homeTileW() - 30));
            g.fill(tx + homeTileW() / 2 - line / 2, ty + 81, tx + homeTileW() / 2 + line / 2, ty + 83, accent);
        }
        centered(g, "Esc to close", width / 2, y + 156 + rise, 0x90FFFFFF);
    }

    private static float ease(float t) {
        float left = 1 - Math.max(0, Math.min(1, t));
        return 1 - left * left * left;
    }

    // selected tab and button, glassy in the theme color
    private static void soft(GuiGraphicsExtractor g, int x, int y, int w, int h, int top, int bottom) {
        Theme.box(g, x, y, w, h, Opt.fade(mix(top, bottom, 0.4F), 0.8F));
    }

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = (a >>> shift) & 255, to = (b >>> shift) & 255;
            out |= Math.round(from + (to - from) * t) << shift;
        }
        return out;
    }

    private static void icon(GuiGraphicsExtractor g, String[] art, int x, int y, int scale, int color) {
        for (int row = 0; row < art.length; row++) {
            for (int col = 0; col < art[row].length(); col++) {
                if (art[row].charAt(col) == '#') {
                    g.fill(x + col * scale, y + row * scale, x + (col + 1) * scale, y + (row + 1) * scale, color);
                }
            }
        }
    }

    private void centered(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        g.text(font, text, x - font.width(text) / 2, y, color);
    }

    private void list(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = left(), y = top(), w = panelW(), h = panelH();
        int accent = Theme.light(), deep = Theme.dark();
        g.fill(0, 0, width, height, 0x28000000);
        Theme.box(g, x - 1, y - 1, w + 2, h + 2, 0xFF34284F);
        Theme.box(g, x, y, w, h, 0xF0121019);

        // header
        Theme.box(g, x + 8, y + 9, 24, 24, 0xFF221D33);
        g.text(font, "<", x + 17, y + 17, 0xFFFFFFFF);
        String title = page == Page.MODELS ? "3D Models"
                : page == Page.VISUALS ? "Visuals" : page == Page.SETTINGS ? "Settings" : "Themes";
        g.text(font, "\u00a7l" + title, x + 40, y + 11, 0xFFFFFFFF);
        g.text(font, page == Page.THEMES ? "Pick a color" : "BlxnK client", x + 40, y + 23, 0xFF8E8E96);
        if (search.visible) Theme.box(g, x + w - 112, y + 11, 104, 22, 0xFF1D1929);
        g.fill(x + 8, y + TOP - 4, x + w - 8, y + TOP - 3, 0xFF2B2440);

        // tabs on the left
        String[] tabs = tabs();
        for (int i = 0; i < tabs.length; i++) {
            int ty = y + TOP + 2 + i * 23;
            boolean chosen = query.isEmpty() && i == tab;
            boolean hover = inside(mouseX, mouseY, x + 8, ty, SIDE - 14, 20);
            if (chosen) soft(g, x + 8, ty, SIDE - 14, 20, accent, deep);
            else if (hover) Theme.box(g, x + 8, ty, SIDE - 14, 20, 0xFF221D33);
            g.text(font, tabs[i], x + 15, ty + 6, chosen ? 0xFFFFFFFF : 0xFFB4B4BE);
        }

        if (page == Page.SETTINGS) {
            soft(g, x + 8, y + h - 40, SIDE - 14, 16, accent, deep);
            centered(g, "Move HUD", x + 8 + (SIDE - 14) / 2, y + h - 36, 0xFFFFFFFF);
            centered(g, "Reset HUD", x + 8 + (SIDE - 14) / 2, y + h - 18, 0xFF9A9AA2);
        }

        List<String> cards = cards();
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
        int shown = Math.min(cards.size(), (scroll + rowsShown()) * 2);
        for (int i = scroll * 2; i < shown; i++) {
            String name = cards.get(i);
            int cw = cardW(), cx = x + SIDE + (i % 2) * (cw + 5), cy = y + TOP + 2 + (i / 2 - scroll) * STEP;
            boolean theme = page == Page.THEMES;
            boolean active = theme ? Settings.get("theme", "Purple").equals(name) : Settings.on(name);
            boolean hover = inside(mouseX, mouseY, cx, cy, cw, STEP - 4);
            Theme.box(g, cx, cy, cw, STEP - 4, hover ? 0xFF2A2440 : active ? 0xFF221C34 : 0xFF191622);
            if (active) g.fill(cx, cy + 7, cx + 2, cy + STEP - 11, accent);
            g.text(font, font.plainSubstrByWidth("\u00a7l" + name, cw - 26), cx + 9, cy + 7,
                    theme ? Theme.light(i) : 0xFFFFFFFF);
            String below = theme ? (active ? "Selected" : "Click to use") : Descriptions.TEXT.get(name);
            g.text(font, font.plainSubstrByWidth(below, cw - (theme ? 14 : 44)), cx + 9, cy + 20, 0xFFB6B6C4);
            if (theme) continue;
            // three dots open the settings, same as a right click
            for (int dot = 0; dot < 3; dot++) {
                g.fill(cx + cw - 18 + dot * 4, cy + 8, cx + cw - 16 + dot * 4, cy + 10, hover ? 0xFFFFFFFF : 0xFF6A6A75);
            }
            Theme.box(g, cx + cw - 30, cy + 19, 23, 11, active ? accent : 0xFF2E2D38);
            Theme.box(g, active ? cx + cw - 17 : cx + cw - 29, cy + 20, 9, 9, 0xFFF4F4F8);
        }
        centered(g, "Click: on or off   Right click or ...: change", x + SIDE + (w - SIDE - 8) / 2, y + h - 11, 0xFF9A9AAA);
        if (cards.isEmpty()) g.text(font, "Nothing found", x + SIDE + 8, y + TOP + 12, 0xFF85858F);
        if (maxScroll() > 0) {
            int track = rowsShown() * STEP - 4;
            int bar = Math.max(12, track * rowsShown() / ((cards.size() + 1) / 2));
            int by = y + TOP + 2 + (track - bar) * scroll / maxScroll();
            g.fill(x + w - 5, by, x + w - 3, by + bar, accent);
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (panel != null) {
            if (!panel.click(mx, my)) panel = null;
            return true;
        }
        if (page == Page.HOME) {
                        Page[] pages = {Page.VISUALS, Page.MODELS, Page.SETTINGS, Page.THEMES};
            for (int i = 0; i < 4; i++) {
                if (inside(mx, my, homeX(i), homeY(), homeTileW(), 90)) {
                    open(pages[i]);
                    return true;
                }
            }
            return super.mouseClicked(event, doubleClick);
        }
        int x = left(), y = top();
        if (inside(mx, my, x + 8, y + 9, 24, 24)) {
            open(Page.HOME);
            return true;
        }
        String[] tabs = tabs();
        for (int i = 0; i < tabs.length; i++) {
            if (inside(mx, my, x + 8, y + TOP + 2 + i * 23, SIDE - 14, 20)) {
                tab = i;
                scroll = 0;
                search.setValue("");
                return true;
            }
        }
        // the HUD tab has two extra buttons under the tabs
        if (page == Page.SETTINGS) {
            if (inside(mx, my, x + 8, y + panelH() - 40, SIDE - 14, 16)) {
                Minecraft.getInstance().gui.setScreen(new HudEditScreen());
                return true;
            }
            if (inside(mx, my, x + 8, y + panelH() - 21, SIDE - 14, 14)) {
                Hud.WIDGETS.forEach(w -> {
                    w.resetPosition();
                    Opt.reset(w.title);
                });
                return true;
            }
        }
        List<String> cards = cards();
        for (int i = scroll * 2; i < Math.min(cards.size(), (scroll + rowsShown()) * 2); i++) {
            int cx = x + SIDE + (i % 2) * (cardW() + 5), cy = y + TOP + 2 + (i / 2 - scroll) * STEP;
            if (!inside(mx, my, cx, cy, cardW(), STEP - 4)) continue;
            String name = cards.get(i);
            if (page == Page.THEMES) Settings.set("theme", name);
            else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT
                    || inside(mx, my, cx + cardW() - 24, cy, 24, 15)) {
                panel = new OptionPanel(name, (int) mx, (int) my, width, height, null);
            } else Settings.toggle(name);
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (panel != null) panel.release();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (panel == null) scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(scrollY)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
