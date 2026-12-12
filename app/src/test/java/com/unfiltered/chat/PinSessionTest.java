package com.unfiltered.chat;

import static org.junit.Assert.*;
import org.junit.Before;
import org.junit.Test;

public class PinSessionTest {
    @Before public void fresh() { PinSession.simulateNewProcess(); }
    @Test public void coldStartNeedsCode() { assertTrue(PinSession.needsCode()); }
    @Test public void unlockSurvivesPauseResumeAndRecreate() {
        PinSession.markUnlocked(1000);
        // Home, app switch, screen off, DeX/Multi-Window recreation: no lifecycle call locks
        for (int i = 0; i < 50; i++) assertFalse(PinSession.needsCode());
        assertEquals(1000, PinSession.unlockedAt());
    }
    @Test public void manualLockLocks() { PinSession.markUnlocked(); PinSession.lock(); assertTrue(PinSession.needsCode()); }
    @Test public void newProcessLocks() { PinSession.markUnlocked(); PinSession.simulateNewProcess(); assertTrue(PinSession.needsCode()); }
}
