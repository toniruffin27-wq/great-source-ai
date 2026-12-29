package com.unfiltered.chat;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.HashSet;
import org.junit.Test;

/** v1.0.21: Grok-family frontier option, natural conversation + Think Mode, interactive Settings sub-pages with Back, spoken-text cleaning. */
public class V1021SuiteTest {
    static Path res(String p) {
        Path a = Paths.get(p);
        if (Files.exists(a)) return a;
        if (p.startsWith("app/")) { Path b = Paths.get(p.substring(4)); if (Files.exists(b)) return b; }
        return a;
    }
    static String readStr(String p) throws Exception { return new String(Files.readAllBytes(res(p)), StandardCharsets.UTF_8); }

    @Test public void grokFrontierOptionIsInTheOneTapListAndRoutesThroughBridge() {
        assertEquals("x-ai/grok-4.7", SourceCloudBridge.FRONTIER_MODEL);
        assertTrue(Arrays.asList(SourceCloudBridge.BRIDGE_MODELS).contains(SourceCloudBridge.FRONTIER_MODEL));
        assertTrue(Arrays.asList(MainActivity.MODEL_SLUGS).contains("x-ai/grok-4.7"));
        assertTrue(SourceCloudBridge.isBridgeModel("x-ai/grok-4.7"));
        int idx = Arrays.asList(MainActivity.MODEL_SLUGS).indexOf("x-ai/grok-4.7");
        assertTrue(MainActivity.MODEL_LABELS[idx].contains("Grok 4.7"));
        assertFalse(MainActivity.MODEL_LABELS[idx].toLowerCase().contains("spacex"));
        SourceCloudBridge.Route r = SourceCloudBridge.route("x-ai/grok-4.7", "https://openrouter.ai/api/v1", "", "");
        assertTrue(r.bridge);
        assertEquals(SourceCloudBridge.CHAT_URL, r.url);
        assertEquals("x-ai/grok-4.7", SourceCloudBridge.migrateChoice("x-ai/grok-4.7"));
        assertEquals("openai/gpt-4o-mini", MainActivity.DEFAULT_MODEL);   // default unchanged
    }

    @Test public void conversationPromptIsNaturalContinuousAndHasThinkMode() throws Exception {
        String p = ConversationFlow.PROMPT;
        for (String must : new String[]{"warm human partner", "contractions", "As an AI", "Certainly!", "Here is a breakdown:",
                "walls of bullets", "Match her pace and length", "continuous thread", "earlier turns", "memory", "corrects you",
                "THINK MODE", "step by step", "multi-part", "Don't over-hedge", "owner rule"})
            assertTrue("prompt missing: " + must, p.contains(must));
        String main = readStr("app/src/main/java/com/unfiltered/chat/MainActivity.java");
        assertTrue(main.contains("append(CONVERSATION_FLOW)"));
        assertTrue(main.contains("ConversationFlow.cleanOpener(got)"));
        // history + memory still injected on every request
        assertTrue(main.contains("ContextTrim.trim(turns, CLOUD_HISTORY_CHARS"));
        assertTrue(main.contains("Memory.promptBlock(this)"));
        assertTrue(main.contains("longTermBlock(end, local)"));
        assertTrue(main.contains("OwnerRules.PROMPT"));   // owner rules still first
    }

    @Test public void scriptedOpenersAreRemovedButRealContentStays() {
        assertEquals("Here are the three files.", ConversationFlow.cleanOpener("Certainly! Here are the three files."));
        assertEquals("It's sunny today.", ConversationFlow.cleanOpener("As an AI language model, I can't see outside. It's sunny today."));
        assertEquals("Sure, I'll do that tomorrow.", ConversationFlow.cleanOpener("Sure, I'll do that tomorrow."));
        assertEquals("Of course you can.", ConversationFlow.cleanOpener("Of course you can."));
        assertEquals("Certainly!", ConversationFlow.cleanOpener("Certainly!"));
        assertEquals("Done.\n\n<<<FOLLOWUPS>>>\nMore?", ConversationFlow.cleanOpener("Great question! Done.\n\n<<<FOLLOWUPS>>>\nMore?"));
        assertEquals("Plain answer.", ConversationFlow.cleanOpener("Plain answer."));
        assertNull(ConversationFlow.cleanOpener(null));
        // v1.0.21 fix: models often bold or italicise the scripted opener
        assertEquals("Here is the plan.", ConversationFlow.cleanOpener("**Certainly!** Here is the plan."));
        assertEquals("Done.", ConversationFlow.cleanOpener("*Sure thing!* Done."));
        assertEquals("It's fine.", ConversationFlow.cleanOpener("**As an AI language model, I can't see outside.** It's fine."));
    }

