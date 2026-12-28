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
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("cloudyclient.properties");

    static {
        for (String name : new String[] {"Low Fire", "Small Items", "Low Hands and Shield",
                "FPS Counter", "Coordinates", "Server Address", "Anti-Leak"}) {
            ON.put(name, false);
        }
    }

    public static boolean on(String name) {
        return ON.getOrDefault(name, false);
    }

    public static void load() {
        if (!Files.exists(FILE)) return;
        try (Reader in = Files.newBufferedReader(FILE)) {
            Properties p = new Properties();
            p.load(in);
            ON.replaceAll((k, v) -> Boolean.parseBoolean(p.getProperty(k, "false")));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void toggle(String name) {
        ON.put(name, !on(name));
        try (Writer out = Files.newBufferedWriter(FILE)) {
            Properties p = new Properties();
            ON.forEach((k, v) -> p.setProperty(k, String.valueOf(v)));
            p.store(out, "Cloudy Client");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
