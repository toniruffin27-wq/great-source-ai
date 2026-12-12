# Great Source AI v1.0.14 (vc30) — UNTESTED on hardware

Shipped:
- 0110 lock is now process-lifetime (PinSession static flag). Home, app switch, screen off, brief sleep, DeX/Multi-Window recreation no longer re-ask. Asked again only after the process is killed (swiped from recents, force-stopped, or killed by the system) or manual Lock.
- Root cause of the old re-prompt: onResume re-locked whenever lockTimeout (default 0 s) had passed since onStop.
- Pure-Java logic + tests: ChatFlow (stream Stop/actions, scroll + Jump to latest, 8 x 25 MiB attachments, named status labels, verified citations, auto-title, recency groups), TrustTokens (scoped HMAC session tokens: routine = run now, external-send/delete/smart-home act = one confirm), VoiceTurn (700 ms mid-pause, 1200 ms end-of-turn, 200 ms barge-in, live word-by-word transcript, sentence chunks for TTS, Google recognizer refused).

Not yet wired into the UI (remaining): two-pane rail/720dp column/artifact WebView panel, live transcript screen, AudioRecord+AEC capture, sherpa-onnx ASR adapter + model download, signature-verified IPC broker service, model picker, Memory toggles.
Known Android limit: One UI may kill a backgrounded process to save memory; that looks like a cold start and asks for the code. Set the app to Unrestricted battery.
Minor-safety and adult-content filters unchanged.
