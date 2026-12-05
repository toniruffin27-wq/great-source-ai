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
}
