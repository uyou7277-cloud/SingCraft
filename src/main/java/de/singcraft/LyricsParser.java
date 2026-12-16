package de.singcraft;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

final class LyricsParser {
    private static final Pattern LINE_STAMP = Pattern.compile("\\G\\[(\\d+:\\d{1,2}(?:[.:]\\d{1,3})?)\\]");
    private static final Pattern WORD_STAMP = Pattern.compile("<(\\d+:\\d{1,2}(?:[.:]\\d{1,3})?)>");
    private static final Pattern OFFSET = Pattern.compile("(?im)^\\[offset:([+-]?\\d+)\\][ \\t]*$");
    private static final Pattern TIME = Pattern.compile("(?:(?:(\\d+):)?(\\d+):)?(\\d+(?:\\.\\d+)?)(ms|s)?");
    private static final String TTML_METADATA = "http://www.w3.org/ns/ttml#metadata";

    private LyricsParser() {}

    static List<Lyrics.Line> parseTtml(String text, long durationMs) throws Exception {
        return parseTtml(text, durationMs, false);
    }

    static List<Lyrics.Line> parseMatchingTtml(String text, long durationMs) throws Exception {
        return parseTtml(text, durationMs, true);
    }

    private static List<Lyrics.Line> parseTtml(String text, long durationMs, boolean checkDuration) throws Exception {
        var factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        var document = factory.newDocumentBuilder().parse(new InputSource(new StringReader(text)));
        if (checkDuration && document.getElementsByTagNameNS("*", "body").item(0) instanceof Element body) {
            long length = time(body.getAttribute("dur"));
            // Some TTML files omit the instrumental outro from the declared duration.
            if (length > 0 && (length > durationMs + 7000 || length < durationMs - 25_000)) {
                return List.of();
            }
        }
        var paragraphs = document.getElementsByTagNameNS("*", "p");
        var lines = new ArrayList<Lyrics.Line>();
        for (int index = 0; index < paragraphs.getLength(); index++) {
            var paragraph = (Element) paragraphs.item(index);
            long begin = time(paragraph.getAttribute("begin"));
            if (begin < 0) {
                continue;
            }
            long end = time(paragraph.getAttribute("end"));
            if (end < 0) {
                long duration = time(paragraph.getAttribute("dur"));
                if (duration > 0) {
                    end = begin + duration;
                }
            }
            var segments = new ArrayList<Lyrics.Segment>();
            collect(paragraph, -1, -1, segments);
            var line = new Lyrics.Line(begin, end, List.copyOf(segments));
            if (!line.text().isBlank()) {
                lines.add(line);
            }
        }
        return finish(lines, durationMs);
    }

    static List<Lyrics.Line> parseLyricsfile(String text, long durationMs) {
        var options = new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(0);
        options.setNestingDepthLimit(20);
        options.setCodePointLimit(500_000);
        Object document = new Yaml(new SafeConstructor(options)).load(text);
        if (!(document instanceof Map<?, ?> root) || !"1.0".equals(root.get("version"))
                || !(root.get("lines") instanceof List<?> rows)) {
            return List.of();
        }
        var lines = new ArrayList<Lyrics.Line>();
        for (Object row : rows) {
            if (!(row instanceof Map<?, ?> line) || !(line.get("text") instanceof String content)) {
                continue;
            }
            long start = yamlTime(line, "start_ms");
            long end = yamlTime(line, "end_ms");
            if (start < 0 || start >= durationMs) {
                continue;
            }
            var segments = new ArrayList<Lyrics.Segment>();
            if (line.get("words") instanceof List<?> words) {
                for (Object item : words) {
                    if (item instanceof Map<?, ?> word && word.get("text") instanceof String segment) {
                        segments.add(new Lyrics.Segment(segment, yamlTime(word, "start_ms"), yamlTime(word, "end_ms")));
                    }
                }
            }
            if (segments.isEmpty() || !content.equals(new Lyrics.Line(start, end, segments).text())) {
                segments = new ArrayList<>(List.of(new Lyrics.Segment(content, -1, -1)));
            }
            lines.add(new Lyrics.Line(start, end, List.copyOf(segments)));
        }
        return finish(lines, durationMs);
    }

    private static long yamlTime(Map<?, ?> node, String key) {
        Object value = node.get(key);
        if (value instanceof Integer || value instanceof Long) {
            return Math.max(-1L, ((Number) value).longValue());
        }
        return -1;
    }

