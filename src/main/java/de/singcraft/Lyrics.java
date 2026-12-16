package de.singcraft;

import java.net.URI;
import java.util.List;

record Lyrics(Source source, URI page, List<Line> lines) {
    enum Source {
        LRC_RED("lrc.red", "https://lrc.red/"),
        LRCLIB("LRCLIB", "https://lrclib.net/"),
        AMLL("AMLL", "https://amll.dev/reference/http-api/overview");

        final String label;
        final URI home;

        Source(String label, String home) {
            this.label = label;
            this.home = URI.create(home);
        }
    }

    int activeLine(long position) {
        int low = 0;
        int high = lines.size();
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (lines.get(middle).startMs() <= position) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        for (int index = low - 1; index >= 0; index--) {
            if (position < lines.get(index).endMs()) {
                return index;
            }
        }
        return -1;
    }

    boolean hasWordTiming() {
        return lines.stream().anyMatch(line -> line.segments().stream().anyMatch(Segment::timed));
    }

    record Line(long startMs, long endMs, List<Segment> segments) {
        String text() {
            var text = new StringBuilder();
            segments.forEach(segment -> text.append(segment.text()));
            return text.toString();
        }
    }

    record Segment(String text, long startMs, long endMs) {
        boolean timed() {
            return startMs >= 0;
        }
    }
}
