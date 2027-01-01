package com.unfiltered.chat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.io.File;
import java.util.List;

public class ClipStoryboardTest {
    @Test
    public void storyboardHasThreeScenesAndNarrationLines() {
        List<String> scenes = ClipStoryboard.scenePrompts("a fox in snow");
        assertEquals(ClipMaker.PICTURES, scenes.size());
        assertEquals("a fox in snow", scenes.get(0));
        assertTrue(scenes.get(1).startsWith("a fox in snow"));
        assertTrue(scenes.get(1).contains("shot") || scenes.get(1).contains("moment"));
        List<String> lines = ClipStoryboard.narrationLines("a fox in snow");
        assertEquals(ClipMaker.PICTURES, lines.size());
        assertEquals("Scene 1. A fox in snow.", lines.get(0));
        assertTrue(lines.get(2).startsWith("Scene 3."));
    }

    @Test
    public void emptyIdeaStillGivesUsableScenesAndNarration() {
        assertEquals(ClipMaker.PICTURES, ClipStoryboard.scenePrompts("  ").size());
        assertEquals(ClipMaker.PICTURES, ClipStoryboard.narrationLines(null).size());
        assertTrue(ClipStoryboard.narrationLines("").get(0).contains("local slideshow video"));
        assertTrue(ClipStoryboard.LABEL.contains("Local slideshow video"));
    }

    @Test
    public void wavReaderReturnsMonoPcmAndResamples() throws Exception {
        byte[] wav = wav(22050, 2, new short[]{0, 1000, 2000, 3000, 4000, 5000});
        File f = File.createTempFile("clip", ".wav");
        try {
            Files.write(f.toPath(), wav);
            ClipNarrator.Pcm pcm = ClipNarrator.readWav(f);
            assertNotNull(pcm);
            assertEquals(22050, pcm.sampleRate);
            assertEquals(3 * 2, pcm.data.length);
            short first = (short) ((pcm.data[0] & 0xFF) | (pcm.data[1] << 8));
            assertEquals(500, first);   // average of left 0 and right 1000
            ClipNarrator.Pcm resampled = ClipNarrator.resample(pcm, 16000);
            assertEquals(16000, resampled.sampleRate);
            assertTrue(resampled.data.length >= 2);
        } finally {
            f.delete();
        }
    }

    private static byte[] wav(int rate, int channels, short[] samples) {
        ByteBuffer body = ByteBuffer.allocate(44 + samples.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        body.put("RIFF".getBytes(StandardCharsets.US_ASCII));
        body.putInt(36 + samples.length * 2);
        body.put("WAVEfmt ".getBytes(StandardCharsets.US_ASCII));
        body.putInt(16);
        body.putShort((short) 1);
        body.putShort((short) channels);
        body.putInt(rate);
        body.putInt(rate * channels * 2);
        body.putShort((short) (channels * 2));
        body.putShort((short) 16);
        body.put("data".getBytes(StandardCharsets.US_ASCII));
        body.putInt(samples.length * 2);
        for (short s : samples) body.putShort(s);
        return body.array();
    }
}
