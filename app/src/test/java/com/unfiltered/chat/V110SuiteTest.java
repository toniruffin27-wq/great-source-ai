package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.json.JSONObject;
import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** v1.1.0 safety and honesty checks: confirmation gates, permissions, loopback cleartext, citations, wiring. */
public class V110SuiteTest {
    static Path res(String p) {
        Path a = Paths.get(p);
        if (Files.exists(a)) return a;
        if (p.startsWith("app/")) { Path b = Paths.get(p.substring(4)); if (Files.exists(b)) return b; }
        return a;
    }
    static String readStr(String p) throws Exception { return new String(Files.readAllBytes(res(p)), StandardCharsets.UTF_8); }

    @Test public void noActionBypassesConfirmationAndKeyReadsUseReveal() {
        assertTrue(Features.NO_CONFIRM_ACTIONS.isEmpty());
        String[] mustConfirm = {"delete_chat", "clear_memory", "remove_memory", "remove_model", "add_memory",
                "list_keys", "get_key", "get_base_url", "install_apk", "offer_image", "generate_picture"};
        for (String name : mustConfirm) {
            AiControl.Action a = AiControl.parse("[[ACTION:" + name + "|value=x]]").get(0);
            assertTrue("must confirm: " + name, a.confirm);
        }
        assertTrue(AiControl.isKeyReadAction("list_keys"));
        assertTrue(AiControl.isKeyReadAction("get_key"));
        assertTrue(AiControl.isKeyReadAction("get_base_url"));
        assertFalse(AiControl.isKeyReadAction("set_key"));
        Map<String, String> tap = new HashMap<>();
        tap.put("value", "Buy now");
        assertTrue(AiControl.needsOtherAppConfirm("tap_text", tap));
        tap.put("value", "Pay invoice");
        assertTrue(AiControl.needsOtherAppConfirm("tap_text", tap));
        tap.put("value", "Delete item");
        assertTrue(AiControl.needsOtherAppConfirm("tap_text", tap));
        tap.put("value", "Open settings");
        assertFalse(AiControl.needsOtherAppConfirm("tap_text", tap));
    }

    @Test public void manifestKeepsOnlyTheNeededInstallPermission() throws Exception {
        String m = readStr("app/src/main/AndroidManifest.xml");
        assertFalse(m.contains("android.permission.QUERY_ALL_PACKAGES"));
        assertTrue(m.contains("android.permission.REQUEST_INSTALL_PACKAGES"));
        assertTrue(m.contains("android:usesCleartextTraffic=\"false\""));
        assertTrue(m.contains("android:networkSecurityConfig=\"@xml/network_security_config\""));
        assertTrue(m.contains("android.permission.POST_NOTIFICATIONS"));
        assertTrue(m.contains("android.permission.INTERNET"));
        assertTrue(m.contains("android.permission.RECORD_AUDIO"));
        assertTrue(m.contains("android.permission.FOREGROUND_SERVICE"));
    }

    @Test public void cleartextIsLoopbackOnly() throws Exception {
        String x = readStr("app/src/main/res/xml/network_security_config.xml");
        assertTrue(x.contains("cleartextTrafficPermitted=\"false\""));
        assertTrue(x.contains("cleartextTrafficPermitted=\"true\""));
        assertTrue(x.contains(">127.0.0.1<"));
        assertTrue(x.contains(">localhost<"));
        assertFalse(x.contains("base-config cleartextTrafficPermitted=\"true\""));
        assertFalse(x.contains("includeSubdomains=\"true\""));
    }

    @Test public void citationsWithoutARealLookupAreReplaced() {
        assertEquals(OwnerRules.NO_VERIFIED_SOURCE,
                OwnerRules.guardSourceClaims("According to Harvard, this works 90% of the time.", false));
        assertEquals(OwnerRules.NO_VERIFIED_SOURCE,
                OwnerRules.guardSourceClaims("Source: Journal of Tests", false));
        String ordinary = "Here is the plan. Open https://example.com in your browser.";
        assertEquals(ordinary, OwnerRules.guardSourceClaims(ordinary, false));
        String cited = "According to Harvard, this works.";
        assertEquals(cited, OwnerRules.guardSourceClaims(cited, true));
        assertTrue(OwnerRules.citesSource("References: [1]"));
        assertFalse(OwnerRules.citesSource("Plain answer."));
    }

