package com.unfiltered.chat;

import static org.junit.Assert.*;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

/** v1.0.13: the shared Source Voice protocol (127.0.0.1:8096, Kokoro-82M) used by Sevz, Great Source AI and SourceBots. */
public class SourceVoiceTest {
    static java.nio.file.Path res(String p) { java.nio.file.Path a = Paths.get(p); if (Files.exists(a)) return a; if (p.startsWith("app/")) { java.nio.file.Path b = Paths.get(p.substring(4)); if (Files.exists(b)) return b; } return a; }
    static String src(String p) throws Exception { return new String(Files.readAllBytes(res(p)), StandardCharsets.UTF_8); }

    @Test public void sameEndpointAndVoicesAsSevz() {
        assertEquals("http://127.0.0.1:8096", SourceVoice.base());
        assertEquals("am_michael", SourceVoice.voiceFor("softlow"));
        assertEquals("af_heart", SourceVoice.voiceFor("lady"));
        assertEquals("bm_george", SourceVoice.voiceFor("gentleman"));
        assertEquals(54, SourceVoice.KOKORO_VOICES.length);
        assertEquals(54, new java.util.HashSet<>(Arrays.asList(SourceVoice.KOKORO_VOICES)).size());
        assertTrue(Arrays.asList(SourceVoice.KOKORO_VOICES).containsAll(Arrays.asList("am_michael", "bm_george", "af_heart")));
        assertEquals("cp /sdcard/Download/source_voice.py ~/ && python ~/source_voice.py --setup && python ~/source_voice.py", SourceVoice.TERMUX_SETUP);
    }
    @Test public void jsonAndBody() {
        assertEquals("\"Hi \\\"Kate\\\"\\u000a\\\\\"", SourceVoice.json("Hi \"Kate\"\n\\"));
        assertEquals("{\"text\":\"Hello\",\"voice\":\"af_heart\",\"speed\":1.05}", SourceVoice.body("Hello", "af_heart", 1.05f));
        assertEquals("{\"text\":\"\",\"voice\":\"am_michael\",\"speed\":1.00}", SourceVoice.body(null, null, 1f));
    }
    @Test public void labelsAndPicker() {
        assertEquals("Heart (American English, female) \u2013 af_heart", SourceVoice.label("af_heart"));
        assertEquals("George (British English, male) \u2013 bm_george", SourceVoice.label("bm_george"));
        List<String> o = SourceVoice.pickerOrder(Arrays.asList("zf_xiaobei", "bm_george", "af_heart", "am_michael"));
        assertEquals(Arrays.asList("af_heart", "am_michael", "bm_george", "zf_xiaobei"), o);
        assertEquals(Arrays.asList("af_heart", "am_michael"), SourceVoice.parseVoices("{\"ok\": true, \"voices\": [\"af_heart\", \"am_michael\"], \"sample_rate\": 24000}"));
        assertTrue(SourceVoice.parseVoices("{\"ok\":true}").isEmpty());
        assertTrue(SourceVoice.parseVoices(null).isEmpty());
    }
    @Test public void speedFromPhoneRate() {
        assertEquals(1.0f, SourceVoice.speedFromRate(0.95f), 0.001);
        assertEquals(0.8f, SourceVoice.speedFromRate(0.3f), 0.001);
        assertEquals(1.25f, SourceVoice.speedFromRate(2f), 0.001);
        assertEquals(1.0f, SourceVoice.speedFromRate(Float.NaN), 0.001);
    }
    @Test public void talksToARealLoopbackServer() throws Exception {
        final ServerSocket s = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        final byte[] wav = VoiceTextTest.wav(24000, new short[]{0, 4000, 8000, 4000, 0, 0});
        final String[] gotBody = {null};
        final boolean[] running = {true};
        Thread srv = new Thread(() -> {
            while (running[0]) {
                try (Socket sock = s.accept()) {
                    InputStream in = new BufferedInputStream(sock.getInputStream());
                    ByteArrayOutputStream hdr = new ByteArrayOutputStream();
                    int prev = 0, cur, crlf = 0;
                    while ((cur = in.read()) != -1) {
                        hdr.write(cur);
                        if ((prev == '\r' && cur == '\n') || cur == '\n') {
                            crlf++;
                            if (hdr.size() >= 4) {
                                byte[] hb = hdr.toByteArray();
                                int n = hb.length;
                                if (hb[n - 4] == '\r' && hb[n - 3] == '\n' && hb[n - 2] == '\r' && hb[n - 1] == '\n') break;
                            }
                        }
                        prev = cur;
                    }
                    String head = hdr.toString("ISO-8859-1");
                    String firstLine = head.split("\r?\n")[0];
                    int contentLen = 0;
                    for (String hl : head.split("\r?\n")) {
                        if (hl.toLowerCase(java.util.Locale.US).startsWith("content-length:"))
                            contentLen = Integer.parseInt(hl.substring(15).trim());
                    }
                    byte[] reqBody = new byte[contentLen];
                    int off = 0;
                    while (off < contentLen) { int r = in.read(reqBody, off, contentLen - off); if (r < 0) break; off += r; }
                    OutputStream out = sock.getOutputStream();
                    if (firstLine.contains("/health")) {
                        byte[] b = "{\"ok\": true, \"engine\": \"kokoro\", \"model\": \"kokoro-v1.0-int8\", \"sample_rate\": 24000, \"voices\": [\"af_heart\", \"am_michael\", \"bm_george\"]}".getBytes(StandardCharsets.UTF_8);
                        out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                        out.write(b);
                    } else if (firstLine.contains("/tts")) {
                        gotBody[0] = new String(reqBody, StandardCharsets.UTF_8);
                        out.write(("HTTP/1.1 200 OK\r\nContent-Type: audio/wav\r\nContent-Length: " + wav.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.ISO_8859_1));
                        out.write(wav);
                    } else {
                        out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.ISO_8859_1));
                    }
                    out.flush();
                } catch (Exception ignored) { if (!running[0]) break; }
            }
        }, "sv-test-http");
        srv.setDaemon(true);
        srv.start();
        int old = SourceVoice.port;
        try {
            SourceVoice.port = s.getLocalPort();
            SourceVoice.forget();
            assertTrue(SourceVoice.available());
            assertEquals("kokoro", SourceVoice.engine());
            assertEquals(3, SourceVoice.serverVoices().size());
            byte[] got = SourceVoice.synth("Hello Kate.", "af_heart", 1.0f);
            assertArrayEquals(wav, got);
            assertTrue(gotBody[0].contains("\"voice\":\"af_heart\""));
            assertNotNull(VoiceText.parseWav(got));
        } catch (Exception e) {
            throw e;
        } finally { running[0] = false; try { s.close(); } catch (Exception ignored) {} SourceVoice.port = old; SourceVoice.forget(); }
    }
    @Test public void downServerFallsBack() throws Exception {
        int old = SourceVoice.port;
        try {
            SourceVoice.port = 1;   // nothing listens here
            SourceVoice.forget();
            assertFalse(SourceVoice.available());
            try { SourceVoice.synth("hi", null, 1f); fail("should throw"); } catch (Exception expected) {}
        } finally { SourceVoice.port = old; SourceVoice.forget(); }
    }
    @Test public void bundledServerIsLoopbackKokoro() throws Exception {
        String py = src("app/src/main/assets/source_voice.py");
        assertTrue(py.contains("\"127.0.0.1\"") && py.contains("/health") && py.contains("/voices") && py.contains("/tts") && py.contains("8096"));
        assertTrue(py.contains("kokoro-v1.0.int8.onnx") && py.contains("voices-v1.0.bin") && py.contains("DEFAULT_VOICE = \"am_michael\""));
        assertFalse(py.contains("0.0.0.0"));
    }
    @Test public void appWiring() throws Exception {
        String m = src("app/src/main/java/com/unfiltered/chat/MainActivity.java");
        assertTrue(m.contains("if (neuralWanted()) { neuralSpeak(text, onDone); return; }"));
        assertTrue(m.contains("deviceSpeak(remaining, onDone)"));   // automatic phone-voice fallback
        assertTrue(m.contains("sourceVoiceSection(box);"));
        assertTrue(m.contains("VoiceText.clean(rawText)"));
        String n = src("app/src/main/java/com/unfiltered/chat/NeuralVoice.java");
        assertTrue(n.contains("VoiceText.chunksFastStart(cleanText, 80, 320)") && n.contains("MODE_STREAM") && n.contains("smoothPcm(wav, w, 200, 70, 6)"));
        String net = src("app/src/main/res/xml/network_security_config.xml");
        assertTrue(net.contains("127.0.0.1"));
        for (String f : new String[]{"SourceVoice.java", "VoiceText.java", "NeuralVoice.java", "GoldTrim.java", "SourceStyle.java", "StyleTokens.java"})
            assertFalse(f, src("app/src/main/java/com/unfiltered/chat/" + f).toLowerCase().contains("grok"));
    }
}
