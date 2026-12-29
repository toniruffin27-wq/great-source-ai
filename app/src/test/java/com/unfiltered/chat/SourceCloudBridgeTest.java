package com.unfiltered.chat;

import org.json.JSONObject;
import org.junit.Test;
import java.util.Arrays;
import java.util.HashSet;
import static org.junit.Assert.*;

/** v1.0.19: zero-paste Source Cloud AI Bridge routing, one-tap model list, pictures and studio voice. */
public class SourceCloudBridgeTest {
    static final String OR = "https://openrouter.ai/api/v1";

    @Test public void oneTapListHasAll27Models() {
        assertEquals(8, SourceCloudBridge.BRIDGE_MODELS.length);
        assertEquals(8, SourceCloudBridge.BRIDGE_LABELS.length);
        assertEquals(5, SourceCloudBridge.ONEAI_UNCENSORED.length);
        assertEquals(14, SourceCloudBridge.ONEAI_ALL.length);
        assertEquals(27, MainActivity.MODEL_SLUGS.length);
        assertEquals(27, MainActivity.MODEL_LABELS.length);
        HashSet<String> all = new HashSet<>(Arrays.asList(MainActivity.MODEL_SLUGS));
        assertEquals("no duplicates", 27, all.size());
        for (String m : SourceCloudBridge.BRIDGE_MODELS) assertTrue(m, all.contains(m));
        for (String m : SourceCloudBridge.ONEAI_UNCENSORED) { assertTrue(m, all.contains(m)); assertTrue(SourceCloudBridge.isOneAiModel(m)); }
        for (String m : SourceCloudBridge.ONEAI_ALL) { assertTrue(m, all.contains(m)); assertTrue(SourceCloudBridge.isOneAiModel(m)); }
        assertFalse(all.contains("nvidia/nemotron-3-ultra-550b-a55b:free"));
        assertFalse(all.contains("auto/smartest-free"));
    }

    @Test public void groupsAreLabelled() {
        for (int i = 0; i < 8; i++) assertTrue(MainActivity.MODEL_LABELS[i].startsWith("Source Cloud"));
        for (int i = 8; i < 13; i++) assertTrue(MainActivity.MODEL_LABELS[i].startsWith("One AI API Key \u2014 Uncensored"));
        for (int i = 13; i < 27; i++) assertTrue(MainActivity.MODEL_LABELS[i].startsWith("One AI API Key \u2014 All Models"));
        assertEquals("deepseek-v4.1-flash-1214-uncensored:free", MainActivity.MODEL_SLUGS[8]);
        assertEquals("qwen/qwen4-35b-a3b:free", MainActivity.MODEL_SLUGS[26]);
    }

    @Test public void defaultIsGpt4oMiniAndOneTapSelects() {
        assertEquals("openai/gpt-4o-mini", MainActivity.DEFAULT_MODEL);
        assertEquals("openai/gpt-4o-mini", MainActivity.MODEL_SLUGS[0]);
        // one tap = saving the tapped slug; every listed slug is selectable as-is
        for (String m : MainActivity.MODEL_SLUGS) assertEquals(m, SourceCloudBridge.migrateChoice(m));
    }

    @Test public void oldBrokenDefaultsMigrate() {
        assertEquals("openai/gpt-4o-mini", SourceCloudBridge.migrateChoice("nvidia/nemotron-3-ultra-550b-a55b:free"));
        assertEquals("openai/gpt-4o-mini", SourceCloudBridge.migrateChoice("auto/smartest-free"));
        assertEquals("openai/gpt-4o-mini", SourceCloudBridge.migrateChoice(""));
        assertEquals("openai/gpt-4o-mini", SourceCloudBridge.migrateChoice(null));
        assertEquals("deepseek/deepseek-chat", SourceCloudBridge.migrateChoice("deepseek/deepseek-chat"));
        assertEquals("local/x", SourceCloudBridge.migrateChoice("local/x"));
    }

    @Test public void chatRoutesToBridgeWithNoKey() {
        SourceCloudBridge.Route r = SourceCloudBridge.route("openai/gpt-4o-mini", OR, "", "");
        assertTrue(r.bridge);
        assertEquals("https://sourcehub-bridge.sourcehub-kate.workers.dev/ai/chat", r.url);
        assertNull(r.bearer);
        assertTrue(SourceCloudBridge.route("deepseek/deepseek-chat", null, null, null).bridge);
    }

