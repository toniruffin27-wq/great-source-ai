package com.unfiltered.chat;

import java.util.ArrayList;
import java.util.List;

/**
 * v1.1.0 local slideshow video storyboard. One idea becomes three scenes with shot cues and
 * optional narration lines. No paid video API is used.
 */
final class ClipStoryboard {
    private ClipStoryboard() {}

    static final String LABEL = "Local slideshow video";
    static final int SCENES = ClipMaker.PICTURES;
    private static final String[] SHOT_CUES = {
            ", establishing wide shot",
            ", action moment",
            ", close-up detail"
    };

    /** Picture prompts for the scenes. The first scene is the plan's idea unchanged. */
    static List<String> scenePrompts(String idea) {
        String base = idea == null ? "" : idea.trim();
        List<String> out = new ArrayList<>();
        for (int i = 0; i < SCENES; i++) {
            out.add(i == 0 || base.isEmpty() ? base : base + SHOT_CUES[i % SHOT_CUES.length]);
        }
        return out;
    }

    /** Narration lines for the tablet TTS voice, one per scene. */
    static List<String> narrationLines(String idea) {
        String base = idea == null ? "" : idea.trim();
        if (base.isEmpty()) base = "a short local slideshow video";
        List<String> out = new ArrayList<>();
        for (int i = 0; i < SCENES; i++) {
            out.add("Scene " + (i + 1) + ". " + sentence(base) + ".");
        }
        return out;
    }

    private static String sentence(String s) {
        String t = s.trim();
        if (t.isEmpty()) return t;
        char first = Character.toUpperCase(t.charAt(0));
        return first + t.substring(1);
    }
}
