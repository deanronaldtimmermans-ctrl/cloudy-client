package net.cloudysmp.client;

import java.util.ArrayList;
import java.util.List;

// the extra settings behind every option (right click it)
public final class Opt {
    public static final String[] COLOR_NAMES = {"Default", "Theme", "White", "Green", "Yellow", "Red", "Blue", "Rainbow"};

    public record Setting(String key, String label, int min, int max, int step, int def, String unit) {}

    private static Setting percent(String key, String label, int min, int max, int def) {
        return new Setting(key, label, min, max, 5, def, "%");
    }

    private static final Setting OPACITY = percent("opacity", "Opacity", 10, 100, 100);
    private static final Setting SIZE = percent("size", "Size", 50, 200, 100);

    private static boolean in(String category, String name) {
        for (String entry : Settings.CATEGORIES.get(category)) {
            if (entry.equals(name)) return true;
        }
        return false;
    }

    // true for features that are one line in the info box
    static boolean isLine(String name) {
        if (name.equals("Server Address") || name.equals("Keystrokes") || name.endsWith("Warning")
                || name.equals("Break Reminder")) return false;
        return in("Info", name) || in("Items", name) || in("Gear", name) || name.endsWith(" Count");
    }

    static boolean isWidget(String name) {
        return switch (name) {
            case "FPS Display", "Totem HUD", "Info Box", "Watermark", "Module List", "Player Card", "Spotify Now Playing", "Spotify Lyrics", "Armor HUD",
                    "Keystrokes", "Server Address" -> true;
            default -> false;
        };
    }

    static boolean hasColor(String name) {
        if (name.equals("Cool Swords") || name.equals("Player Nametags")) return false;
        if (isWidget(name) || isLine(name)) return true;
        if (name.endsWith("Warning") || name.equals("Break Reminder")) return true;
        if (name.equals("Wings") || name.equals("Cape") || name.equals("Cloak") || name.equals("China Hat")
                || name.equals("Halo") || name.equals("Demon Horns") || in("Cool FX", name) || in("Kill Effects", name) || in("Swing", name) || name.equals("Sky Lyrics") || name.equals("Split Lyrics")) return true;
        return name.endsWith("Crosshair") || name.equals("Screen Frame");
    }

    private static final java.util.Map<String, List<Setting>> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    public static List<Setting> list(String name) {
        return CACHE.computeIfAbsent(name, Opt::build);
    }

