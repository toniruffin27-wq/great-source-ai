package com.unfiltered.chat;

/** Release switches: a feature is only reachable when it has been verified on the emulator. */
final class Features {
    private Features() {}
    // v0.5.0: Kate turned on PRIVATE_MODE, BARGE_IN, TWINKLE, VOICES, FOLLOWUPS (UNTESTED on a real device).
    // v4.7-local: ONLY the on-device model goes live on top of v4.6-r2. Everything else from wave 2 stays off (untested).
    static final boolean LOCAL = true;            // on-device models she adds by Hugging Face .gguf link
    static final boolean PRIVATE_MODE = true;     // Private mode (was coupled to LOCAL in v4.6; untested, so off)
    static final boolean BARGE_IN = true; 
    static final boolean TWINKLE = true; 
    static final boolean VOICES = true;           // Google voices list + Google Cloud voices
    static final boolean FOLLOWUPS = true; 
    static final boolean THOUGHTS_RELOAD = false; // v4.7 hotfix line in addMessageView (untested in this build)
}
