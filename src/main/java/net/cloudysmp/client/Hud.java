package net.cloudysmp.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

// every movable box on the screen
public final class Hud {
    public abstract static class Widget {
        final String id, title;
        float scale = 1.0F, backgroundLevel = 1.0F;
        private final double defaultX, defaultY;
        int x, y, w, h;

        Widget(String id, String title, double defaultX, double defaultY) {
            this.id = id;
            this.title = title;
            this.defaultX = defaultX;
            this.defaultY = defaultY;
        }

        // sets w and h, false when there is nothing to show
        abstract boolean measure(Minecraft mc);

        abstract void draw(GuiGraphicsExtractor g, Minecraft mc);

        boolean hidden() {
            return Settings.get("w." + id + ".hidden", "false").equals("true");
        }

        boolean background() {
            return !Settings.on("No HUD Background") && Opt.get(title, "bg") > 0;
        }

        // background color faded by the Background slider
        int shade(int color) {
            return Opt.fade(color, Opt.factor(title, "bg"));
        }

        int colorIndex() {
            return Opt.colorIndex(title);
        }

        int color() {
            int fallback = 0xFFFFFFFF;
            if (Settings.on("Rainbow Text")) fallback = Opt.palette(7, fallback);
            else if (Settings.on("Purple Text")) fallback = 0xFFB57BFF;
            else if (Settings.on("Blue Text")) fallback = 0xFF5CC8FF;
            else if (Settings.on("Green Text")) fallback = 0xFF6BFF7A;
            else if (Settings.on("Yellow Text")) fallback = 0xFFFFE14D;
            return Opt.color(title, fallback);
        }

        // size on screen after scaling
        int shownW() {
            return Math.round(w * scale);
        }

        int shownH() {
            return Math.round(h * scale);
        }

        void place(int screenW, int screenH) {
            double fx = read("x", Settings.on("HUD On Right") && id.equals("info") ? 1.0
                    : Settings.on("HUD On Right") && id.equals("modules") ? 0.0 : defaultX);
            double fy = read("y", defaultY);
            x = (int) Math.round(fx * Math.max(0, screenW - shownW() - 4)) + 2;
            y = (int) Math.round(fy * Math.max(0, screenH - shownH() - 4)) + 2;
        }

