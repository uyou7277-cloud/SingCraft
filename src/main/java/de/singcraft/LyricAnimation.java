package de.singcraft;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

final class LyricAnimation {
    private static final Pattern GRAPHEME = Pattern.compile("\\X");
    private static final long HIGHLIGHT_RELEASE_MS = 120;
    private final List<Run> runs;
    private final long startMs;
    private final long endMs;
    private static final Style FACE = Style.EMPTY.withFont(new FontDescription.Resource(SingCraftClient.id("lyrics")));
    private static final String BEAT = "singcraft:beat";

    LyricAnimation(LyricGroups.Group group, long groupEnd) {
        startMs = group.startMs();
        endMs = groupEnd;
        var segments = group.segments();
        var prepared = new ArrayList<Run>(segments.size());
        long nextStart = groupEnd;
        for (int index = segments.size() - 1; index >= 0; index--) {
            Lyrics.Segment segment = segments.get(index);
            long end = segment.endMs() > segment.startMs() ? segment.endMs() : nextStart;
            int[] ends = segment.timed() ? GRAPHEME.matcher(segment.text()).results().mapToInt(match -> match.end()).toArray()
                    : new int[0];
            prepared.add(new Run(segment.text(), segment.startMs(), Math.max(segment.startMs() + 1, end), ends));
            if (segment.timed()) {
                nextStart = segment.startMs();
            }
        }
        runs = List.copyOf(prepared.reversed());
    }

    Component text(Style face, boolean wordTiming, long position, LyricPalette palette) {
        var result = Component.empty();
        for (Run run : runs) {
            if (!wordTiming || run.graphemeEnds().length == 0 || position < run.start()
                    || position >= run.end() + HIGHLIGHT_RELEASE_MS) {
                int color = wordTiming && run.start() >= 0 && position < run.start() ? palette.upcoming : palette.text;
                result.append(Component.literal(run.text()).setStyle(face.withColor(color)));
                continue;
            }

            Style timedFace = position < run.end() ? face.withInsertion(BEAT) : face;
            int count = run.graphemeEnds().length;
            double progress = Math.clamp((double) (position - run.start()) / (run.end() - run.start()), 0, 1);
            double release = smoothstep((double) (position - run.end()) / HIGHLIGHT_RELEASE_MS);
            int start = 0;
            int color = highlightColor(palette, progress, release, 0, count);
            for (int grapheme = 1; grapheme < count; grapheme++) {
                int next = highlightColor(palette, progress, release, grapheme, count);
                if (next != color) {
                    int end = run.graphemeEnds()[grapheme - 1];
                    result.append(Component.literal(run.text().substring(start, end)).setStyle(timedFace.withColor(color)));
                    start = end;
                    color = next;
                }
            }
            result.append(Component.literal(run.text().substring(start)).setStyle(timedFace.withColor(color)));
        }
        return result;
    }

    private static int highlightColor(LyricPalette palette, double progress, double release, int grapheme, int count) {
        // A slightly feathered leading edge moves across the timed word or syllable.
        double feather = 1.6;
        double highlight = smoothstep((progress * (count - 1 + feather) - grapheme) / feather);
        return mixColor(mixColor(palette.upcoming, palette.highlight, highlight), palette.text, release);
    }

    private static int mixColor(int from, int to, double amount) {
        int red = mixChannel(from >> 16, to >> 16, amount);
        int green = mixChannel(from >> 8, to >> 8, amount);
        int blue = mixChannel(from, to, amount);
        return red << 16 | green << 8 | blue;
    }

    private static int mixChannel(int from, int to, double amount) {
        int start = from & 0xff;
        return start + (int) Math.round(((to & 0xff) - start) * amount);
    }

    static double smoothstep(double value) {
        double t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private record Run(String text, long start, long end, int[] graphemeEnds) {}

    record Piece(FormattedCharSequence text, float x, float y) {}
    record Frame(List<Piece> pieces, int alpha, float scale, float slide) {}

    Frame layout(Font font, Settings settings, long position, int wrap) {
        Style face = settings.shadow && settings.colors.shadow != null
                ? FACE.withShadowColor(0xff000000 | settings.colors.shadow) : FACE;
        return layout(font, settings, position, wrap, face);
    }

    Frame layout(Font font, Settings settings, long position, int wrap, Style face) {
        double strength = settings.motion / 100.0;
        double window = Math.max(1, (endMs - startMs) * .24);
        double enter = strength == 0 ? 0 : 1 - smoothstep((position - startMs) / Math.min(120 + 190 * strength, window));
        double exit = strength == 0 ? 0 : 1 - smoothstep((endMs - position) / Math.min(90 + 155 * strength, window));
        float beat = 0;
        if (strength > 0 && settings.wordTiming) {
            for (Run run : runs) {
                if (run.graphemeEnds.length == 0 || position < run.start || position >= run.end) continue;
                double phase = Math.min(1, (position - run.start) / (double) Math.min(400, run.end - run.start));
                beat = (float) (2.25 * strength * Math.pow(Math.sin(Math.PI * phase), 2));
            }
        }
        var lines = font.split(text(face, settings.wordTiming, position, settings.colors), wrap);
        var pieces = new ArrayList<Piece>();
        float y = -lines.size() * (font.lineHeight + 2) * .5f;
        for (var line : lines) {
            float x = -font.width(line) * .5f;
            if (beat < .01f) pieces.add(new Piece(line, x, y));
            else splitBeat(font, line, x, y, beat, pieces);
            y += font.lineHeight + 2;
        }
        return new Frame(List.copyOf(pieces), (int)Math.round(255 * (1 - Math.max(enter, exit))),
                (float)(1 - strength * (.16 * enter + .07 * exit)), (float)(strength * (6 * enter - 4 * exit)));
    }

    private static void splitBeat(Font font, FormattedCharSequence line, float x, float y, float beat,
                                  List<Piece> pieces) {
        // Split the visual-order line after wrapping so a lifted word keeps its place, including in RTL text.
        var glyphs = new ArrayList<FormattedCharSequence>();
        float[] cursor = {x};
        boolean[] lifted = {false};
        line.accept((index, style, codepoint) -> {
            boolean active = BEAT.equals(style.getInsertion());
            if (!glyphs.isEmpty() && lifted[0] != active) {
                var span = FormattedCharSequence.composite(List.copyOf(glyphs));
                pieces.add(new Piece(span, cursor[0], y - (lifted[0] ? beat : 0)));
                cursor[0] += font.width(span);
                glyphs.clear();
            }
            lifted[0] = active;
            glyphs.add(FormattedCharSequence.codepoint(codepoint, style));
            return true;
        });
        if (!glyphs.isEmpty()) pieces.add(new Piece(FormattedCharSequence.composite(glyphs),
                cursor[0], y - (lifted[0] ? beat : 0)));
    }
}