    @Test public void falseActionGateCatchesClaimsWithNotElsewhere() {
        OwnerRules.ActionResult r = OwnerRules.stripFalseActions("I sent the email, not the letter.", new OwnerRules.Performed());
        assertFalse(r.blocked.isEmpty());
        assertTrue(r.text.contains("[Not done:"));
        OwnerRules.ActionResult ok = OwnerRules.stripFalseActions("I did not send the email.", new OwnerRules.Performed());
        assertTrue(ok.blocked.isEmpty());
    }

    @Test public void everySettingsItemHasItsOwnInteractiveSubPage() throws Exception {
        assertTrue(SettingsCatalog.ALL.length >= 40);
        HashSet<String> ids = new HashSet<>();
        for (SettingsCatalog.Item it : SettingsCatalog.ALL) {
            assertTrue("duplicate " + it.id, ids.add(it.id));
            assertFalse(it.title.trim().isEmpty());
            assertTrue(SettingsCatalog.matches(it, ""));
        }
        String main = readStr("app/src/main/java/com/unfiltered/chat/MainActivity.java");
        int hub = main.indexOf("private void openSettingsItem(String id)");
        int end = main.indexOf("private void textSettingPage(", hub);
        String dispatch = main.substring(hub, end);
        for (SettingsCatalog.Item it : SettingsCatalog.ALL)
            assertTrue("no sub-page for settings item " + it.id, dispatch.contains("case \"" + it.id + "\""));
        // every existing settings preference is still reachable from a sub-page or an existing page
        for (String key : new String[]{"\"apiKey\"", "\"baseUrl\"", "\"localThink\"", "\"followups\"", "\"muiControl\"", "\"muiManageSecrets\"",
                "\"webTools\"", "\"bgAnim\"", "\"startOnBoot\"", "SevBrain.PREF_FALLBACK", "SevBrain.PREF_ALWAYS", "\"bargeIn\"", "\"autoRead\"",
                "\"micMode\"", "\"pauseSec\"", "\"muteBeep\"", "\"theme\"", "\"textScale\"", "\"lockTimeout\"", "\"imageBaseUrl\"", "\"imageApiKey\"",
                "\"cfAccountId\"", "\"cfApiToken\"", "\"system\"", "chat.accent"})
            assertTrue("setting lost: " + key, dispatch.contains(key));
        // existing pages reused, classic all-in-one page kept
        for (String call : new String[]{"showVoicePicker()", "showMemory()", "showLongTermMemory()", "showPrivacy()", "showDeletionAudit()",
                "showUsage()", "showAbout()", "showSettingsAllInOne()", "showAddModel(null)", "showDeleteModel(null, null)", "exportChat()", "startBackup()", "startRestore()"})
            assertTrue("missing " + call, dispatch.contains(call));
        assertTrue(main.contains("private void showSettingsAllInOne()"));
        assertTrue(main.contains(".setNegativeButton(\"Cancel\", null));"));
        // Back button on every page, and system Back closes the top page
        assertTrue(main.contains("back.setContentDescription(\"Back\")"));
        assertTrue(main.contains("back.setText(\"\\u2039  Back\")"));
        assertTrue(main.contains("pages.get(pages.size() - 1).dismiss(); return;"));
        assertTrue(SettingsCatalog.matches(SettingsCatalog.find("voices"), "una"));
        assertFalse(SettingsCatalog.matches(SettingsCatalog.find("voices"), "backup"));
    }

    @Test public void studioVoiceGetsMarkdownStrippedText() throws Exception {
        String spoken = SourceCloudBridge.voiceBody("**Hello** # Kate\n\n- one\n- two\n\n\u0060\u0060\u0060code\u0060\u0060\u0060 see https://example.com/x and www.example.org", "coral").getString("prompt");
        for (String bad : new String[]{"**", "#", "\u0060", "https://", "www."}) assertFalse("spoken text still has " + bad, spoken.contains(bad));
        assertTrue(spoken.contains("Hello"));
        assertTrue(spoken.contains("Kate"));
        String main = readStr("app/src/main/java/com/unfiltered/chat/MainActivity.java");
        assertTrue(main.contains("final String text = VoiceText.clean(rawText);"));
    }

    @Test public void standingRulesStillHold() throws Exception {
        String main = readStr("app/src/main/java/com/unfiltered/chat/MainActivity.java");
        assertFalse(main.contains("FLAG_SECURE"));
        assertFalse(main.toLowerCase().contains("untested"));
        assertEquals(6, StudioVoice.IDS.length);
        assertTrue(new HashSet<>(Arrays.asList(StudioVoice.NAMES)).containsAll(Arrays.asList("Eve", "Ara", "Rex", "Sal", "Leo", "Una")));
        assertTrue(readStr("app/src/main/java/com/unfiltered/chat/MediaSafety.java").contains("MINOR_REFUSAL"));
        assertEquals(0xFFD6B874, Theme.CLASSIC_SKY[0]);
        assertEquals(0xFFAE5B35, Theme.CLASSIC_SKY[5]);
        assertEquals("1.0.21", ReleaseInfo.VERSION);
        assertEquals(37, ReleaseInfo.CODE);
    }
}
