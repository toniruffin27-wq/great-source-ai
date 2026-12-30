package com.unfiltered.chat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Text-command protocol for MUI. Tags look like [[ACTION:name]] or [[ACTION:name|k=v|k2=v2]].
 * Hidden from the chat bubble and from spoken text. Confirm rules follow Kate's v1.0.1 allow-list
 * (whole-web search; keys, lock, and password typing behind confirm + the manage-keys toggle).
 */
public final class AiControl {
    private AiControl() {}

    public static final Pattern TAG = Pattern.compile("\\[\\[\\s*ACTION\\s*:\\s*([^|\\]]+)((?:\\|[^\\]]+)*)\\s*\\]\\]", Pattern.CASE_INSENSITIVE);

    public static final class Action {
        public final String name;
        public final Map<String, String> args;
        public final boolean confirm;
        public final String title, body;
        public Action(String name, Map<String, String> args, boolean confirm, String title, String body) {
            this.name = name; this.args = args; this.confirm = confirm; this.title = title; this.body = body;
        }
        public String get(String k) { return args.get(k); }
        public String get(String k, String d) { String v = args.get(k); return v == null || v.isEmpty() ? d : v; }
    }

    public static String strip(String text) {
        if (text == null) return null;
        String s = TAG.matcher(text).replaceAll("");
        return s.replaceAll("\\n{3,}", "\n\n").trim();
    }

    public static List<Action> parse(String text) {
        List<Action> out = new ArrayList<>();
        if (text == null) return out;
        Matcher m = TAG.matcher(text);
        while (m.find()) {
            String name = m.group(1).trim().toLowerCase(Locale.US).replace(' ', '_');
            Map<String, String> args = new LinkedHashMap<>();
            String rest = m.group(2);
            if (rest != null && rest.startsWith("|")) {
                for (String part : rest.substring(1).split("\\|")) {
                    int eq = part.indexOf('=');
                    if (eq > 0) args.put(part.substring(0, eq).trim().toLowerCase(Locale.US), part.substring(eq + 1).trim());
                    else if (!part.trim().isEmpty()) args.put("value", part.trim());
                }
            }
            out.add(describe(name, args));
        }
        return out;
    }

