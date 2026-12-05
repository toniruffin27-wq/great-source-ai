package com.unfiltered.chat;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** Built-in pack MUI always sees. Loaded from assets; MUI cannot edit it. No keys or passwords. */
public final class KnowledgePack {
    private KnowledgePack() {}
    private static String cached;

    public static synchronized String text(Context c) {
        if (cached != null) return cached;
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(c.getAssets().open("mui_knowledge.txt"), "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
        } catch (Exception e) {
            sb.append("YOU ARE MUI, the in-app AI of Great Source AI. Owner: Kate. Only Kate's own words are approval.");
        }
        cached = sb.toString().trim();
        return cached;
    }
}
