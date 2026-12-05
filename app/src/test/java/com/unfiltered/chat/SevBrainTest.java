package com.unfiltered.chat;

import org.junit.Test;
import static org.junit.Assert.*;

import com.unfiltered.chat.SevBrain.Decision;
import com.unfiltered.chat.SevBrain.Source;

public class SevBrainTest {

    private static Decision decide(boolean always, boolean fallback, boolean offline, boolean priv,
            boolean afterFail, Integer code, String msg, boolean sev, boolean local,
            boolean triedSev, boolean triedLocal) {
        return SevBrain.decide(always, fallback, offline, priv, afterFail, code, msg, sev, local, triedSev, triedLocal);
    }

    @Test public void firstTryGoesOnlineWhenConnected() {
        Decision d = decide(false, true, false, false, false, null, null, true, true, false, false);
        assertEquals(Source.ONLINE, d.source);
    }

    @Test public void alwaysSevUsesSevEvenWhenOnline() {
        Decision d = decide(true, true, false, false, false, null, null, true, true, false, false);
        assertEquals(Source.SEV, d.source);
    }

    @Test public void alwaysSevFallsToLocalIfSevDown() {
        Decision d = decide(true, true, false, false, false, null, null, false, true, false, false);
        assertEquals(Source.LOCAL, d.source);
    }

    @Test public void alwaysSevShowsTermuxMessageIfNothingLocal() {
        Decision d = decide(true, true, false, false, false, null, null, false, false, false, false);
        assertEquals(Source.NONE, d.source);
        assertEquals(SevBrain.START_SEV_MESSAGE, d.message);
    }

    @Test public void offlineUsesSevWhenFallbackOn() {
        Decision d = decide(false, true, true, false, false, null, null, true, false, false, false);
        assertEquals(Source.SEV, d.source);
    }

    @Test public void offlineFallsToLocalIfSevDown() {
        Decision d = decide(false, true, true, false, false, null, null, false, true, false, false);
        assertEquals(Source.LOCAL, d.source);
    }

    @Test public void offlineShowsTermuxMessageIfSevDownAndNoLocal() {
        Decision d = decide(false, true, true, false, false, null, null, false, false, false, false);
        assertEquals(Source.NONE, d.source);
        assertEquals(SevBrain.START_SEV_MESSAGE, d.message);
    }

    @Test public void offlineKeepsOnlinePathWhenFallbackOff() {
        Decision d = decide(false, false, true, false, false, null, null, true, true, false, false);
        assertEquals(Source.ONLINE, d.source);
    }

    @Test public void http429TriggersSev() {
        Decision d = decide(false, true, false, false, true, 429, "Too many requests", true, false, false, false);
        assertEquals(Source.SEV, d.source);
    }

    @Test public void http402PaymentRequiredTriggersSev() {
        Decision d = decide(false, true, false, false, true, 402, "Payment required", true, false, false, false);
        assertEquals(Source.SEV, d.source);
    }

    @Test public void rateLimitTextTriggersSevEvenWithout429() {
        Decision d = decide(false, true, false, false, true, 503, "Rate limit exceeded", true, false, false, false);
        assertEquals(Source.SEV, d.source);
    }

    @Test public void quotaTextTriggersSev() {
        Decision d = decide(false, true, false, false, true, 400, "You exceeded your quota", true, false, false, false);
        assertEquals(Source.SEV, d.source);
    }

    @Test public void freeModelUnavailableTriggersSev() {
        Decision d = decide(false, true, false, false, true, 404, "Free model is unavailable: no endpoints", true, false, false, false);
        assertEquals(Source.SEV, d.source);
    }

    @Test public void dailyFreeLimitMessageIsALimit() {
        assertTrue(SevBrain.isOnlineLimit(429, "Rate limit exceeded: free-models-per-day", false));
    }

    @Test public void ordinary404IsNotALimit() {
        assertFalse(SevBrain.isOnlineLimit(404, "Model or address not found", false));
        Decision d = decide(false, true, false, false, true, 404, "Model or address not found", true, true, false, false);
        assertEquals(Source.NONE, d.source);
        assertNull(d.message);
    }

