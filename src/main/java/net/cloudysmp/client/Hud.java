package net.cloudysmp.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

// every movable box on the screen
public final class Hud {
    public static final String[] COLOR_NAMES = {"Default", "Theme", "White", "Green", "Yellow", "Red", "Blue", "Rainbow"};

    public abstract static class Widget {
        final String id, title;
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
            return !Settings.on("No HUD Background")
                    && Settings.get("w." + id + ".bg", "true").equals("true");
        }

        int colorIndex() {
            try {
                return Math.floorMod(Integer.parseInt(Settings.get("w." + id + ".color", "0")), COLOR_NAMES.length);
            } catch (NumberFormatException e) {
                return 0;
            }
        }

        int color() {
            int choice = colorIndex();
            if (choice == 0) {
                if (Settings.on("Rainbow Text")) choice = 7;
                else if (Settings.on("Purple Text")) return 0xFFB57BFF;
                else if (Settings.on("Blue Text")) choice = 6;
                else if (Settings.on("Green Text")) choice = 3;
                else if (Settings.on("Yellow Text")) choice = 4;
            }
            return switch (choice) {
                case 1 -> Theme.light();
                case 3 -> 0xFF6BFF7A;
                case 4 -> 0xFFFFE14D;
                case 5 -> 0xFFFF5555;
                case 6 -> 0xFF5CC8FF;
                case 7 -> 0xFF000000 | java.awt.Color.HSBtoRGB(
                        (System.currentTimeMillis() % 3000) / 3000.0F, 0.6F, 1.0F);
                default -> 0xFFFFFFFF;
            };
        }

        void place(int screenW, int screenH) {
            double fx = read("x", Settings.on("HUD On Right") && id.equals("info") ? 1.0
                    : Settings.on("HUD On Right") && id.equals("modules") ? 0.0 : defaultX);
            double fy = read("y", defaultY);
            x = (int) Math.round(fx * Math.max(0, screenW - w - 4)) + 2;
            y = (int) Math.round(fy * Math.max(0, screenH - h - 4)) + 2;
        }

        private double read(String axis, double fallback) {
            try {
                return Double.parseDouble(Settings.get("w." + id + "." + axis, String.valueOf(fallback)));
            } catch (NumberFormatException e) {
                return fallback;
            }
        }

        void moveTo(int newX, int newY, int screenW, int screenH) {
            double fx = (newX - 2) / (double) Math.max(1, screenW - w - 4);
            double fy = (newY - 2) / (double) Math.max(1, screenH - h - 4);
            Settings.set("w." + id + ".x", String.valueOf(Math.max(0, Math.min(1, fx))));
            Settings.set("w." + id + ".y", String.valueOf(Math.max(0, Math.min(1, fy))));
        }

