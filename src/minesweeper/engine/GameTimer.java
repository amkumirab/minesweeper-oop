package minesweeper.engine;

import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Tracks elapsed time and enforces an optional countdown limit.
 *
 * Encapsulation: raw timestamps are private; consumers use only formatted strings
 * and boolean checks.
 */
public class GameTimer {

    private final int  limitSeconds;      // 0 means no limit
    private final LongSupplier nanoTime;
    private       long startedAtNanos;
    private       long stoppedElapsedNanos;
    private       boolean running;

    // ── constructor ──────────────────────────────────────────────────────────

    public GameTimer(int limitSeconds) {
        this(limitSeconds, System::nanoTime);
    }

    GameTimer(int limitSeconds, LongSupplier nanoTime) {
        this.limitSeconds = limitSeconds;
        this.nanoTime = Objects.requireNonNull(nanoTime, "clock");
    }

    // ── lifecycle ────────────────────────────────────────────────────────────

    public void start() {
        startedAtNanos = nanoTime.getAsLong();
        stoppedElapsedNanos = 0;
        running = true;
    }

    public void stop() {
        if (running) {
            stoppedElapsedNanos = nanoTime.getAsLong() - startedAtNanos;
            running = false;
        }
    }

    // ── queries ──────────────────────────────────────────────────────────────

    public long getElapsedSeconds() {
        long elapsed = running ? nanoTime.getAsLong() - startedAtNanos : stoppedElapsedNanos;
        return TimeUnit.NANOSECONDS.toSeconds(elapsed);
    }

    public long getRemainingSeconds() {
        if (limitSeconds <= 0) return Long.MAX_VALUE;
        return Math.max(0, limitSeconds - getElapsedSeconds());
    }

    public boolean isTimeUp() {
        return running && limitSeconds > 0 && getElapsedSeconds() >= limitSeconds;
    }

    public boolean isRunning() { return running; }
    public int     getLimit()  { return limitSeconds; }

    // ── formatting ───────────────────────────────────────────────────────────

    public String getFormattedElapsed() {
        return format(getElapsedSeconds());
    }

    public String getFormattedRemaining() {
        long rem = getRemainingSeconds();
        return rem == Long.MAX_VALUE ? "∞" : format(rem);
    }

    private static String format(long totalSeconds) {
        long m = totalSeconds / 60;
        long s = totalSeconds % 60;
        return String.format("%02d:%02d", m, s);
    }
}
