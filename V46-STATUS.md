# Great Source AI v4.6 (versionCode 12, 0.4.6): WAVE 1 SHIPPED

APK (use this one): GreatSourceAI-v4.6-r2.apk https://drive.google.com/file/d/1hmY59vxIHgkY5Z4p449BJGEeQS6m_0lQ/view?usp=drivesdk
Size 7,892,885 bytes, sha256 52ba051a62271056260a58b9e8a6e985fbe8409049ea968066d964af8b6d4e84
(Superseded first upload GreatSourceAI-v4.6.apk, id 1NdEhx8xvvzUa3mZNe9pGZw02M80LQmk3: its Open Dialogue note promised barge-in, which is off in this build.)
Cert SHA-256 74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683 (matches). TEST_HOOKS=false. arm64-v8a.

Verified on the x86_64 emulator (test-hooks build, same code), proofs in test-shots/v46-*. Mocked replies; 0 real chat requests.
- Memory: saved, injected into the system prompt, list shown, delete works (v46-memory-*.png, v46-memory-log.txt)
- Thoughts: split for 3 cases, collapsed and expanded UI (v46-thoughts-*.png/log)
- Retired direct-vendor chat option was present in this older build; it has since been removed.
- Lockdown: allowlist blocks other hosts, http, and Wikimedia by default and look-alike hosts; allows openrouter.ai (v46-allowlist-log.txt, v46-privacy-dialog.png). The manifest has allowBackup=false, backup/extraction rules, cleartext off and a network security config (v46-manifest-aapt.txt). Mock requests carry data_collection:deny.
- Context summary: host unit test (v46-contexttrim-unit-test.txt). Date/time line seen in the system prompt log.

Switched off in Features.java (wave 2 / v4.7): on-device model + Private mode, barge-in, star twinkle, Google voices list + Google Cloud voices, follow-up chips.
HUD dialogue look: verified, opens and renders with no crash (v46-hud-dialogue.png). Voice turns themselves can't be tested: the emulator has no speech recognition.
