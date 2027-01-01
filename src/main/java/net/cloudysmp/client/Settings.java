package net.cloudysmp.client;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;

public final class Settings {
    public static final Map<String, Boolean> ON = new LinkedHashMap<>();
    public static final Map<String, String[]> CATEGORIES = new LinkedHashMap<>();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("cloudyclient.properties");

    static {
        CATEGORIES.put("Spotify", new String[] {"Spotify Now Playing", "Spotify Lyrics", "Split Lyrics", "Sky Lyrics"});
        CATEGORIES.put("Cool FX", new String[] {"Black Hole", "Tornado", "Orbit Orbs", "Energy Rings", "Galaxy", "Jump Circle", "Anchor Shake", "Pink Trail"});
        CATEGORIES.put("Cosmetics", new String[] {"Minion Mode", "Wings", "Cape", "Cloak", "China Hat", "Halo", "Demon Horns", "Armor HUD"});
        CATEGORIES.put("CPvP", new String[] {"Low Fire", "Custom Shield", "Small Items", "Low Hands and Shield", "Totem Count", "Crystal Count", "Obsidian Count", "Pearl Count", "XP Bottle Count", "Gapple Count", "Anchor Count", "Glowstone Count", "Arrow Count"});
        CATEGORIES.put("Items", new String[] {"God Apple Count", "Cobweb Count", "Ender Chest Count", "Shield Count", "Elytra Count", "Rocket Count", "Wind Charge Count", "Mace Count", "Chorus Count", "Golden Carrot Count", "Steak Count", "Potion Count", "Splash Potion Count", "Water Bucket Count", "Lava Bucket Count", "TNT Count", "Diamond Count", "Netherite Count", "Emerald Count", "Iron Count", "Gold Count", "Torch Count"});
        CATEGORIES.put("Info", new String[] {"FPS Counter", "Ping", "Coordinates", "Nether Coordinates", "Chunk Position", "Direction", "Dimension", "Light Level", "Server Address", "Players Online", "Clock", "Play Time", "World Day", "Speed Meter", "Top Speed", "Distance Walked", "Memory Usage", "Hunger and Saturation", "Health Number", "Armor Points", "XP Level", "Attack Cooldown", "Air Supply", "Fall Distance", "Movement State", "Empty Slots", "Selected Slot", "Held Item Name", "Offhand Item Name"});
        CATEGORIES.put("Gear", new String[] {"Armor Status", "Held Item Durability", "Offhand Durability", "Keystrokes", "Low Armor Warning", "Low Health Warning", "Low Food Warning", "No Totem Warning", "Void Warning", "Break Reminder"});
        CATEGORIES.put("Swing", new String[] {"Swing Effect", "Block Outline", "Cool Swords"});
        CATEGORIES.put("Sky", new String[] {"Custom Sky"});
        CATEGORIES.put("Kill Effects", new String[] {"Kill Lightning", "Kill Burst", "Kill Soul", "Kill Shockwave", "Kill Vortex", "Kill Firework", "Kill Skull", "Kill Head Rip"});
        CATEGORIES.put("World", new String[] {"Freelook", "FPS Boost", "Zoom", "World Rain", "No Rain", "No View Bobbing"});
        CATEGORIES.put("Crosshair", new String[] {"Dot Crosshair", "Plus Crosshair", "Box Crosshair", "Big Crosshair", "Green Crosshair", "Purple Crosshair", "Red Crosshair", "Elytra Crosshair"});
        CATEGORIES.put("Effects", new String[] {"Rain Overlay", "Snow Overlay", "Fireflies", "Falling Leaves", "Confetti", "Purple Tint", "Blue Tint", "Warm Tint", "Night Tint", "Cinematic Bars", "Screen Frame"});
        CATEGORIES.put("HUD", new String[] {"Totem HUD", "Watermark", "Info Box", "Module List", "Player Card", "Glass Inventory", "Inventory Blur", "Custom Hotbar", "Armor By Hotbar", "Fast Mouse", "FPS Display", "Player Nametags"});
        CATEGORIES.put("Style", new String[] {"Purple Text", "Blue Text", "Green Text", "Yellow Text", "Rainbow Text", "No HUD Background", "HUD On Right", "Anti-Leak"});
        for (String[] names : CATEGORIES.values()) {
            for (String name : names) ON.put(name, false);
        }
        ON.put("Module List", true);
        ON.put("Watermark", true);
        ON.put("Totem HUD", true);
        for (String name : new String[] {"Jump Circle", "Anchor Shake", "Pink Trail", "Freelook", "Cool Swords", "Elytra Crosshair", "Glass Inventory", "Inventory Blur", "Custom Hotbar",
                "Armor By Hotbar", "Fast Mouse", "FPS Display", "Player Nametags"}) {
            ON.put(name, true);
        }
    }

    // extra choices such as theme and widget positions
    private static final Properties EXTRA = new Properties();

    public static boolean on(String name) {
        return ON.getOrDefault(name, false);
    }

    public static String get(String key, String fallback) {
        return EXTRA.getProperty(key, fallback);
    }

    public static void set(String key, String value) {
        if (value == null) EXTRA.remove(key);
        else EXTRA.setProperty(key, value);
        save();
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try (Reader in = Files.newBufferedReader(FILE)) {
            Properties p = new Properties();
            p.load(in);
            ON.replaceAll((k, v) -> Boolean.parseBoolean(p.getProperty(k, String.valueOf(v))));
            for (String key : p.stringPropertyNames()) {
                if (!ON.containsKey(key)) EXTRA.setProperty(key, p.getProperty(key));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void toggle(String name) {
        ON.put(name, !on(name));
        // a new info line needs the box it lives in
        if (on(name) && Opt.isLine(name)) ON.put("Info Box", true);
        save();
    }

    public static void allOff() {
        ON.replaceAll((k, v) -> false);
        save();
    }

    private static void save() {
        try (Writer out = Files.newBufferedWriter(FILE)) {
            Properties p = new Properties();
            p.putAll(EXTRA);
            ON.forEach((k, v) -> p.setProperty(k, String.valueOf(v)));
            p.store(out, "BlxnK Client");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