        void reset() {
            for (String part : new String[] {"x", "y", "color", "bg", "hidden"}) {
                Settings.set("w." + id + "." + part, null);
            }
        }
    }

    public static final List<Widget> WIDGETS = List.of(
            new Info(), new Modules(), new SpotifyCard(), new Lyrics(), new Armor(), new Keys(),
            new Server(), new PlayerCard());

    public static void draw(GuiGraphicsExtractor g, Minecraft mc, boolean editing) {
        if (mc.player == null) return;
        for (Widget widget : WIDGETS) {
            boolean something = !widget.hidden() && widget.measure(mc);
            if (!something) {
                if (!editing) continue;
                widget.w = Math.max(60, mc.font.width(widget.title) + 12);
                widget.h = 18;
            }
            widget.place(g.guiWidth(), g.guiHeight());
            if (something) {
                widget.draw(g, mc);
            } else {
                Theme.box(g, widget.x, widget.y, widget.w, widget.h, 0x80303038);
                g.text(mc.font, widget.title, widget.x + 6, widget.y + 5, 0xFF9A9AA2);
            }
        }
    }

    private static final class Info extends Widget {
        private List<String> lines = List.of();

        Info() {
            super("info", "Info", 0, 0);
        }

        @Override
        boolean measure(Minecraft mc) {
            lines = CloudyClient.infoLines(mc, mc.player);
            int max = Math.max(1, (mc.getWindow().getGuiScaledHeight() - 16) / 11);
            if (lines.size() > max) lines = lines.subList(0, max);
            w = 8;
            for (String line : lines) w = Math.max(w, mc.font.width(line) + 8);
            h = lines.size() * 11 + 3;
            return !lines.isEmpty();
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            int color = color();
            for (int i = 0; i < lines.size(); i++) {
                int ly = y + i * 11;
                if (background()) g.fill(x, ly, x + mc.font.width(lines.get(i)) + 8, ly + 11, 0x90000000);
                g.text(mc.font, lines.get(i), x + 4, ly + 2, color);
            }
        }
    }

    private static final class Modules extends Widget {
        private List<String> names = List.of();

        Modules() {
            super("modules", "Module List", 1, 0);
        }

        @Override
        boolean measure(Minecraft mc) {
            if (!Settings.on("Module List")) return false;
            List<String> on = new ArrayList<>();
            for (String name : Settings.ON.keySet()) {
                if (Settings.on(name) && !name.equals("Module List")) on.add(name);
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
            boolean right = x + w / 2 > mc.getWindow().getGuiScaledWidth() / 2;
            int accent = colorIndex() == 0 ? Theme.light() : color();
            for (int i = 0; i < names.size(); i++) {
                int width = mc.font.width(names.get(i)) + 14;
                int rx = right ? x + w - width : x;
                int ry = y + i * 14;
                if (background()) Theme.box(g, rx, ry, width, 13, 0xD0161A26);
                int bar = right ? rx + width - 2 : rx;
                g.fill(bar, ry + 2, bar + 2, ry + 11, accent);
                g.text(mc.font, names.get(i), rx + 6, ry + 3, 0xFFFFFFFF);
            }
        }
    }

    private static final class SpotifyCard extends Widget {
        SpotifyCard() {
            super("spotify", "Spotify", 0.5, 0);
        }

        @Override
        boolean measure(Minecraft mc) {
            w = 176;
            h = 42;
            return Settings.on("Spotify Now Playing");
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            Spotify.card(g, mc.font, x, y, w, background(), colorIndex() == 0 ? 0xFF1DB954 : color());
        }
    }

    private static final class Lyrics extends Widget {
        Lyrics() {
            super("lyrics", "Lyrics", 0.5, 0.74);
        }

        @Override
        boolean measure(Minecraft mc) {
            w = Math.min(240, mc.getWindow().getGuiScaledWidth() - 20);
            h = 48;
            return Settings.on("Spotify Lyrics");
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            Spotify.lyrics(g, mc.font, x, y, w, background(), colorIndex() == 0 ? 0xFF1DB954 : color());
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
                if (background()) Theme.box(g, x, sy, w, 18, 0x90000000);
                g.item(stack, x + w - 18, sy + 1);
                if (!stack.isDamageableItem()) continue;
                int left = CloudyClient.percent(stack);
                String text = left + "%";
                int shade = colorIndex() != 0 ? color() : left > 50 ? 0xFF6BFF7A : left > 20 ? 0xFFFFE14D : 0xFFFF5555;
                g.text(mc.font, text, x + w - 21 - mc.font.width(text), sy + 5, shade);
            }
        }
    }

    private static final class Keys extends Widget {
        Keys() {
            super("keys", "Keystrokes", 0, 0.6);
        }

        @Override
        boolean measure(Minecraft mc) {
            w = 62;
            h = 83;
            return Settings.on("Keystrokes");
        }

        @Override
        void draw(GuiGraphicsExtractor g, Minecraft mc) {
            key(g, mc, "W", x + 21, y, 20, mc.options.keyUp.isDown());
            key(g, mc, "A", x, y + 21, 20, mc.options.keyLeft.isDown());
            key(g, mc, "S", x + 21, y + 21, 20, mc.options.keyDown.isDown());
            key(g, mc, "D", x + 42, y + 21, 20, mc.options.keyRight.isDown());
            key(g, mc, "LMB", x, y + 42, 30, mc.options.keyAttack.isDown());
            key(g, mc, "RMB", x + 32, y + 42, 30, mc.options.keyUse.isDown());
            key(g, mc, "SPACE", x, y + 63, 62, mc.options.keyJump.isDown());
        }

        private void key(GuiGraphicsExtractor g, Minecraft mc, String label, int kx, int ky, int width,
                boolean down) {
            if (down) Theme.box(g, kx, ky, width, 20, Theme.dark());
            else if (background()) Theme.box(g, kx, ky, width, 20, 0x90000000);
            g.text(mc.font, label, kx + (width - mc.font.width(label)) / 2, ky + 6, color());
        }
    }

    private static final class Server extends Widget {
        private String ip = "";

        Server() {
            super("server", "Server", 0, 0.28);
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
            if (background()) Theme.box(g, x, y, w, h, 0xC0080809);
            ServerIcon.draw(g, mc.font, x + 3, y + 3, Settings.on("Anti-Leak"));
            g.text(mc.font, ip, x + 33, y + 11, color());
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
            if (background()) Theme.box(g, x, y, w, h, 0xC0080809);
            Theme.box(g, x + 4, y + 4, 22, 22, Theme.dark());
            g.text(mc.font, name.substring(0, 1).toUpperCase(), x + 12, y + 11, 0xFFFFFFFF);
            g.text(mc.font, name, x + 31, y + 6, color());
            float health = Math.min(1.0F, mc.player.getHealth() / Math.max(1.0F, mc.player.getMaxHealth()));
            int bar = w - 37;
            g.fill(x + 31, y + 19, x + 31 + bar, y + 23, 0xFF2A2A30);
            g.fill(x + 31, y + 19, x + 31 + (int) (bar * health), y + 23, Theme.light());
        }
    }
}
