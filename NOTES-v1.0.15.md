# Great Source AI v1.0.15 (vc31) — UNTESTED on hardware

Part 9 luxury pass + Parts 1–9 UI wiring (Samsung Galaxy Tab S11, arm64-v8a).

Wired live in the app:
- Look: lock-screen sky with soft light peach at the bottom on every screen (night keeps its colours and gains a soft light-peach horizon glow in the chat sky, lock screen, pages and the new screens); gold trim, 16–24 dp rounding, Tab S11 type/spacing tokens (LuxeTokens), finished empty / loading / error panels (LuxeUi), one haptic tick per tap (TapFx, no double ticks).
- Two-pane: on windows 840 dp+ the conversation rail docks beside the chat (collapsible; More > Rail toggles docked/full screen); grouped Pinned / Project · X ("[X] title" or "X: title") / Today / Yesterday / Previous 7 days / Previous 30 days / Older; untitled chats auto-titled. Narrow windows keep the full-screen list.
- Center stream capped at 720 dp, centered.
- Artifact panel (right side at 1000 dp+, takes the chat area on narrower windows): HTML / SVG / code preview in a sealed WebView (opaque data: origin, file/content access off, DOM storage + database off, network loads blocked, every navigation and sub-request refused, strict CSP, no JavaScript bridge objects). Opens itself for HTML/SVG answers on wide windows; "Preview" link on any answer with a previewable block.
- ChatFlow: Send becomes STOP while streaming (one tap, no confirm); Copy / Edit / Retry / Regenerate / Feedback on answers; auto-scroll only when anchored at the bottom, gold "Jump to latest" pill otherwise; named status banner (Sending your message / Reading file / Searching sources / Reading page / Writing) that taps open into the full step list; polite screen-reader announcements; empty-state example prompt chips; citation chips + collapsible Sources list when an answer lists numbered sources; whole-reply Markdown sanitizing (script/iframe/event handlers/javascript: links removed, cut-off code fence closed).
- Model picker chip above the composer (curated model list); More > Memory on/off (off = nothing remembered is sent, no memory suggestions); "Choose files (up to 8 × 25 MB)" with ChatFlow limits (text files are read into the message, first picture attached, other files listed by name).
- More > Live voice transcript: AudioRecord 16 kHz mono (VOICE_COMMUNICATION) + hardware AcousticEchoCanceler / NoiseSuppressor when offered, EnergyVad 20 ms frames -> VoiceTurn (700 ms pause, 1200 ms end of turn, 200 ms barge-in stops speech + cancels the reply), live level meter, word-by-word transcript area, honest offline engine status + Set up. Google speech recognition never used here.
- More > Bots (SourceBots): Streamline client for SourceBots on 127.0.0.1:8097 (Bearer token from SourceBots Settings > Bot runtime), SEVZ / SourceBots install + ECOSYSTEM_AUTH permission status, bot list, single-confirmation delete (tap "Yes, delete it" once or say "yes, delete it" on the live transcript screen; "delete bot NAME" by voice opens the confirmation). TrustTokens data:delete must answer CONFIRM (session unlocked); SourceBots also refuses without confirmed=true. Each request logged to bot-deletions.log on the tablet.
- 0110 lock unchanged: process-lifetime (PinSession); lock also ends the Streamline session.

Still depends on the tablet / outside this build:
- Not verified on the Tab S11 hardware yet.
- sherpa-onnx native engine is NOT bundled; without it the transcript shows timing/barge-in but no words. Model weights (encoder/decoder/joiner/tokens) must also be placed in files/asr/sherpa-onnx-streaming-zipformer-en.
- ECOSYSTEM_AUTH is signature-level: granted only if SEVZ and Great Source AI are signed with the same release key (they are not today). SEVZ's broker also lists com.sourceai.greatsource, not this app's package com.unfiltered.chat.
- Bot list/delete needs SourceBots running with its runtime token pasted once.
Minor-safety and adult-content filters unchanged.