    @Test public void auth401IsNotALimit() {
        assertFalse(SevBrain.isOnlineLimit(401, "Unauthorized", false));
        Decision d = decide(false, true, false, false, true, 401, "Unauthorized", true, true, false, false);
        assertEquals(Source.NONE, d.source);
        assertNull(d.message);
    }

    @Test public void fallbackOffDoesNotUseSevAfter429() {
        Decision d = decide(false, false, false, false, true, 429, "free-models-per-day", true, true, false, false);
        assertEquals(Source.NONE, d.source);
        assertNull(d.message);
    }

    @Test public void afterSevFailsUseLocal() {
        Decision d = decide(false, true, false, false, true, 429, "free-models-per-day", false, true, true, false);
        assertEquals(Source.LOCAL, d.source);
    }

    @Test public void afterSevAndLocalFailShowTermuxMessage() {
        Decision d = decide(false, true, false, false, true, 429, "free-models-per-day", false, false, true, true);
        assertEquals(Source.NONE, d.source);
        assertEquals(SevBrain.START_SEV_MESSAGE, d.message);
    }

    @Test public void privateModeWithFallbackPrefersSev() {
        Decision d = decide(false, true, false, true, false, null, null, true, true, false, false);
        assertEquals(Source.SEV, d.source);
    }

    @Test public void privateModeFallbackOffUsesLocalOnly() {
        Decision d = decide(false, false, false, true, false, null, null, true, true, false, false);
        assertEquals(Source.LOCAL, d.source);
    }

    @Test public void privateModeFallbackOffNoLocalExplains() {
        Decision d = decide(false, false, false, true, false, null, null, true, false, false, false);
        assertEquals(Source.NONE, d.source);
        assertTrue(d.message.toLowerCase().contains("private mode"));
    }

    @Test public void isSevModelRecognizesIds() {
        assertTrue(SevBrain.isSevModel("sev/on-tablet"));
        assertTrue(SevBrain.isSevModel("Sev on tablet"));
        assertTrue(SevBrain.isSevModel("sev"));
        assertFalse(SevBrain.isSevModel("google/gemma-4-31b-it:free"));
        assertFalse(SevBrain.isSevModel(null));
    }

    @Test public void loopbackCleartextOnlyAllows127() {
        assertTrue(SevBrain.isLoopbackCleartextUrl("http://127.0.0.1:8081/v1/chat/completions"));
        assertTrue(SevBrain.isLoopbackCleartextUrl("http://127.0.0.1/health"));
        assertTrue(SevBrain.isLoopbackCleartextUrl("HTTP://127.0.0.1:8081/"));
        assertFalse(SevBrain.isLoopbackCleartextUrl("http://localhost:8081/v1/chat/completions"));
        assertFalse(SevBrain.isLoopbackCleartextUrl("http://127.0.0.1.example.com/"));
        assertFalse(SevBrain.isLoopbackCleartextUrl("http://10.0.0.1:8081/"));
        assertFalse(SevBrain.isLoopbackCleartextUrl("https://127.0.0.1:8081/"));
        assertFalse(SevBrain.isLoopbackCleartextUrl("http://127.0.0.1.evil.com/"));
        assertFalse(SevBrain.isLoopbackCleartextUrl(null));
    }

    // ---- v1.0.8 ----
    private static Decision decide12(boolean always, boolean fallback, boolean offline, boolean afterFail, Integer code, String msg,
            boolean sevReach, boolean local, boolean triedSev, boolean triedLocal, boolean freeRetryDone) {
        return SevBrain.decide(always, fallback, offline, false, afterFail, code, msg, sevReach, local, triedSev, triedLocal, freeRetryDone);
    }

    @Test public void http400IsNotALimit() {
        assertFalse(SevBrain.isOnlineLimit(400, "Provider returned error", false));
    }

    @Test public void http400FirstTimeKeepsTheFreeModelRetry() {
        Decision d = decide12(false, true, false, true, 400, "Provider returned error", true, false, false, false, false);
        assertEquals(Source.NONE, d.source);
        assertNull(d.message);   // caller does the one retry on another free model
    }

    @Test public void http400AfterFreeRetryGoesToSev() {
        Decision d = decide12(false, true, false, true, 400, "Provider returned error", true, false, false, false, true);
        assertEquals(Source.SEV, d.source);
    }

