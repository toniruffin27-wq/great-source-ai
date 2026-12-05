# Great Source AI v1.0.7 (versionCode 23) — UNTESTED on Kate's Tab S11

Package: com.unfiltered.chat. Built for arm64-v8a only. Same signing cert as earlier official builds
(SHA-256 74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683). No Grok. No embedded keys.
Paid cloud video stays removed (v1.0.6). Kate installs the APK herself.

## What is new

1. **Sev's brain when the online limit runs out (or you are offline).**  
   When the online (OpenRouter) model returns HTTP 429, a rate-limit or quota error, payment-required (402),
   or an error saying a free model is unavailable, or the tablet has no internet, Great Source answers with
   Sev's brain running on the tablet. That is the Sev llama-server at
   `http://127.0.0.1:8081/v1/chat/completions` (OpenAI-compatible), started in Termux with `sh ~/sev/sev-start`.
   Only if Sev is not reachable does the app fall back to Great Source's own on-device engine, and only if
   she has already downloaded a local model. Otherwise it shows a clear message:  
   “Sev's brain isn't running on this tablet. In Termux, run: sh ~/sev/sev-start”.
   Each of those replies is marked **Sev on tablet**.

2. **Settings**  
   - “Use Sev's brain when the online limit runs out” — default ON.  
   - “Always use Sev's brain” — default off. When this is on, the online model is not used.

3. **The apps stay separate.** Great Source talks to Sev over HTTP on 127.0.0.1 only. No shared code.
   Android cleartext (http) is allowed only to 127.0.0.1.

4. **Peach at the bottom of the sky, on every screen.** The lock-screen color gradient now ends in light
   peach (#FFE5D4 to #FFD8BE). Chat, the lock screen, and the other full-screen backgrounds use that
   same gradient. Night mode keeps a dusky peach stop at the bottom.

5. **New launcher icon** in the same sky-to-peach colors (adaptive icon foreground and background).

## What is unchanged

- Free 8-second clips made on the tablet from pictures (no paid video path).
- Pictures at 1024×1024, no 4K upscaling, FLUX when her Cloudflare details are set.
- Her rule that she installs every app herself; anything untested is labeled UNTESTED.
- No zip files in this delivery; the APK is uploaded on its own.

## What has not been tested on her tablet

The Sev fallback (limit, offline, “always use Sev”, the Termux start message, and the “Sev on tablet”
label), the new peach background on every screen, and the new icon all still need a try on the Tab S11.
Sev must be started in Termux for the fallback to answer. The APK itself was checked on the build
machine (package, version, ABI, cert, no secrets, no Grok) after GitHub Actions signed it.
