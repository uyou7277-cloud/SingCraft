package de.singcraft;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Locale;

final class SpotifySession {
    private static final Logger LOGGER = LoggerFactory.getLogger("SingCraft");
    private static final long STALE_NANOS = 5_000_000_000L;
    private static final String OPTIONS = "singcraft.status.";
    private final boolean supported = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    private volatile Sample sample = new Sample(null, "idle", System.nanoTime());
    private volatile boolean closed;
    private volatile Process process;
    private Thread thread;

    void start() {
        if (!supported || thread != null) {
            return;
        }
        thread = Thread.ofVirtual().name("SingCraft Spotify").start(this::watch);
    }

    Playback playback() {
        Sample current = sample;
        return System.nanoTime() - current.receivedAt() < STALE_NANOS ? current.playback() : null;
    }

    String status() {
        if (!supported) {
            return OPTIONS + "windows";
        }
        Sample current = sample;
        String status = System.nanoTime() - current.receivedAt() < STALE_NANOS ? current.state() : "media_error";
        return OPTIONS + status;
    }

    void close() {
        closed = true;
        Process child = process;
        if (child != null) {
            child.destroy();
        }
        if (thread != null) {
            thread.interrupt();
        }
    }

    private void watch() {
        while (!closed) {
            try {
                readWindowsSession();
            } catch (IOException | RuntimeException e) {
                if (!closed) {
                    LOGGER.debug("Could not read the Windows Spotify session", e);
                }
            }
            if (!closed) {
                sample = new Sample(null, "media_error", System.nanoTime());
                try {
                    Thread.sleep(5_000);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private void readWindowsSession() throws IOException {
        String script;
        try (InputStream stream = SpotifySession.class.getResourceAsStream("/singcraft/spotify-session.ps1")) {
            if (stream == null) {
                throw new IOException("Missing Windows media session script");
            }
            script = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
        String command = Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        String powershell = Path.of(System.getenv().getOrDefault("SystemRoot", "C:\\Windows"),
                "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toString();
        Process child = new ProcessBuilder(powershell, "-NoLogo", "-NoProfile", "-NonInteractive",
                "-WindowStyle", "Hidden", "-EncodedCommand", command)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
        process = child;
        try (var output = new BufferedReader(new InputStreamReader(child.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while (!closed && (line = output.readLine()) != null) {
                if (line.startsWith("{")) {
                    accept(JsonParser.parseString(line).getAsJsonObject());
                }
            }
        } finally {
            child.destroy();
            process = null;
        }
    }

    private void accept(JsonObject data) {
        long now = System.nanoTime();
        switch (data.get("state").getAsString()) {
            case "Playing", "Paused" -> {
                long duration = data.get("duration").getAsLong();
                if (duration <= 0) {
                    sample = new Sample(null, "no_timeline", now);
                    return;
                }
                var album = data.get("album");
                var track = new Playback.Track(data.get("title").getAsString(), data.get("artist").getAsString(),
                        album == null || album.isJsonNull() ? "" : album.getAsString(), duration);
                boolean playing = data.get("state").getAsString().equals("Playing");
                var playback = Playback.sample(track, playing, data.get("position").getAsLong(), now,
                        data.get("rate").getAsDouble(), sample.playback());
                sample = new Sample(playback, playing ? "playing" : "paused", now);
            }
            case "Idle" -> sample = new Sample(null, "idle", now);
            default -> sample = new Sample(null, "media_error", now);
        }
    }

    private record Sample(Playback playback, String state, long receivedAt) {}
}