    private static void collect(Element element, long begin, long end, List<Lyrics.Segment> segments) {
        for (Node child = element.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element nested) {
                if ("x-bg".equals(nested.getAttributeNS(TTML_METADATA, "role"))) {
                    continue;
                }
                if ("br".equals(nested.getLocalName())) {
                    segments.add(new Lyrics.Segment("\n", -1, -1));
                    continue;
                }
                long nestedBegin = time(nested.getAttribute("begin"));
                long nestedEnd = time(nested.getAttribute("end"));
                collect(nested, nestedBegin < 0 ? begin : nestedBegin, nestedEnd < 0 ? end : nestedEnd, segments);
            } else if (child.getNodeType() == Node.TEXT_NODE || child.getNodeType() == Node.CDATA_SECTION_NODE) {
                String text = child.getNodeValue().replaceAll("[\\t\\r\\n ]+", " ");
                if (!text.isEmpty()) {
                    segments.add(new Lyrics.Segment(text, begin, end));
                }
            }
        }
    }

    static List<Lyrics.Line> parseLrc(String text, long durationMs) {
        var offsetMatcher = OFFSET.matcher(text);
        long offset = offsetMatcher.find() ? Long.parseLong(offsetMatcher.group(1)) : 0;
        var lines = new ArrayList<Lyrics.Line>();
        text.lines().forEach(row -> {
            var stamp = LINE_STAMP.matcher(row.stripLeading());
            var starts = new ArrayList<Long>();
            int textStart = 0;
            while (stamp.find()) {
                starts.add(lrcTime(stamp.group(1)));
                textStart = stamp.end();
            }
            String words = row.stripLeading().substring(textStart).strip();
            if (!starts.isEmpty()) {
                long first = starts.getFirst();
                for (long start : starts) {
                    long adjusted = Math.max(0, start - offset);
                    lines.add(new Lyrics.Line(adjusted, -1, lrcSegments(words, start - first - offset)));
                }
            }
        });
        return finish(lines, durationMs);
    }

    private static List<Lyrics.Segment> lrcSegments(String text, long shift) {
        var segments = new ArrayList<Lyrics.Segment>();
        var stamp = WORD_STAMP.matcher(text);
        int previousEnd = 0;
        long begin = -1;
        while (stamp.find()) {
            long end = Math.max(0, lrcTime(stamp.group(1)) + shift);
            if (stamp.start() > previousEnd) {
                segments.add(new Lyrics.Segment(text.substring(previousEnd, stamp.start()), begin, end));
            }
            begin = end;
            previousEnd = stamp.end();
        }
        if (previousEnd < text.length()) {
            segments.add(new Lyrics.Segment(text.substring(previousEnd), begin, -1));
        }
        return List.copyOf(segments);
    }

    private static long lrcTime(String clock) {
        int fraction = clock.lastIndexOf(':');
        if (clock.indexOf(':') != fraction) {
            clock = clock.substring(0, fraction) + "." + clock.substring(fraction + 1);
        }
        return time(clock);
    }

    private static List<Lyrics.Line> finish(List<Lyrics.Line> lines, long durationMs) {
        lines.sort(Comparator.comparingLong(Lyrics.Line::startMs));
        var timed = new ArrayList<Lyrics.Line>();
        for (int index = 0; index < lines.size(); index++) {
            Lyrics.Line line = lines.get(index);
            if (line.text().isBlank()) {
                continue;
            }
            long next = durationMs;
            for (int following = index + 1; following < lines.size(); following++) {
                if (lines.get(following).startMs() > line.startMs()) {
                    next = lines.get(following).startMs();
                    break;
                }
            }
            long end = line.endMs() > line.startMs() ? line.endMs() : Math.min(next, line.startMs() + 10_000);
            if (end > line.startMs()) {
                timed.add(new Lyrics.Line(line.startMs(), end, line.segments()));
            }
        }
        return List.copyOf(timed);
    }

    private static long time(String value) {
        var matcher = TIME.matcher(value.strip());
        if (!matcher.matches()) {
            return -1;
        }
        double seconds = Double.parseDouble(matcher.group(3));
        if ("ms".equals(matcher.group(4))) {
            return Math.round(seconds);
        }
        if (matcher.group(1) != null) {
            seconds += Long.parseLong(matcher.group(1)) * 3600.0;
        }
        if (matcher.group(2) != null) {
            seconds += Long.parseLong(matcher.group(2)) * 60.0;
        }
        return Math.round(seconds * 1000);
    }
}
