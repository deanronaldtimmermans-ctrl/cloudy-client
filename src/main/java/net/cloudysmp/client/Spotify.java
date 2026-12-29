package net.cloudysmp.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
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
import javax.imageio.ImageIO;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/*
 * Reads the song from the Spotify app's window title (Windows only, no login).
 * Cover art comes from the iTunes search and lyrics from lrclib.net. Both are sent the artist and song name.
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
    private static volatile int[] cover;
    private static volatile long length;
    private static final int ART = 32;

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
            cover = null;
            length = 0;
            fetchCover(newArtist, newSong);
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

    public static void card(GuiGraphicsExtractor g, Font font, int x, int y, int w, boolean background,
            int accent) {
        if (background) Theme.box(g, x, y, w, 42, 0xE0101012);
        int[] art = cover;
        if (art != null) {
            for (int py = 0; py < ART; py++) {
                for (int px = 0; px < ART; px++) {
                    g.fill(x + 5 + px, y + 5 + py, x + 6 + px, y + 6 + py, art[py * ART + px]);
                }
            }
        } else {
            Theme.box(g, x + 5, y + 5, ART, ART, 0xFF26262C);
            g.text(font, "\u266a", x + 18, y + 17, accent);
        }
        int tx = x + 43, room = w - 49;
        String name = song.isEmpty() ? status : song;
        g.text(font, playing ? "\u25b6" : "\u23f8", tx, y + 6, accent);
        g.text(font, font.plainSubstrByWidth("\u00a7l" + name, room - 10), tx + 10, y + 6, 0xFFFFFFFF);
        g.text(font, font.plainSubstrByWidth(song.isEmpty() ? "" : artist, room), tx, y + 18, 0xFF9A9AA2);
        if (song.isEmpty()) return;
        long total = length;
        long at = total > 0 ? Math.min(position(), total) : position();
        String time = clock(at) + (total > 0 ? " / " + clock(total) : "");
        int bar = room - font.width(time) - 5;
        g.fill(tx, y + 33, tx + bar, y + 35, 0xFF33333A);
        if (total > 0) g.fill(tx, y + 33, tx + (int) (bar * at / total), y + 35, accent);
        g.text(font, time, tx + bar + 5, y + 30, 0xFFC8C8D0);
    }

    private static String clock(long ms) {
        long seconds = ms / 1000;
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    // cover picture and song length from the free iTunes search
    private static void fetchCover(String by, String name) {
        try {
            String url = "https://itunes.apple.com/search?media=music&entity=song&limit=1&term="
                    + URLEncoder.encode(by + " " + name, StandardCharsets.UTF_8);
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).build();
            String body = HTTP.send(request, HttpResponse.BodyHandlers.ofString()).body();
            var results = JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("results");
            if (results.isEmpty()) return;
            JsonObject first = results.get(0).getAsJsonObject();
            if (first.has("trackTimeMillis")) length = first.get("trackTimeMillis").getAsLong();
            if (!first.has("artworkUrl100")) return;
            HttpRequest art = HttpRequest.newBuilder(URI.create(first.get("artworkUrl100").getAsString()))
                    .timeout(Duration.ofSeconds(8)).build();
            byte[] data = HTTP.send(art, HttpResponse.BodyHandlers.ofByteArray()).body();
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(data));
            if (image == null) return;
            int[] out = new int[ART * ART];
            for (int y = 0; y < ART; y++) {
                for (int x = 0; x < ART; x++) {
                    out[y * ART + x] = 0xFF000000 | image.getRGB(x * image.getWidth() / ART,
                            y * image.getHeight() / ART);
                }
            }
            cover = out;
        } catch (Exception e) {
            // no picture, the card still works
        }
    }

    private static String shownLine = "";
    private static long changedAt;

    // previous line, current line and next line in one soft panel
    static void lyrics(GuiGraphicsExtractor g, Font font, int x, int y, int w, boolean background,
            int accent) {
        List<Line> now = lines;
        String before = "", current = status, after = "";
        float progress = 0;
        if (!now.isEmpty()) {
            long at = position();
            int index = -1;
            for (int i = 0; i < now.size() && now.get(i).time() <= at; i++) index = i;
            current = index < 0 ? "" : now.get(index).text();
            before = index > 0 ? now.get(index - 1).text() : "";
            after = index + 1 < now.size() ? now.get(index + 1).text() : "";
            if (index >= 0 && index + 1 < now.size()) {
                long start = now.get(index).time(), end = now.get(index + 1).time();
                progress = Math.min(1.0F, (at - start) / (float) Math.max(1, end - start));
            }
            if (current.isEmpty()) current = "\u266a \u266a \u266a";
        }
        if (current.isEmpty()) return;
        if (!current.equals(shownLine)) {
            shownLine = current;
            changedAt = System.currentTimeMillis();
        }
        float fade = Math.min(1.0F, (System.currentTimeMillis() - changedAt) / 250.0F);

        if (background) Theme.box(g, x, y, w, 48, 0xB0080809);
        int middle = x + w / 2;
        line(g, font, before, middle, y + 5, w - 16, 0x70FFFFFF);
        int alpha = 80 + (int) (175 * fade);
        line(g, font, "\u00a7l" + current, middle, y + 19 + (int) ((1 - fade) * 4), w - 16,
                (alpha << 24) | 0xFFFFFF);
        line(g, font, after, middle, y + 33, w - 16, 0x70FFFFFF);
        g.fill(x + 8, y + 45, x + w - 8, y + 46, 0x30FFFFFF);
        g.fill(x + 8, y + 45, x + 8 + (int) ((w - 16) * progress), y + 46, accent);
    }

    private static void line(GuiGraphicsExtractor g, Font font, String text, int middle, int y, int max, int color) {
        if (font.width(text) > max) text = font.plainSubstrByWidth(text, max - font.width("...")) + "...";
        g.text(font, text, middle - font.width(text) / 2, y, color);
    }
}
