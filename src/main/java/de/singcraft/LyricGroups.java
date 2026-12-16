package de.singcraft;

import java.text.BreakIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class LyricGroups {
    private LyricGroups() {}

    static List<Group> split(Lyrics.Line line, int limit) {
        if (limit == 0) {
            return List.of(new Group(line.startMs(), line.segments()));
        }

        String text = line.text();
        var words = BreakIterator.getWordInstance(Locale.ROOT);
        words.setText(text);
        var boundaries = new ArrayList<Boundary>();
        boundaries.add(new Boundary(0, 0, line.startMs()));
        int wordCount = 0;
        int lastWordEnd = 0;
        int segmentStart = 0;
        int segmentIndex = 0;
        long lastTime = line.startMs();
        for (int start = words.first(), end = words.next(); end != BreakIterator.DONE; start = end, end = words.next()) {
            if (!text.substring(start, end).codePoints().anyMatch(Character::isLetterOrDigit)) {
                continue;
            }
            if (wordCount > 0 && wordCount % limit == 0) {
                while (segmentIndex + 1 < line.segments().size()
                        && start >= segmentStart + line.segments().get(segmentIndex).text().length()) {
                    segmentStart += line.segments().get(segmentIndex++).text().length();
                }
                Lyrics.Segment segment = line.segments().get(segmentIndex);
                String prefix = segment.text().substring(0, start - segmentStart);
                long candidate = prefix.isBlank() ? segment.startMs() : -1;
                long time = -1;
                if (candidate > lastTime && candidate < line.endMs()) {
                    time = candidate;
                    lastTime = candidate;
                }
                boundaries.add(new Boundary(groupStart(text, lastWordEnd, start), wordCount, time));
            }
            wordCount++;
            lastWordEnd = end;
        }
        if (boundaries.size() == 1) {
            return List.of(new Group(line.startMs(), line.segments()));
        }
        boundaries.add(new Boundary(text.length(), wordCount, line.endMs()));

        var groups = new ArrayList<Group>();
        int previousTimed = 0;
        for (int nextTimed = 1; nextTimed < boundaries.size(); nextTimed++) {
            Boundary right = boundaries.get(nextTimed);
            if (right.time() < 0) {
                continue;
            }
            Boundary left = boundaries.get(previousTimed);
            for (int index = previousTimed; index < nextTimed; index++) {
                Boundary current = boundaries.get(index);
                double fraction = (double) (current.wordsBefore() - left.wordsBefore())
                        / (right.wordsBefore() - left.wordsBefore());
                long startTime = left.time() + Math.round((right.time() - left.time()) * fraction);
                groups.add(new Group(startTime, slice(line.segments(), current.offset(), boundaries.get(index + 1).offset())));
            }
            previousTimed = nextTimed;
        }
        return List.copyOf(groups);
    }

    private static int groupStart(String text, int previousWordEnd, int nextWordStart) {
        // Keep opening punctuation next to its word when there is a preceding space.
        for (int index = nextWordStart - 1; index >= previousWordEnd; index--) {
            char value = text.charAt(index);
            if (Character.isWhitespace(value) || Character.isSpaceChar(value)) {
                return index + 1;
            }
        }
        return nextWordStart;
    }

    private static List<Lyrics.Segment> slice(List<Lyrics.Segment> segments, int from, int to) {
        var result = new ArrayList<Lyrics.Segment>();
        int offset = 0;
        for (Lyrics.Segment segment : segments) {
            int end = offset + segment.text().length();
            if (end > from && offset < to) {
                String text = segment.text().substring(Math.max(0, from - offset), Math.min(end, to) - offset);
                result.add(new Lyrics.Segment(text, segment.startMs(), segment.endMs()));
            }
            offset = end;
            if (offset >= to) {
                break;
            }
        }
        while (!result.isEmpty()) {
            Lyrics.Segment last = result.removeLast();
            String trimmed = last.text().stripTrailing();
            if (!trimmed.isEmpty()) {
                result.add(new Lyrics.Segment(trimmed, last.startMs(), last.endMs()));
                break;
            }
        }
        return List.copyOf(result);
    }

    static Group at(List<Group> groups, long position) {
        for (int index = groups.size() - 1; index > 0; index--) {
            if (groups.get(index).startMs() <= position) {
                return groups.get(index);
            }
        }
        return groups.getFirst();
    }

    record Group(long startMs, List<Lyrics.Segment> segments) {}

    private record Boundary(int offset, int wordsBefore, long time) {}
}