    private static List<Setting> build(String name) {
        List<Setting> out = new ArrayList<>();
        if (isWidget(name)) {
            out.add(OPACITY);
            out.add(SIZE);
            out.add(percent("bg", "Background", 0, 100, name.equals("Spotify Lyrics") ? 0 : 100));
        } else if (isLine(name)) {
            out.add(OPACITY);
            out.add(percent("bg", "Background", 0, 100, 100));
        } else if (name.endsWith("Warning") || name.equals("Break Reminder")) {
            out.add(OPACITY);
            out.add(SIZE);
        } else if (name.endsWith("Crosshair")) {
            out.add(OPACITY);
            out.add(percent("size", "Size", 50, 300, 100));
        } else if (in("Cool FX", name)) {
            out.add(OPACITY);
            out.add(percent("size", "Size", 50, 300, 100));
            out.add(percent("speed", "Speed", 0, 300, 100));
            if (name.equals("Black Hole")) out.add(new Setting("height", "Height", -150, 150, 10, 0, ""));
        } else if (in("Kill Effects", name)) {
            out.add(OPACITY);
            out.add(percent("size", "Size", 50, 300, 100));
        } else if (name.equals("Swing Effect")) {
            out.add(new Setting("style", "Style", 0, SwingBlock.STYLES.length - 1, 1, 0, ""));
            out.add(OPACITY);
            out.add(percent("size", "Size", 50, 200, 100));
            out.add(percent("thick", "Thickness", 25, 300, 100));
            out.add(new Setting("flip", "Other way (1 = yes)", 0, 1, 1, 0, ""));
        } else if (name.equals("Player Nametags")) {
            out.add(percent("size", "Size", 50, 200, 100));
        } else if (name.equals("Cool Swords")) {
            out.add(new Setting("style", "Style", 0, Swords.STYLES.length - 1, 1, 0, ""));
        } else if (name.equals("Freelook")) {
            out.add(new Setting("distance", "Camera distance", 2, 40, 1, 6, " blocks"));
        } else if (name.equals("Block Outline")) {
            out.add(OPACITY);
            out.add(new Setting("thick", "Thickness", 1, 12, 1, 3, ""));
            out.add(percent("fill", "Fill", 0, 60, 0));
        } else if (name.equals("Minion Mode")) {
            out.add(percent("size", "How small", 25, 90, 50));
        } else if (name.equals("Split Lyrics")) {
            out.add(OPACITY);
            out.add(percent("size", "Size", 50, 200, 100));
        } else if (name.equals("Sky Lyrics")) {
            out.add(OPACITY);
            out.add(percent("size", "Size", 50, 300, 100));
            out.add(new Setting("height", "Height in the sky", 0, 20, 1, 5, ""));
            out.add(new Setting("distance", "Distance", 6, 40, 1, 14, " blocks"));
        } else if (name.equals("Custom Sky")) {
            out.add(new Setting("style", "Style", 0, Sky.STYLES.length - 1, 1, 0, ""));
            out.add(OPACITY);
            out.add(percent("stars", "Stars", 0, 200, 100));
        } else if (name.equals("Custom Shield")) {
            out.add(new Setting("height", "Shield height (low = lower)", -80, 30, 2, -20, ""));
            out.add(percent("size", "Shield size", 30, 140, 100));
            out.add(new Setting("side", "Sideways", -40, 40, 2, 0, ""));
        } else if (name.equals("Cape") || name.equals("Cloak")) {
            if (name.equals("Cape")) {
                out.add(new Setting("style", "Style", 0, Capes.STYLES.length - 1, 1, 0, ""));
            }
            out.add(OPACITY);
            out.add(percent("size", "Size", 60, 160, 100));
        } else if (name.equals("Wings") || name.equals("China Hat") || name.equals("Halo")
                || name.equals("Demon Horns")) {
            if (name.equals("Wings")) {
                out.add(new Setting("style", "Style", 0, WingStyles.NAMES.length - 1, 1, 0, ""));
            }
            out.add(OPACITY);
            out.add(percent("size", "Size", 50, 300, 100));
            out.add(new Setting("height", "Height", -50, 50, 5, 0, ""));
            if (name.equals("Wings")) out.add(percent("speed", "Flap speed", 0, 300, 100));
        } else if (name.equals("Low Fire")) {
            out.add(new Setting("height", "Fire height (low = lower)", -60, 40, 5, -30, ""));
        } else if (name.equals("Small Items")) {
            out.add(new Setting("amount", "Smaller", 5, 80, 5, 30, ""));
        } else if (name.equals("Low Hands and Shield")) {
            out.add(new Setting("height", "Hand height", -50, 20, 2, -18, ""));
            out.add(new Setting("side", "Sideways", -30, 30, 2, 0, ""));
        } else if (name.equals("Zoom")) {
            out.add(new Setting("fov", "Zoom view (low = closer)", 30, 60, 1, 30, ""));
        } else if (name.equals("World Rain")) {
            out.add(percent("strength", "Strength", 10, 100, 100));
        } else if (name.endsWith(" Tint")) {
            out.add(percent("opacity", "Strength", 10, 300, 100));
        } else if (name.equals("Cinematic Bars")) {
            out.add(OPACITY);
            out.add(percent("size", "Bar height", 25, 250, 100));
        } else if (name.equals("Screen Frame")) {
            out.add(OPACITY);
            out.add(new Setting("thick", "Thickness", 1, 8, 1, 2, " px"));
        } else if (in("Effects", name)) {
            out.add(OPACITY);
            out.add(percent("amount", "Amount", 25, 300, 100));
            out.add(percent("speed", "Speed", 25, 300, 100));
        }
        return out;
    }

    static String[] styles(String name) {
        return switch (name) {
            case "Custom Sky" -> Sky.STYLES;
            case "Wings" -> WingStyles.NAMES;
            case "Cape" -> Capes.STYLES;
            case "Cool Swords" -> Swords.STYLES;
            default -> SwingBlock.STYLES;
        };
    }

    public static int get(String name, String key) {
        for (Setting s : list(name)) {
            if (!s.key().equals(key)) continue;
            try {
                int value = Integer.parseInt(Settings.get("o." + name + "." + key, String.valueOf(s.def())));
                return Math.max(s.min(), Math.min(s.max(), value));
            } catch (NumberFormatException e) {
                return s.def();
            }
        }
        return 100;
    }

    static float factor(String name, String key) {
        return get(name, key) / 100.0F;
    }

    static int colorIndex(String name) {
        try {
            return Math.floorMod(Integer.parseInt(Settings.get("o." + name + ".color", "0")), COLOR_NAMES.length);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // the picked color, or the fallback while it is on Default
    static int color(String name, int fallback) {
        return palette(colorIndex(name), fallback);
    }

    static int palette(int choice, int fallback) {
        return switch (choice) {
            case 1 -> Theme.light();
            case 2 -> 0xFFFFFFFF;
            case 3 -> 0xFF6BFF7A;
            case 4 -> 0xFFFFE14D;
            case 5 -> 0xFFFF5555;
            case 6 -> 0xFF5CC8FF;
            case 7 -> 0xFF000000 | java.awt.Color.HSBtoRGB(
                    (System.currentTimeMillis() % 3000) / 3000.0F, 0.6F, 1.0F);
            default -> fallback;
        };
    }

    static int fade(int color, float amount) {
        int alpha = Math.max(0, Math.min(255, Math.round((color >>> 24) * amount)));
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    static void reset(String name) {
        for (Setting s : list(name)) Settings.set("o." + name + "." + s.key(), null);
        Settings.set("o." + name + ".color", null);
    }
}
