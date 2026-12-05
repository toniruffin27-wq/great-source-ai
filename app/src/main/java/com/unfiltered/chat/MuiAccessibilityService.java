package com.unfiltered.chat;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.ArrayList;
import java.util.List;

/**
 * Optional "other apps" control. Kate must turn this on in Android Settings → Accessibility.
 * May type into password or PIN fields when Kate asked MUI to, after a confirm tap in the app.
 * Card fields also require a confirm tap. Sending / posting / deleting still needs her confirm.
 * Screen reads still hide the contents of password fields.
 */
public class MuiAccessibilityService extends AccessibilityService {
    private static MuiAccessibilityService inst;

    public static boolean available() { return inst != null; }

    @Override protected void onServiceConnected() { super.onServiceConnected(); inst = this; }
    @Override public void onDestroy() { if (inst == this) inst = null; super.onDestroy(); }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {}
    @Override public void onInterrupt() {}

    public static String readScreen() {
        MuiAccessibilityService s = inst;
        if (s == null) return "Accessibility is off. Turn on Great Source AI in Android Settings → Accessibility.";
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return "Nothing is on screen that I can read.";
        StringBuilder sb = new StringBuilder();
        walk(root, sb, 0);
        root.recycle();
        String t = sb.toString().trim();
        return t.isEmpty() ? "No visible text on this screen." : (t.length() > 4000 ? t.substring(0, 4000) + "…" : t);
    }

    public static String tapText(String want) {
        MuiAccessibilityService s = inst;
        if (s == null) return "Accessibility is off.";
        if (want == null || want.trim().isEmpty()) return "Nothing to tap.";
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return "No screen to tap.";
        AccessibilityNodeInfo n = find(root, want.trim(), true);
        String r;
        if (n == null) r = "I couldn't find \"" + want + "\" on this screen.";
        else {
            boolean ok = n.performAction(AccessibilityNodeInfo.ACTION_CLICK) || clickParent(n);
            if (ok && isSecret(n)) r = "Tapped a password, PIN, or card field (to focus it).";
            else r = ok ? "Tapped \"" + want + "\"." : "Found it, but the tap didn't go through.";
            n.recycle();
        }
        root.recycle();
        return r;
    }

    public static String typeText(String text) {
        MuiAccessibilityService s = inst;
        if (s == null) return "Accessibility is off.";
        if (text == null) return "Nothing to type.";
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return "No screen to type into.";
        AccessibilityNodeInfo focus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focus == null) focus = firstEditable(root);
        String r;
        if (focus == null) r = "No text field is focused.";
        else {
            // Password-field typing via accessibility is allowed after Kate's confirm tap in the app.
            android.os.Bundle b = new android.os.Bundle();
            b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text);
            boolean ok = focus.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b);
            boolean secret = isSecret(focus);
            if (ok && secret) r = "Typed into the password, PIN, or card field after confirm.";
            else if (ok) r = "Typed the text into the focused field.";
            else r = "Couldn't type into that field.";
            focus.recycle();
        }
        root.recycle();
        return r;
    }

    static boolean isSecret(AccessibilityNodeInfo n) {
        if (n == null) return false;
        if (n.isPassword()) return true;
        String desc = ("" + n.getContentDescription() + " " + n.getText() + " " + n.getViewIdResourceName()).toLowerCase();
        if (desc.contains("password") || desc.contains("passcode") || desc.contains("pin") || desc.contains("cvv") || desc.contains("card number") || desc.contains("security code")) return true;
        String cls = n.getClassName() == null ? "" : n.getClassName().toString().toLowerCase();
        return cls.contains("password");
    }

    static boolean clickParent(AccessibilityNodeInfo n) {
        AccessibilityNodeInfo p = n.getParent();
        int hops = 0;
        while (p != null && hops++ < 5) {
            if (p.isClickable() && p.performAction(AccessibilityNodeInfo.ACTION_CLICK)) { p.recycle(); return true; }
            AccessibilityNodeInfo n2 = p.getParent(); p.recycle(); p = n2;
        }
        return false;
    }

    static AccessibilityNodeInfo firstEditable(AccessibilityNodeInfo n) {
        if (n == null) return null;
        if (n.isEditable()) return AccessibilityNodeInfo.obtain(n);
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo ch = n.getChild(i);
            if (ch == null) continue;
            AccessibilityNodeInfo f = firstEditable(ch);
            ch.recycle();
            if (f != null) return f;
        }
        return null;
    }

    static AccessibilityNodeInfo find(AccessibilityNodeInfo n, String want, boolean clickablePreferred) {
        if (n == null) return null;
        String w = want.toLowerCase();
        CharSequence t = n.getText(), d = n.getContentDescription();
        boolean hit = (t != null && t.toString().toLowerCase().contains(w)) || (d != null && d.toString().toLowerCase().contains(w));
        if (hit && (!clickablePreferred || n.isClickable() || n.isCheckable())) return AccessibilityNodeInfo.obtain(n);
        AccessibilityNodeInfo fallback = hit ? AccessibilityNodeInfo.obtain(n) : null;
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo ch = n.getChild(i);
            if (ch == null) continue;
            AccessibilityNodeInfo f = find(ch, want, clickablePreferred);
            ch.recycle();
            if (f != null) { if (fallback != null) fallback.recycle(); return f; }
        }
        return fallback;
    }

    static void walk(AccessibilityNodeInfo n, StringBuilder sb, int depth) {
        if (n == null || depth > 18) return;
        CharSequence t = n.getText();
        if (t != null && t.length() > 0 && !isSecret(n)) {
            for (int i = 0; i < depth && i < 6; i++) sb.append("  ");
            sb.append(t).append('\n');
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            AccessibilityNodeInfo ch = n.getChild(i);
            if (ch == null) continue;
            walk(ch, sb, t != null && t.length() > 0 ? depth + 1 : depth);
            ch.recycle();
        }
    }

    /** True if the focused (or first editable) field is a password, PIN, or card field. */
    public static boolean focusedIsSecret() {
        MuiAccessibilityService s = inst;
        if (s == null) return false;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return false;
        AccessibilityNodeInfo focus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (focus == null) focus = firstEditable(root);
        boolean secret = focus != null && isSecret(focus);
        if (focus != null) focus.recycle();
        root.recycle();
        return secret;
    }

    public static boolean targetIsSecret(String want) {
        MuiAccessibilityService s = inst;
        if (s == null || want == null) return false;
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return false;
        AccessibilityNodeInfo n = find(root, want.trim(), true);
        boolean secret = n != null && isSecret(n);
        if (n != null) n.recycle();
        root.recycle();
        return secret;
    }
}