    static Action describe(String name, Map<String, String> a) {
        String v = a.get("value"); if (v == null) v = a.get("on"); if (v == null) v = firstVal(a);
        switch (name) {
            case "delete_chat":
            case "clear_memory":
            case "remove_memory":
            case "remove_model":
                return new Action(name, a, true, "Delete this?", "MUI wants to " + name.replace('_', ' ') + label(a) + ". This cannot be undone.");
            case "share_media":
            case "share_all_media":
            case "share_text":
            case "share_to":
                return new Action(name, a, true, "Share outside the app?", "MUI wants to open the share sheet" + label(a) + ". You still pick the destination.");
            case "export_chat":
            case "backup":
            case "restore":
                return new Action(name, a, true, "Export or restore?", "MUI wants to " + name.replace('_', ' ') + ". This opens the system file picker.");
            case "set_private_mode":
                return new Action(name, a, true, "Change Private mode?", "MUI wants to turn Private mode " + onOff(a) + ".");
            case "set_deny_data":
                return new Action(name, a, isOff(a), "Change privacy flag?", "MUI wants to set “don't store or train on my prompts” to " + onOff(a) + ".");
            case "set_web_images":
            case "set_web_tools":
                return new Action(name, a, isOn(a), "Allow web access?", "MUI wants to turn " + name.replace('_', ' ') + " " + onOff(a) + ".");
            case "switch_model":
                return new Action(name, a, looksPaid(v), "Switch model?", "MUI wants to switch the chat model to " + (v == null ? "(unnamed)" : v) + (looksPaid(v) ? " (this may use paid credits)." : "."));
            case "add_cloud_model":
            case "add_local_model":
                return new Action(name, a, true, "Add a model?", "MUI wants to add " + (v == null ? "a model" : v) + (name.contains("local") ? ". Downloading a GGUF can be large." : "."));
            case "set_system_prompt":
                return new Action(name, a, true, "Change the system prompt?", "New prompt:\n\n" + (v == null ? "(empty)" : v));
            case "lock_now":
            case "unlock_now":
            case "set_lock_timeout":
            case "set_lock_code":
                return new Action(name, a, true, "Change the lock?", lockBody(name, a));
            case "list_keys":
            case "get_key":
            case "get_base_url":
                return new Action(name, a, true, "Reveal a key or URL to MUI?",
                        "MUI wants to look at " + (name.equals("list_keys") ? "which API keys and base URLs are set" : ("the " + keyName(a))) + ". Tap Reveal only if you asked for this. The value is passed only to MUI for this turn, is not auto-sent, and is not written to logcat or the saved chat. MUI must not recite the full value in the visible reply.");
            case "add_memory":
                return new Action(name, a, true, "Remember this?", "MUI wants to save this in memory on this tablet: " + (v == null || v.isEmpty() ? "(empty)" : v));
            case "set_key":
            case "set_base_url":
                return new Action(name, a, true, "Change a key or base URL?",
                        "MUI wants to set " + keyName(a) + " to " + maskSecret(firstVal(a)) + ". This is saved on the tablet. Confirm only if you asked for this.");
            case "set_manage_secrets":
                return new Action(name, a, true, "Change key & password control?", "MUI wants to turn “Let MUI manage keys & passwords” " + onOff(a) + ".");
            case "draft_email":
            case "draft_sms":
            case "dial":
            case "install_apk":
                return new Action(name, a, true, "Leave this app?", "MUI wants to " + name.replace('_', ' ') + label(a) + ". You still confirm in the other app or the system installer.");
            case "offer_image":
            case "offer_video":
                return new Action(name, a, true, "Create media?", "MUI wants to offer a " + (name.contains("video") ? "free animated clip made from pictures on this tablet" : "picture") + label(a) + ". A confirm still appears first.");
            case "tap_text":
            case "type_text":
            case "open_app":
                return new Action(name, a, needsOtherAppConfirm(name, a), "Use another app?", "MUI wants to " + name.replace('_', ' ') + label(a) + ".");
            case "generate_picture":
            case "draw_picture":
                return new Action(name, a, true, "Draw a picture?", "MUI wants to draw a picture with FLUX.1 schnell (native 1024×1024, no upscaling) and save it to Pictures/GreatSourceAI.\n\nPrompt: " + (v == null ? "(none)" : v));
            case "open_library":
                return new Action(name, a, false, "", "");
            case "web_search":
            case "read_page":
            case "find_photos":
            case "image_search":
                return new Action(name, a, false, "", "");
            default:
                return new Action(name, a, false, "", "");
        }
    }

    static boolean needsOtherAppConfirm(String name, Map<String, String> a) {
        String t = (a.get("text") + " " + a.get("value") + " " + firstVal(a)).toLowerCase(Locale.US);
        return name.equals("type_text") || t.matches(".*\\b(send|post|share|install|buy|pay|purchase|delete|remove|order)\\b.*");
    }

    static boolean looksPaid(String model) {
        if (model == null) return false;
        String m = model.toLowerCase(Locale.US);
        return m.contains("/") && !m.contains(":free") && !m.startsWith("local/") && !m.startsWith("auto/");
    }