    @Test public void customKeyOverridesBridge() {
        SourceCloudBridge.Route r = SourceCloudBridge.route("openai/gpt-4o-mini", OR, "custom-key", "");
        assertFalse(r.bridge);
        assertEquals("https://openrouter.ai/api/v1/chat/completions", r.url);
        assertEquals("custom-key", r.bearer);
        SourceCloudBridge.Route c = SourceCloudBridge.route("openai/gpt-4o-mini", "https://example.com/v1/", "", "");
        assertFalse(c.bridge);
        assertEquals("https://example.com/v1/chat/completions", c.url);
        // v1.0.21 fix: a proxy whose path mentions openrouter.ai is a custom base, not the official bridge
        SourceCloudBridge.Route p = SourceCloudBridge.route("openai/gpt-4o-mini", "https://proxy.example/openrouter.ai/v1", "", "");
        assertFalse(p.bridge);
        assertEquals("https://proxy.example/openrouter.ai/v1/chat/completions", p.url);
    }

    @Test public void oneAiRouting() {
        SourceCloudBridge.Route b = SourceCloudBridge.route("qwen4-35b-uncensored:free", OR, "", "");
        assertTrue(b.bridge);
        assertEquals(SourceCloudBridge.CHAT_URL, b.url);
        SourceCloudBridge.Route d = SourceCloudBridge.route("step-5:free", OR, "", "oneai-key");
        assertTrue(d.oneAiDirect);
        assertFalse(d.bridge);
        assertEquals("https://api.oneaiapikey.com/v1/chat/completions", d.url);
        assertEquals("oneai-key", d.bearer);
        assertEquals(SourceCloudBridge.ONEAI_NOT_CONNECTED,
                SourceCloudBridge.friendlyOneAiError("step-5:free", true, "HTTP 400: step-5:free is not a valid model ID"));
        assertNull(SourceCloudBridge.friendlyOneAiError("openai/gpt-4o-mini", true, "HTTP 400: x is not a valid model ID"));
    }

    @Test public void bridgeHeaderMatchesSourceHub() {
        assertEquals("X-SourceHub-Client", SourceCloudBridge.CLIENT_HEADER);
        assertTrue(SourceCloudBridge.CLIENT_VALUE.startsWith("shb_"));
        assertTrue(SourceCloudBridge.isBridgeUrl(SourceCloudBridge.IMAGINE_URL));
        assertTrue(SourceCloudBridge.isBridgeUrl(SourceCloudBridge.VOICE_URL));
        assertFalse(SourceCloudBridge.isBridgeUrl(OR));
        assertEquals("Connected automatically via Source Cloud AI Bridge (no pasting needed)", SourceCloudBridge.CONNECTED);
    }

    @Test public void bridgeBodyGetsOutputCap() throws Exception {
        JSONObject b = new JSONObject().put("model", "anthropic/claude-haiku-4.5");
        SourceCloudBridge.tuneBridgeBody(b);
        assertEquals(4000, b.getInt("max_tokens"));
        JSONObject c = new JSONObject().put("max_tokens", 100);
        SourceCloudBridge.tuneBridgeBody(c);
        assertEquals(100, c.getInt("max_tokens"));
    }

    @Test public void imageAndVoiceEndpoints() throws Exception {
        assertEquals("https://sourcehub-bridge.sourcehub-kate.workers.dev/ai/imagine", SourceCloudBridge.IMAGINE_URL);
        assertEquals("https://sourcehub-bridge.sourcehub-kate.workers.dev/ai/voice-turn", SourceCloudBridge.VOICE_URL);
        assertEquals("gold flower", SourceCloudBridge.imagineBody(" gold flower ").getString("prompt"));
        byte[] jpg = SourceCloudBridge.imagineBytes("{\"ok\":true,\"imageBase64\":\"/9j/4AAQSkZJRg==\"}");
        assertEquals((byte) 0xFF, jpg[0]);
        byte[] fromUrl = SourceCloudBridge.imagineBytes("{\"ok\":true,\"imageUrl\":\"data:image/jpeg;base64,/9j/4AAQSkZJRg==\"}");
        assertArrayEquals(jpg, fromUrl);
        JSONObject v = SourceCloudBridge.voiceBody("Hello Kate", null);
        assertEquals("Hello Kate", v.getString("prompt"));
        assertTrue(v.getString("systemPrompt").contains("word for word"));
        assertArrayEquals("ID3".getBytes("UTF-8"), SourceCloudBridge.voiceBytes("{\"ok\":true,\"audioBase64\":\"SUQz\"}"));
        try { SourceCloudBridge.voiceBytes("{\"ok\":false,\"error\":\"nope\"}"); fail(); } catch (Exception expected) {}
    }
}
