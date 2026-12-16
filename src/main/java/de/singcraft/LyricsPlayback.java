package de.singcraft;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class LyricsPlayback {
    private static final Logger LOGGER = LoggerFactory.getLogger("SingCraft");
    private static final long RETRY_NANOS = 30_000_000_000L;
    private static final Lyrics PREVIEW = new Lyrics(null, null, List.of(
            new Lyrics.Line(0, 3200, List.of(
                    new Lyrics.Segment("Sing ", 0, 450), new Lyrics.Segment("mit ", 450, 800),
                    new Lyrics.Segment("dem ", 800, 1150), new Lyrics.Segment("Wind", 1150, 2550))),
            new Lyrics.Line(3200, 6500, List.of(
                    new Lyrics.Segment("Lass ", 3200, 3650), new Lyrics.Segment("die ", 3650, 4000),
                    new Lyrics.Segment("Worte ", 4000, 4730), new Lyrics.Segment("schweben", 4730, 6100))),
            new Lyrics.Line(6500, 9400, List.of(
                    new Lyrics.Segment("Hier ", 6500, 7100), new Lyrics.Segment("bleibt ", 7100, 7700),
                    new Lyrics.Segment("jede ", 7700, 8300), new Lyrics.Segment("Zeile", 8300, 9250)))));
    private final SpotifySession spotify;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            Thread.ofVirtual().name("SingCraft lyrics").factory());
    private final List<Provider> providers;
    private final LinkedHashMap<Playback.Track, Lookup> cache = new LinkedHashMap<>(32, 0.75f, true);
    private Playback.Track track;
    private Future<Lookup> lookup;
    private Lookup result;
    private long previewStart;
    private boolean preview;

    LyricsPlayback(SpotifySession spotify) {
        this.spotify = spotify;
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
        var primary = new LrcRed(http);
        var backups = new BackupLyrics(http);
        providers = List.of(new Provider(Lyrics.Source.LRC_RED, primary::find),
                new Provider(Lyrics.Source.LRCLIB, backups::fromLrclib),
                new Provider(Lyrics.Source.AMLL, backups::fromAmll));
    }

    void tick(boolean active) {
        Playback playback = active ? spotify.playback() : null;
        Playback.Track current = playback == null ? null : playback.track();
        if (!java.util.Objects.equals(track, current)) {
            if (lookup != null) {
                lookup.cancel(true);
                lookup = null;
            }
            track = current;
            result = track == null ? null : cache.get(track);
        }
        if (track == null) {
            return;
        }
        if (lookup != null && lookup.isDone()) {
            try {
                result = lookup.get();
                cache.put(track, result);
                if (cache.size() > 32) {
                    cache.pollFirstEntry();
                }
            } catch (java.util.concurrent.ExecutionException e) {
                LOGGER.debug("Lyrics lookup failed", e.getCause());
                result = new Lookup(null, System.nanoTime() + RETRY_NANOS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            lookup = null;
        }
        if (lookup == null && playback.playing()
                && (result == null || result.retryAt() != 0 && System.nanoTime() >= result.retryAt())) {
            Playback.Track requested = track;
            lookup = worker.submit(() -> find(requested));
        }
    }

    private Lookup find(Playback.Track requested) throws InterruptedException {
        Lyrics best = null;
        boolean failed = false;
        for (Provider provider : providers) {
            try {
                Lyrics found = provider.search().find(requested);
                if (found != null) {
                    if (found.hasWordTiming()) {
                        return new Lookup(found, 0);
                    }
                    if (best == null) {
                        best = found;
                    }
                }
            } catch (java.io.IOException | RuntimeException e) {
                LOGGER.debug("Lyrics lookup on {} failed", provider.source().label, e);
                failed = true;
            }
        }
        return new Lookup(best, best == null && failed ? System.nanoTime() + RETRY_NANOS : 0);
    }

    void startPreview() {
        preview = true;
        previewStart = System.nanoTime();
    }

    Frame frame(Settings settings) {
        long now = System.nanoTime();
        Frame sample = previewFrame(now);
        if (sample != null) {
            return sample;
        }
        Playback playback = spotify.playback();
        return settings.enabled && playback != null && playback.playing() ? songFrame(playback, settings.offsetMs, now) : null;
    }

    Frame previewFrame(long now) {
        if (preview) {
            long position = (now - previewStart) / 1_000_000;
            if (position < 9400) {
                return new Frame(PREVIEW, Math.max(0, position));
            }
            preview = false;
        }
        return null;
    }

    static Frame sampleFrame(long position) {
        return new Frame(PREVIEW, position);
    }

    Frame songFrame(Playback playback, int offset, long now) {
        if (!playback.track().equals(track) || result == null || result.lyrics() == null) {
            return null;
        }
        return new Frame(result.lyrics(), playback.positionAt(now) + offset);
    }

    String status() {
        if (!"singcraft.status.playing".equals(spotify.status())) {
            return spotify.status();
        }
        if (lookup != null || result == null) {
            return "singcraft.status.searching";
        }
        if (result.lyrics() == null) {
            return result.retryAt() == 0 ? "singcraft.status.no_lyrics" : "singcraft.status.lyrics_error";
        }
        return result.lyrics().hasWordTiming() ? "singcraft.status.word_sync" : "singcraft.status.line_sync";
    }

    Lyrics.Source source() {
        return result != null && result.lyrics() != null ? result.lyrics().source() : Lyrics.Source.LRC_RED;
    }

    URI sourcePage() {
        return result != null && result.lyrics() != null ? result.lyrics().page() : Lyrics.Source.LRC_RED.home;
    }

    void close() {
        worker.shutdownNow();
    }

    record Frame(Lyrics lyrics, long position) {}

    private record Lookup(Lyrics lyrics, long retryAt) {}

    private record Provider(Lyrics.Source source, Search search) {}

    @FunctionalInterface
    private interface Search {
        Lyrics find(Playback.Track requested) throws java.io.IOException, InterruptedException;
    }
}
