v4.5 status (2026-11-18 ~20:18 ET)
Release APK: GreatSourceAI-v4.5.apk, 737,941 bytes, sha256 ce483be8f9dc1606f239cab9eb71be32dd68e7d9404c9db20556f92b39ff7a3f
versionCode 11 / 0.4.5, cert SHA-256 74e8ddb4...0683 (same as v4.4, installs over it; verified upgrade on emulator)
Drive: https://drive.google.com/file/d/1Crc3KQiL50JAMcGaVjUQ3kPKMs7BjpY1/view?usp=drivesdk

DONE
- Voice sync: Open Dialogue continues the CURRENT tab (overflow "Open Dialogue in a new chat" for a separate one).
  Talk + Dialogue turns send VOICE_NOTE (formatting-only) instead of SPOKEN_HINT; same model, history, system prompt.
  Dictation mic already fills the input and uses the typed path.
- Persona (Jarvis spirit, candid and direct) prepended to her own system prompt (kept, unchanged); applies to every path.
- Day/night toggle: sun/moon icon in top bar (between Talk and More). Saves pref "theme", recreates. Day unchanged.
  Night: navy #0B1A40 -> #010208 gradient, ~1.7x denser stars, a few glowing ones. No twinkle animation.
- "Smartest free" model (auto/smartest-free, first in picker): ranks live OpenRouter free models at start
  (currently nemotron-3-ultra-550b first). Fallback: one automatic retry on another free model on error/empty reply
  (not for 401/402/offline/daily-limit 429). Each attempt is a real request and counts once.
- <think> blocks stripped from shown/saved replies (no collapsible toggle).
- Voice picker: "Install Google voices" (Play Store) + "Download voice data" (ACTION_INSTALL_TTS_DATA on Google engine).
- Model list checked against live /api/v1/models 20:05 ET: all 4 existing slugs live; nothing dropped.

NOT DONE (v4.6)
- On-device Qwen3 1.7B: llama.cpp snapshot + own JNI bridge (app/src/main/cpp) + LocalLlm.java compile for
  arm64-v8a and x86_64 (opt-in: ./gradlew assembleDebug -PwithNative -Pabis=arm64-v8a), but NOT wired into the
  chat/model picker or download UI, and not run on a device. Release APK ships without the native lib.
- Memory, Thoughts toggle, Google Cloud voices, friendly Google voice list, barge-in, HUD dialogue look.

Tests: emulator (x86_64, API 30) with test build (/tmp/test45.apk: FLAG_SECURE off + lock skipped; NOT for delivery):
launch, night, toggle to day, model picker. Not tested: live chat request, fallback, Open Dialogue/Talk (no mic on emulator).
Screens: test-shots/v45-night-stars-toggle.png, v45-day-unchanged.png, v45-model-picker.png
