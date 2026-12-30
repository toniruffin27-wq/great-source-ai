package com.unfiltered.chat;

import java.util.ArrayList;
import java.util.List;

/**
 * v1.0.21: every Settings item in Great Source AI. Each item opens its own dedicated, interactive sub-page
 * (full-screen page with a Back button) from the Settings hub. Pure Java so plain JUnit tests can check it.
 */
final class SettingsCatalog {
    private SettingsCatalog() {}

    static final class Item {
        final String id, section, title, keywords;
        Item(String id, String section, String title, String keywords) { this.id = id; this.section = section; this.title = title; this.keywords = keywords; }
    }

    static final String CONNECTION = "Connection";
    static final String MODELS = "Models";
    static final String STYLE = "Replies & style";
    static final String CONTROLS = "MUI controls & web";
    static final String SEV = "Sev's brain";
    static final String MEMORY = "Memory & privacy";
    static final String VOICES = "Voices";
    static final String MIC = "Microphone";
    static final String LOOK = "Appearance";
    static final String SECURITY = "Security";
    static final String IMAGES = "Pictures";
    static final String DATA = "Your data";

    static final Item[] ALL = {
        new Item("connection_status", CONNECTION, "Source Cloud connection", "bridge connected status cloud"),
        new Item("api_key", CONNECTION, "API key (optional override)", "openrouter key password"),
        new Item("oneai_key", CONNECTION, "One AI API Key (optional)", "oneai key"),
        new Item("base_url", CONNECTION, "Base URL", "endpoint openrouter url"),
        new Item("credits", CONNECTION, "Add OpenRouter credit", "pay buy credit 10"),
        new Item("chat_model", MODELS, "Chat model", "gpt claude gemini frontier choose model brain"),
        new Item("pictures_model", MODELS, "Pictures model", "image model"),
        new Item("add_model", MODELS, "Add a model", "custom openrouter gguf hugging face"),
        new Item("delete_model", MODELS, "Delete or hide a model", "remove restore hidden"),
        new Item("local_think", MODELS, "On-device model thinking", "think step by step thoughts local"),
        new Item("response_style", STYLE, "Response style & custom instructions", "system prompt tone length"),
        new Item("followups", STYLE, "Follow-up suggestions", "chips questions"),
        new Item("auto_read", STYLE, "Read every reply aloud", "auto read speak"),
        new Item("mui_control", CONTROLS, "Let MUI control this app", "actions tags"),
        new Item("mui_secrets", CONTROLS, "Let MUI manage keys & passwords", "secrets"),
        new Item("web_tools", CONTROLS, "Web tools", "search pages internet"),
        new Item("accessibility", CONTROLS, "Other apps (Accessibility)", "android accessibility"),
        new Item("sev_fallback", SEV, "Sev's brain when the online limit runs out", "termux offline fallback"),
        new Item("sev_always", SEV, "Always use Sev's brain", "termux local"),
        new Item("memory", MEMORY, "Memory", "remembered facts"),
        new Item("ltm", MEMORY, "Long-term memory", "years recall sevz"),
        new Item("privacy", MEMORY, "Privacy & Private mode", "data collection web images"),
        new Item("audit", MEMORY, "Deletion audit log", "deleted"),
        new Item("voices", VOICES, "Studio Cloud Voices", "eve ara rex sal leo una preview test"),
        new Item("mic_mode", MIC, "Mic mode", "continuous tap to talk"),
        new Item("pause", MIC, "Pause before answering", "seconds silence"),
        new Item("barge_in", MIC, "Barge-in (Open Dialogue)", "interrupt stop talking"),
        new Item("mute_beep", MIC, "Mic restart beep", "hide sound"),
        new Item("theme", LOOK, "Day / Night", "theme light dark appearance"),
        new Item("text_size", LOOK, "Text size", "font large small"),
        new Item("chat_color", LOOK, "This chat's color", "accent bubbles"),
        new Item("bg_anim", LOOK, "Moving background", "animation sky sun moon"),
        new Item("lock", SECURITY, "Lock when I leave the app", "pin timeout 0110"),
        new Item("lock_now", SECURITY, "Lock now", "pin"),
        new Item("image_base_url", IMAGES, "Image base URL", "pictures endpoint"),
        new Item("image_api_key", IMAGES, "Image API key", "pictures key"),
        new Item("flux", IMAGES, "FLUX pictures (Cloudflare)", "account id token schnell"),
        new Item("export", DATA, "Export this chat", "txt md"),
        new Item("backup", DATA, "Back up chats & settings", "save file"),
        new Item("restore", DATA, "Restore from a backup", "load file"),
        new Item("usage", DATA, "Usage", "tokens cost"),
        new Item("github", DATA, "GitHub issue reporting", "github pat token ecosystem issues source hub outbox"),
        new Item("boot", DATA, "Background runner after reboot", "boot notification"),
        new Item("about", DATA, "About Great Source AI", "version"),
        new Item("all_in_one", DATA, "All settings on one page", "classic full settings list save"),
    };

    static List<String> sections() {
        List<String> s = new ArrayList<>();
        for (Item i : ALL) if (!s.contains(i.section)) s.add(i.section);
        return s;
    }

    static Item find(String id) {
        for (Item i : ALL) if (i.id.equals(id)) return i;
        return null;
    }

    /** Case-insensitive match on title, section, keywords and id; empty query matches everything. */
    static boolean matches(Item i, String q) {
        if (q == null || q.trim().isEmpty()) return true;
        String t = q.trim().toLowerCase(java.util.Locale.US);
        String hay = (i.title + " " + i.section + " " + i.keywords + " " + i.id.replace('_', ' ')).toLowerCase(java.util.Locale.US);
        for (String w : t.split("\\s+")) if (!hay.contains(w)) return false;
        return true;
    }
}
