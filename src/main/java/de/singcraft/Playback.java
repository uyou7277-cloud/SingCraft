package de.singcraft;

record Playback(Track track, boolean playing, long positionMs, long sampledAtNanos, double rate) {
    long positionAt(long nowNanos) {
        long elapsed = playing ? Math.max(0, nowNanos - sampledAtNanos) / 1_000_000 : 0;
        return Math.min(track.durationMs(), Math.max(0, positionMs + Math.round(elapsed * rate)));
    }

    record Track(String title, String artist, String album, long durationMs) {}
}
