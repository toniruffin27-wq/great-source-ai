package com.unfiltered.chat;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Stream;
import org.junit.Test;

/**
 * v1.0.16 end-to-end verification suite:
 * - Zero FLAG_SECURE across app/src/main/
 * - Zero UNTESTED labels across app/src/main/java and app/src/main/assets
 * - Zero grok/xai strings across app/src/main/java and app/src/main/assets
 * - ReleaseInfo matches app/build.gradle (1.0.16, vc32)
 * - EcosystemBus / EcosystemEvents / EcosystemPins (unified 74e8ddb4... cert) + Manifest wiring
 * - PdfText, TurnQueue, DeletionAudit, LtmCore, TabletProfile
 */
public class V1016SuiteTest {
    static Path res(String p) {
        Path a = Paths.get(p);
        if (Files.exists(a)) return a;
        if (p.startsWith("app/")) {
            Path b = Paths.get(p.substring(4));
            if (Files.exists(b)) return b;
        }
        return a;
    }

    static String readStr(String p) throws Exception {
        return new String(Files.readAllBytes(res(p)), StandardCharsets.UTF_8);
    }

    @Test public void zeroFlagSecureInMain() throws Exception {
        Path root = res("app/src/main");
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                String name = p.toString();
                if (name.contains("/cpp/") || name.endsWith(".png") || name.endsWith(".webp") || name.endsWith(".ogg")) continue;
                String body = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
                assertFalse("FLAG_SECURE found in " + p, body.contains("FLAG_SECURE"));
            }
        }
    }

    @Test public void zeroUntestedAndNoBrandingInJavaAndAssets() throws Exception {
        for (String dir : new String[]{"app/src/main/java", "app/src/main/assets"}) {
            try (Stream<Path> s = Files.walk(res(dir))) {
                for (Path p : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                    String body = new String(Files.readAllBytes(p), StandardCharsets.UTF_8).toLowerCase();
                    assertFalse("UNTESTED found in " + p, body.contains("untested"));
                    // v1.0.21: Kate asked for a Grok-family model option; only the one model id x-ai/grok-4.7 and its plain label are allowed
                    String cleaned = body.replace("x-ai/grok-4.7", "").replace("grok 4.7", "");
                    assertFalse("grok found outside the Grok 4.7 model option in " + p, cleaned.contains("grok"));
                    assertFalse("xai branding found in " + p, body.contains("xai"));
                    assertFalse("spacex branding found in " + p, body.contains("spacex"));
                }
            }
        }
    }

    @Test public void releaseInfoMatchesBuildGradle() throws Exception {
        assertEquals("1.0.21", ReleaseInfo.VERSION);
        assertEquals(37, ReleaseInfo.CODE);
        String g = readStr("app/build.gradle");
        assertTrue(g.contains("versionCode 37"));
        assertTrue(g.contains("versionName '1.0.21'"));
    }

    @Test public void manifestHasEcosystemAndMultiWindow() throws Exception {
        String m = readStr("app/src/main/AndroidManifest.xml");
        assertTrue(m.contains("android:resizeableActivity=\"true\""));
        assertTrue(m.contains("com.sourceai.action.ECOSYSTEM_HANDOFF"));
        assertTrue(m.contains("com.sourceai.action.ECOSYSTEM_EVENT"));
        assertTrue(m.contains(".EcosystemEventReceiver"));
        assertTrue(m.contains("com.sourceai.permission.ECOSYSTEM_AUTH"));
    }

    @Test public void ecosystemPinsAndEventsWork() {
        assertTrue(EcosystemPins.pinned(EcosystemPins.SEVZ, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.GSAI, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEHUB, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.sameKey(EcosystemPins.GSAI, EcosystemPins.SOURCEHUB));
        assertTrue(EcosystemEvents.APPS.contains(EcosystemPins.SOURCEHUB));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEBOTS, EcosystemPins.CERT_SHARED));
        assertTrue(EcosystemPins.pinned(EcosystemPins.SOURCEBOTS, EcosystemPins.CERT_SOURCEBOTS));
        assertFalse(EcosystemPins.pinned(EcosystemPins.SEVZ, "deadbeef"));

        long now = 1_760_000_000_000L;
        EcosystemEvents.Event e = EcosystemEvents.make(EcosystemPins.SEVZ, EcosystemEvents.Type.MEMORY_FACT, now, "text", "Kate prefers 120 Hz");
        EcosystemEvents.Event decoded = EcosystemEvents.decode(e.encode(), EcosystemPins.SEVZ, now + 1000);
        assertNotNull(decoded);
        assertEquals("Kate prefers 120 Hz", decoded.data.optString("text"));
        assertNull(EcosystemEvents.decode(e.encode(), EcosystemPins.SOURCEBOTS, now + 1000));

        EcosystemEvents.Handoff h = new EcosystemEvents.Handoff(EcosystemPins.GSAI, "c1", "Research", "Kate: summarize", 42L, now);
        EcosystemEvents.Handoff h2 = EcosystemEvents.decodeHandoff(h.encode(), EcosystemPins.GSAI, now + 1000);
        assertNotNull(h2);
        assertEquals("Research", h2.title);
        assertEquals(42L, h2.memoryCursor);
    }

    @Test public void pdfTextExtractsPlainAndFlagsEncrypted() {
        assertTrue(PdfText.isPdf("report.pdf", null));
        assertTrue(PdfText.isPdf("doc", "application/pdf"));
        String simplePdf = "%PDF-1.4\n1 0 obj << /Type /Page >> endobj\n2 0 obj << /Length 28 >> stream\nBT (Hello Kate from PDF) Tj ET\nendstream endobj\n%%EOF";
        PdfText.Result r = PdfText.extract(simplePdf.getBytes(StandardCharsets.ISO_8859_1));
        assertTrue(r.pdf);
        assertFalse(r.encrypted);
        assertTrue(r.text.contains("Hello Kate from PDF"));

        String encPdf = "%PDF-1.4\n1 0 obj << /Encrypt 2 0 R >> endobj\n%%EOF";
        PdfText.Result re = PdfText.extract(encPdf.getBytes(StandardCharsets.ISO_8859_1));
        assertTrue(re.encrypted);
        assertEquals(PdfText.ENCRYPTED_CAVEAT, re.caveat);
    }

    @Test public void turnQueuePersistsAndRecovers() throws Exception {
        File f = File.createTempFile("turn-queue-test", ".json");
        try {
            TurnQueue q = new TurnQueue(f);
            q.enqueue("chat1", "Draft a brief", 0, 1000L);
            assertEquals(1, q.markInFlight("chat1", 1010L));
            TurnQueue q2 = new TurnQueue(f);
            assertEquals(1, q2.recover(2000L).size());
            assertTrue(q2.hasQueued("chat1"));
            assertEquals(1, q2.complete("chat1", 1500L));
            assertEquals(0, q2.size());
        } finally { f.delete(); }
    }

    @Test public void deletionAuditFormatsReadableEntries() {
        String log = DeletionAudit.line("chat", "Old notes", null, "tap-menu", true, new Date(1_760_000_000_000L))
                + DeletionAudit.line("bot", "Scout", "b1", "voice", true, new Date(1_760_000_060_000L));
        List<DeletionAudit.Entry> parsed = DeletionAudit.parse(log);
        assertEquals(2, parsed.size());
        assertEquals("bot", parsed.get(0).kind);
        assertTrue(DeletionAudit.readable(parsed.get(0)).contains("Scout"));
        assertTrue(DeletionAudit.readable(parsed.get(0)).contains("Deleted"));
    }

    @Test public void ltmCoreFiltersSecretsAndBuildsPrompt() {
        assertFalse(LtmCore.worthStoring("user", "my key is sk-or-v1-1234567890abcdef1234567890abcdef"));
        assertTrue(LtmCore.worthStoring("fact", "Kate uses a Samsung Galaxy Tab S11"));
        List<String> terms = LtmCore.terms("Samsung Galaxy Tab S11 display");
        assertTrue(terms.contains("samsung"));
        assertTrue(terms.contains("galaxy") && terms.contains("display"));
        LtmCore.Rec rec = new LtmCore.Rec(1L, EcosystemPins.GSAI, "fact", "Kate uses a Tab S11", 1_760_000_000_000L, 1.0);
        String block = LtmCore.promptBlock(Collections.singletonList(rec), 1_760_000_100_000L);
        assertTrue(block.contains("Tab S11"));
    }

    @Test public void tabletProfileDetectsTabS11And120Hz() {
        assertTrue(TabletProfile.isTabS11Panel(2560, 1600));
        assertTrue(TabletProfile.isTabS11Panel(1600, 2560));
        assertFalse(TabletProfile.isTabS11Panel(1920, 1080));
        int idx = TabletProfile.pickMode(new int[]{2560, 2560, 1920}, new int[]{1600, 1600, 1080}, new float[]{60f, 120f, 144f}, 2560, 1600, 120f);
        assertEquals(1, idx);
        assertTrue(TabletProfile.isStylus(TabletProfile.TOOL_TYPE_STYLUS));
        TabletProfile.Profile p = TabletProfile.of(1280, 800, 2560, 1600);
        assertEquals(TabletProfile.Size.EXPANDED, p.size);
        assertTrue(p.tabS11Panel);
        assertTrue(TabletProfile.describe(p, 120f).contains("120 Hz"));
    }
}
