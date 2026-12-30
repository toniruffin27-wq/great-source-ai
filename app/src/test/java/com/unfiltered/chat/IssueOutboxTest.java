package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** v1.1.0 issue outbox: dedupe, persistence, 1m/5m/15m/1h backoff and flush. */
public class IssueOutboxTest {
    static JSONObject ev(String code, String message) {
        return EcosystemProtocol.issueEvent(EcosystemProtocol.APP_GSAI, "1.1.0", "error", "network", code, message,
                new JSONObject(), "", 0L, 1798622400000L);
    }

    @Test public void deduplicatesByFingerprintAndDedupeKey() {
        IssueOutbox box = new IssueOutbox(null);
        JSONObject a = ev("TIMEOUT", "No reply after 45 seconds");
        JSONObject b = ev("TIMEOUT", " no reply after 45 seconds ");
        assertTrue(box.add(a));
        assertFalse("same fingerprint + dedupe key must not queue twice", box.add(b));
        assertEquals(1, box.size());
        assertTrue(box.add(ev("TIMEOUT", "A different failure")));
        assertEquals(2, box.size());
    }

    @Test public void backoffIsOneFiveFifteenSixtyMinutes() {
        assertEquals(60_000L, IssueOutbox.backoffMs(1));
        assertEquals(5 * 60_000L, IssueOutbox.backoffMs(2));
        assertEquals(15 * 60_000L, IssueOutbox.backoffMs(3));
        assertEquals(60 * 60_000L, IssueOutbox.backoffMs(4));
        assertEquals(60 * 60_000L, IssueOutbox.backoffMs(99));
    }

    @Test public void failedSendRetriesOnScheduleAndSurvivesReload() {
        File f = null;
        try {
            f = File.createTempFile("gsai-outbox", ".json");
            IssueOutbox box = new IssueOutbox(f);
            JSONObject e = ev("OFFLINE", "Network unavailable");
            assertTrue(box.add(e));
            long t0 = 1_000_000L;
            assertEquals(1, box.due(t0).size());
            assertEquals(0, box.flush(ev -> false, t0));
            assertEquals(0, box.due(t0 + 59_999L).size());
            assertEquals(1, box.due(t0 + 60_000L).size());
            // reload from disk: event, attempts and deadline are kept
            IssueOutbox reloaded = new IssueOutbox(f);
            assertEquals(1, reloaded.size());
            assertEquals(0, reloaded.flush(ev -> false, t0 + 60_000L));
            assertEquals(0, reloaded.due(t0 + 60_000L + 5 * 60_000L - 1).size());
            assertEquals(1, reloaded.due(t0 + 60_000L + 5 * 60_000L).size());
            // success removes it
            assertEquals(1, reloaded.flush(ev -> true, t0 + 60_000L + 5 * 60_000L));
            assertEquals(0, reloaded.size());
            assertEquals(0, new IssueOutbox(f).size());
        } catch (Exception e) {
            fail(e.toString());
        } finally {
            if (f != null) f.delete();
        }
    }

    @Test public void transportFailureDoesNotLoseTheEvent() {
        IssueOutbox box = new IssueOutbox(null);
        JSONObject e = ev("BRIDGE", "Bridge error");
        box.add(e);
        final List<String> sent = new ArrayList<>();
        int n = box.flush(event -> { sent.add(event.getString("code")); throw new RuntimeException("offline"); }, 500L);
        assertEquals(0, n);
        assertEquals(1, box.size());
        assertEquals(1, sent.size());
        assertEquals(1, box.due(500L + 60_000L).size());
        assertEquals(1, box.flush(event -> true, 500L + 60_000L));
        assertEquals(0, box.size());
    }
}
