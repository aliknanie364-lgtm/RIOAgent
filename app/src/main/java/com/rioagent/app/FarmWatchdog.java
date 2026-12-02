package com.rioagent.app;

/**
 * Stall recovery policy for unattended farming (pure logic, no Android dependencies).
 * A stage is retried a bounded number of times; only then does the workflow pause.
 * Progress (a confirmed stage change) resets the retry budget.
 */
public final class FarmWatchdog {
    public enum Verdict { OK, RETRY, PAUSE }

    public static final int MAX_RETRIES = 3;
    public static final long NAVIGATION_TIMEOUT_MS = 90_000L;
    public static final long IDLE_TIMEOUT_MS = 8L * 60_000L;

    private int retries;
    private long navigationSince;
    private long lastProgressAt;

    public void reset(long now) { retries = 0; navigationSince = 0; lastProgressAt = now; }

    /** Call when the game confirms a real stage transition. */
    public void onProgress(long now) { retries = 0; navigationSince = 0; lastProgressAt = now; }

    /** A confirmation timeout: retry the same stage a few times, then pause. */
    public Verdict onConfirmTimeout() {
        if (retries < MAX_RETRIES) { retries++; return Verdict.RETRY; }
        return Verdict.PAUSE;
    }

    public int retries() { return retries; }

    /** Call each frame while steering toward a marker; pass active=false when not steering. */
    public Verdict onNavigation(boolean active, long now) {
        if (!active) { navigationSince = 0; return Verdict.OK; }
        if (navigationSince == 0) navigationSince = now;
        if (now - navigationSince > NAVIGATION_TIMEOUT_MS) {
            navigationSince = 0;
            return retries < MAX_RETRIES ? bump() : Verdict.PAUSE;
        }
        return Verdict.OK;
    }

    /** Whole-workflow idleness (no confirmed progress). maturityWait allows the long growth wait. */
    public Verdict onIdle(boolean maturityWait, long now) {
        long limit = maturityWait ? 40L * 60_000L : IDLE_TIMEOUT_MS;
        if (lastProgressAt != 0 && now - lastProgressAt > limit) return Verdict.PAUSE;
        return Verdict.OK;
    }

    private Verdict bump() { retries++; return Verdict.RETRY; }
}
