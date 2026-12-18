package de.singcraft;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

final class LyricAnimation {
    private static final Pattern GRAPHEME = Pattern.compile("\\X");
    private static final long HIGHLIGHT_RELEASE_MS = 220;
    private static final Style FACE = Style.EMPTY.withFont(new FontDescription.Resource(SingCraftClient.id("lyrics")));
    private final List<Run> runs;
    private final long startMs;
    private final long endMs;
    private final int cellCount;
    private Layout layout;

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
        cellCount = runs.stream().mapToInt(Run::cells).sum();
    }

    // Each grapheme carries its logical index through Minecraft's line wrapping and bidi pass.
    // The positions remain fixed as the highlight and lift travel through the visual-order rows.
    private Layout prepare(Font font, int wrap, Style face) {
        var text = Component.empty();
        float[] widths = new float[runs.size() + 1];
        int cell = 0;
        for (int i = 0; i < runs.size(); i++) {
            Run run = runs.get(i);
            widths[i + 1] = widths[i] + font.getSplitter().stringWidth(Component.literal(run.text).setStyle(face));
            int from = 0;
            for (int n = 0; n < run.cells(); n++) {
                int to = run.start < 0 ? run.text.length() : run.graphemeEnds[n];
                text.append(Component.literal(run.text.substring(from, to))
                        .setStyle(face.withInsertion(Integer.toString(cell++))));
                from = to;
            }
        }
        var rows = new ArrayList<List<Glyph>>();
        for (var line : font.split(text, wrap)) {
            var glyphs = new ArrayList<Glyph>();
            float[] x = {-font.getSplitter().stringWidth(line) * .5f};
            line.accept((index, style, codepoint) -> {
                String tag = style.getInsertion();
                glyphs.add(new Glyph(tag == null ? 0 : Integer.parseInt(tag), codepoint, x[0]));
                x[0] += font.getSplitter().stringWidth(FormattedCharSequence.codepoint(codepoint, style));
                return true;
            });
            rows.add(List.copyOf(glyphs));
        }
        return new Layout(font, wrap, face, rows, widths);
    }

    private static int highlightColor(LyricPalette palette, double progress, double release, int grapheme, int count) {
        // A slightly feathered leading edge moves across the timed word or syllable.
        double feather = Math.clamp(count * .4, 2, 4);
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

    private record Run(String text, long start, long end, int[] graphemeEnds) {
        int cells() {
            return start < 0 ? 1 : graphemeEnds.length;
        }

        void paint(Style[] styles, int offset, Style face, LyricPalette palette, long position, boolean timed) {
            if (!timed || start < 0 || position < start || position >= end + HIGHLIGHT_RELEASE_MS) {
                int color = timed && position < start ? palette.upcoming : palette.text;
                Arrays.fill(styles, offset, offset + cells(), face.withColor(color));
                return;
            }
            double progress = Math.clamp((double) (position - start) / (end - start), 0, 1);
            double release = smoothstep((double) (position - end) / HIGHLIGHT_RELEASE_MS);
            for (int n = 0; n < cells(); n++) {
                styles[offset + n] = face.withColor(highlightColor(palette, progress, release, n, cells()));
            }
        }

        float lift(long position, float strength) {
            if (graphemeEnds.length == 0 || position <= start || position >= end + HIGHLIGHT_RELEASE_MS) return 0;
            // Small accents on fast syllables, a sustained lift on longer notes. The release
            // overlaps the next attack so adjacent words can move independently.
            long duration = end - start;
            double attack = smoothstep((position - start) / Math.clamp(duration * .48, 110, 230));
            double release = smoothstep((position - end) / (double) HIGHLIGHT_RELEASE_MS);
            double height = .45 + 1.05 * smoothstep(duration / 450.0);
            return (float) (strength * height * attack * (1 - release));
        }
    }

    /** Follow the leading edge of the vocals, including through pauses on long HUD lines. */
    float scroll(float available, boolean wordTiming, long position) {
        float[] widths = layout.widths;
        float overflow = widths[runs.size()] - available;
        if (overflow <= 0) return 0;
        if (wordTiming) {
            double cursor = 0;
            float previous = 0;
            for (int i = 0; i < runs.size(); i++) {
                Run run = runs.get(i);
                if (run.start < 0) continue;
                // Include intervening untimed spaces and punctuation with the next word.
                double t = smoothstep((double) (position + 130 - run.start) / Math.max(180, run.end - run.start));
                cursor += (widths[i + 1] - previous) * t;
                previous = widths[i + 1];
            }
            if (previous > 0) {
                double tail = smoothstep((position - startMs) / (double) Math.max(1, endMs - startMs));
                cursor += (widths[runs.size()] - previous) * tail;
                return (float) Math.clamp(cursor - available * .68, 0, overflow);
            }
        }
        return (float) (overflow * smoothstep((double) (position - startMs) / Math.max(1, endMs - startMs)));
    }

    private record Layout(Font font, int wrap, Style face, List<List<Glyph>> rows, float[] widths) {}
    private record Glyph(int cell, int codepoint, float x) {}

    record Piece(FormattedCharSequence text, float x, float y) {}
    record Frame(List<Piece> pieces, int alpha, float scale, float slide) {}

    Frame layout(Font font, Settings settings, long position, int wrap, LyricSequence.Motion motion) {
        Style face = settings.shadow && settings.colors.shadow != null
                ? FACE.withShadowColor(0xff000000 | settings.colors.shadow) : FACE;
        return layout(font, settings, position, wrap, motion, face);
    }

    Frame layout(Font font, Settings settings, long position, int wrap, LyricSequence.Motion motion, Style face) {
        if (layout == null || layout.font != font || layout.wrap != wrap || !layout.face.equals(face)) {
            layout = prepare(font, wrap, face);
        }
        // The render thread can still be consuming the previous frame. Only share immutable geometry.
        Style[] styles = new Style[cellCount];
        float[] lifts = new float[cellCount];
        int offset = 0;
        for (Run run : runs) {
            run.paint(styles, offset, face, settings.colors, position, settings.wordTiming);
            if (settings.motion > 0 && settings.wordTiming) {
                Arrays.fill(lifts, offset, offset + run.cells(), run.lift(position, settings.motion / 100f));
            }
            offset += run.cells();
        }
        var pieces = new ArrayList<Piece>();
        int spacing = font.lineHeight + 2;
        float y = -layout.rows.size() * spacing * .5f;
        for (var row : layout.rows) {
            int from = 0;
            while (from < row.size()) {
                Glyph first = row.get(from);
                float lift = lifts[first.cell];
                int to = from + 1;
                while (to < row.size() && lifts[row.get(to).cell] == lift) to++;
                pieces.add(new Piece(span(row, from, to, styles), first.x, y - lift));
                from = to;
            }
            y += spacing;
        }
        float slide = motion.slide() * Math.min(3, layout.rows.size());
        return new Frame(List.copyOf(pieces), Math.round(255 * motion.alpha()), motion.scale(), slide);
    }

    private static FormattedCharSequence span(List<Glyph> row, int from, int to, Style[] styles) {
        return sink -> {
            for (int i = from; i < to; i++) {
                Glyph glyph = row.get(i);
                if (!sink.accept(i - from, styles[glyph.cell], glyph.codepoint)) return false;
            }
            return true;
        };
    }
}
