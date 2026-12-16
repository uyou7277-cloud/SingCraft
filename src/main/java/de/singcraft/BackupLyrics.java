package de.singcraft;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static de.singcraft.LyricsHttp.encode;

final class BackupLyrics {
    private static final Logger LOGGER = LoggerFactory.getLogger("SingCraft");
    private final LyricsHttp lrclib;
    private final LyricsHttp amll;

    BackupLyrics(HttpClient http) {
        lrclib = new LyricsHttp(http, Lyrics.Source.LRCLIB.home.toString());
        amll = new LyricsHttp(http, "https://api.amll.dev/");
    }

    Lyrics fromLrclib(Playback.Track track) throws IOException, InterruptedException {
        var match = new TrackMatch(track);
        String response = lrclib.get("api/search?track_name=" + encode(match.titleForSearch())
                + "&artist_name=" + encode(match.artistForSearch()));
        if (response == null) {
            return null;
        }
        for (var hit : rank(JsonParser.parseString(response).getAsJsonArray(), candidate ->
                match.score(List.of(TrackMatch.value(candidate, "trackName")), List.of(TrackMatch.value(candidate, "artistName")),
                        List.of(TrackMatch.value(candidate, "albumName")), TrackMatch.duration(candidate)))) {
            var candidate = hit.data();
            List<Lyrics.Line> lines = List.of();
            if ("true".equals(TrackMatch.value(candidate, "hasWordSync"))) {
                try {
                    lines = LyricsParser.parseLyricsfile(TrackMatch.value(candidate, "lyricsfile"), track.durationMs());
                } catch (RuntimeException e) {
                    LOGGER.debug("Could not parse LRCLIB Lyricsfile", e);
                }
            }
            if (lines.isEmpty()) {
                lines = LyricsParser.parseLrc(TrackMatch.value(candidate, "syncedLyrics"), track.durationMs());
            }
            if (!lines.isEmpty()) {
                return new Lyrics(Lyrics.Source.LRCLIB, Lyrics.Source.LRCLIB.home, lines);
            }
        }
        return null;
    }

    Lyrics fromAmll(Playback.Track track) throws IOException, InterruptedException {
        var match = new TrackMatch(track);
        String response = amll.get("v1/lyrics/search?musicName=" + encode(match.titleForSearch())
                + "&artistName=" + encode(match.artistForSearch()) + "&pageSize=20");
        if (response == null) {
            return null;
        }
        var items = JsonParser.parseString(response).getAsJsonObject().getAsJsonObject("data").getAsJsonArray("items");
        Lyrics best = null;
        for (var hit : rank(items, candidate -> match.score(values(candidate, "musicNames"),
                values(candidate, "artistNames"), values(candidate, "albumNames"), Double.NaN)).stream().limit(3).toList()) {
            String id = TrackMatch.value(hit.data(), "id");
            if (!id.matches("[0-9]{1,19}")) {
                continue;
            }
            String entry = amll.get("v1/lyrics/get?id=" + id);
            if (entry == null) {
                continue;
            }
            var data = JsonParser.parseString(entry).getAsJsonObject().getAsJsonObject("data");
            try {
                var lines = LyricsParser.parseMatchingTtml(TrackMatch.value(data, "lyrics"), track.durationMs());
                if (!lines.isEmpty()) {
                    var lyrics = new Lyrics(Lyrics.Source.AMLL, Lyrics.Source.AMLL.home, lines);
                    if (lyrics.hasWordTiming()) {
                        return lyrics;
                    }
                    if (best == null) {
                        best = lyrics;
                    }
                }
            } catch (Exception e) {
                LOGGER.debug("Could not parse AMLL TTML for {}", id, e);
            }
        }
        return best;
    }

    private static List<String> values(JsonObject candidate, String key) {
        var array = candidate.getAsJsonArray(key);
        return array == null ? List.of() : array.asList().stream().map(JsonElement::getAsString).toList();
    }

    private static List<Match> rank(JsonArray candidates, java.util.function.ToDoubleFunction<JsonObject> score) {
        var matches = new ArrayList<Match>();
        for (var candidate : candidates) {
            if (candidate.isJsonObject()) {
                var data = candidate.getAsJsonObject();
                double value = score.applyAsDouble(data);
                if (Double.isFinite(value)) {
                    matches.add(new Match(data, value));
                }
            }
        }
        matches.sort(Comparator.comparingDouble(Match::score).reversed());
        return matches;
    }

    private record Match(JsonObject data, double score) {}
}
