package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** v1.1.1: cross-app wire compatibility, issue bus delivery, handoffs, and cloud model fallback chain. */
public class CrossAppCompatTest {

    @Test public void pinsTrustSourceBotsWithSharedKeyAndLegacyKey() {
        assertTrue(EcosystemPins.sameKey(EcosystemPins.GSAI, EcosystemPins.SOURCEBOTS));
        assertTrue(EcosystemPins.sameKey(EcosystemPins.SOURCEHUB, EcosystemPins.SOURCEBOTS));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEBOTS, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEBOTS, EcosystemPins.CERT_SOURCEBOTS));
        assertFalse(EcosystemPins.pinned("com.evil.fake", EcosystemPins.CERT_SHARED));
    }

    @Test public void decodesSourceBotsEnvelopeAndMapsTypes() throws Exception {
        long now = 1_800_000_000_000L;
        String legacy = new JSONObject()
                .put("id", "evt-1").put("type", "MEMORY_WRITTEN").put("source", EcosystemPins.SOURCEBOTS)
                .put("version", "0.9.0").put("ts", now)
                .put("payload", new JSONObject().put("text", "Kate uses a Galaxy Tab S11")).toString();
        EcosystemEvents.Event ev = EcosystemEvents.decodeAny(legacy, EcosystemPins.SOURCEBOTS, now + 1000, true);
        assertNotNull(ev);
        assertEquals(EcosystemEvents.Type.MEMORY_FACT, ev.type);
        assertEquals("com.sourcebots.app", ev.from);
        assertEquals("Kate uses a Galaxy Tab S11", ev.data.getString("text"));
        assertEquals("com.sourcebots.app", EcosystemEvents.peekSender(legacy));

        String turn = legacy.replace("MEMORY_WRITTEN", "TURN_COMPLETED");
        EcosystemEvents.Event tev = EcosystemEvents.decodeAny(turn, EcosystemPins.SOURCEBOTS, now + 1000, true);
        assertNotNull(tev);
        assertEquals(EcosystemEvents.Type.TURN_UPDATED, tev.type);
        String hand = legacy.replace("MEMORY_WRITTEN", "CONTEXT_HANDOFF");
        assertEquals(EcosystemEvents.Type.HANDOFF, EcosystemEvents.decodeAny(hand, EcosystemPins.SOURCEBOTS, now + 1000, true).type);
    }

    @Test public void hubReceivesLegacyBotsEventAndIssueEvent() throws Exception {
        long now = 1_800_000_000_000L;
        final List<String> banners = new ArrayList<>();
        EcosystemEvents.Hub hub = new EcosystemEvents.Hub(EcosystemPins.GSAI,
                (pkg, perm, json) -> true,
                new EcosystemEvents.Trust() {
                    @Override public boolean pinnedAndInstalled(String pkg) { return EcosystemPins.SOURCEBOTS.equals(pkg); }
                    @Override public boolean sameKey(String pkg) { return false; }
                },
                new EcosystemEvents.Sink() {
                    @Override public void memory(String fromApp, String text, long ts) {}
                    @Override public void deleted(String fromApp, String kind, String item) {}
                    @Override public void banner(String text) { banners.add(text); }
                    @Override public void handoffNotice(String fromApp, String title) {}
                });
        String legacy = new JSONObject().put("id", "e1").put("type", "TURN_COMPLETED")
                .put("source", EcosystemPins.SOURCEBOTS).put("version", "0.9.0").put("ts", now)
                .put("payload", new JSONObject().put("title", "Fix build")).toString();
        assertTrue(hub.receive(legacy, EcosystemPins.SOURCEBOTS, now + 100));
        assertFalse(banners.isEmpty());

        JSONObject issue = EcosystemProtocol.issueEvent(EcosystemProtocol.APP_GSAI, "1.1.1", "error", "network",
                "HTTP_429", "Model quota empty", new JSONObject(), "", 100L, now);
        EcosystemEvents.Event ie = new EcosystemEvents.Event("i1", EcosystemPins.GSAI, EcosystemEvents.Type.ISSUE_EVENT, now, issue);
        String banner = EcosystemEvents.banner(ie);
        assertTrue(banner.contains("HTTP_429"));
        assertTrue(banner.contains("Source Hub"));
    }

    @Test public void handoffAcceptsGreatSourceHubAndSourceBotsSchemas() throws Exception {
        long now = 1_800_000_000_000L;
        String gs = new EcosystemEvents.Handoff(EcosystemPins.GSAI, "chat-1", "Travel", "Plan a trip", 7L, now).encode();
        EcosystemEvents.Handoff a = EcosystemEvents.decodeHandoff(gs, EcosystemPins.GSAI, now + 100);
        assertNotNull(a);
        assertEquals("Plan a trip", a.summary);
        assertEquals(7L, a.memoryCursor);

        String hub = new JSONObject().put("from", EcosystemPins.SOURCEHUB).put("title", "Task")
                .put("summary", "Fix the build").put("cursor", "not-a-number").put("ts", now).toString();
        EcosystemEvents.Handoff b = EcosystemEvents.decodeHandoff(hub, EcosystemPins.SOURCEHUB, now + 100);
        assertNotNull(b);
        assertEquals("Fix the build", b.summary);
        assertEquals(0L, b.memoryCursor);

        String bots = new JSONObject().put("source", EcosystemPins.SOURCEBOTS).put("title", "From Bots")
                .put("summary", "Check CI").put("ts", now).toString();
        String named = EcosystemEvents.peekSender(bots);
        assertEquals(EcosystemPins.SOURCEBOTS, named);
        EcosystemEvents.Handoff c = EcosystemEvents.decodeHandoff(bots, named, now + 100);
        assertNotNull(c);
        assertEquals("Check CI", c.summary);
        assertEquals(EcosystemPins.SOURCEBOTS, c.from);

        assertNull(EcosystemEvents.decodeHandoff(bots, "com.evil.fake", now + 100));
        assertNull(EcosystemEvents.decodeHandoff(bots, EcosystemPins.SOURCEBOTS, now + EcosystemEvents.MAX_AGE_MS + 1));
    }

    @Test public void onlineFallbackChainCoversEveryBridgeModelOnce() {
        List<String> tried = new ArrayList<>();
        String cur = SourceCloudBridge.BRIDGE_MODELS[0];
        tried.add(cur);
        int steps = 0;
        while (true) {
            String next = MainActivity.nextOnlineFallback(cur, tried);
            if (next == null) break;
            assertFalse("duplicate fallback " + next, tried.contains(next));
            tried.add(next);
            cur = next;
            steps++;
            assertTrue("chain did not terminate", steps < 20);
        }
        assertEquals(SourceCloudBridge.BRIDGE_MODELS.length, tried.size());
        for (String m : SourceCloudBridge.BRIDGE_MODELS) assertTrue(tried.contains(m));
        assertTrue(tried.contains(SourceCloudBridge.FRONTIER_MODEL));
        assertNull(MainActivity.nextOnlineFallback(cur, tried));
    }

    @Test public void mainActivityRoutesIssueTapToSourceHubAndHasHubHandoff() throws Exception {
        String main = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(
                "src/main/java/com/unfiltered/chat/MainActivity.java")), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(main.contains("Hand off to Source Hub"));
        assertTrue(main.contains("handOff(EcosystemPins.SOURCEHUB)"));
        assertTrue(main.contains("studio-speech-\" + token + \"-\" + System.nanoTime() + \".mp3\""));
        String notify = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(
                "src/main/java/com/unfiltered/chat/EcoNotify.java")), java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(notify.contains("getLaunchIntentForPackage(\"com.source.hub\")"));
    }
}
