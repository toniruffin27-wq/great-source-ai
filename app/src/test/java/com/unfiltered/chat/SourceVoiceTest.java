package com.unfiltered.chat;

import static org.junit.Assert.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import org.json.JSONObject;
import org.junit.Test;

/** v1.0.20: Studio Cloud Voice only. No phone / Android TextToSpeech voice, no Google voice, no ElevenLabs, no Termux Kokoro. */
public class SourceVoiceTest {
    static java.nio.file.Path res(String p) { java.nio.file.Path a = Paths.get(p); if (Files.exists(a)) return a; if (p.startsWith("app/")) { java.nio.file.Path b = Paths.get(p.substring(4)); if (Files.exists(b)) return b; } return a; }
    static String src(String p) throws Exception { return new String(Files.readAllBytes(res(p)), StandardCharsets.UTF_8); }
    static final String MAIN = "app/src/main/java/com/unfiltered/chat/MainActivity.java";

    @Test public void sixStudioVoicesInOrder() {
        assertArrayEquals(new String[]{"coral", "shimmer", "ash", "sage", "ballad", "verse"}, StudioVoice.IDS);
        assertArrayEquals(new String[]{"Eve", "Ara", "Rex", "Sal", "Leo", "Una"}, StudioVoice.NAMES);
        assertEquals("coral", StudioVoice.DEFAULT);
        assertEquals("Eve", StudioVoice.name(null));
        assertEquals("Ara", StudioVoice.name("shimmer"));
    }

    @Test public void selectionIsNormalisedAndPersisted() {
        assertEquals("coral", StudioVoice.normalize(null));
        assertEquals("coral", StudioVoice.normalize(""));
        assertEquals("coral", StudioVoice.normalize("am_michael"));   // old Kokoro id -> Eve
        assertEquals("ash", StudioVoice.normalize(" Rex "));
        assertEquals("verse", StudioVoice.normalize("verse"));
        assertEquals(5, StudioVoice.indexOf("verse"));
        assertTrue(StudioVoice.label("sage").startsWith("Sal"));
    }

    @Test public void voiceTurnPayloadCarriesSelectedVoice() throws Exception {
        for (String id : StudioVoice.IDS) {
            JSONObject b = StudioVoice.body("Hello Kate.", id);
            assertEquals(id, b.getString("voice"));
            assertEquals("Hello Kate.", b.getString("prompt"));
            assertTrue(b.getString("systemPrompt").toLowerCase().contains("word for word"));
        }
        assertEquals("coral", StudioVoice.body("x", "not-a-voice").getString("voice"));
        assertTrue(SourceCloudBridge.VOICE_URL.endsWith("/ai/voice-turn"));
    }

    @Test public void noGoogleAndroidTtsElevenLabsOrKokoroVoicePaths() throws Exception {
        String m = src(MAIN);
        for (String bad : new String[]{"TextToSpeech", "deviceSpeak", "gcloudSpeak", "gcloudVoice", "texttospeech.googleapis.com",
                "com.google.android.tts", "elevenSpeak", "neuralSpeak", "SourceVoice", "NeuralVoice", "source_voice", "Kokoro",
                "Install Google voices", "Download voice data", "Set up Source Voice in Termux", "phone voice"}) {
            assertFalse("MainActivity still has: " + bad, m.contains(bad));
        }
        assertFalse(Files.exists(res("app/src/main/java/com/unfiltered/chat/SourceVoice.java")));
        assertFalse(Files.exists(res("app/src/main/java/com/unfiltered/chat/NeuralVoice.java")));
        assertFalse(Files.exists(res("app/src/main/assets/source_voice.py")));
        String np = src("app/src/main/java/com/unfiltered/chat/NetPolicy.java");
        assertFalse(np.contains("texttospeech.googleapis.com"));
        assertFalse(np.contains("api.elevenlabs.io"));
        assertFalse(src("app/src/main/assets/gsai_manual.txt").toLowerCase().contains("google cloud voices"));
    }

    @Test public void spokenRepliesUseStudioCloudVoiceWithSelection() throws Exception {
        String m = src(MAIN);
        assertTrue(m.contains("studioSpeak(text, onDone, StudioVoice.normalize(prefs.getString(StudioVoice.PREF, StudioVoice.DEFAULT)))"));
        assertTrue(m.contains("SourceCloudBridge.VOICE_URL, null, StudioVoice.body(clip, voice)"));
        assertTrue(m.contains("prefs.edit().putString(StudioVoice.PREF, id).apply();"));
        assertTrue(m.contains("Test / Preview voice"));
        assertTrue(m.contains("section(box, \"Voices\");"));
    }

    @Test public void errorBubblesUseNormalChatWidth() throws Exception {
        String m = src(MAIN);
        int i = m.indexOf("private View systemRow(");
        String row = m.substring(i, m.indexOf("/** Errors are shown", i));
        assertTrue(row.contains("new CapLayout(this, 0.85f, dp(720))"));
        assertTrue(row.contains("slp.width = ViewGroup.LayoutParams.MATCH_PARENT"));
        assertTrue(row.contains("MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT"));
        assertFalse(Arrays.asList(row.split("\n")).stream().anyMatch(l -> l.contains("setSingleLine(true)")));
    }
}
