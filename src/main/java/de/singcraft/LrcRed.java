package de.singcraft;

import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.http.HttpClient;
import java.util.List;
import java.util.regex.Pattern;

import static de.singcraft.TrackMatch.*;

final class LrcRed {
    private static final Logger LOGGER = LoggerFactory.getLogger("SingCraft");
    private static final Pattern ISRC = Pattern.compile("[A-Z]{2}[A-Z0-9]{3}[0-9]{7}");
    private static final Lyrics.Source SOURCE = Lyrics.Source.LRC_RED;
    private final LyricsHttp http;

    LrcRed(HttpClient http) {
        this.http = new LyricsHttp(http, SOURCE.home.toString());
    }

    Lyrics find(Playback.Track track) throws IOException, InterruptedException {
        TrackMatch match = new TrackMatch(track);
        String query = LyricsHttp.encode(match.titleForSearch() + " " + match.artistForSearch());
        String search = http.get("search.json?q=" + query);
        if (search == null) {
            return null;
        }
        String best = null;
        double bestScore = Double.NEGATIVE_INFINITY;
        var hits = JsonParser.parseString(search).getAsJsonObject().getAsJsonArray("hits");
        for (var hit : hits) {
            var candidate = hit.getAsJsonObject();
            String isrc = value(candidate, "isrc");
            if (!ISRC.matcher(isrc).matches()) {
                continue;
            }
            double score = match.score(List.of(value(candidate, "title")), List.of(value(candidate, "artist")),
                    List.of(value(candidate, "album")), duration(candidate));
            if (score > bestScore) {
                bestScore = score;
                best = isrc;
            }
        }
        if (best == null) {
            return null;
        }

        String ttml = http.get("s/" + best + ".ttml");
        if (ttml != null) {
            try {
                List<Lyrics.Line> lines = LyricsParser.parseTtml(ttml, track.durationMs());
                if (!lines.isEmpty()) {
                    return new Lyrics(SOURCE, SOURCE.home.resolve("s/" + best), lines);
                }
            } catch (Exception e) {
                LOGGER.debug("Could not parse TTML for {}", best, e);
            }
        }
        String lrc = http.get("s/" + best + ".lrc");
        if (lrc != null) {
            List<Lyrics.Line> lines = LyricsParser.parseLrc(lrc, track.durationMs());
            if (!lines.isEmpty()) {
                return new Lyrics(SOURCE, SOURCE.home.resolve("s/" + best), lines);
            }
        }
        return null;
    }

}
