# Great Source AI v1.0.8 (versionCode 24) — UNTESTED on Kate's Tab S11

Package com.unfiltered.chat, arm64-v8a only, same signing cert as every earlier build (74e8ddb4...0683). No embedded keys.

## New
1. **Send to SourceBots** (button under each reply, next to Copy/Share). Opens SourceBots directly (ACTION_SEND text/plain,
   setPackage com.sourcebots.app) with the visible reply text only (follow-up markers and <think> blocks removed).
   Not installed -> short note. `com.sourcebots.app` is in `<queries>`. Needs SourceBots 0.7.1+ to show the "Send to which bot?" picker.
2. **Screenshot reading.** Attach / Take a photo / **Paste image** (clipboard) / share an image to the app. The picture is
   downscaled to 1568 px longest side (JPEG) and sent as an `image_url` part only to a free vision model (OpenRouter live list,
   `:free`, input_modalities has image). If the chosen model can't take images, that one request switches to a free vision model
   and the reply badge shows which. No free vision model / offline / Sev or on-device model answering -> text recognition on the
   tablet (ML Kit bundled Latin model, offline) and the text is sent with a note that only the text was read.
   Empty question = "Look at this screenshot, say plainly what the problem is and the exact fix."
3. **HTTP 400 fixes.** After an OpenRouter 400 and the one free-model retry, Great Source tries Sev (when the fallback switch is on).
   400 is not added to the "limit" list. "Online already tried this turn" is tracked per turn, so after Sev fails it goes to the
   on-device model if there is one, else shows Sev's error with Retry; it never returns a do-nothing "online" answer.
   Sev requests are fitted to llama-server's window (n_ctx read from /props, default 2048) with max_tokens 256, oldest turns
   dropped first; image parts never go to Sev.
4. **Brain pill** on the chat screen (Auto / Online only / Sev only), one tap, no Save; maps onto the two existing Sev switches.
5. **Look and feel:** thin gold outlines (pills, action links, top-bar buttons, fields), pressed state + light haptic tick on every
   tap (TapFx, honors the system haptics setting). Icons are vectors; launcher PNGs already have xxxhdpi.

## Unchanged
Sev fallback, sky-to-peach gradient, icon, no paid video, FLUX 1024x1024, lock screen, MuiAccessibilityService (not touched).

## Not done / untested
Not installed or run on the Tab S11. Separate-page navigation for every dialog was not rebuilt (GSAI is single-activity with dialogs).
ML Kit's bundled recognizer may send anonymous usage stats to Google; no paid service and nothing from xAI is used.
