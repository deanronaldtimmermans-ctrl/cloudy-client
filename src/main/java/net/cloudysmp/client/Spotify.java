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
    private static volatile String status = "Play a song in Spotify";
    private static volatile List<Line> lines = List.of();
    private static volatile boolean playing;
    private static volatile long played; // ms of the song before the last pause
    private static volatile long since;  // when it last started playing
    private static volatile long offset;
    private static volatile int[] cover;
    private static volatile long length;
    private static final int ART = 36;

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

    private static boolean wanted() {
        return Settings.on("Spotify Now Playing") || Settings.on("Spotify Lyrics") || Settings.on("Sky Lyrics") || Settings.on("Split Lyrics");
    }

    private static void loop() {
        while (true) {
            try {
                if (wanted()) {
                    if (System.getProperty("os.name").toLowerCase().contains("windows")) listen();
                    else status = "Spotify only works on Windows";
                }
                Thread.sleep(1000);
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

    // one PowerShell stays open and prints the window title every 100 ms
    private static void listen() throws Exception {
        String script = "[Console]::OutputEncoding=[Text.Encoding]::UTF8;$p=$null;$n=0;"
                + "while($true){"
                + "if(($null -eq $p) -and ($n % 10 -eq 0)){$p=Get-Process Spotify -ErrorAction SilentlyContinue"
                + " | Where-Object {$_.MainWindowTitle} | Select-Object -First 1};"
                + "$t='';if($p){$p.Refresh();if($p.HasExited){$p=$null}else{$t=$p.MainWindowTitle}};"
                + "if(($t -eq '') -and ($n % 10 -eq 9)){$p=$null};"
                + "[Console]::Out.WriteLine($t);[Console]::Out.Flush();"
                + "if(($n % 20 -eq 0) -and !(Get-Process -Id " + ProcessHandle.current().pid()
                + " -ErrorAction SilentlyContinue)){break};"
                + "$n++;Start-Sleep -Milliseconds 100}";
        Process process = new ProcessBuilder("powershell", "-NoProfile", "-Command", script)
                .redirectErrorStream(true).start();
        try (BufferedReader in = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while (wanted() && (line = in.readLine()) != null) update(line.trim());
        } finally {
            process.destroy();
        }
    }

    private static void update(String title) {
        int dash = title.indexOf(" - ");
        if (dash < 0 || title.startsWith("Spotify")) {
            // paused, or Spotify is closed
            if (playing) {
                played += System.currentTimeMillis() - since;
                playing = false;
            }
            status = title.isEmpty() ? "Play a song in Spotify" : "Paused";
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
            status = "Looking for lyrics...";
            // downloads run on their own threads so the title keeps updating
            background(() -> fetchCover(newArtist, newSong));
            background(() -> fetchLyrics(newArtist, newSong));
        } else if (!playing) {
            since = System.currentTimeMillis();
            playing = true;
        }
    }

    private static void background(Runnable job) {
        Thread thread = new Thread(job, "BlxnK download");
        thread.setDaemon(true);
        thread.start();
    }

    // false once the player moved on to another song
    private static boolean current(String by, String name) {
        return by.equals(artist) && name.equals(song);
    }

    private static void fetchLyrics(String by, String name) {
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
                if (!current(by, name)) return;
                lines = found;
                status = "";
                return;
            }
            if (current(by, name)) status = "No lyrics for this song";
        } catch (Exception e) {
            if (current(by, name)) status = "Could not load lyrics";
        }
    }

    static final int CARD_W = 180, CARD_H = 50;

    public static void card(GuiGraphicsExtractor g, Font font, int x, int y, int w, float background,
            int accent) {
        if (background > 0) {
            Theme.box(g, x, y, w, CARD_H, Opt.fade(0xE83A2358, background));
            Theme.box(g, x + 1, y + CARD_H / 2, w - 2, CARD_H / 2 - 1, Opt.fade(0x60140A26, background));
        }
        int[] art = cover;
        int ax = x + 7, ay = y + 7;
        if (art != null) {
            for (int py = 0; py < ART; py++) {
                int start = 0;
                for (int px = 1; px <= ART; px++) {
                    if (px < ART && art[py * ART + px] == art[py * ART + start]) continue;
                    Theme.fill(g, ax + start, ay + py, ax + px, ay + py + 1, art[py * ART + start]);
                    start = px;
                }
            }
        } else {
            Theme.box(g, ax, ay, ART, ART, 0xFF2A1C42);
            Theme.text(g, font, "\u266a", ax + 15, ay + 14, accent);
        }
        int tx = x + 50, room = w - 57;
        String name = song.isEmpty() ? status : song;
        Theme.text(g, font, font.plainSubstrByWidth("\u00a7l" + name, room - 18), tx, y + 6, 0xFFFFFFFF);
        Theme.text(g, font, font.plainSubstrByWidth(song.isEmpty() ? "" : artist, room - 18), tx, y + 16,
                0xFFB6A6D0);
        // bouncing bars in the corner
        double time = System.currentTimeMillis() / 180.0;
        for (int i = 0; i < 4; i++) {
            int high = playing ? 3 + (int) Math.abs(Math.sin(time + i * 1.7) * 8) : 3;
            Theme.fill(g, x + w - 20 + i * 4, y + 17 - high, x + w - 18 + i * 4, y + 17, accent);
        }
        if (song.isEmpty()) return;
        long total = length;
        long at = total > 0 ? Math.min(position(), total) : position();
        String time2 = clock(at);
        int bar = room - font.width(time2) - 6;
        Theme.fill(g, tx, y + 28, tx + bar, y + 30, 0xFF5B4680);
        if (total > 0) {
            int done = (int) (bar * at / total);
            Theme.fill(g, tx, y + 28, tx + done, y + 30, accent);
            Theme.box(g, tx + done - 2, y + 27, 4, 4, 0xFFFFFFFF);
        }
        Theme.text(g, font, time2, tx + bar + 6, y + 25, 0xFFD9CFF0);
        controls(g, tx + bar / 2, y + 35, accent);
    }

    // previous, pause or play, next: they show what is happening, you can't click the HUD
    private static void controls(GuiGraphicsExtractor g, int middle, int y, int accent) {
        int white = 0xFFFFFFFF;
        for (int i = 0; i < 5; i++) { // previous and next triangles
            Theme.fill(g, middle - 26 + i, y + 4 - i, middle - 25 + i, y + 6 + i, white);
            Theme.fill(g, middle + 25 - i, y + 4 - i, middle + 26 - i, y + 6 + i, white);
        }
        Theme.fill(g, middle - 28, y, middle - 26, y + 10, white);
        Theme.fill(g, middle + 26, y, middle + 28, y + 10, white);
        Theme.box(g, middle - 6, y - 1, 12, 12, accent);
        if (playing) {
            Theme.fill(g, middle - 3, y + 2, middle - 1, y + 8, white);
            Theme.fill(g, middle + 1, y + 2, middle + 3, y + 8, white);
        } else {
            for (int i = 0; i < 4; i++) {
                Theme.fill(g, middle - 2 + i, y + 2 + i, middle - 1 + i, y + 9 - i, white);
            }
        }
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
            if (!current(by, name)) return;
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
                    // slightly fewer shades, so more pixels join into one rectangle
                    out[y * ART + x] = 0xFF000000 | (image.getRGB(x * image.getWidth() / ART,
                            y * image.getHeight() / ART) & 0xE8E8E8);
                }
            }
            if (current(by, name)) cover = out;
        } catch (Exception e) {
            // no picture, the card still works
        }
    }

    private static String shownLine = "";
    private static long changedAt;

    // previous line, current line and next line in one soft panel
    record Now(String before, String current, String after, float progress, float fade, long age, boolean synced) {}

    // the line being sung and the ones around it
    static Now now() {
        List<Line> all = lines;
        String before = "", current = status, after = "";
        float progress = 0;
        if (!all.isEmpty()) {
            long at = position();
            int index = -1;
            for (int i = 0; i < all.size() && all.get(i).time() <= at; i++) index = i;
            current = index < 0 ? "" : all.get(index).text();
            before = index > 0 ? all.get(index - 1).text() : "";
            after = index + 1 < all.size() ? all.get(index + 1).text() : "";
            if (index >= 0 && index + 1 < all.size()) {
                long start = all.get(index).time(), end = all.get(index + 1).time();
                progress = Math.min(1.0F, (at - start) / (float) Math.max(1, end - start));
            }
            if (current.isEmpty()) current = "\u266a \u266a \u266a";
        }
        if (!current.equals(shownLine)) {
            shownLine = current;
            changedAt = System.currentTimeMillis();
        }
        float fade = Math.min(1.0F, (System.currentTimeMillis() - changedAt) / 250.0F);
        return new Now(before, current, after, progress, fade, System.currentTimeMillis() - changedAt, !all.isEmpty());
    }

    static void lyrics(GuiGraphicsExtractor g, Font font, int x, int y, int w, float background,
            int accent) {
        Now now = now();
        String before = now.before(), current = now.current(), after = now.after();
        float progress = now.progress(), fade = now.fade();
        if (current.isEmpty()) return;

        if (background > 0) Theme.box(g, x, y, w, 48, Opt.fade(0xB0080809, background));
        int middle = x + w / 2;
        line(g, font, before, middle, y + 3, w - 16, 0x66FFFFFF);
        // the line being sung is bigger and slides in
        int alpha = 90 + (int) (165 * fade);
        float big = 1.3F;
        g.pose().pushMatrix();
        g.pose().translate((float) middle, y + 17 + (1 - fade) * 4);
        g.pose().scale(big, big);
        line(g, font, "\u00a7l" + current, 0, 0, (int) ((w - 8) / big), (alpha << 24) | 0xFFFFFF);
        g.pose().popMatrix();
        // a short colored mark that fills up with the line
        int mark = 36;
        Theme.fill(g, middle - mark / 2, y + 30, middle - mark / 2 + (int) (mark * progress), y + 31, accent);
        line(g, font, after, middle, y + 36, w - 16, 0x66FFFFFF);
    }

    // the first three words of the line on the left of your screen, the last three on the right
    static void split(GuiGraphicsExtractor g, Font font) {
        if (!Settings.on("Split Lyrics")) return;
        Now now = now();
        String current = now.current().trim();
        if (current.isEmpty() || !now.synced()) return;
        String[] words = current.split("\\s+");
        int first = Math.min(3, words.length);
        int from = Math.max(first, words.length - 3);
        String left = String.join(" ", java.util.Arrays.copyOfRange(words, 0, first));
        String right = String.join(" ", java.util.Arrays.copyOfRange(words, from, words.length));
        int picked = Opt.colorIndex("Split Lyrics") == 0 ? 0xFFFFFF : Opt.color("Split Lyrics", 0xFFFFFFFF) & 0xFFFFFF;
        float shown = Math.max(0.05F, now.fade()) * Opt.factor("Split Lyrics", "opacity");
        int color = Opt.fade(0xFF000000 | picked, shown);
        float size = 1.6F * Opt.factor("Split Lyrics", "size");
        int slide = (int) ((1 - now.fade()) * 10);
        side(g, font, left, g.guiWidth() / 2 - 26 - slide, g.guiHeight() / 2 - 14, size, g.guiWidth() / 2 - 40, color, true);
        side(g, font, right, g.guiWidth() / 2 + 26 + slide, g.guiHeight() / 2 + 4, size, g.guiWidth() / 2 - 40, color, false);
    }

    // "edge" is the side of the text nearest your crosshair
    private static void side(GuiGraphicsExtractor g, Font font, String text, int edge, int y, float size, int room,
            int color, boolean endsThere) {
        if (text.isEmpty()) return;
        String bold = "\u00a7l" + text;
        float fit = Math.min(size, room / (float) Math.max(1, font.width(bold)));
        g.pose().pushMatrix();
        g.pose().translate((float) edge, (float) y);
        g.pose().scale(fit, fit);
        g.text(font, bold, endsThere ? -font.width(bold) : 0, 0, color);
        g.pose().popMatrix();
    }

    private static void line(GuiGraphicsExtractor g, Font font, String text, int middle, int y, int max, int color) {
        if (font.width(text) > max) text = font.plainSubstrByWidth(text, max - font.width("...")) + "...";
        Theme.text(g, font, text, middle - font.width(text) / 2, y, color);
    }
}
