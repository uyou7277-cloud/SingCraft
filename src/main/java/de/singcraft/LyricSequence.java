package de.singcraft;

import java.util.List;

/** Shared playback and transition timing for the world, studio and HUD. */
final class LyricSequence {
    private static final int MAX_TRANSITION_MS = 260;
    private Lyrics lyrics;
    private long lastPosition;
    private int limit;
    private List<LyricGroups.Group> groups;
    private LyricGroups.Group group;
    private Cue current;
    private Cue previous;

    record Cue(int line, int group, long start, long end, boolean followed, LyricAnimation animation) {}

    Cue current() {
        return current;
    }

    Cue previous() {
        return previous;
    }

    void clear() {
        lyrics = null;
        groups = null;
        group = null;
        current = previous = null;
    }

    /** Returns whether the source line changed, independent of grouping or a skipped transition. */
    boolean update(Lyrics source, int index, int wordLimit, long position) {
        boolean newLine = source != lyrics || current == null || current.line != index;
        if (source != lyrics || limit != wordLimit) {
            clear();
            lyrics = source;
            limit = wordLimit;
        }
        Lyrics.Line line = source.lines().get(index);
        if (newLine || groups == null) {
            groups = LyricGroups.split(line, limit);
        }
        var active = LyricGroups.at(groups, position);
        if (active != group) {
            group = active;
            int n = groups.indexOf(group);
            long next = n + 1 < groups.size() ? groups.get(n + 1).startMs() : Long.MAX_VALUE;
            if (index + 1 < source.lines().size()) {
                next = Math.min(next, source.lines().get(index + 1).startMs());
            }
            long end = Math.min(next, line.endMs());
            boolean continuous = position >= lastPosition && position - lastPosition <= MAX_TRANSITION_MS;
            previous = continuous && current != null && current.end == group.startMs() ? current : null;
            current = new Cue(index, n, group.startMs(), end, end == next, new LyricAnimation(group, end));
        }
        if (position - current.start >= transitionMs()) previous = null;
        lastPosition = position;
        return newLine;
    }

    private double transitionMs() {
        return Math.clamp((current.end - current.start) * .46, 1, MAX_TRANSITION_MS);
    }

    record Motion(float alpha, float scale, float slide) {
        static final Motion STILL = new Motion(1, 1, 0);
    }

    Motion motion(Cue cue, long position, int amount) {
        if (amount == 0) return Motion.STILL;
        float strength = amount / 100f;
        double age = position - current.start;
        double duration = transitionMs();
        if (previous != null) {
            // Roll neighboring cues past one another. Keep the two baselines separated at mid-fade.
            float t = (float) LyricAnimation.smoothstep(age / duration);
            float travel = 11 * strength;
            // Compensate for lost contrast when both lines are translucent against the sky.
            float blend = .8f * strength * t * (1 - t);
            if (cue == previous) return new Motion(1 - t + blend, 1 - .055f * strength * t, -travel * t);
            return new Motion(t + blend, 1 - .055f * strength * (1 - t), travel * (1 - t));
        }

        float enter = (float) (1 - LyricAnimation.smoothstep(age / duration));
        float exit = cue.followed ? 0 : (float) (1 - LyricAnimation.smoothstep((cue.end - position) / duration));
        return new Motion(1 - Math.max(enter, exit), 1 - strength * (.065f * enter + .035f * exit),
                strength * (4 * enter - 3 * exit));
    }
}