        private double read(String axis, double fallback) {
            try {
                return Double.parseDouble(Settings.get("w." + id + "." + axis, String.valueOf(fallback)));
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        void moveTo(int newX, int newY, int screenW, int screenH) {
            double fx = (newX - 2) / (double) Math.max(1, screenW - shownW() - 4);
            double fy = (newY - 2) / (double) Math.max(1, screenH - shownH() - 4);
            Settings.set("w." + id + ".x", String.valueOf(Math.max(0, Math.min(1, fx))));
            Settings.set("w." + id + ".y", String.valueOf(Math.max(0, Math.min(1, fy))));
        }

        void resetPosition() {
            Settings.set("w." + id + ".x", null);
            Settings.set("w." + id + ".y", null);
        }
    }

    public static final List<Widget> WIDGETS = List.of(
            new Mark(), new Info(), new Modules(), new SpotifyCard(), new Lyrics(), new Armor(), new Keys(),
            new Server(), new PlayerCard(), new Totems());

    public static void draw(GuiGraphicsExtractor g, Minecraft mc, boolean editing) {
        if (mc.player == null) return;
        for (Widget widget : WIDGETS) {
            widget.scale = Opt.factor(widget.title, "size");
            boolean something = widget.measure(mc);
            if (!something) {
                if (!editing) continue;
                widget.w = Math.max(60, mc.font.width(widget.title) + 12);
                widget.h = 18;
            }
            widget.place(g.guiWidth(), g.guiHeight());
            if (something) {
                Theme.opacity = Opt.factor(widget.title, "opacity");
                g.pose().pushMatrix();
                g.pose().translate((float) widget.x, (float) widget.y);
                g.pose().scale(widget.scale, widget.scale);
                g.pose().translate((float) -widget.x, (float) -widget.y);
                widget.draw(g, mc);
                g.pose().popMatrix();
                Theme.opacity = 1.0F;
            } else {
                widget.scale = 1.0F;
                Theme.box(g, widget.x, widget.y, widget.w, widget.h, 0x80303038);
                Theme.text(g, mc.font, widget.title, widget.x + 6, widget.y + 5, 0xFF9A9AA2);
            }
        }
    }

    private static final class Mark extends Widget {
        Mark() {
            super("mark", "Watermark", 0, 0);
        }

        @Override
        boolean measure(Minecraft mc) {
            w = mc.font.width("\u00a7lBlxnK") + 14;
            h = 17;
            return Settings.on("Watermark");
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            if (background()) Theme.box(g, x, y, w, h, shade(0xF0141318));
            int tx = x + 7;
            Theme.text(g, mc.font, "\u00a7lB", tx, y + 5, Opt.color(title, Theme.light()));
            Theme.text(g, mc.font, "\u00a7llxnK", tx + mc.font.width("\u00a7lB"), y + 5, 0xFFFFFFFF);
        }
    }

    private static final class Info extends Widget {
        private CloudyClient.Lines lines = new CloudyClient.Lines();
        private int count;
        private long updated;

        Info() {
            super("info", "Info Box", 0, 0.1);
        }

        @Override
        boolean measure(Minecraft mc) {
            if (!Settings.on("Info Box")) return false;
            // ten times a second is enough, and much cheaper than every frame
            long now = System.currentTimeMillis();
            if (now - updated > 100) {
                updated = now;
                lines = CloudyClient.infoLines(mc, mc.player);
                count = Math.min(lines.size(), Math.max(1, (mc.getWindow().getGuiScaledHeight() - 16) / 11));
                w = 8;
                for (int i = 0; i < count; i++) w = Math.max(w, mc.font.width(lines.get(i)) + 8);
                h = count * 11 + 3;
            }
            return count > 0;
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            float whole = Theme.opacity;
            int base = color();
            for (int i = 0; i < count; i++) {
                String owner = lines.owners.get(i);
                int ly = y + i * 11;
                Theme.opacity = whole * Opt.factor(owner, "opacity");
                if (background()) {
                    int back = Opt.fade(shade(0x90000000), Opt.factor(owner, "bg"));
                    Theme.fill(g, x, ly, x + mc.font.width(lines.get(i)) + 8, ly + 11, back);
                }
                Theme.text(g, mc.font, lines.get(i), x + 4, ly + 2, Opt.color(owner, base));
            }
            Theme.opacity = whole;
        }
    }

    private static final class Modules extends Widget {
        private List<String> names = List.of();
        private long updated;

        Modules() {
            super("modules", "Module List", 1, 0);
        }

        @Override
        boolean measure(Minecraft mc) {
            if (!Settings.on("Module List")) return false;
            long now = System.currentTimeMillis();
            if (now - updated < 250) return !names.isEmpty();
            updated = now;
            List<String> on = new ArrayList<>();
            for (String name : Settings.ON.keySet()) {
                if (Settings.on(name) && !name.equals("Module List") && !name.equals("Watermark")
                        && !name.equals("Info Box")) on.add(name);
            }
            on.sort(Comparator.comparingInt((String name) -> mc.font.width(name)).reversed());
            int max = Math.max(1, (mc.getWindow().getGuiScaledHeight() - 16) / 14);
            names = on.size() > max ? on.subList(0, max) : on;
            w = names.isEmpty() ? 0 : mc.font.width(names.get(0)) + 14;
            h = names.size() * 14;
            return !names.isEmpty();
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            boolean right = x + shownW() / 2 > mc.getWindow().getGuiScaledWidth() / 2;
            int accent = colorIndex() == 0 ? Theme.light() : color();
            for (int i = 0; i < names.size(); i++) {
                int width = mc.font.width(names.get(i)) + 14;
                int rx = right ? x + w - width : x;
                int ry = y + i * 14;
                if (background()) Theme.box(g, rx, ry, width, 13, shade(0xD0161A26));
                int bar = right ? rx + width - 2 : rx;
                Theme.fill(g, bar, ry + 2, bar + 2, ry + 11, accent);
                Theme.text(g, mc.font, names.get(i), rx + 6, ry + 3, 0xFFFFFFFF);
            }
        }
    }

    private static final class SpotifyCard extends Widget {
        SpotifyCard() {
            super("spotify", "Spotify Now Playing", 0.5, 0);
        }

        @Override
        boolean measure(Minecraft mc) {
            w = 160;
            h = 36;
            return Settings.on("Spotify Now Playing");
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            Spotify.card(g, mc.font, x, y, w, background() ? Opt.factor(title, "bg") : 0, Opt.color(title, 0xFF1DB954));
        }
    }

    private static final class Lyrics extends Widget {
        Lyrics() {
            super("lyrics", "Spotify Lyrics", 0.5, 0.74);
        }

        @Override
        boolean measure(Minecraft mc) {
            w = Math.min(240, mc.getWindow().getGuiScaledWidth() - 20);
            h = 48;
            return Settings.on("Spotify Lyrics");
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            Spotify.lyrics(g, mc.font, x, y, w, background() ? Opt.factor(title, "bg") : 0, Opt.color(title, 0xFF1DB954));
        }
    }

    private static final class Armor extends Widget {
        private final List<ItemStack> stacks = new ArrayList<>();

        Armor() {
            super("armor", "Armor HUD", 1, 0.7);
        }

        @Override
        boolean measure(Minecraft mc) {
            if (!Settings.on("Armor HUD")) return false;
            stacks.clear();
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                    EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack stack = mc.player.getItemBySlot(slot);
                if (!stack.isEmpty()) stacks.add(stack);
            }
            w = 52;
            h = stacks.size() * 19;
            return !stacks.isEmpty();
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            for (int i = 0; i < stacks.size(); i++) {
                ItemStack stack = stacks.get(i);
                int sy = y + i * 19;
                if (background()) Theme.box(g, x, sy, w, 18, shade(0x90000000));
                g.item(stack, x + w - 18, sy + 1);
                if (!stack.isDamageableItem()) continue;
                int left = CloudyClient.percent(stack);
                String text = left + "%";
                int shade = colorIndex() != 0 ? color() : left > 50 ? 0xFF6BFF7A : left > 20 ? 0xFFFFE14D : 0xFFFF5555;
                Theme.text(g, mc.font, text, x + w - 21 - mc.font.width(text), sy + 5, shade);
            }
        }
    }

