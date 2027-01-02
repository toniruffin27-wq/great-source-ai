# Great Source AI 1.1.0

A personal tablet-first Android assistant for Kate. It brings chat, voice, pictures, research tools and the Source
ecosystem together in one app. The look uses matte gold, champagne and peach tones with fine-line sacred geometry,
a day/night sky and a tablet layout.

- **Package:** `com.unfiltered.chat`
- **Name shown on device:** Great Source AI
- **Version:** 1.1.0, version code 38
- **Android:** 7.0 or newer (API 24), target API 34
- **Native code:** ARM64 (`arm64-v8a`) for the optional on-device model

Status: JVM unit tests and the Android debug build pass locally. **UNTESTED on physical tablets.** Use
[HARDWARE-TEST-CHECKLIST.md](HARDWARE-TEST-CHECKLIST.md) before calling a release finished.

The shared manual for the four Source apps is [SOURCE-APPS-MANUAL.md](SOURCE-APPS-MANUAL.md). It covers what
each app can do and how to build, test, sign, and install each app by hand. A PDF copy is attached to the
[latest release](../../releases/latest).

## What it does

- **AI chat:** streamed replies with Stop, Retry, Regenerate, Copy, Edit and feedback controls. Replies show
  first-token timing and wrap at the normal chat width. Earlier turns and memory carry forward, and Think Mode is
  always on for step-by-step answers. Markdown is sanitized, and HTML/SVG/code answers can open in a sealed preview
  panel on wide screens.
- **Models:** the Source Cloud AI Bridge works on first run with no key pasting. The default is Source Cloud
  GPT-4o Mini, with Claude Haiku 4.5, Gemini 2.5 Flash Lite, DeepSeek Chat, Llama 3.3 70B, Qwen 2.5 72B, Dolphin
  Mistral 24B Venice and Grok 4.7 also in the list. Optional One AI API Key models and custom OpenRouter model IDs
  can be added.
- **Cloud / Local / Auto:** a switch in the composer picks the route. Cloud uses the Source Cloud AI Bridge. Local
  sends prompts only to an on-device GGUF model. Auto chooses what is available. Private mode forces the local
  route and pauses web tools and picture search.
- **On-device model:** add a GGUF file by Hugging Face link. It runs through llama.cpp in `libgsllm.so`, is free
  and offline, and has no built-in weights. The app checks for a supported processor before it loads one.
- **Voice:** Talk mode, Open Dialogue for a live call, spoken replies and barge-in. Spoken replies use the Studio
  Cloud Voice picker (Eve, Ara, Rex, Sal, Leo or Una) through the bridge, with preview buttons. Markdown is stripped
  before speech.
- **Live voice transcript:** the screen, timing, level meter and barge-in controls exist. The sherpa-onnx engine and
  model files are not bundled, so the transcript shows no words until those files are added on the tablet.
- **Memory:** short-term and long-term memory can be turned off. Memory writes, removals and clears ask for
  confirmation. The deletion audit log is under Settings.
- **MUI controls:** an optional accessibility service lets MUI, when asked, read the screen and tap or type in
  other apps. It asks before send, post, delete or install actions. Password/PIN fields need a confirm tap, and
  card fields need another confirm tap. It is off until you turn it on in Android Settings.
- **Pictures and web tools:** FLUX pictures through Cloudflare when credentials are set, else the free no-key
  picture service. Paid image models are not used. Web tools and web pictures use HTTPS and follow the allowlist.
- **Local slideshow video:** say or type "make a video of …" to plan a three-scene storyboard, draw the scenes,
  and render an 8-second local slideshow video on the tablet (MediaCodec/MediaMuxer), with optional tablet TTS
  voice narration. The output is labeled "Local slideshow video", not true AI video.
- **Reply modes:** the composer mode chip cycles Grounded, Imaginative and Think. Grounded stays with verified
  facts, Imaginative asks the model to mark speculation with `[Speculation]` and keep it apart from verified
  facts, and Think shows short step-by-step reasoning before the answer.
