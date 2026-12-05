# Great Source AI v1.0.9 (versionCode 25) — UNTESTED on Kate's Tab S11

Package com.unfiltered.chat, arm64-v8a only, same signing cert as every earlier build (74e8ddb4...0683). No embedded keys.
Free models only. MuiAccessibilityService and the API key handling are unchanged.

## New
1. **Separate pages (Kate's UI overhaul order, the part 1.0.8 left out).** `Page.java` + `showPage()` in MainActivity:
   full-screen in-app pages that slide in from the right (260 ms decelerate) and out on Back / the top-left arrow (220 ms).
   Background is the same peach sky (`Backdrop` PLAIN), content sits in a card with the gold outline, buttons are the gold
   pills, taps keep TapFx's pressed state + haptic tick. Pages stack, Back closes the top one, and they are hidden
   (and hidden from TalkBack) while the app is locked. Converted: Settings, Chat/Pictures model chooser, Memory,
   All chats, Usage, Voice, Google Cloud voices, Privacy, About, Picture library, Videos. New pages: **Brain**
   (More > Brain or long-press the brain pill; Auto / Online only / Sev only, one tap) and **Manual**
   (More > Manual, `assets/gsai_manual.txt`). Small confirms (delete, rename, download, export, MUI action confirms)
   stay dialogs. These are views inside the one MainActivity, not separate Android activities (all state lives there).
2. **"send that to my bot NAME"** (typed, Talk mode, Open Dialogue). `BotCommand.parse` (unit-tested) matches a whole
   message: optional "hey/ok/please/can you", then send|give|pass + this|that|it (+ reply/idea/one/over/along) + to
   + optional "my/the bot (called|named)" + NAME (1-3 words, 4 with "bot"), optional "in SourceBots", optional
   ": inline text". Without the word "bot", pronouns and common words (me, them, the printer, the next ...) are
   refused so ordinary requests aren't hijacked. Matched messages never go to the model and aren't stored in the chat.
   Content: inline text, else the last assistant reply (cleaned like the button), else her previous message.
   Confirm: a chat line "Sent to your SourceBots bot “NAME”." plus a toast.
3. **Send to SourceBots button made reliable (GSAI side).** A brand-new Intent per tap, `FLAG_ACTIVITY_NEW_TASK`,
   unique `request_id` extra + `Intent.setIdentifier(uuid)` on Android 10+ (so no two hand-overs are ever "equal"),
   text in both `EXTRA_TEXT` and `ClipData`, `source=great_source`. Not CLEAR_TASK: that would wipe SourceBots' open
   screen and state.

## Contract with SourceBots (send to a bot by name)
Explicit activity intent, package `com.sourcebots.app`, action `com.sourcebots.action.SEND_TO_BOT`, started with
`startActivityForResult(i, 49, opts)` (no NEW_TASK, so SourceBots' `getCallingPackage()` returns com.unfiltered.chat);
on Android 14+ `opts = ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle()`. SourceBots 0.7.9 auto-starts only for an identified caller. The result is ignored.
| extra | type | value |
|---|---|---|
| `bot_name` | String | the name as she said/typed it (e.g. "Robert"); SourceBots matches it (case-insensitive, trimmed) |
| `text` | String | cleaned reply text, max 12,000 chars, no `<think>` or follow-up markers |
| `source` | String | `great_source` |
| `start` | boolean | `true` |
| `request_id` | String | random UUID, unique per hand-over (also the Intent identifier on API 29+) |
GSAI calls `resolveActivity()` first. If nothing handles the action (older SourceBots), it falls back to the plain
`ACTION_SEND text/plain` share (SourceBots shows its "Send to which bot?" picker) and tells Kate to update SourceBots.
The button keeps using `ACTION_SEND` without `bot_name` (= SourceBots shows its picker); it also carries `request_id`.

## Receiver-side fixes SourceBots needs (not edited from here)
Read from sourcebots @ db667d8 (ShareActivity / MainActivity.takeShare / offerShare):
1. `MainActivity.onCreate` only takes the share when `savedInstanceState == null` (`if (b == null) takeShare(getIntent())`).
   If Android recreates MainActivity with saved state while delivering a share, the text is dropped → empty box.
   Fix: always take it, and de-duplicate by `request_id` (remember the last consumed id in saved state/prefs).
2. `ShareActivity` reads only `getCharSequenceExtra(EXTRA_TEXT)`. Fall back to `getClipData().getItemAt(0).coerceToText()`,
   and forward `request_id` to MainActivity together with the text.
3. `offerShare()` captures the text in the picker's closure. If a second share arrives while the first picker is open
   and the lock isn't re-shown, the old picker would paste the old text. Keep one pending share keyed by
   `request_id`, dismiss any open picker when a new share arrives, and read the text at tap time.
4. `openBot()` runs `input.setText(shareDraft != null ? shareDraft : "")` and then the picker sets the text; keep that
   order (set the draft after `openBot`/`show("chat")`, posted to the UI thread) so a re-render can't blank it.
5. New: handle `com.sourcebots.action.SEND_TO_BOT` (exported activity, lock first), match `bot_name`; if no bot matches,
   show the picker with the text. Decide what `start=true` does behind the lock and confirm rules.

## Checks
CI unit tests (SevBrain, SevFit, Vision, SbLink, BotCommand) must pass; aapt: arm64-v8a, versionCode 25, versionName 1.0.9;
apksigner cert SHA-256 74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683; no secrets in the APK.

## Untested
Nothing ran on a device or emulator (no KVM on the build box). Page slide animations, Back handling, pages under the
lock, the keyboard on pages with fields, the voice command in Talk mode / Open Dialogue, and the SourceBots hand-over
(both the button and the by-name intent) are untested. The by-name path needs a SourceBots build that implements the
contract above; until then it falls back to the picker.
