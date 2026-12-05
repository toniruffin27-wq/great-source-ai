package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class VisionTest {
    private static JSONObject model(String id, String in, String out) throws Exception {
        return new JSONObject().put("id", id).put("architecture", new JSONObject()
                .put("input_modalities", new JSONArray(in.split(","))).put("output_modalities", new JSONArray(out.split(","))));
    }

    @Test public void fitScalesLongestSideAndNeverUpscales() {
        assertArrayEquals(new int[]{1568, 784}, Vision.fit(3136, 1568, 1568));
        assertArrayEquals(new int[]{784, 1568}, Vision.fit(1568, 3136, 1568));
        assertArrayEquals(new int[]{800, 600}, Vision.fit(800, 600, 1568));
        assertArrayEquals(new int[]{1568, 1568}, Vision.fit(1568, 1568, 1568));
        assertEquals(1568, Vision.MAX_SIDE);
    }

    @Test public void onlyFreeModelsThatTakeImagesAreKept() throws Exception {
        JSONArray data = new JSONArray()
                .put(model("google/gemma-4-31b-it:free", "text,image", "text"))
                .put(model("meta/llama:free", "text", "text"))
                .put(model("vendor/paid-vision", "text,image", "text"))
                .put(model("vendor/imagegen:free", "text,image", "image"))
                .put(model("qwen/vl:free", "image,text", "text"));
        List<String> ids = Vision.ids(Vision.filterFreeVision(data));
        assertEquals(Arrays.asList("google/gemma-4-31b-it:free", "qwen/vl:free"), ids);
    }

    @Test public void resolveKeepsAFreeVisionChoiceElseSwitches() {
        List<String> live = Arrays.asList("a/vision:free", "b/vision:free");
        assertEquals("b/vision:free", Vision.resolve("b/vision:free", live));
        assertEquals("a/vision:free", Vision.resolve("meta/text-only:free", live));
        assertEquals("a/vision:free", Vision.resolve(null, live));
        assertNull(Vision.resolve("anything", null));
        assertNull(Vision.resolve("anything", Arrays.<String>asList()));
    }

    private static JSONArray withPicture() throws Exception {
        JSONArray parts = new JSONArray()
                .put(new JSONObject().put("type", "text").put("text", Vision.DIAGNOSE_PROMPT))
                .put(new JSONObject().put("type", "image_url").put("image_url", new JSONObject().put("url", "data:image/jpeg;base64,AAAA")));
        return new JSONArray()
                .put(new JSONObject().put("role", "system").put("content", "rules"))
                .put(new JSONObject().put("role", "user").put("content", "earlier"))
                .put(new JSONObject().put("role", "user").put("content", parts));
    }

    @Test public void pictureIsAnImageUrlPartForVisionModels() throws Exception {
        JSONArray m = withPicture();
        assertTrue(Vision.anyImage(m));
        assertEquals(2, Vision.lastImageMessage(m));
        JSONArray parts = m.getJSONObject(2).getJSONArray("content");
        assertEquals("image_url", parts.getJSONObject(1).getString("type"));
        assertTrue(parts.getJSONObject(1).getJSONObject("image_url").getString("url").startsWith("data:image/jpeg;base64,"));
    }

    @Test public void withOcrRemovesEveryImagePartAndAddsTextWithNote() throws Exception {
        JSONArray t = Vision.withOcr(withPicture(), "Error 0x80070005\nAccess denied");
        assertFalse(Vision.anyImage(t));
        for (int i = 0; i < t.length(); i++) assertTrue("content must be a plain string", t.getJSONObject(i).get("content") instanceof String);
        String last = t.getJSONObject(2).getString("content");
        assertTrue(last.startsWith(Vision.DIAGNOSE_PROMPT));
        assertTrue(last.contains(Vision.OCR_HEADER));
        assertTrue(last.contains("Access denied"));
        assertFalse(t.toString().contains("image_url"));
        assertFalse(t.toString().contains("base64"));
    }

    @Test public void withOcrWithoutTextSaysSo() throws Exception {
        String last = Vision.withOcr(withPicture(), "   ").getJSONObject(2).getString("content");
        assertTrue(last.contains(Vision.NO_TEXT_NOTE));
        assertFalse(last.contains(Vision.OCR_HEADER));
    }

    @Test public void olderPicturesBecomeANote() throws Exception {
        JSONArray m = withPicture();
        m.put(new JSONObject().put("role", "assistant").put("content", "ok"));
        JSONArray older = new JSONArray()
                .put(new JSONObject().put("role", "system").put("content", "rules"))
                .put(m.getJSONObject(2))
                .put(m.getJSONObject(3))
                .put(new JSONObject().put("role", "user").put("content", new JSONArray()
                        .put(new JSONObject().put("type", "text").put("text", "again"))
                        .put(new JSONObject().put("type", "image_url").put("image_url", new JSONObject().put("url", "data:image/jpeg;base64,BBBB")))));
        JSONArray t = Vision.withOcr(older, "second text");
        assertTrue(t.getJSONObject(1).getString("content").contains("attached earlier"));
        assertTrue(t.getJSONObject(3).getString("content").contains("second text"));
    }

    @Test public void longRecognizedTextIsCut() throws Exception {
        StringBuilder b = new StringBuilder(); for (int i = 0; i < 9000; i++) b.append('a');
        assertTrue(Vision.ocrBlock(b.toString()).length() < Vision.OCR_MAX_CHARS + 200);
    }

    @Test public void diagnosePromptIsExact() {
        assertEquals("Look at this screenshot, say plainly what the problem is and the exact fix.", Vision.DIAGNOSE_PROMPT);
    }

    @Test public void switchNoteNamesTheModel() {
        assertEquals("Reading the picture with free vision model gemma-4-31b-it", Vision.switchNote("google/gemma-4-31b-it:free"));
    }
}