- **Ecosystem:** Source Hub issue reports, SourceBots handoff to a named bot, SEVZ handoff, and shared Source
  message contracts in [docs/ecosystem/schemas.json](docs/ecosystem/schemas.json). SourceBots bot list/delete works
  over `127.0.0.1:8097` when the SourceBots runtime token is pasted once.
- **App lock:** the default code is `0110`. Unlock lasts for the app process, so rotation, DeX and Multi-Window do
  not ask again; leaving the app for the set time locks it. Locking also ends the SourceBots session.
- **Data tools:** export a chat, back up and restore chats/settings, view usage, and read the About page.

Settings has a searchable hub where each item opens its own page with a Back button, plus the classic all-in-one
page.

## Safety and limits

- Deletes (chat, memory, model), memory writes and removes, key reads, APK installs and picture generation ask for a
  fresh confirmation. Key reads use an explicit **Reveal** step and are never auto-sent.
- Replies that cite a source without a real lookup get an honest "no verified source" reply.
- Remote traffic uses HTTPS with the system certificate store. Plain HTTP is allowed only for `127.0.0.1` and
  `localhost`.
- The Source Cloud AI Bridge URL and baked bridge client value stay unchanged. The client value is never written to
  logs, docs, tests or chat.
- The preview WebView has file access, DOM storage and network loads turned off, with a strict CSP and no
  JavaScript bridge.
- Known ecosystem limit: `com.sourceai.permission.ECOSYSTEM_AUTH` is signature-level. It works only when the apps
  share a release signing key. SEVZ's broker also lists `com.sourceai.greatsource`, not `com.unfiltered.chat`.
- Release signing uses CI secrets. There is no local release keystore in this repo.

See [legal/PRIVACY_POLICY.md](legal/PRIVACY_POLICY.md) and [legal/THIRD_PARTY_TERMS.md](legal/THIRD_PARTY_TERMS.md).

## Install on Android

The debug APK is built for `arm64-v8a` tablets:

```
app/build/outputs/apk/debug/app-debug.apk
```

1. Copy the APK to the tablet.
2. Allow "Install unknown apps" for your file manager.
3. Tap the APK and allow the install.

The debug APK is signed with the Android debug key. It is for direct install only, not a Play Store upload, and has
not been checked on a physical tablet yet.

## Build and test

Needs JDK 17, Android SDK Platform 34, NDK `26.3.11579264` and CMake `3.22.1`.

```
export JAVA_HOME=/path/to/jdk17
export ANDROID_HOME=/path/to/android-sdk
./gradlew --no-daemon testDebugUnitTest -PnoNative
./gradlew --no-daemon assembleDebug
./gradlew --no-daemon lintDebug -PnoNative
```

- `-PnoNative` skips the llama.cpp native build for fast unit tests and lint.
- `-Pabis=arm64-v8a` selects the release ABI. The CI workflow uses this and builds a signed release with the
  `SIGNING_KEYSTORE_B64` and signing secrets.
- Without `-PnoNative`, `assembleDebug` builds `libgsllm.so` for `arm64-v8a`.

GitHub Actions runs the unit tests, release build, APK checks and release publishing in
[.github/workflows/build.yml](.github/workflows/build.yml). The optional Play internal upload workflow does nothing
unless its service-account secret exists.

## Docs

- [HARDWARE-TEST-CHECKLIST.md](HARDWARE-TEST-CHECKLIST.md) — tablet sign-off list
- [docs/ecosystem/schemas.json](docs/ecosystem/schemas.json) — shared Source ecosystem schemas
- [V47-LOCAL-STATUS.md](V47-LOCAL-STATUS.md) and the older `NOTES-v*.md` / `V*-STATUS.md` files — build history
- [LICENSE](LICENSE) — personal-use license
- [legal/PRIVACY_POLICY.md](legal/PRIVACY_POLICY.md) — privacy policy
- [legal/THIRD_PARTY_TERMS.md](legal/THIRD_PARTY_TERMS.md) — third-party licenses and services