    @Test public void confirmationAndIssueWiringIsPresent() throws Exception {
        String main = readStr("app/src/main/java/com/unfiltered/chat/MainActivity.java");
        assertFalse(main.contains("confirm skipped"));
        assertTrue(main.contains("EcoIssueReporter.reportAsync"));
        assertTrue(main.contains("EcoNotify.issue"));
        assertTrue(main.contains("maybeAskNotificationPermission"));
        assertTrue(main.contains("ModelRouter.Mode.LOCAL"));
        assertTrue(main.contains("attachIdeaBrief"));
        assertTrue(main.contains("OwnerRules.guardSourceClaims"));
        assertTrue(main.contains("setPositiveButton(positive"));
        assertTrue(main.contains("EcoNotify.shouldAskPermission"));
        String pic = readStr("app/src/main/java/com/unfiltered/chat/PictureCard.java");
        assertFalse(pic.contains("confirm skipped"));
        assertTrue(pic.contains("setNegativeButton(\"Cancel\""));
        assertTrue(main.contains("showGitHubSettings"));
    }

    @Test public void notificationChannelsAndIssueReporterContract() throws Exception {
        assertTrue(EcoNotify.validChannel("source_status"));
        assertTrue(EcoNotify.validChannel("ecosystem_issues"));
        assertTrue(EcoNotify.validChannel("playback"));
        assertFalse(EcoNotify.validChannel("random"));
        assertTrue(EcoNotify.importanceFor("ecosystem_issues") > EcoNotify.importanceFor("source_status"));
        assertTrue(EcoNotify.importanceFor("source_status") > EcoNotify.importanceFor("playback"));
        assertEquals("ecosystem_issues", EcoNotify.CHANNEL_ISSUES);
        String reporter = readStr("app/src/main/java/com/unfiltered/chat/EcoIssueReporter.java");
        assertTrue(reporter.contains("GitHubPatStore.get"));
        assertTrue(reporter.contains("api.github.com") || reporter.contains("EcosystemProtocol.ISSUE_API"));
        String store = readStr("app/src/main/java/com/unfiltered/chat/GitHubPatStore.java");
        assertTrue(store.contains("AndroidKeyStore"));
        assertTrue(store.contains("AES/GCM/NoPadding"));
        assertFalse(store.contains("getSharedPreferences(\"settings\""));
    }

    @Test public void versionAndBridgeLabelsAreHonest() throws Exception {
        assertEquals("1.1.0", ReleaseInfo.VERSION);
        assertEquals(38, ReleaseInfo.CODE);
        String labels = java.util.Arrays.toString(SourceCloudBridge.BRIDGE_LABELS);
        assertTrue(labels.contains("Grok 4.7"));
        assertTrue(labels.contains("Bridged"));
        // the bridge URL/client header and shared secret value are untouched (only presence is checked)
        assertEquals("https://sourcehub-bridge.sourcehub-kate.workers.dev", SourceCloudBridge.BRIDGE_URL);
        assertTrue(SourceCloudBridge.isBridgeUrl(SourceCloudBridge.IMAGINE_URL));
    }

    @Test public void issueEventSchemaSampleIsValid() {
        JSONObject ev = EcosystemProtocol.issueEvent(EcosystemProtocol.APP_GSAI, ReleaseInfo.VERSION, "warning", "logic",
                "SAMPLE", "A test event", new JSONObject(), Collections.emptyList().toString(), 1L, 1798622400000L);
        assertEquals(Collections.emptyList(), EcosystemProtocol.validateIssueEvent(ev));
    }
}