    static boolean isOn(Map<String, String> a) {
        String v = a.get("value"); if (v == null) v = a.get("on"); if (v == null) v = firstVal(a);
        return v != null && (v.equalsIgnoreCase("on") || v.equalsIgnoreCase("true") || v.equals("1") || v.equalsIgnoreCase("yes"));
    }
    static boolean isOff(Map<String, String> a) {
        String v = a.get("value"); if (v == null) v = a.get("on"); if (v == null) v = firstVal(a);
        return v != null && (v.equalsIgnoreCase("off") || v.equalsIgnoreCase("false") || v.equals("0") || v.equalsIgnoreCase("no"));
    }
    static String onOff(Map<String, String> a) { return isOff(a) ? "off" : (isOn(a) ? "on" : String.valueOf(firstVal(a))); }
    static String firstVal(Map<String, String> a) {
        if (a.containsKey("value")) return a.get("value");
        for (String v : a.values()) return v;
        return "";
    }
    static String label(Map<String, String> a) {
        if (a.isEmpty()) return "";
        String v = firstVal(a);
        return (v == null || v.isEmpty()) ? "" : " (" + v + ")";
    }

    public static String catalog() {
        return "Allowed [[ACTION:]] names (use only these): "
            + "set_private_mode, set_barge_in, set_followups, set_twinkle, set_auto_read, set_mic_mode, set_pause, set_mute_beep, set_local_think, set_web_images, set_deny_data, set_web_tools, set_bg_anim, set_theme, set_text_size, set_accent, "
            + "list_models, switch_model, add_cloud_model, add_local_model, remove_model, "
            + "list_memory, add_memory, remove_memory, clear_memory, "
            + "new_chat, open_chat, search_chats, rename_chat, pin_chat, close_tab, delete_chat, export_chat, backup, restore, "
            + "save_media, save_all_media, share_media, share_all_media, share_text, offer_image, offer_video, "
            + "start_talk, stop_talk, open_dialogue, close_dialogue, stop_speaking, read_aloud, "
            + "read_system_prompt, set_system_prompt, "
            + "open_settings, open_memory, open_history, open_usage, open_about, open_privacy, open_voice, "
            + "lock_now, unlock_now, set_lock_timeout, set_lock_code, "
            + "list_keys, get_key, set_key, get_base_url, set_base_url, set_manage_secrets, "
            + "generate_picture, draw_picture, open_library, web_search, read_page, find_photos (real photos from the internet, safe search on; value = what to find), send_to_sev (value = text for Sevz), "
            + "open_app, draft_email, draft_sms, dial, share_to, install_apk, read_screen, tap_text, type_text. "
            + "Do not invent actions. web_search covers the whole web (DuckDuckGo, then Brave/Bing/Mojeek, plus Wikipedia), not Wikipedia only. "
            + "Keys, base URLs, lock code changes, and unlock require the “Let MUI manage keys & passwords” switch (default on). Reading keys or base URLs always asks for a Reveal confirmation first and is never auto-sent; changing them also asks. "
            + "Never put a full API key, password, or lock code in the visible reply.";
    }

    static String lockBody(String name, Map<String, String> a) {
        if ("unlock_now".equals(name)) return "MUI wants to unlock the app, the same as entering the lock code. Confirm only if you asked for this.";
        if ("lock_now".equals(name)) return "MUI wants to lock the app now.";
        if ("set_lock_code".equals(name)) {
            String v = firstVal(a);
            if (v == null || v.isEmpty()) return "MUI wants to change the lock code, but no new code was given.";
            return "MUI wants to change the lock code to: " + v + "\n\nThis replaces the current code (default 0110 unless you already changed it). The app stores only a hash, not the code in logs.";
        }
        return "MUI wants to " + name.replace('_', ' ') + label(a) + ".";
    }

    public static boolean isKeyReadAction(String name) {
        return "list_keys".equals(name) || "get_key".equals(name) || "get_base_url".equals(name);
    }

    static String keyName(Map<String, String> a) {
        String n = a.get("name"); if (n == null || n.isEmpty()) n = a.get("key"); if (n == null || n.isEmpty()) n = "apiKey";
        return n;
    }

    /** For confirm dialogs and on-screen text. Never log the unmasked value. */
    public static String maskSecret(String s) {
        if (s == null || s.isEmpty()) return "(empty)";
        if (s.length() <= 4) return "(" + s.length() + " characters, hidden)";
        return "…" + s.substring(s.length() - 4) + " (" + s.length() + " characters)";
    }
}
