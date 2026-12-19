package com.unfiltered.chat;

/** v1.0.16 version shown in About / Settings / the manual (pure Java; a unit test keeps it equal to app/build.gradle). */
final class ReleaseInfo {
    private ReleaseInfo() {}
    static final String VERSION = "1.0.16";
    static final int CODE = 32;
    static final String NEW_IN = "New in 1.0.16: PDFs you attach are read (text, page count, title and author; scanned PDFs are read with "
            + "on-device text recognition). Messages that were waiting or mid-reply when the app closed are kept on disk and resume after "
            + "a restart. Long-term memory keeps facts, preferences and past conversations for years and can recall them alongside SEVZ's "
            + "shared memory (Settings \u203A Long-term memory). Settings \u203A Deletion audit log shows every deletion: when, what, how it "
            + "was confirmed and the outcome. Tab S11: up to 120 Hz, S Pen hover and handwriting in the message box, split screen, "
            + "pop-up windows and DeX keep your chat and draft.";
}