    // left half of the keyboard with the mouse next to it
    private static final class Keys extends Widget {
        // label, scancode, column start, row, width
        private static final Object[][] LAYOUT = {
            {"1", 30, 0, 0, 12}, {"2", 31, 13, 0, 12}, {"3", 32, 26, 0, 12}, {"4", 33, 39, 0, 12},
            {"5", 34, 52, 0, 12},
            {"Tab", 43, 0, 1, 19}, {"Q", 20, 20, 1, 12}, {"W", 26, 33, 1, 12}, {"E", 8, 46, 1, 12},
            {"R", 21, 59, 1, 12}, {"T", 23, 72, 1, 12},
            {"Cap", 57, 0, 2, 22}, {"A", 4, 23, 2, 12}, {"S", 22, 36, 2, 12}, {"D", 7, 49, 2, 12},
            {"F", 9, 62, 2, 12}, {"G", 10, 75, 2, 12},
            {"Shift", 225, 0, 3, 28}, {"Z", 29, 29, 3, 12}, {"X", 27, 42, 3, 12}, {"C", 6, 55, 3, 12},
            {"V", 25, 68, 3, 12}, {"B", 5, 81, 3, 12},
            {"Ctrl", 224, 0, 4, 22}, {"", 44, 36, 4, 57}
        };

        private final java.util.ArrayDeque<Long> left = new java.util.ArrayDeque<>();
        private final java.util.ArrayDeque<Long> right = new java.util.ArrayDeque<>();
        private boolean leftWas, rightWas;

        // clicks in the last second
        private static int count(java.util.ArrayDeque<Long> clicks, boolean down, boolean was, long now) {
            if (down && !was) clicks.add(now);
            while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.pollFirst();
            return clicks.size();
        }

        private void small(GuiGraphicsExtractor g, Minecraft mc, String text, int middle, int ty) {
            g.pose().pushMatrix();
            g.pose().translate((float) middle, (float) ty);
            g.pose().scale(0.8F, 0.8F);
            Theme.text(g, mc.font, text, -mc.font.width(text) / 2, 0, color());
            g.pose().popMatrix();
        }

        Keys() {
            super("keys", "Keystrokes", 0, 0.62);
        }

        @Override
        boolean measure(Minecraft mc) {
            w = 128;
            h = 64;
            return Settings.on("Keystrokes");
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            boolean playing = mc.gui.screen() == null;
            for (Object[] key : LAYOUT) {
                boolean down = playing && InputConstants.isKeyDown((Integer) key[1]);
                cap(g, mc, (String) key[0], x + (Integer) key[2], y + (Integer) key[3] * 13, (Integer) key[4], 12,
                        down);
            }
            // the mouse, with clicks per second under it
            int mx = x + 98, my = y;
            boolean attack = playing && mc.options.keyAttack.isDown(), use = playing && mc.options.keyUse.isDown();
            if (background()) Theme.box(g, mx, my, 30, 44, shade(0xB0101014));
            cap(g, mc, "L", mx + 2, my + 2, 12, 20, attack);
            cap(g, mc, "R", mx + 16, my + 2, 12, 20, use);
            Theme.fill(g, mx + 14, my + 6, mx + 16, my + 15, Theme.light());
            long now = System.currentTimeMillis();
            int lcps = count(left, attack, leftWas, now), rcps = count(right, use, rightWas, now);
            leftWas = attack;
            rightWas = use;
            small(g, mc, lcps + " | " + rcps, mx + 15, my + 47);
            small(g, mc, "CPS", mx + 15, my + 56);
        }

