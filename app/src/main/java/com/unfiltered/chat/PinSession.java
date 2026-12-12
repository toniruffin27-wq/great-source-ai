package com.unfiltered.chat;

/**
 * Process-lifetime unlock for the 0110 lock code (v1.0.14).
 * The unlocked flag lives in a static field, so it survives Home, app switching, screen off,
 * DeX / Multi-Window Activity recreation and onPause/onStop/onResume. It resets only when the
 * process dies (swiped out of recents, force-stopped, or killed by the system) or Kate taps Lock.
 * No idle timers, no background grace periods.
 */
public final class PinSession {
    private static volatile boolean unlocked = false;
    private static volatile long unlockedAtMs = 0L;
    private PinSession() {}

    public static synchronized void markUnlocked(long nowMs) { unlocked = true; unlockedAtMs = nowMs; }
    public static void markUnlocked() { markUnlocked(System.currentTimeMillis()); }
    /** Explicit manual Lock / Sign out (or a cold-start lock screen before the code is entered). */
    public static synchronized void lock() { unlocked = false; unlockedAtMs = 0L; }
    public static boolean isUnlocked() { return unlocked; }
    public static long unlockedAt() { return unlockedAtMs; }
    /** Activity lifecycle events never lock. Only answers whether the lock screen must show. */
    public static boolean needsCode() { return !unlocked; }
    /** Test-only: simulates a brand-new process (static state starts locked). */
    static synchronized void simulateNewProcess() { unlocked = false; unlockedAtMs = 0L; }
}
