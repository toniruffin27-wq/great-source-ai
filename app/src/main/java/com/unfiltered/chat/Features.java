package com.unfiltered.chat;

/** Release switches: a feature is only reachable when it has been verified on the emulator. */
final class Features {
    private Features() {}
    // v0.5.0: Kate turned on PRIVATE_MODE, BARGE_IN, TWINKLE, VOICES, FOLLOWUPS.
    // v4.7-local: ONLY the on-device model goes live on top of v4.6-r2. Everything else from wave 2 stays off.
    static final boolean LOCAL = true;            // on-device models she adds by Hugging Face .gguf link
    static final boolean PRIVATE_MODE = true;     // Private mode (was coupled to LOCAL in v4.6)
    static final boolean BARGE_IN = true; 
    static final boolean TWINKLE = true; 
    static final boolean VOICES = true;           // v1.0.20: Studio Cloud Voice picker (Eve, Ara, Rex, Sal, Leo, Una)
    static final boolean FOLLOWUPS = true; 
    static final boolean THOUGHTS_RELOAD = false; // v4.7 hotfix line in addMessageView
    // v1.0.11: pictures only from free sources (Cloudflare FLUX free tier with Kate's keys, else the free no-key service); never the paid image model
    static final boolean FREE_PICTURES_ONLY = true;
    // v1.1.0: deletes, memory writes/removals and key reads always require a fresh confirmation. Kept as an empty
    // set so older callers/tests compile, but nothing is exempt from the confirmation gate.
    static final java.util.Set<String> NO_CONFIRM_ACTIONS = java.util.Collections.emptySet();
}
