package com.unfiltered.chat;

/** v1.0.8: what "Send to SourceBots" sends. Pure Java. Only visible reply text; hidden markers are removed. */
public final class SbLink {
    private SbLink() {}
    public static final String PACKAGE = "com.sourcebots.app";
    public static final String NOT_INSTALLED = "SourceBots isn't installed on this tablet.";
    static final String FOLLOWUP_MARK = "<<<FOLLOWUPS>>>";
    static final int MAX = 12000;

    public static String clean(String reply) {
        if (reply == null) return "";
        String s = reply;
        int f = s.indexOf(FOLLOWUP_MARK);
        if (f >= 0) s = s.substring(0, f);
        s = s.replaceAll("(?s)<think>.*?</think>", "").replaceAll("(?s)<think>.*$", "").replace("</think>", "");
        s = s.replace("\u0000", "").trim();
        if (s.length() > MAX) s = s.substring(0, MAX);
        return s;
    }
}
