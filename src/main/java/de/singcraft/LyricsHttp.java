package de.singcraft;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

final class LyricsHttp {
    private static final String USER_AGENT = "SingCraft/" + FabricLoader.getInstance().getModContainer("singcraft")
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse("dev")
            + " (+https://github.com/uyou7277-cloud/SingCraft; contact: uyou7277@gmail.com)";
    private final HttpClient http;
    private final URI base;
    private long blockedUntil;

    LyricsHttp(HttpClient http, String base) {
        this.http = http;
        this.base = URI.create(base);
    }

    String get(String path) throws IOException, InterruptedException {
        if (blockedUntil != 0 && System.nanoTime() - blockedUntil < 0) {
            throw new IOException(base.getHost() + " rate limit is active");
        }
        var request = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(5))
                .header("User-Agent", USER_AGENT).GET().build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        int status = response.statusCode();
        if (status == 404 || status == 204) {
            return null;
        }
        if (status == 429) {
            long seconds = retryDelay(response.headers().firstValue("Retry-After").orElse(""));
            blockedUntil = System.nanoTime() + Duration.ofSeconds(Math.clamp(seconds, 5, 86_400)).toNanos();
        }
        if (status != 200) {
            throw new IOException(base.getHost() + " returned HTTP " + status);
        }
        return response.body();
    }

    static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static long retryDelay(String header) {
        if (header.matches("[0-9]{1,9}")) {
            return Long.parseLong(header);
        }
        try {
            return Duration.between(ZonedDateTime.now(), ZonedDateTime.parse(header,
                    DateTimeFormatter.RFC_1123_DATE_TIME)).toSeconds();
        } catch (DateTimeParseException ignored) {
            return 60;
        }
    }
}