        private void cap(GuiGraphicsExtractor g, Minecraft mc, String label, int kx, int ky, int width, int height,
                boolean down) {
            int back = down ? Theme.dark() : shade(0xA0101014);
            if (down || background()) {
                Theme.fill(g, kx + 1, ky, kx + width - 1, ky + height, back);
                Theme.fill(g, kx, ky + 1, kx + 1, ky + height - 1, back);
                Theme.fill(g, kx + width - 1, ky + 1, kx + width, ky + height - 1, back);
            }
            if (label.isEmpty()) {
                Theme.fill(g, kx + 14, ky + height / 2, kx + width - 14, ky + height / 2 + 1, color());
                return;
            }
            float small = label.length() > 1 ? 0.7F : 0.85F;
            g.pose().pushMatrix();
            g.pose().translate(kx + width / 2.0F, ky + height / 2.0F);
            g.pose().scale(small, small);
            Theme.text(g, mc.font, label, -mc.font.width(label) / 2, -4, color());
            g.pose().popMatrix();
        }
    }

    // totem picture and how many you carry, just above the XP level
    private static final class Totems extends Widget {
        private ItemStack icon;
        private int total;

        Totems() {
            super("totem", "Totem HUD", 0.5, 0.8);
        }

        @Override
        boolean measure(Minecraft mc) {
            if (!Settings.on("Totem HUD")) return false;
            total = 0;
            for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
                ItemStack stack = mc.player.getInventory().getItem(i);
                if (stack.is(Items.TOTEM_OF_UNDYING)) total += stack.getCount();
            }
            w = 18;
            h = 17;
            return true;
        }

        @Override
        void place(int screenW, int screenH) {
            super.place(screenW, screenH);
            // until you drag it, sit exactly over the level number
            if (Settings.get("w.totem.x", null) == null) {
                x = (screenW - shownW()) / 2;
                y = screenH - 36 - shownH();
            }
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            if (icon == null) icon = new ItemStack(Items.TOTEM_OF_UNDYING);
            g.item(icon, x + 1, y);
            String text = String.valueOf(total);
            // drawn after the picture, a little to the right of its corner
            Theme.text(g, mc.font, "\u00a7l" + text, x + 19 - mc.font.width(text), y + 9,
                    total == 0 ? 0xFFFF5555 : color());
        }
    }

    private static final class Server extends Widget {
        private String ip = "";

        Server() {
            super("server", "Server Address", 0, 0.28);
        }

        @Override
        boolean measure(Minecraft mc) {
            var server = mc.getCurrentServer();
            if (!Settings.on("Server Address") || server == null) return false;
            ip = Settings.on("Anti-Leak") ? "Server hidden" : server.ip;
            w = mc.font.width(ip) + 40;
            h = 30;
            return true;
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            if (background()) Theme.box(g, x, y, w, h, shade(0xC0080809));
            ServerIcon.draw(g, mc.font, x + 3, y + 3, Settings.on("Anti-Leak"));
            Theme.text(g, mc.font, ip, x + 33, y + 11, color());
        }
    }

    private static final class PlayerCard extends Widget {
        private String name = "";

        PlayerCard() {
            super("player", "Player Card", 1, 0.98);
        }

        @Override
        boolean measure(Minecraft mc) {
            if (!Settings.on("Player Card")) return false;
            name = mc.player.getName().getString();
            w = Math.max(100, mc.font.width(name) + 40);
            h = 30;
            return true;
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            if (background()) Theme.box(g, x, y, w, h, shade(0xC0080809));
            Theme.box(g, x + 4, y + 4, 22, 22, Theme.dark());
            Theme.text(g, mc.font, name.substring(0, 1).toUpperCase(), x + 12, y + 11, 0xFFFFFFFF);
            Theme.text(g, mc.font, name, x + 31, y + 6, color());
            float health = Math.min(1.0F, mc.player.getHealth() / Math.max(1.0F, mc.player.getMaxHealth()));
            int bar = w - 37;
            Theme.fill(g, x + 31, y + 19, x + 31 + bar, y + 23, 0xFF2A2A30);
            Theme.fill(g, x + 31, y + 19, x + 31 + (int) (bar * health), y + 23, Theme.light());
        }
    }
}
