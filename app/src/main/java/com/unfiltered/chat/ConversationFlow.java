package com.unfiltered.chat;

import java.util.regex.Pattern;

/**
 * v1.0.21: natural conversation. The prompt block is added after the persona on every request (typed, Talk, Open
 * Dialogue, cloud and on-device). The recent multi-turn history, saved Memory facts and long-term memory are already
 * sent with every request (MainActivity.apiMessages); this block tells the model to use them as one continuous thread.
 * cleanOpener() removes scripted help-desk openers from a finished reply without touching the rest.
 * Pure Java, unit-tested.
 */
final class ConversationFlow {
    private ConversationFlow() {}

    static final String PROMPT =
            "HOW TO TALK (always on):\n"
            + "- Speak like a sharp, warm human partner in a real-time back-and-forth. Use natural contractions and plain spoken sentences.\n"
            + "- Never use scripted, help-desk or robotic openers or filler such as \"As an AI...\", \"As an AI language model\", \"Certainly!\", "
            + "\"Of course!\", \"Great question!\", \"Sure thing!\", \"I'd be happy to help\", or \"Here is a breakdown:\". Just start with the answer.\n"
            + "- When Kate is just talking, answer conversationally in sentences. Don't dump walls of bullets, numbered lists or headings unless she asks for a list, steps or a breakdown.\n"
            + "- Match her pace and length: short and casual when she is brief, fuller when she wants depth.\n"
            + "CONTINUITY:\n"
            + "- Treat the whole conversation as one continuous thread. Use the earlier turns in this chat, the saved memory facts and long-term memory "
            + "to carry context forward: remember names, decisions, preferences and what was already said or done, and don't ask again for things she already told you.\n"
            + "- When Kate corrects you, apply the correction right away and keep it for the rest of the conversation; don't repeat the earlier mistake.\n"
            + "- Refer back naturally (\"like you said earlier\") only when it helps; never restart as if each message were an isolated question.\n"
            + "THINK MODE (always on, nothing to turn on):\n"
            + "- For novel, tricky or multi-part questions, think it through carefully step by step first, then answer clearly and directly with the result.\n"
            + "- Answer every part of a multi-part question. Don't over-hedge, don't pad with disclaimers, and don't repeat Kate's question back to her.\n"
            + "- Simple chat stays simple and quick; deep reasoning shows in a better answer, not in narrating the steps, unless she asks how you got there.\n"
            + "- Keep every owner rule, safety rule and honesty rule exactly as given.";

    private static final Pattern OPENER = Pattern.compile(
            "^\\s*(?:[*_]{0,2}(?:certainly|of course|sure thing|great question|good question)[*_]{0,2}\\s*[!,.]\\s*[*_]{0,2}\\s*"
            + "|[*_]{0,2}as an ai(?: language model)?[^.!?\\n]*[.!?][*_]{0,2}\\s*"
            + "|[*_]{0,2}i(?:'|’)d be happy to help[^.!?\\n]*[.!?][*_]{0,2}\\s*"
            + "|[*_]{0,2}here(?:'|’)s (?:a|the) breakdown\\s*[:.][*_]{0,2}\\s*"
            + "|[*_]{0,2}here is (?:a|the) breakdown\\s*[:.][*_]{0,2}\\s*)+",
            Pattern.CASE_INSENSITIVE);

    /** Removes leading scripted openers. Never returns empty when the input had content. */
    static String cleanOpener(String reply) {
        if (reply == null) return null;
        String t = reply;
        String follow = "";
        int fm = t.indexOf("<<<FOLLOWUPS>>>");
        if (fm >= 0) { follow = t.substring(fm); t = t.substring(0, fm); }
        String lead = "";
        java.util.regex.Matcher think = Pattern.compile("^\\s*<think>[\\s\\S]*?</think>\\s*").matcher(t);
        if (think.find()) { lead = think.group(); t = t.substring(think.end()); }
        String stripped = OPENER.matcher(t).replaceFirst("");
        if (stripped.trim().isEmpty()) stripped = t;
        else if (!stripped.equals(t) && Character.isLowerCase(stripped.charAt(0)) && stripped.length() > 1)
            stripped = Character.toUpperCase(stripped.charAt(0)) + stripped.substring(1);
        String out = lead + stripped.trim() + (follow.isEmpty() ? "" : (stripped.trim().isEmpty() ? "" : "\n\n") + follow);
        return out.trim().isEmpty() ? reply : out;
    }
}
