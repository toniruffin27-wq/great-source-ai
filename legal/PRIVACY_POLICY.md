# Great Source AI privacy policy

Great Source AI is a single-user app for Kate. It has no accounts, ads, analytics or tracking SDKs.

## Data kept on this device

- Chats, settings, memories, deletion audits, usage counts, hidden/added model lists and downloaded GGUF models
  live in app-private storage.
- The app lock stores a SHA-256 hash of the unlock code, not the code itself. Unlock lasts for the app process.
- The optional GitHub PAT is encrypted with an Android Keystore key (`AES/GCM/NoPadding`), masked in Settings and
  never logged. Optional API keys, Cloudflare credentials and other service settings stay in app-private settings.
- Backups are written only where you choose to save them. Files and pictures you pick stay on the tablet unless a
  feature you requested sends them.

## Network calls

- Remote calls use HTTPS and trust the system certificate store. Plain HTTP is allowed only on loopback
  (`127.0.0.1` and `localhost`) for local tools such as Sev's brain.
- Chat, voice, pictures and optional issue reporting can use the Source Cloud AI Bridge. The bridge URL and its
  baked client value are part of the app and are never logged.
- Depending on the route you pick, text or files may go to configured model or picture providers (for example
  OpenRouter, One AI API Key, Cloudflare FLUX or the free picture service), to Hugging Face for model downloads, to
  SourceBots on loopback, or to GitHub Issues on Source-Hub when you add a PAT.
- Private mode forces the local route where possible and pauses web tools and picture search.
- Error reports become redacted `IssueEvent` entries in a local outbox. With no PAT or no network they wait on the
  tablet. Notifications about issues contain no secrets.

## Third-party services

Each service you connect has its own terms and privacy policy. See
[THIRD_PARTY_TERMS.md](THIRD_PARTY_TERMS.md).

## Contact

This is a personal app for Kate. There is no sale or sharing of personal data by the app author.