    @Test public void http400AfterFreeRetryStaysOnlineErrorWhenFallbackOff() {
        Decision d = decide12(false, false, false, true, 400, "Provider returned error", true, true, false, false, true);
        assertEquals(Source.NONE, d.source);
        assertNull(d.message);
    }

    @Test public void http400BeforeAnyOnlineAttemptIsNeverSev() {
        // not after an online failure: first request goes online
        Decision d = decide12(false, true, false, false, 400, null, true, true, false, false, true);
        assertEquals(Source.ONLINE, d.source);
    }

    @Test public void sevFailureGoesToLocalWhenOneExists() {
        Decision d = decide12(false, true, false, true, 400, "x", false, true, true, false, true);
        assertEquals(Source.LOCAL, d.source);
    }

    @Test public void sevFailureWithoutLocalNeverReturnsOnline() {
        Decision d = decide12(false, true, false, true, 500, "exceeds the available context size", true, false, true, false, true);
        assertNotEquals(Source.ONLINE, d.source);
        assertEquals(Source.NONE, d.source);
    }

    @Test public void sevThenLocalBothTriedStops() {
        Decision d = decide12(true, true, false, true, 500, "x", true, true, true, true, true);
        assertEquals(Source.NONE, d.source);
    }

    @Test public void noDecisionLoopsBackOnlineAfterEveryBrainTried() {
        for (boolean always : new boolean[]{false, true}) for (boolean fb : new boolean[]{false, true})
            for (boolean sevT : new boolean[]{false, true}) for (boolean locT : new boolean[]{false, true})
                for (Integer code : new Integer[]{null, 400, 429, 500}) {
                    Decision d = decide12(always, fb, false, true, code, "x", !sevT, !locT, sevT, locT, true);
                    assertNotEquals("after an online failure the answer is never ONLINE", Source.ONLINE, d.source);
                    if (sevT) assertNotEquals(Source.SEV, d.source);
                    if (locT) assertNotEquals(Source.LOCAL, d.source);
                }
    }

    @Test public void parseNCtxReadsLlamaServerProps() {
        assertEquals(2048, SevBrain.parseNCtx("{\"default_generation_settings\":{\"id\":0,\"n_ctx\":2048,\"speculative\":false}}"));
        assertEquals(4096, SevBrain.parseNCtx("{\"n_ctx\" : 4096}"));
        assertEquals(0, SevBrain.parseNCtx("{}"));
        assertEquals(0, SevBrain.parseNCtx(null));
    }

    @Test public void brainPillModesMapOntoTheTwoSwitches() {
        assertEquals(SevBrain.MODE_AUTO, SevBrain.modeOf(false, true));
        assertEquals(SevBrain.MODE_ONLINE, SevBrain.modeOf(false, false));
        assertEquals(SevBrain.MODE_SEV, SevBrain.modeOf(true, true));
        assertEquals(SevBrain.MODE_SEV, SevBrain.modeOf(true, false));
        assertEquals(SevBrain.MODE_ONLINE, SevBrain.nextMode(SevBrain.MODE_AUTO));
        assertEquals(SevBrain.MODE_SEV, SevBrain.nextMode(SevBrain.MODE_ONLINE));
        assertEquals(SevBrain.MODE_AUTO, SevBrain.nextMode(SevBrain.MODE_SEV));
        boolean[] auto = SevBrain.switchesFor(SevBrain.MODE_AUTO, false);
        assertFalse(auto[0]); assertTrue(auto[1]);
        boolean[] online = SevBrain.switchesFor(SevBrain.MODE_ONLINE, true);
        assertFalse(online[0]); assertFalse(online[1]);
        boolean[] sev = SevBrain.switchesFor(SevBrain.MODE_SEV, true);
        assertTrue(sev[0]);
        // every mode round-trips
        for (String m : new String[]{SevBrain.MODE_AUTO, SevBrain.MODE_ONLINE, SevBrain.MODE_SEV}) {
            boolean[] sw = SevBrain.switchesFor(m, true);
            assertEquals(m, SevBrain.modeOf(sw[0], sw[1]));
        }
    }
}
