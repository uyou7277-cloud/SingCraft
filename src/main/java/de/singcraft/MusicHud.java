package de.singcraft;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class MusicHud {
    static final int WIDTH = 254;
    static final int HEIGHT = 38;
    private static final float PRIMARY_SIZE = 0.97f;
    private static final float SECONDARY_SIZE = 0.82f;
    private final Settings settings;
    private Lyrics.Line lyricLine;
    private LyricAnimation animation;
    private Component plainLyric;

    MusicHud(Settings settings) {
        this.settings = settings;
    }

    void render(GuiGraphicsExtractor graphics, LyricsPlayback playback, SpotifySession spotify) {
        var client = Minecraft.getInstance();
        HudSettings hud = settings.hud;
        if (!hud.enabled || client.player == null || client.gui.screen() instanceof HudSettingsScreen) {
            return;
        }
        long now = System.nanoTime();
        var preview = playback.previewFrame(now);
        var song = spotify.playback();
        if (preview == null && song == null) {
            return;
        }

        TrackView view = preview != null ? example(preview)
                : new TrackView(song.track().title(), song.track().artist(), song.playing(),
                song.positionAt(now), song.track().durationMs(),
                hud.lyrics ? playback.songFrame(song, settings.offsetMs, now) : null);
        float scale = Math.min(hud.scale / 100f, (graphics.guiWidth() - 16) / (float) WIDTH);
        if (scale <= 0) {
            return;
        }
        int x = 8 + Math.round((graphics.guiWidth() - 16 - WIDTH * scale) * hud.position.alignment);
        int y = hud.position.bottom ? Math.max(6, graphics.guiHeight() - 63 - Math.round(HEIGHT * scale)) : 7;
        draw(graphics, client.font, view, x, y, scale, now);
    }

    void preview(GuiGraphicsExtractor graphics, Font font, int x, int y, float scale, long now, long ageMs) {
        draw(graphics, font, example(LyricsPlayback.sampleFrame(ageMs % 9400)), x, y, scale, now);
    }

    private static TrackView example(LyricsPlayback.Frame frame) {
        return new TrackView(Component.translatable("singcraft.hud.sample_song").getString(), "SingCraft",
                true, 68_000 + frame.position(), 182_000, frame);
    }

    private void draw(GuiGraphicsExtractor graphics, Font font, TrackView view,
                      int x, int y, float scale, long now) {
        HudSettings hud = settings.hud;
        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale);
        int opacity = Math.round(hud.opacity * 255 / 100f);
        int accent = 0xff000000 | hud.accent;
        HudStyle.panel(graphics, 0, 2, WIDTH, HEIGHT, 0x46000000);
        HudStyle.panel(graphics, 0, 0, WIDTH, HEIGHT, opacity << 24 | hud.background);
        HudStyle.panel(graphics, 1, 1, WIDTH - 2, HEIGHT - 2, 0x08ffffff);
        vinyl(graphics, accent);

        LyricsPlayback.Frame frame = view.lyrics();
        int active = frame != null && hud.lyrics ? frame.lyrics().activeLine(frame.position()) : -1;
        Lyrics.Line line = active >= 0 ? frame.lyrics().lines().get(active) : null;
        Lyrics.Source source = line == null ? null : frame.lyrics().source();
        boolean credit = source != null;
        boolean reserved = hud.waveform || credit || !view.playing();
        int textX = 39;
        int textRight = WIDTH - (reserved ? 39 : 11);
        int textWidth = textRight - textX;
        String title = line == null ? view.title() : view.title() + "  ·  " + view.artist();
        HudStyle.text(graphics, font, fit(font, title, textWidth, PRIMARY_SIZE), textX, 6, HudStyle.TEXT, PRIMARY_SIZE);
        if (line == null) {
            HudStyle.text(graphics, font, fit(font, view.artist(), textWidth, SECONDARY_SIZE),
                    textX, 20, HudStyle.MUTED, SECONDARY_SIZE);
        } else {
            drawLyrics(graphics, font, line, frame.position(), textX, textRight);
        }

        if (!view.playing()) {
            graphics.fill(WIDTH - 25, 11, WIDTH - 23, 18, accent);
            graphics.fill(WIDTH - 20, 11, WIDTH - 18, 18, accent);
        } else if (hud.waveform) {
            wave(graphics, accent, now, credit ? 12 : 17);
        }
        if (credit) {
            HudStyle.label(graphics, font, Component.literal(source.label), WIDTH - 33, 22, HudStyle.MUTED, 0.68f);
        }
        if (hud.progress && view.duration() > 0) {
            int barWidth = WIDTH - textX - 12;
            int filled = (int) Math.round(barWidth * Math.clamp((double) view.position() / view.duration(), 0, 1));
            graphics.fill(textX, 32, textX + barWidth, 33, 0x2affffff);
            if (filled > 0) {
                graphics.fill(textX, 32, textX + filled, 33, accent);
            }
        }
        pose.popMatrix();
    }

    private void drawLyrics(GuiGraphicsExtractor graphics, Font font, Lyrics.Line line,
                            long position, int left, int right) {
        if (line != lyricLine) {
            lyricLine = line;
            plainLyric = Component.literal(line.text()).setStyle(HudStyle.FACE);
            animation = new LyricAnimation(new LyricGroups.Group(line.startMs(), line.segments()), line.endMs());
        }
        int available = right - left;
        float lineWidth = font.width(plainLyric) * SECONDARY_SIZE;
        int overflow = Math.max(0, (int) Math.ceil(lineWidth - available));
        double progress = Math.clamp((double) (position - line.startMs()) / Math.max(1, line.endMs() - line.startMs()), 0, 1);
        if (overflow > 0 && settings.wordTiming) {
            // Follow the timed spans even when the singer leaves a long gap between words.
            int chars = 0;
            for (Lyrics.Segment segment : line.segments()) {
                if (segment.timed() && position < segment.startMs()) {
                    break;
                }
                chars += segment.text().length();
            }
            float visibleThrough = font.width(Component.literal(plainLyric.getString().substring(0, chars)).setStyle(HudStyle.FACE))
                    * SECONDARY_SIZE;
            int scroll = Math.clamp((int) Math.ceil(visibleThrough - available + 8), 0, overflow);
            progress = Math.max(progress, (double) scroll / overflow);
        }
        int shift = (int) Math.round(overflow * progress);
        var frame = animation.layout(font, settings, position, Integer.MAX_VALUE / 2, HudStyle.FACE);
        if (frame.alpha() < 5) return;
        graphics.enableScissor(left, 18, right, 31);
        var pose = graphics.pose();
        pose.pushMatrix();
        try {
            pose.translate(left - shift, 20);
            pose.scale(SECONDARY_SIZE * frame.scale());
            pose.translate(font.width(plainLyric) * .5f, (font.lineHeight + 2) * .5f + frame.slide() * .45f);
            for (var piece : frame.pieces()) {
                pose.pushMatrix();
                pose.translate(piece.x(), piece.y());
                graphics.text(font, piece.text(), 0, 0, frame.alpha() << 24 | 0xffffff, false);
                pose.popMatrix();
            }
        } finally {
            pose.popMatrix();
            graphics.disableScissor();
        }
    }

    private static Component fit(Font font, String value, int width, float scale) {
        var label = Component.literal(value).setStyle(HudStyle.FACE);
        if (font.width(label) * scale <= width) {
            return label;
        }
        var ellipsis = Component.literal("…").setStyle(HudStyle.FACE);
        int limit = Math.max(0, (int) (width / scale) - font.width(ellipsis));
        String shortened = font.substrByWidth(label, limit).getString();
        return Component.literal(shortened.stripTrailing() + "…").setStyle(HudStyle.FACE);
    }

    private static void vinyl(GuiGraphicsExtractor graphics, int accent) {
        HudStyle.circle(graphics, 8, 6, 26, accent);
        HudStyle.circle(graphics, 9, 7, 24, 0xff2b223b);
        HudStyle.circle(graphics, 11, 9, 20, 0xff4c3b60);
        HudStyle.circle(graphics, 12, 10, 18, 0xff30243f);
        HudStyle.circle(graphics, 15, 13, 12, accent);
        HudStyle.circle(graphics, 19, 17, 4, 0xff2b223b);
    }

    private static void wave(GuiGraphicsExtractor graphics, int accent, long now, int center) {
        double phase = (now % 6_000_000_000L) / 6_000_000_000.0 * Math.TAU;
        for (int index = 0; index < 5; index++) {
            double pulse = 0.5 + 0.5 * Math.sin(phase * (3 + index % 3) + index * 1.3);
            int height = 3 + (int) Math.round(8 * pulse);
            int x = WIDTH - 30 + index * 4;
            graphics.fill(x, center - height / 2, x + 2, center - height / 2 + height, accent);
        }
    }

    private record TrackView(String title, String artist, boolean playing, long position, long duration,
                             LyricsPlayback.Frame lyrics) {}
}
