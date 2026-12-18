package de.singcraft;

record Playback(Track track, boolean playing, long positionMs, long sampledAtNanos, double rate, long correctionMs) {
    private static final double SETTLE_MS = 450;

    static Playback sample(Track track, boolean playing, long position, long now, double rate, Playback previous) {
        long correction = 0;
        if (playing && previous != null && previous.playing && previous.track.equals(track)) {
            // Ease small media-session timing corrections into the next half-second of playback.
            // Seeks, track changes and pause/resume take effect immediately.
            long delta = previous.positionAt(now) - position;
            if (Math.abs(delta) <= 100 * Math.min(1, rate)) correction = delta;
        }
        return new Playback(track, playing, position, now, rate, correction);
    }

    long positionAt(long nowNanos) {
        double elapsed = playing ? Math.max(0, nowNanos - sampledAtNanos) / 1_000_000.0 : 0;
        double t = Math.min(1, elapsed / SETTLE_MS);
        double correction = correctionMs * (1 - t * t * (3 - 2 * t));
        return Math.clamp(positionMs + Math.round(elapsed * rate + correction), 0, track.durationMs());
    }

    record Track(String title, String artist, String album, long durationMs) {}
}
