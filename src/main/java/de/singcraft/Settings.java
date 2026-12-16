package de.singcraft;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class Settings {
    static final int MAX_WORDS_PER_GROUP = 12;
    private static final Logger LOGGER = LoggerFactory.getLogger("SingCraft");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("singcraft.json");

    boolean enabled = true;
    boolean wordTiming = true;
    boolean shadow = true;
    boolean seeThrough = false;
    boolean sky = false;
    SkyTheme skyTheme = SkyTheme.ORIGINAL;
    int glow = 0;
    int motion = 100;
    int light = 0;
    double size = 0.10;
    double height = 2.3;
    double distance = 10;
    int offsetMs = 0;
    int wordsPerGroup = 0;
    boolean repositionPerGroup = false;
    LyricPalette colors = new LyricPalette();
    HudSettings hud = new HudSettings();

    static Settings load() {
        if (Files.isRegularFile(FILE)) {
            try (var reader = Files.newBufferedReader(FILE)) {
                Settings settings = GSON.fromJson(reader, Settings.class);
                if (settings != null) {
                    if (settings.skyTheme == null) settings.skyTheme = SkyTheme.ORIGINAL;
                    settings.size = clamp(settings.size, 0.04, 0.18, 0.10);
                    settings.height = clamp(settings.height, 0.6, 5, 2.3);
                    settings.distance = clamp(settings.distance, 5, 24, 10);
                    settings.offsetMs = Math.clamp(settings.offsetMs, -2000, 2000);
                    settings.wordsPerGroup = Math.clamp(settings.wordsPerGroup, 0, MAX_WORDS_PER_GROUP);
                    settings.glow = Math.clamp(settings.glow, 0, 100);
                    settings.motion = Math.clamp(settings.motion, 0, 100);
                    settings.light = Math.clamp(settings.light, 0, 15);
                    if (settings.colors == null) {
                        settings.colors = new LyricPalette();
                    }
                    settings.colors.validate();
                    if (settings.hud == null) {
                        settings.hud = new HudSettings();
                    }
                    settings.hud.validate();
                    return settings;
                }
            } catch (IOException | RuntimeException e) {
                LOGGER.warn("Could not read SingCraft settings", e);
            }
        }
        return new Settings();
    }

    private static double clamp(double value, double min, double max, double fallback) {
        return Double.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Path temporary = FILE.resolveSibling("singcraft.json.tmp");
            Files.writeString(temporary, GSON.toJson(this));
            try {
                Files.move(temporary, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temporary, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOGGER.warn("Could not save SingCraft settings", e);
        }
    }
}
