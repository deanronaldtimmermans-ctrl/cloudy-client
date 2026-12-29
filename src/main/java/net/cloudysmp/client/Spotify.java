package net.cloudysmp.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/*
 * Reads the song from the Spotify app's window title (Windows only, no login).
 * Lyrics come from lrclib.net, which is sent the artist and song name.
 */
public final class Spotify {
    private record Line(long time, String text) {}

    private static final Pattern STAMP = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\]\\s*(.*)");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    private static volatile String song = "";
    private static volatile String artist = "";
    private static volatile String status = "Open Spotify and play a song";
    private static volatile List<Line> lines = List.of();
    private static volatile boolean playing;
    private static volatile long played; // ms of the song before the last pause
    private static volatile long since;  // when it last started playing
    private static volatile long offset;

    public static void start() {
        Thread thread = new Thread(Spotify::loop, "BlxnK Spotify");
        thread.setDaemon(true);
        thread.start();
    }

    public static void shift(long ms) {
        offset += ms;
    }

    private static long position() {
        return Math.max(0, played + (playing ? System.currentTimeMillis() - since : 0) + offset);
    }

    private static void loop() {
        while (true) {
            try {
                if (Settings.on("Spotify Now Playing") || Settings.on("Spotify Lyrics")) check();
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                status = "Could not read Spotify";
                try {
                    Thread.sleep(10000);
                } catch (InterruptedException stop) {
                    return;
                }
            }
        }
    }

    private static void check() throws Exception {
        if (!System.getProperty("os.name").toLowerCase().contains("windows")) {
            status = "Spotify only works on Windows";
            return;
        }
        String title = windowTitle();
        int dash = title.indexOf(" - ");
        if (dash < 0 || title.startsWith("Spotify")) {
            // paused, or Spotify is closed
            if (playing) {
                played += System.currentTimeMillis() - since;
                playing = false;
            }
            status = title.isEmpty() ? "Open Spotify and play a song" : "Paused";
            return;
        }
        String newArtist = title.substring(0, dash);
        String newSong = title.substring(dash + 3);
        if (!newSong.equals(song) || !newArtist.equals(artist)) {
            artist = newArtist;
            song = newSong;
            played = 0;
            offset = 0;
            since = System.currentTimeMillis();
            playing = true;
            lines = List.of();
            fetchLyrics(newArtist, newSong);
        } else if (!playing) {
            since = System.currentTimeMillis();
            playing = true;
        }
    }

    private static String windowTitle() throws Exception {
        Process process = new ProcessBuilder("powershell", "-NoProfile", "-Command",
                "[Console]::OutputEncoding=[Text.Encoding]::UTF8;"
                        + "(Get-Process Spotify -ErrorAction SilentlyContinue | "
                        + "Where-Object {$_.MainWindowTitle} | Select-Object -First 1).MainWindowTitle")
                .redirectErrorStream(true).start();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line = in.readLine();
            process.waitFor();
            return line == null ? "" : line.trim();
        }
    }

    private static void fetchLyrics(String by, String name) {
        status = "Looking for lyrics...";
        try {
            String url = "https://lrclib.net/api/search?artist_name=" + URLEncoder.encode(by, StandardCharsets.UTF_8)
                    + "&track_name=" + URLEncoder.encode(name, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", "BlxnK-Client/0.7.0").timeout(Duration.ofSeconds(10)).build();
            String body = HTTP.send(request, HttpResponse.BodyHandlers.ofString()).body();
            for (JsonElement element : JsonParser.parseString(body).getAsJsonArray()) {
                JsonObject result = element.getAsJsonObject();
                if (!result.has("syncedLyrics") || result.get("syncedLyrics").isJsonNull()) continue;
                List<Line> found = new ArrayList<>();
                for (String row : result.get("syncedLyrics").getAsString().split("\n")) {
                    Matcher m = STAMP.matcher(row.trim());
                    if (!m.matches()) continue;
                    long time = (long) ((Integer.parseInt(m.group(1)) * 60 + Double.parseDouble(m.group(2))) * 1000);
                    found.add(new Line(time, m.group(3)));
                }
                lines = found;
                status = "";
                return;
            }
            status = "No lyrics for this song";
        } catch (Exception e) {
            status = "Could not load lyrics";
        }
    }

    public static void draw(GuiGraphicsExtractor g, Font font, int width, int height) {
        if (Settings.on("Spotify Now Playing")) {
            String top = song.isEmpty() ? status : song;
            long seconds = position() / 1000;
            String below = song.isEmpty() ? "" : artist + "  " + seconds / 60 + ":" + String.format("%02d", seconds % 60)
                    + (playing ? "" : "  paused");
            top = font.plainSubstrByWidth(top, 150);
            below = font.plainSubstrByWidth(below, 150);
            int w = Math.max(font.width(top), font.width(below)) + 24;
            int x = (width - w) / 2;
            g.fill(x, 4, x + w, 30, 0xC0080809);
            g.fill(x, 4, x + 3, 30, 0xFF1DB954);
            g.text(font, "\u266a", x + 8, 8, 0xFF1DB954);
            g.text(font, top, x + 18, 8, 0xFFFFFFFF);
            g.text(font, below, x + 18, 19, 0xFF9A9AA2);
        }
        if (Settings.on("Spotify Lyrics")) {
            List<Line> now = lines;
            String current = status;
            String next = "";
            if (!now.isEmpty()) {
                long at = position();
                current = "...";
                next = now.get(0).text();
                for (int i = 0; i < now.size(); i++) {
                    if (now.get(i).time() > at) break;
                    current = now.get(i).text();
                    next = i + 1 < now.size() ? now.get(i + 1).text() : "";
                }
            }
            centered(g, font, current, width / 2, height - 80, 0xFFFFFFFF);
            centered(g, font, next, width / 2, height - 68, 0xFF9A9AA2);
        }
    }

    private static void centered(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color) {
        if (text.isEmpty()) return;
        int w = font.width(text);
        g.fill(x - w / 2 - 3, y - 2, x + w / 2 + 3, y + 10, 0x90000000);
        g.text(font, text, x - w / 2, y, color);
    }
}
