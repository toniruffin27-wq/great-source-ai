# Great Source AI Hardware Test Checklist — v1.1.0

Status: **not signed off on physical hardware yet**. Do not mark a release as hardware-verified until every box is
checked on both tablets.

Target devices:
- Samsung Galaxy Tab A9+ 5G
- Samsung Galaxy Tab S11

## Install and build
- [ ] Install the signed release APK or the debug APK on both tablets.
- [ ] Confirm the package is `com.unfiltered.chat` and About shows `1.1.0 (versionCode 38)`.
- [ ] Confirm the app name is "Great Source AI" in the launcher and app info.
- [ ] Confirm the launcher, Quick launch widget and Usage widget work.
- [ ] Confirm no secret, token, API key or bridge value appears in logcat.

## Chat and models
- [ ] First-run chat works with the Source Cloud AI Bridge without pasting a key.
- [ ] Streaming reply shows text, Stop cancels, Retry works, and first-token timing appears.
- [ ] Model picker shows Source Cloud models, including GPT-4o Mini and Grok 4.7.
- [ ] Cloud / Local / Auto switch selects the expected route.
- [ ] Private mode forces the local route and pauses web tools and picture search.
- [ ] Replies with a claim and no real lookup show the "no verified source" reply.
- [ ] Think Mode and memory on/off behave as described.
- [ ] Delete chat, clear/remove memory and other destructive actions ask for a fresh confirmation.

## Local model and voice
- [ ] Add an on-device GGUF model by Hugging Face link; download resumes after a stop.
- [ ] Local model answers on an ARM64 tablet with dot-product support; unsupported tablet shows the plain reason.
- [ ] Studio Cloud Voice previews each voice and reads replies with markdown stripped.
- [ ] Talk mode and Open Dialogue work; barge-in stops speech and cancels the reply.
- [ ] Live voice transcript either shows words after the optional sherpa-onnx files are added, or shows the honest
      setup message when they are missing.

## MUI, pictures and data
- [ ] Accessibility service is off by default and its screen description matches the app.
- [ ] Normal taps work in allowed apps; send/post/delete/install asks first; card fields ask again.
- [ ] Key read actions show a Reveal step and do not auto-send the key.
- [ ] Free picture generation works; paid picture models are not used.
- [ ] Export chat and backup/restore work and do not lose chats or settings.

## Lock and ecosystem
- [ ] The default lock code is `0110`; lock on leave and lock now work.
- [ ] Rotation, DeX and Multi-Window do not ask for the code again in the same process.
- [ ] Locking ends the SourceBots session.
- [ ] GitHub PAT saves encrypted, appears masked, Test works, and issue reports wait in the local outbox without
      a PAT and send with one.
- [ ] Notification channels and the one-warning-per-issue rule work; notifications contain no secrets.
- [ ] SourceBots handoff sends text to a named bot; bot list/delete needs SourceBots running with its runtime
      token on `127.0.0.1:8097`.
- [ ] Shared release-signature ecosystem auth and SEVZ broker limits match the README.
- [ ] Day/night theme, gold/champagne/peach palette, sacred geometry and tablet layouts look right.
