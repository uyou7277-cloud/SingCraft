package de.singcraft;

import com.google.gson.JsonObject;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class TrackMatch {
    private static final Pattern REMASTER = Pattern.compile(
            "(?i)\\s*(?:[-–]\\s*|[\\[(])(?:\\d{4}\\s+)?remaster(?:ed)?(?:\\s+\\d{4})?[)\\]]?\\s*$");
    private final Playback.Track track;
    private final String artist;

    TrackMatch(Playback.Track track) {
        this.track = track;
        this.artist = track.artist().split("\\s*[,;]\\s*", 2)[0];
    }

    String titleForSearch() {
        return withoutRemaster(track.title());
    }

    String artistForSearch() {
        return artist;
    }

    double score(List<String> titles, List<String> artists, List<String> albums, double seconds) {
        String title = normalize(titleForSearch());
        if (title.isEmpty() || titles.stream().noneMatch(candidate -> title.equals(normalize(withoutRemaster(candidate))))
                || !(matches(artists, artist) || matches(artists, track.artist()))) {
            return Double.NEGATIVE_INFINITY;
        }
        double difference = Double.isNaN(seconds) ? 4 : Math.abs(track.durationMs() / 1000.0 - seconds);
        if (difference > 7) {
            return Double.NEGATIVE_INFINITY;
        }
        return (matches(albums, track.album()) ? 2 : 0) + (matches(titles, track.title()) ? 1 : 0) - difference;
    }

    static String value(JsonObject object, String key) {
        var value = object.get(key);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }

    static double duration(JsonObject object) {
        var value = object.get("duration");
        return value == null || value.isJsonNull() ? Double.NaN : value.getAsDouble();
    }

    private static boolean matches(List<String> candidates, String expected) {
        String normalized = normalize(expected);
        return !normalized.isBlank() && candidates.stream().anyMatch(value -> normalize(value).equals(normalized));
    }

    private static String withoutRemaster(String value) {
        return REMASTER.matcher(value).replaceFirst("").strip();
    }

    private static String normalize(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replaceAll("[’'\\p{Pd}]", "").replaceAll("[^\\p{L}\\p{N}]+", " ").strip();
    }
}
