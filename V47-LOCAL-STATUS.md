# Great Source AI v4.7-local (versionCode 13, 0.4.7): UNTESTED phone build uploaded on parent's order, 01:32 ET

APK: GreatSourceAI-v4.7-local-UNTESTED-arm64.apk (Drive root, id 1FpRvI8pJg8lydW-hBuRHNUrMMNyYwtWx)
https://drive.google.com/file/d/1FpRvI8pJg8lydW-hBuRHNUrMMNyYwtWx/view?usp=drivesdk
Size 15,206,558 bytes (Drive size matches), sha256 5c4d44ad17712bcb999cc23bd508e9d57c7c31d5ea59f06645ecf063aac5a6d3
native-code: 'arm64-v8a' 'x86_64'. Cert SHA-256 74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683, apksigner Verifies (v2). TEST_HOOKS=false.
Built from the tree as-is (./gradlew -Pabis=arm64-v8a,x86_64 assembleDebug). Not installed on any device of hers.
The earlier GreatSourceAI-v4.7-local-UNTESTED.apk (uploaded by the parent at 01:25) is x86_64-only and won't install on a phone.

## Locally Uncensored model check (live, cited)
- https://locallyuncensored.com : desktop app + LU Cloud; the site lists no phone model itself.
- github.com/PurpleDoubleD/locally-uncensored @985b23d, src/mobile/data/mobile-models.ts: 'qwen3-1.7b-abliterated' =
  mradermacher/Qwen3-1.7B-abliterated-GGUF / Qwen3-1.7B-abliterated.Q4_K_M.gguf, 1,107,409,024 bytes, sha256 6fb5977e...f448.
  MOBILE_RECOMMENDATIONS (uncensored): Android 8 GB -> qwen3-1.7b-abliterated (ours). 3 GB -> qwen2.5-0.5b-abliterated,
  4 GB -> qwen3.5-0.8b-abliterated, 6 GB -> dolphin3-qwen2.5-1.5b, 12/16 GB -> qwen3.5-4b-abliterated. Not swapped.
- HF API matches size + sha256; the in-app download on t30 matched too (v47l-gguf-sha256-on-device.txt).

## Flags (Features.java)
LOCAL=true, PRIVATE_MODE=false (new, split from LOCAL), BARGE_IN=false, TWINKLE=false, VOICES=false, FOLLOWUPS=false, THOUGHTS_RELOAD=false (new).

## Changes
- Features.java: flags above. NetPolicy.privateMode(): gated on PRIVATE_MODE.
- LocalLlm.java: LABEL "Locally Uncensored — Qwen3 1.7B Abliterated (on-device, no daily limit)"; SHA256 const + sha256() check after download;
  chatml(): all system messages kept (owner rules first). UA 0.4.7.
- MainActivity.java: download dialog shows "1.1 GB (1,056 MB)"; Private-mode UI hidden; addMessageView v4.7 line gated;
  runLocal(): test-hook timing logs; onSend()->submitUserMessage(text, source) = single send path (typed, talk, live); dialogueSend() removed;
  reportNote(); apiMessages(): OwnerRules.PROMPT is msg[0]; requestReply(): owner-rule gates A/B/C/C+, "unverified" label in renderAssistant(),
  spoken replies get "I haven't verified this."; 429 free-models-per-day -> addCreditLine()/openCredits() (opens https://openrouter.ai/settings/credits);
  Settings button "Add $10 OpenRouter credit"; live bar placed above the chat list.
- DialogueScreen.java: rewritten as a thin live bar (orb, LIVE timer, state, mute, STOP) over the same chat screen.
- OwnerRules.java (new): PROMPT, isRefusal, stripFalseActions, hasUnverifiedFacts, guardLiveData, spoken.
Backups: *.v4.7-pre-local.java.bak, *.v4.7-pre-unify.java.bak, v47-local-only-src/.

## Test results (t30 x86_64 emulator, test-hooks build)
PASS: in-app download (confirm dialog with size, ~12 min, sha256 check, Ready) v47l-02..06 png.
FAIL: offline reply. Airplane mode on. Load 7.0 s; NO first token after 12 min 19 s (run 1, ended by reinstall). Run 2 (01:31:01, load 8.1 s)
  still silent at 01:33. Cause: emulator is software-emulated (no KVM), not a file problem; host CPU reference (not the app) gave
  first token ~9.4 s, ~19-20 tok/s, v47l-host-reference-bench.txt. Real-phone speed NOT measured. v47l-offline-result.txt.
  Host reference also showed the 1.7B model invents lottery numbers and a fake source despite the rules prompt -> code gate C+ added.
PASS (mocked replies, 0 cloud requests): gate A typed (refusal -> retry with on-device model + order restated -> "The model refused this."),
  gate B+C typed (false "sent" claim replaced, Unverified label shown), gate C+ live (lottery numbers replaced with honest answer),
  live message + reply in the SAME chat list with the live bar (v47-live-unified-gateC.png, v47-submit-log.txt), request msg[0] = owner rules
  on cloud and on-device requests (logcat). Host unit test of OwnerRules: v47-ownerrules-unit-test.txt (all pass).
NOT TESTED: credit line / Settings button (built, not run); real cloud request in this build; talk mode; spoken label (emulator has no TTS/ASR);
  typed->live->typed switching screenshot; no-key / data-policy 404 parity in the running app.
