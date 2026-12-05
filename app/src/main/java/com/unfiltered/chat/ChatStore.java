package com.unfiltered.chat;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/** Persists chats as JSON files under filesDir/chats; media (images, videos, attachments) under filesDir/media. */
public class ChatStore {
    public static class Message {
        public String role;          // user | assistant | image | video | system
        public String text = "";     // raw text (assistant raw markdown), or prompt for image/video
        public String model;         // model that produced an assistant reply
        public String media;         // file name in media dir for image/video
        public String attach;        // file name in media dir for a user photo attachment
        public long time = System.currentTimeMillis();
        public JSONObject extra = new JSONObject(); // e.g. Wikimedia results per [[image:]] tag

        public Message(String role, String text) { this.role = role; this.text = text; }

        JSONObject toJson() throws Exception {
            JSONObject j = new JSONObject().put("role", role).put("text", text).put("time", time).put("extra", extra);
            if (model != null) j.put("model", model);
            if (media != null) j.put("media", media);
            if (attach != null) j.put("attach", attach);
            return j;
        }

        static Message fromJson(JSONObject j) {
            Message m = new Message(j.optString("role", "user"), j.optString("text", ""));
            m.model = j.has("model") ? j.optString("model") : null;
            m.media = j.has("media") ? j.optString("media") : null;
            m.attach = j.has("attach") ? j.optString("attach") : null;
            m.time = j.optLong("time", System.currentTimeMillis());
            JSONObject e = j.optJSONObject("extra");
            if (e != null) m.extra = e;
            return m;
        }
    }

    public static class Chat {
        public String id;
        public String title = "New chat";
        public boolean pinned;
        public boolean customTitle;
        public long created = System.currentTimeMillis(), updated = System.currentTimeMillis();
        public String draft = "";
        public String accent = Accent.DEFAULT;
        public final List<Message> messages = new ArrayList<>();

        JSONObject toJson() throws Exception {
            JSONArray arr = new JSONArray();
            for (Message m : messages) arr.put(m.toJson());
            JSONObject o = new JSONObject().put("id", id).put("title", title).put("pinned", pinned).put("customTitle", customTitle)
                    .put("created", created).put("updated", updated).put("draft", draft).put("messages", arr);
            if (accent != null && !accent.isEmpty()) o.put("accent", accent);
            return o;
        }

        static Chat fromJson(JSONObject j) {
            Chat c = new Chat();
            c.id = j.optString("id");
            c.title = j.optString("title", "New chat");
            c.pinned = j.optBoolean("pinned");
            c.customTitle = j.optBoolean("customTitle");
            c.created = j.optLong("created");
            c.updated = j.optLong("updated");
            c.draft = j.optString("draft", "");
            c.accent = j.optString("accent", Accent.DEFAULT); if (c.accent.isEmpty()) c.accent = Accent.DEFAULT;
            JSONArray arr = j.optJSONArray("messages");
            if (arr != null) for (int i = 0; i < arr.length(); i++) {
                JSONObject m = arr.optJSONObject(i);
                if (m != null) c.messages.add(Message.fromJson(m));
            }
            return c;
        }

        /** All searchable text. */
        public String haystack() {
            StringBuilder sb = new StringBuilder(title).append('\n');
            for (Message m : messages) sb.append(m.text).append('\n');
            return sb.toString().toLowerCase();
        }
    }

    private final File dir, media;

    public ChatStore(Context ctx) {
        dir = new File(ctx.getFilesDir(), "chats");
        media = new File(ctx.getFilesDir(), "media");
        dir.mkdirs();
        media.mkdirs();
    }

    public File mediaDir() { return media; }
    public File mediaFile(String name) { return name == null ? null : new File(media, name); }

    public Chat create() {
        Chat c = new Chat();
        c.id = "c" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6);
        save(c);
        return c;
    }

    /** v4.8: tab-bar info without re-parsing a chat file that hasn't changed. */
    public static final class Meta { public final String title; public final boolean pinned; final long mtime, len; Meta(String t, boolean p, long m, long l) { title = t; pinned = p; mtime = m; len = l; } }
    private final java.util.HashMap<String, Meta> metaCache = new java.util.HashMap<>();

    public synchronized Meta meta(String id) {
        if (id == null) return null;
        File f = new File(dir, id + ".json");
        if (!f.isFile()) { metaCache.remove(id); return null; }
        Meta m = metaCache.get(id);
        if (m != null && m.mtime == f.lastModified() && m.len == f.length()) return m;
        String title = null; boolean pinned = false;
        try (FileInputStream in = new FileInputStream(f)) {   // header only: id/title/pinned are written before "messages"
            byte[] buf = new byte[8192]; int n = in.read(buf);
            String head = n > 0 ? new String(buf, 0, n, "UTF-8") : "";
            int k = head.indexOf(",\"messages\":");
            if (k > 0) { JSONObject h = new JSONObject(head.substring(0, k) + "}"); title = h.optString("title", "New chat"); pinned = h.optBoolean("pinned"); }
        } catch (Exception ignored) {}
        if (title == null) { Chat c = load(id); if (c == null) return null; title = c.title; pinned = c.pinned; }
        m = new Meta(title, pinned, f.lastModified(), f.length());
        metaCache.put(id, m);
        return m;
    }

    public boolean exists(String id) { return id != null && new File(dir, id + ".json").isFile(); }

    public Chat load(String id) {
        if (id == null) return null;
        File f = new File(dir, id + ".json");
        if (!f.exists()) return null;
        try { return Chat.fromJson(new JSONObject(new String(read(f), "UTF-8"))); } catch (Exception e) { return null; }
    }

    public synchronized void save(Chat c) {
        try {
            File tmp = new File(dir, c.id + ".json.tmp");
            try (FileOutputStream fo = new FileOutputStream(tmp)) { fo.write(c.toJson().toString().getBytes("UTF-8")); }
            File dst = new File(dir, c.id + ".json");
            if (!tmp.renameTo(dst)) { dst.delete(); tmp.renameTo(dst); }
        } catch (Exception ignored) {}
    }

    public void delete(Chat c) {
        for (Message m : c.messages) {
            if (m.media != null) new File(media, m.media).delete();
            if (m.attach != null) new File(media, m.attach).delete();
        }
        new File(dir, c.id + ".json").delete();
    }

    /** All chats, pinned first, then most recently updated. */
    public List<Chat> all() {
        List<Chat> out = new ArrayList<>();
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) {
            if (!f.getName().endsWith(".json")) continue;
            try { out.add(Chat.fromJson(new JSONObject(new String(read(f), "UTF-8")))); } catch (Exception ignored) {}
        }
        Collections.sort(out, (a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            return Long.compare(b.updated, a.updated);
        });
        return out;
    }

    public String newMediaName(String ext) { return "m" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6) + ext; }

    public static byte[] read(File f) throws Exception {
        try (FileInputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[65536]; int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            return bo.toByteArray();
        }
    }

    public static void write(File f, byte[] data) throws Exception {
        try (FileOutputStream fo = new FileOutputStream(f)) { fo.write(data); }
    }
}
