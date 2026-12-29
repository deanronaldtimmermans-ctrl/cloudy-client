package net.cloudysmp.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class MenuScreen extends Screen {
    private static final int TOP = 46;
    private static final int STEP = 28;

    private enum Page { HOME, VISUALS, MODELS, SETTINGS, THEMES }

    private static final String[] TILE_NAMES = {"Visuals", "3D Models", "Settings", "Themes"};

    private static Page page = Page.HOME;
    private static int scroll;
    private String query = "";
    private EditBox search;

    // one line of a list: a heading, a feature switch, the HUD editor button or a theme
    private record Row(String kind, String name) {}

    public MenuScreen() {
        super(Component.literal("BlxnK Client"));
    }

    private int panelW() {
        return Math.min(280, width - 12);
    }

    private int panelH() {
        return Math.min(240, height - 12);
    }

    private int left() {
        return (width - panelW()) / 2;
    }

    private int top() {
        return (height - panelH()) / 2;
    }

    private int rowsShown() {
        return Math.max(1, (panelH() - TOP - 4) / STEP);
    }

    @Override
    protected void init() {
        search = new EditBox(font, left() + panelW() - 100, top() + 16, 90, 12, Component.literal("Search"));
        search.setBordered(false);
        search.setHint(Component.literal("Search..."));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            scroll = 0;
        });
        addRenderableWidget(search);
        search.visible = page == Page.VISUALS || page == Page.SETTINGS;
    }

    private void open(Page next) {
        page = next;
        openedAt = System.currentTimeMillis();
        scroll = 0;
        search.setValue("");
        search.visible = page == Page.VISUALS || page == Page.SETTINGS;
    }

    private void addGroup(List<Row> rows, String category) {
        boolean header = false;
        for (String name : Settings.CATEGORIES.get(category)) {
            if (!name.toLowerCase().contains(query.toLowerCase())) continue;
            if (!header) rows.add(new Row("head", category));
            header = true;
            rows.add(new Row("switch", name));
        }
    }

    private List<Row> rows() {
        List<Row> rows = new ArrayList<>();
        if (page == Page.VISUALS) {
            for (String c : new String[] {"CPvP", "Effects", "World", "Crosshair"}) addGroup(rows, c);
        } else if (page == Page.MODELS) {
            for (String name : new String[] {"Wings", "China Hat", "Halo"}) rows.add(new Row("switch", name));
        } else if (page == Page.SETTINGS) {
            if (query.isEmpty()) {
                rows.add(new Row("edit", "Edit HUD layout"));
                rows.add(new Row("reset", "Reset HUD to default"));
            }
            for (String c : new String[] {"HUD", "Spotify", "Info", "Gear", "Items", "Style"}) addGroup(rows, c);
            // armor icons live with the cosmetics list, show them here too
            if ("armor hud".contains(query.toLowerCase())) rows.add(new Row("switch", "Armor HUD"));
        } else if (page == Page.THEMES) {
            for (String name : Theme.NAMES) rows.add(new Row("theme", name));
        }
        return rows;
    }

    private int maxScroll() {
        return Math.max(0, rows().size() - rowsShown());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        if (page == Page.HOME) home(g, mouseX, mouseY);
        else list(g, mouseX, mouseY);
        super.extractRenderState(g, mouseX, mouseY, delta);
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

    private void home(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        long now = System.currentTimeMillis();
        float step = Math.min(1.0F, (now - lastFrame) / 120.0F);
        lastFrame = now;
        float t = Math.min(1.0F, (now - openedAt) / 260.0F);
        int slide = Math.round((1 - t) * (1 - t) * (1 - t) * 18);
        int accent = Theme.light(), deep = Theme.dark();

        // darken the world a little behind the menu
        g.fill(0, 0, width, height, (int) (0x70 * t) << 24);

        int scale = tileH() >= 90 ? 3 : 2;
        for (int i = 0; i < 4; i++) {
            int bx = left() + (i % 2) * (tileW() + 8), by = top() + (i / 2) * (tileH() + 8);
            boolean hover = inside(mouseX, mouseY, bx, by, tileW(), tileH()) && !overCard(mouseX, mouseY);
            glow[i] = Math.max(0, Math.min(1, glow[i] + (hover ? step : -step)));
            int x = bx + (i % 2 == 0 ? -slide : slide), y = by + (i < 2 ? -slide : slide);

            // colored edge, then a top to bottom fade
            soft(g, x, y, tileW(), tileH(), mix(0xFF2A2A33, accent, glow[i]), mix(0xFF1C1C22, deep, glow[i]));
            soft(g, x + 1, y + 1, tileW() - 2, tileH() - 2,
                    mix(0xF61A1822, mix(0xFF1A1822, deep, 0.45F), glow[i]), 0xF609090C);

            int cx = x + (i % 2 == 0 ? tileW() * 2 / 5 : tileW() * 3 / 5);
            int cy = y + (i < 2 ? tileH() * 2 / 5 : tileH() * 3 / 5) - Math.round(glow[i] * 3);
            int iy = cy - 8;
            // round glow behind the icon
            for (int r = 24; r > 6; r -= 3) disc(g, cx, iy, r, (accent & 0xFFFFFF) | ((7 + (int) (5 * glow[i])) << 24));
            icon(g, ICONS[i], cx - 11 * scale / 2, iy - 11 * scale / 2 + 1, scale, deep);
            icon(g, ICONS[i], cx - 11 * scale / 2, iy - 11 * scale / 2, scale, mix(accent, 0xFFFFFFFF, 0.25F + glow[i] * 0.4F));
            centered(g, "\u00a7l" + TILE_NAMES[i], cx, cy + 14, 0xFFFFFFFF);
        }

        int x = width / 2 - 40, y = height / 2 - 34;
        // the accent edge around the middle card slowly pulses
        float pulse = 0.5F + 0.5F * (float) Math.sin(now / 500.0);
        soft(g, x - 5, y - 5, 90, 78, 0xFF000000, 0xFF000000);
        soft(g, x - 1, y - 1, 82, 70, mix(accent, deep, pulse), 0xFF24242C);
        soft(g, x, y, 80, 68, 0xFF23212B, 0xFF121216);
        var player = Minecraft.getInstance().player;
        String name = player == null ? "Player" : player.getName().getString();
        for (int r = 22; r > 14; r -= 2) disc(g, width / 2, y + 22, r, (accent & 0xFFFFFF) | 0x14000000);
        soft(g, width / 2 - 15, y + 7, 30, 30, accent, deep);
        centered(g, "\u00a7l" + name.substring(0, 1).toUpperCase(), width / 2, y + 18, 0xFFFFFFFF);
        centered(g, font.plainSubstrByWidth(name, 74), width / 2, y + 42, 0xFFFFFFFF);
        centered(g, "BlxnK client", width / 2, y + 54, mix(accent, 0xFF8A8A94, 0.4F));
    }

    // rounded box with a top to bottom color fade
    private static void soft(GuiGraphicsExtractor g, int x, int y, int w, int h, int top, int bottom) {
        int[] corner = {6, 4, 3, 2, 1, 1};
        for (int row = 0; row < h; row++) {
            int edge = Math.min(row, h - 1 - row);
            int in = edge < corner.length ? corner[edge] : 0;
            g.fill(x + in, y + row, x + w - in, y + row + 1, mix(top, bottom, row / (float) Math.max(1, h - 1)));
        }
    }

    private static void disc(GuiGraphicsExtractor g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy < r; dy++) {
            int half = (int) Math.sqrt(r * r - (dy + 0.5) * (dy + 0.5));
            g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, color);
        }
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

    private static int mix(int a, int b, float t) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            int from = (a >>> shift) & 255, to = (b >>> shift) & 255;
            out |= Math.round(from + (to - from) * t) << shift;
        }
        return out;
    }

    private boolean overCard(double mx, double my) {
        return inside(mx, my, width / 2 - 44, height / 2 - 38, 88, 76);
    }

    private void centered(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        g.text(font, text, x - font.width(text) / 2, y, color);
    }

    private void list(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = left(), y = top(), w = panelW();
        Theme.box(g, x, y, w, panelH(), 0xF5080809);
        g.text(font, "<", x + 10, y + 16, 0xFFB8B8BE);
        String title = page == Page.MODELS ? "3D Models"
                : page == Page.VISUALS ? "Visuals" : page == Page.SETTINGS ? "Settings" : "Themes";
        g.text(font, "\u00a7l" + title, x + 26, y + 12, 0xFFFFFFFF);
        g.text(font, page == Page.MODELS ? "Press F5 to see them" : page == Page.VISUALS ? "Looks and effects"
                : page == Page.SETTINGS ? "HUD and more" : "Pick a color", x + 26, y + 24, 0xFF8E8E96);
        if (search.visible) Theme.box(g, x + w - 108, y + 10, 100, 22, 0xFF171718);

        List<Row> rows = rows();
        scroll = Math.max(0, Math.min(maxScroll(), scroll));
        for (int i = scroll; i < Math.min(rows.size(), scroll + rowsShown()); i++) {
            Row row = rows.get(i);
            int ry = y + TOP + (i - scroll) * STEP;
            boolean hover = inside(mouseX, mouseY, x + 6, ry, w - 16, STEP - 2);
            if (row.kind().equals("head")) {
                g.text(font, "\u00a7l" + row.name(), x + 10, ry + 12, Theme.light());
                continue;
            }
            if (row.kind().equals("edit")) {
                Theme.box(g, x + 6, ry, w - 16, STEP - 2, hover ? Theme.light() : Theme.dark());
                g.text(font, "\u00a7l" + row.name(), x + 14, ry + 4, 0xFFFFFFFF);
                g.text(font, "Drag widgets anywhere", x + 14, ry + 15, 0xFFEBD6FF);
                g.text(font, ">", x + w - 24, ry + 9, 0xFFFFFFFF);
                continue;
            }
            if (hover) Theme.box(g, x + 6, ry, w - 16, STEP - 2, 0xFF151517);
            if (row.kind().equals("reset")) {
                g.text(font, "\u00a7l" + row.name(), x + 14, ry + 4, 0xFFFFFFFF);
                g.text(font, "Positions and colors", x + 14, ry + 15, 0xFF8E8E96);
                continue;
            }
            boolean theme = row.kind().equals("theme");
            boolean active = theme ? Settings.get("theme", "Purple").equals(row.name()) : Settings.on(row.name());
            String below = theme ? (active ? "Selected" : "Click to use") : Descriptions.TEXT.get(row.name());
            g.text(font, "\u00a7l" + row.name(), x + 14, ry + 4,
                    theme ? Theme.light(i) : 0xFFFFFFFF);
            g.text(font, font.plainSubstrByWidth(below, w - 70), x + 14, ry + 15, 0xFF8E8E96);
            // switch
            int sx = x + w - 42, sy = ry + 7;
            Theme.box(g, sx, sy, 26, 12, active ? Theme.light() : 0xFF29292E);
            Theme.box(g, active ? sx + 15 : sx + 1, sy + 1, 10, 10, 0xFFF0F0F4);
            g.fill(x + 12, ry + STEP - 2, x + w - 14, ry + STEP - 1, 0xFF18181C);
        }
        if (maxScroll() > 0) {
            int track = rowsShown() * STEP - 2;
            int bar = Math.max(12, track * rowsShown() / rows.size());
            int by = y + TOP + (track - bar) * scroll / maxScroll();
            g.fill(x + w - 6, by, x + w - 3, by + bar, Theme.dark());
        }
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        if (page == Page.HOME) {
            if (overCard(mx, my)) return true;
            Page[] pages = {Page.VISUALS, Page.MODELS, Page.SETTINGS, Page.THEMES};
            for (int i = 0; i < 4; i++) {
                int x = left() + (i % 2) * (tileW() + 8), y = top() + (i / 2) * (tileH() + 8);
                if (inside(mx, my, x, y, tileW(), tileH())) {
                    open(pages[i]);
                    return true;
                }
            }
            return super.mouseClicked(event, doubleClick);
        }
        if (inside(mx, my, left() + 2, top() + 6, 22, 30)) {
            open(Page.HOME);
            return true;
        }
        List<Row> rows = rows();
        for (int i = scroll; i < Math.min(rows.size(), scroll + rowsShown()); i++) {
            Row row = rows.get(i);
            int ry = top() + TOP + (i - scroll) * STEP;
            if (row.kind().equals("head") || !inside(mx, my, left() + 6, ry, panelW() - 16, STEP - 2)) continue;
            if (row.kind().equals("switch")) Settings.toggle(row.name());
            else if (row.kind().equals("theme")) Settings.set("theme", row.name());
            else if (row.kind().equals("reset")) Hud.WIDGETS.forEach(Hud.Widget::reset);
            else Minecraft.getInstance().gui.setScreen(new HudEditScreen());
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, Math.min(maxScroll(), scroll - (int) Math.signum(scrollY)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
