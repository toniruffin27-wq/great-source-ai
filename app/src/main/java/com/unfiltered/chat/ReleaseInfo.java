package com.unfiltered.chat;

/** v1.0.16 version shown in About / Settings / the manual (pure Java; a unit test keeps it equal to app/build.gradle). */
final class ReleaseInfo {
    private ReleaseInfo() {}
    static final String VERSION = "1.0.20";
    static final int CODE = 36;
    static final String NEW_IN = "New in 1.0.20: spoken replies use only the Studio Cloud Voice through the Source Cloud AI Bridge. Settings \u203A Voices lets you tap Eve (default), Ara, Rex, Sal, Leo or Una, with a Test / Preview button. The Termux Source Voice setup and all Google, phone and ElevenLabs voices are removed. Error messages now wrap across the normal chat width. New in 1.0.19: AI chat, AI tools, FLUX pictures and studio voice work right away through the Source Cloud AI Bridge, with no key pasting. The one-tap model list has 7 live Source Cloud models (GPT-4o Mini is the default) plus 19 One AI API Key models; One AI API Key models answer once a One AI API Key is saved in Settings or connected on the bridge. New in 1.0.18: the final approved classic Source look with zero blue: velvety matte gold at the top flowing through champagne and light peach into deep matte peach at the bottom, with crisp static fine-line engraved gold Sri Yantra, Flower of Life, Metatron's Cube, 3D Star Tetrahedron, 3D Icosahedron and Seed of Life on every screen, and a matching launcher icon with an engraved gold Sri Yantra."
            + "New in 1.0.17: the classic Source look returns on every screen and on the launcher icon: medium-pastel matte baby blue only in the top band, flowing into warm cream, soft matte gold and light-to-deeper matte peach, with matte gold Sri Yantra and star tetrahedrons slowly turning clockwise and counter-clockwise. "
            + "New in 1.0.16: PDFs you attach are read (text, page count, title and author; scanned PDFs are read with "
            + "on-device text recognition). Messages that were waiting or mid-reply when the app closed are kept on disk and resume after "
            + "a restart. Long-term memory keeps facts, preferences and past conversations for years and can recall them alongside SEVZ's "
            + "shared memory (Settings \u203A Long-term memory). Settings \u203A Deletion audit log shows every deletion: when, what, how it "
            + "was confirmed and the outcome. Tab S11: up to 120 Hz, S Pen hover and handwriting in the message box, split screen, "
            + "pop-up windows and DeX keep your chat and draft.";
}
