package com.unfiltered.chat;

import static org.junit.Assert.*;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.util.List;

public class ImageSearchTest {
    private static JSONObject r(String title, String thumb, boolean mature, String tag) throws Exception {
        JSONObject o = new JSONObject().put("title", title).put("thumbnail", thumb).put("mature", mature)
                .put("license", "by").put("license_version", "2.0").put("creator", "Jo").put("source", "flickr")
                .put("foreign_landing_url", "https://example.org/p");
        if (tag != null) o.put("tags", new JSONArray().put(new JSONObject().put("name", tag)));
        return o;
    }

    @Test public void safeSearchAlwaysInUrl() throws Exception {
        String u = ImageSearch.url("red fox");
        assertTrue(u.startsWith("https://api.openverse.org/v1/images/?q=red+fox"));
        assertTrue(u.contains("mature=false"));
    }
    @Test public void filtersMatureAdultAndHttp() throws Exception {
        JSONArray a = new JSONArray()
                .put(r("Red Fox", "https://api.openverse.org/v1/images/1/thumb/", false, "animal"))
                .put(r("Flagged", "https://api.openverse.org/v1/images/2/thumb/", true, null))
                .put(r("Beach nude", "https://api.openverse.org/v1/images/3/thumb/", false, null))
                .put(r("Tagged", "https://api.openverse.org/v1/images/4/thumb/", false, "nsfw"))
                .put(r("Plain http", "http://x.org/a.jpg", false, null));
        List<ImageSearch.Hit> hits = ImageSearch.parse(new JSONObject().put("results", a), 6);
        assertEquals(1, hits.size());
        assertEquals("Red Fox", hits.get(0).title);
        assertEquals("CC BY 2.0", hits.get(0).license);
        String md = ImageSearch.markdown("red fox", hits);
        assertTrue(md.contains("![Red Fox](https://api.openverse.org/v1/images/1/thumb/)"));
        assertEquals(1, Reply.parse(md, true).stream().filter(s -> s.type.equals(Reply.T_IMG)).count());
    }
    @Test(expected = Exception.class) public void adultQueryRefusedBeforeNetwork() throws Exception {
        ImageSearch.search("naked people");
    }
    @Test public void freePictureUrlIsSafe() throws Exception {
        String u = FreePictures.url("a portrait of a woman", 42);
        assertTrue(u.startsWith("https://image.pollinations.ai/prompt/a%20portrait%20of%20a%20woman?"));
        assertTrue(u.contains("safe=true"));
        assertTrue(u.contains("width=1024") && u.contains("height=1024"));
    }
}
