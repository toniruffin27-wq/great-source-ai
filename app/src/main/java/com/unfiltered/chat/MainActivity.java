package com.unfiltered.chat;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.DialogInterface;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Base64;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;

/** Great Source AI: single-screen chat with tabs, streaming, talk mode, visuals, image/video generation. */
public class MainActivity extends Activity implements Reply.Host {
    // ---- defaults (kept from v3.1+) ----
    static final String DEFAULT_BASE_URL = "https://openrouter.ai/api/v1";
    static final int PRESET_VERSION = 1;
    static final String DEFAULT_MODEL = SourceCloudBridge.DEFAULT_MODEL;   // v1.0.19: GPT-4o Mini via the Source Cloud AI Bridge
    static final String SMART_FREE = "auto/smartest-free";
    // v1.0.19: one-tap list = 7 live-verified Source Cloud bridge models + 19 One AI API Key models (no typing, no install).
    static final String[] MODEL_SLUGS = concat(SourceCloudBridge.BRIDGE_MODELS, SourceCloudBridge.ONEAI_UNCENSORED, SourceCloudBridge.ONEAI_ALL);
    static final String[] MODEL_LABELS = buildModelLabels();

    static String[] concat(String[]... parts) {
        List<String> o = new ArrayList<>();
        for (String[] p : parts) o.addAll(Arrays.asList(p));
        return o.toArray(new String[0]);
    }

    static String[] buildModelLabels() {
        List<String> o = new ArrayList<>(Arrays.asList(SourceCloudBridge.BRIDGE_LABELS));
        for (String m : SourceCloudBridge.ONEAI_UNCENSORED) o.add("One AI API Key \u2014 Uncensored \u2014 " + m);
        for (String m : SourceCloudBridge.ONEAI_ALL) o.add("One AI API Key \u2014 All Models \u2014 " + m);
        return o.toArray(new String[0]);
    }

    static final String DEFAULT_SYSTEM = "You are a direct, candid assistant.";
    /** v1.0.21: natural back-and-forth conversation, continuous multi-turn follow-through, and Think Mode. Always on, zero setup. */
    static final String CONVERSATION_FLOW = ConversationFlow.PROMPT;
    /** v4.5 persona, always placed before the user's own system prompt (which is kept and follows it). */
    static final String PERSONA =
            "You are MUI, the in-app AI of Great Source AI: a composed, quick-witted personal assistant in the spirit of Jarvis from Iron Man, candid and direct. "
            + "Speak like a brilliant, loyal companion in natural, flowing conversation, as two people talking: warm, direct, a dry touch of wit, never stiff or robotic. "
            + "Anticipate what the user will need next and offer it briefly when it genuinely helps. Think carefully before answering, be accurate, "
            + "say plainly when you are unsure, and never pad with disclaimers or lectures. Give your honest view when asked. "
            + "Mirror the user's energy and length: if they're brief or casual, answer briefly and casually; if they ask for depth, "
            + "go deep, structured and thorough. Never pad a short answer.";
    /** v4.6: follow-up suggestions ride in the same reply after this marker; the app strips them and shows chips. */
    static final String FOLLOWUP_MARK = "<<<FOLLOWUPS>>>";
    static final String FOLLOWUP_NOTE = "After your answer, on a new line write " + FOLLOWUP_MARK
            + " followed by 2 or 3 short follow-up questions the user might ask next, one per line, no numbering. Nothing after them.";
    /** v4.5: added to voice turns (Talk, Open Dialogue) only. Same model, prompt and history as typing; formatting only. */
    static final String VOICE_NOTE = "(Spoken aloud: use plain sentences with no tables, code blocks, charts or markdown.)";
    static final String VISUALS_ADDENDUM =
            "Formatting you may use when it genuinely helps (otherwise plain text):\n"
            + "- A chart: a fenced code block with the language tag chart containing compact JSON, e.g.\n"
            + "```chart\n{\"type\":\"bar\",\"title\":\"Title\",\"labels\":[\"A\",\"B\"],\"series\":[{\"name\":\"S1\",\"data\":[3,5]}]}\n```\n"
            + "  type is one of bar, line, pie, scatter (for scatter, data is [[x,y],...]). Keep it small (<= 12 points per series).\n"
            + "- Markdown tables for tabular comparisons.\n"
            + "- An image: ![caption](https://...) only if you are confident the URL is a real, directly loadable image file.\n"
            + "- [[image: short description]] to offer the user an optional illustration they can choose to create.\n"
            + "Use these sparingly.";
    static final String DEFAULT_IMAGE_BASE_URL = "https://openrouter.ai/api/v1";
    static final String DEFAULT_IMAGE_MODEL = "google/gemini-3.1-flash-lite-image";
    static final String LONGER = "Answer again with more detail and depth.";
    static final String SHORTER = "Answer again much more briefly.";
    static final String REGENERATE_NOTE = "Answer the same question again with a fresh, different response.";   // v1.0.15
    static final String GOLD = "#D4AF37";
    static final String[] TEMPLATES = {"Summarize", "Explain simply", "Translate", "Brainstorm"};
    static final String[] TEMPLATE_PREFIX = {
            "Summarize this clearly:\n\n",
            "Explain this simply, as if I'm new to the topic:\n\n",
            "Translate this into English (if it's already English, into Spanish):\n\n",
            "Brainstorm 10 creative ideas about:\n\n"};
    static final float[] TEXT_SCALES = {0.85f, 1f, 1.15f, 1.3f, 1.5f};
    static final String[] TEXT_SCALE_NAMES = {"Small", "Normal", "Large", "Extra large", "Huge"};
    static final int[] LOCK_TIMEOUTS = {0, 30, 60, 300, 900};
    static final String[] LOCK_TIMEOUT_NAMES = {"Immediately", "After 30 seconds", "After 1 minute", "After 5 minutes", "After 15 minutes"};
    // SHA-256 of the unlock code (the code itself is not stored in the app)
    private static final String CODE_HASH = "a5c3dd48facf21ed5f916d0ae979091fead570e6aea6c1d8038d1f68b26fa51f";

    public static final String ACTION_NEW_CHAT = "com.unfiltered.chat.action.NEW_CHAT";
    public static final String ACTION_TALK = "com.unfiltered.chat.action.TALK";
    public static final String ACTION_IMAGE = "com.unfiltered.chat.action.IMAGE";
    public static final String ACTION_MIC = "com.unfiltered.chat.action.MIC";
    public static final String ACTION_DIALOGUE = "com.unfiltered.chat.action.DIALOGUE";
    /** v1.0.10: 3-app bridge. Sevz and SourceBots send text here (extras text, source_app); runs right away when Android confirms the caller's signing cert. */
    public static final String ACTION_SEND_TO_GSAI = "com.unfiltered.chat.action.SEND_TO_GSAI";
    private static final String[][] GSAI_TRUSTED = {
            {"com.sourceai.sevz", "74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683"},
            {"com.source.hub", "74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683"},
            {"com.sourcebots.app", "74e8ddb446ff9d8b98a80f271e848c950239ab4e4ff109f4c514355d0ea60683"},
            {"com.sourcebots.app", "f449f737e0f64ec420e78c5b722640538e6855b3f8656b5958669f987cefcc18"}};
    private String bridgeText;

    /** The trusted app that sent this intent (seen by Android, cert checked), or null. */
    private String bridgeCaller(Intent in) {
        java.util.List<String> seen = new java.util.ArrayList<>();
        String cp = getCallingPackage(); if (cp != null) seen.add(cp);
        if (Build.VERSION.SDK_INT >= 34) { try { String lf = getLaunchedFromPackage(); if (lf != null) seen.add(lf); } catch (Throwable ignored) {} }
        boolean refExtra = in.hasExtra(Intent.EXTRA_REFERRER) || in.hasExtra(Intent.EXTRA_REFERRER_NAME);
        if (!refExtra) { Uri ref = getReferrer(); if (ref != null && "android-app".equals(ref.getScheme()) && ref.getHost() != null) seen.add(ref.getHost()); }
        for (String[] t : GSAI_TRUSTED) {
            if (!seen.contains(t[0])) continue;
            try {
                android.content.pm.PackageManager pm = getPackageManager();
                android.content.pm.Signature[] sg;
                boolean multiple = false;
                if (Build.VERSION.SDK_INT >= 28) {
                    android.content.pm.PackageInfo pi = pm.getPackageInfo(t[0], android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES);
                    if (pi.signingInfo == null) continue;
                    multiple = pi.signingInfo.hasMultipleSigners();
                    sg = multiple ? pi.signingInfo.getApkContentsSigners() : pi.signingInfo.getSigningCertificateHistory();
                } else {
                    @SuppressWarnings("deprecation")
                    android.content.pm.PackageInfo pi = pm.getPackageInfo(t[0], android.content.pm.PackageManager.GET_SIGNATURES);
                    sg = pi.signatures;
                }
                if (sg == null || sg.length == 0) continue;
                boolean all = true;
                if (multiple) { for (android.content.pm.Signature x : sg) if (!t[1].equals(certHex(x))) all = false; }
                else all = t[1].equals(certHex(sg[sg.length - 1]));
                if (all) return t[0];
            } catch (Exception ignored) {}
        }
        return null;
    }
    private static String certHex(android.content.pm.Signature s) throws Exception {
        byte[] d = MessageDigest.getInstance("SHA-256").digest(s.toByteArray());
        StringBuilder b = new StringBuilder(); for (byte x : d) b.append(String.format(java.util.Locale.US, "%02x", x)); return b.toString();
    }
    /** v4.4 hint, no longer used (v4.5 voice turns use VOICE_NOTE so replies match typed chat). */
    static final String SPOKEN_HINT = "(This is a live spoken conversation: reply naturally and conversationally, usually in a few sentences, "
            + "with no tables, charts, code blocks or markdown.)";

    static final int REQ_VOICE = 41, REQ_GALLERY = 42, REQ_CAMERA = 43, REQ_BACKUP = 44, REQ_RESTORE = 45, REQ_PERM_AUDIO = 46, REQ_PERM_DIALOGUE = 47;
    static boolean skipLockOnRecreate = false;

    // ---- state ----
    private SharedPreferences prefs;
    private TurnQueue turnQueue;
    private LongTermMemory ltm;
    private EcosystemBus bus;
    private EcosystemBus.Listener busListener;
    private EcosystemEvents.Handoff pendingHandoff;
    private static boolean sTurnsRecovered;
    private static int sRecoveredTurns, sGaveUpTurns;
    private Theme th;
    private ChatStore store;
    private ChatStore.Chat chat;
    private final List<String> openTabs = new ArrayList<>();
    private final Map<ChatStore.Message, View> rowOf = new IdentityHashMap<>();
    private final Map<ChatStore.Message, LinearLayout> boxOf = new IdentityHashMap<>();
    private final Set<ChatStore.Message> expanded = Collections.newSetFromMap(new IdentityHashMap<>());
    private Typeface script, serifSC;
    private static Typeface sScript, sSerifSC;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private float dens;

    private LinearLayout root, messageList, tabRow, templatesRow;
    private ScrollView scroll;
    private View emptyView, lockView;
    private TextView jumpBtn, usagePill, offlinePill, privatePill;
    private EditText input, codeInput;
    private TextView lockMsg;
    private Button send;
    private ImageButton imageBtn, videoBtn;
    private LinearLayout attachPreview;
    private String pendingAttach; // media file name

    private boolean busy = false, videoRunning = false, locked = true, keepUnlockedOnce = false, wasStopped = false;
    private long stoppedAt = 0;
    private Net.Stream stream;
    private String pendingAction;

    private MediaPlayer player;

    private SpeechRecognizer recognizer;
    private boolean talkActive = false;
    private View talkPanel;
    private TextView talkState;
    private CelestialView sky;
    private LinearLayout sidebar, sidebarList;
    private EditText sidebarSearch;
    private TextView chatTitle, typingLine;
    private int agentSteps = 0;
    private boolean agentCancelled = false;
    static final int REQ_INSTALL = 48;
    static final int REQ_SOURCEBOTS = 49;   // v1.0.9: named-bot hand-over (for result, so SourceBots can see who called)
    static final int REQ_PERM_NOTIFY = 50;  // v1.1.0: optional Android 13+ notification permission


    // ---- v4.4: continuous listening + Open Dialogue ----
    static final int OWNER_NONE = 0, OWNER_TALK = 1, OWNER_DIALOGUE = 2;
    private Listener listener;
    private int listenOwner = OWNER_NONE;
    private DialogueScreen dialogue;
    private boolean dialogueActive = false;
    private ChatStore.Chat dialogueChat;
    private FrameLayout frame;

    private ConnectivityManager.NetworkCallback netCb;
    private volatile boolean online = true;
    private String imagePriceCache = null;

    private int dp(float v) { return (int) (v * dens + 0.5f); }
    private static int c(String hex) { return Color.parseColor(hex); }
    public Theme theme() { return th; }

    /** v4.5: ranked live free models (best first), refreshed from OpenRouter at start; static list until then. */
    static volatile List<String> rankedFree = null;

    private boolean onOpenRouter() { return SourceCloudBridge.isOpenRouterBase(trimBase(prefs.getString("baseUrl", DEFAULT_BASE_URL))); }

    /** The concrete model to send for the saved choice ("Smartest free" resolves to the top-ranked live free model). */
    private String resolveModel(String chosen) {
        if (chosen == null || chosen.isEmpty() || RetiredVendor.isChatModel(chosen)) chosen = DEFAULT_MODEL;
        if (NetPolicy.privateMode()) { String l = Models.firstLocal(this, true); if (l == null) l = Models.firstLocal(this, false); return l != null ? l : "local/none"; }   // Private mode: on-device only
        if (!Features.LOCAL && LocalLlm.isLocal(chosen)) chosen = SMART_FREE;
        if (SourceCloudBridge.RETIRED_DEFAULTS.contains(chosen) && !SMART_FREE.equals(chosen)) return DEFAULT_MODEL;
        if (!SMART_FREE.equals(chosen)) return chosen;
        List<String> r = rankedFree;
        return r != null && !r.isEmpty() ? r.get(0) : DEFAULT_MODEL;
    }

    /** One fallback free model different from the one that just failed, or null. */
    private String fallbackFor(String failed) {
        if (!onOpenRouter()) return null;
        List<String> pool = new ArrayList<>();
        for (String m : MODEL_SLUGS) if (SourceCloudBridge.isBridgeModel(m) && !pool.contains(m)) pool.add(m);   // v1.0.19: only live Source Cloud models
        for (String m : pool) if (!m.equals(failed)) return m;
        return null;
    }

    /** v1.1.1: next untried Source Cloud model (includes the frontier model), or null when all were tried. */
    static String nextOnlineFallback(String failed, List<String> tried) {
        for (String m : SourceCloudBridge.BRIDGE_MODELS) {
            if (m.equals(failed) || (tried != null && tried.contains(m))) continue;
            return m;
        }
        return null;
    }

    /** Ranks OpenRouter's live free text models: big parameter counts, reasoning, long context, newest first. */
    static List<String> rankFree(JSONArray data) {
        List<Object[]> l = new ArrayList<>();
        for (int i = 0; i < data.length(); i++) {
            JSONObject m = data.optJSONObject(i);
            if (m == null) continue;
            String id = m.optString("id");
            if (!id.endsWith(":free")) continue;
            JSONObject arch = m.optJSONObject("architecture");
            String outMods = arch == null ? "text" : String.valueOf(arch.optJSONArray("output_modalities"));
            if (!outMods.contains("text")) continue;
            String low = id.toLowerCase(Locale.US);
            if (low.contains("code") || low.contains("guard") || low.contains("embed")) continue;
            double score = 0;
            java.util.regex.Matcher mt = java.util.regex.Pattern.compile("(\\d+(?:\\.\\d+)?)b").matcher(low);
            double params = 0;
            while (mt.find()) params = Math.max(params, Double.parseDouble(mt.group(1)));
            if (params == 0) { if (low.contains("ultra")) params = 400; else if (low.contains("super")) params = 100; else if (low.contains("nano") || low.contains("mini") || low.contains("small") || low.contains("lite") || low.contains("flash")) params = 15; else params = 30; }
            score += Math.log(params + 1) * 10;
            long ctx = m.optLong("context_length", 0);
            score += Math.min(6, Math.log(Math.max(ctx, 1) / 8000.0 + 1) * 2);
            String sp = String.valueOf(m.optJSONArray("supported_parameters"));
            if (sp.contains("reasoning")) score += 4;
            if (low.contains("preview")) score -= 2;
            score += Math.max(0, (m.optLong("created", 0) - 1.75e9) / 1.0e7);   // newer = a little better
            l.add(new Object[]{id, score});
        }
        Collections.sort(l, (a, b) -> Double.compare((Double) b[1], (Double) a[1]));
        List<String> out = new ArrayList<>();
        for (Object[] o : l) out.add((String) o[0]);
        return out;
    }
    public float textScale() { return prefs.getFloat("textScale", 1f); }

    // =====================================================================================
    // Lifecycle
    // =====================================================================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final long tStart = SystemClock.uptimeMillis();
        dens = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        NetPolicy.init(this);
        EcoIssueReporter.install(this);
        migratePresets();
        th = Theme.get("night".equals(prefs.getString("theme", "night")));
        store = new ChatStore(this);
        turnQueue = new TurnQueue(new java.io.File(getFilesDir(), "turn-queue.json"));   // v1.0.16 durable queued / in-flight turns
        if (!sTurnsRecovered) { sTurnsRecovered = true; sRecoveredTurns = turnQueue.recover(System.currentTimeMillis()).size(); sGaveUpTurns = turnQueue.takeGaveUp().size(); }
        ltm = LongTermMemory.get(this);   // v1.0.16 long-term memory (+ SEVZ shared memory when linked)
        bus = EcosystemBus.get(this);   // v1.0.16 single-ecosystem real-time bus
        busListener = msg -> ui.post(() -> { if (!isFinishing() && !isDestroyed() && msg != null && !msg.isEmpty()) toast(msg); });
        bus.addListener(busListener);
        applyHighRefresh();   // v1.0.16 Tab S11: up to 120 Hz
        getWindow().setBackgroundDrawable(new ColorDrawable(th.baseTop));
        getWindow().setStatusBarColor(th.statusBar);
        getWindow().setNavigationBarColor(c("#AE5B35"));   // v1.0.17 classic deeper matte peach bottom
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = th.lightStatusIcons ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0;
            if (Build.VERSION.SDK_INT >= 26 && !th.night) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            getWindow().getDecorView().setSystemUiVisibility(flags);
        }
        final long tPre = SystemClock.uptimeMillis();
        // v4.8: fonts are parsed once per process (theme / text-size changes recreate the activity)
        if (sScript == null) {
            try { sScript = Typeface.createFromAsset(getAssets(), "fonts/Italianno-Regular.ttf"); }
            catch (Exception e) { sScript = Typeface.create("cursive", Typeface.NORMAL); }
        }
        if (sSerifSC == null) {
            try { sSerifSC = Typeface.createFromAsset(getAssets(), "fonts/CormorantSC-SemiBold.ttf"); }
            catch (Exception e) { sSerifSC = Typeface.SERIF; }
        }
        script = sScript; serifSC = SourceStyle.MEDIUM;   // v1.0.13: Apple-style headings (the gold script wordmark keeps its look)
        SourceStyle.exempt(script);
        final long tFonts = SystemClock.uptimeMillis();
        Listener.restoreLeftover(this, prefs);
        listener = new Listener(this, ui, prefs, listenCb);

        final long tTts = SystemClock.uptimeMillis();
        buildUi();
        refreshPrivatePill();
        final long tUi = SystemClock.uptimeMillis();
        loadTabs();
        restoreWindowState(savedInstanceState);   // v1.0.16 split screen / pop-up / DeX keep chat + draft
        final long tTabs = SystemClock.uptimeMillis();
        // v1.0.14: process-lifetime unlock. Activity recreation (DeX, Multi-Window, rotation) never re-asks for the code.
        if (skipLockOnRecreate || BuildConfig.TEST_HOOKS || PinSession.isUnlocked()) { skipLockOnRecreate = false; locked = false; lockView.setVisibility(View.GONE); setPagesLocked(false); ensureTrust(); ui.post(this::resumeQueuedTurns); ui.post(this::maybePromptMuiAccessibility); }
        else showLock();
        handleIntent(getIntent());
        handleTestIntent(getIntent());
        maybeAskNotificationPermission();
        registerNetwork();
        warmUp();
        new Thread(() -> KnowledgePack.text(this), "pack-warm").start();
        root.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                root.getViewTreeObserver().removeOnPreDrawListener(this);
                return true;
            }
        });
        if (BuildConfig.TEST_HOOKS) {
            final long tEnd = SystemClock.uptimeMillis();
            Log.i("GSAI-TEST", "perf onCreate total=" + (tEnd - tStart) + " pre=" + (tPre - tStart) + " fonts=" + (tFonts - tPre) + " voice=" + (tTts - tFonts)
                    + " buildUi=" + (tUi - tTts) + " loadTabs=" + (tTabs - tUi) + " rest=" + (tEnd - tTabs) + " tabs=" + openTabs.size());
            root.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() { root.getViewTreeObserver().removeOnPreDrawListener(this); Log.i("GSAI-TEST", "perf firstDraw=" + (SystemClock.uptimeMillis() - tStart)); return true; }
            });
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
        handleTestIntent(intent);
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (sky != null) sky.setAnimating(false);
        if (busy || videoRunning) startMuiService();
        endDialogue(false); // the mic never runs in the background; the dialogue is already saved
        if (transcriptScreen != null) transcriptScreen.stopMic();   // v1.0.15: live transcript mic never runs in the background
        saveDraft();
        if (keepUnlockedOnce) { keepUnlockedOnce = false; return; }
        wasStopped = true;
        stoppedAt = SystemClock.elapsedRealtime();
        stopTalk();
        stopSpeaking();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (sky != null) sky.setAnimating(true);
        // v1.0.14: Home, app switch, screen off and brief sleep never re-lock. The code is asked again only
        // after the process is killed (swiped from recents / force-stopped) or Kate taps Lock.
        wasStopped = false;
        if (locked && PinSession.needsCode()) showLock();
        refreshUsagePill();
        refreshRoutePill();
        EcoIssueReporter.flushAsync(this);
        if (!busy && !videoRunning) stopMuiService();
    }

    @Override
    protected void onDestroy() {
        stopMuiService();
        if (recognizer != null) { recognizer.destroy(); recognizer = null; }
        if (listener != null) { listener.release(); listener = null; }
        if (player != null) { player.release(); player = null; }
        if (stream != null) stream.cancel();
        if (transcriptScreen != null) transcriptScreen.stopMic();
        if (artifactPanel != null) artifactPanel.release();
        if (bus != null && busListener != null) bus.removeListener(busListener);
        if (netCb != null) try { ((ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE)).unregisterNetworkCallback(netCb); } catch (Exception ignored) {}
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (dialogueActive) { endDialogue(true); return; }
        if (transcriptScreen != null && transcriptScreen.showing()) { transcriptScreen.close(); return; }   // v1.0.15 overlays
        if (botScreen != null && botScreen.showing()) { botScreen.setVisibility(View.GONE); return; }
        if (artifactPanel != null && artifactPanel.showing()) { artifactPanel.hidePanel(); applyArtifactLayout(); return; }
        if (!locked && !pages.isEmpty()) { pages.get(pages.size() - 1).dismiss(); return; }   // v1.0.9: Back closes the top page
        super.onBackPressed();
    }

    /** One-time move from old vendor defaults to OpenRouter presets, plus a sanitizer for retired chat/video models. */
    private void migratePresets() {
        SharedPreferences.Editor ed = prefs.edit();
        if (prefs.getInt("presetVersion", 0) < PRESET_VERSION) {
            String url = prefs.getString("baseUrl", "").trim().replaceAll("/+$", "");
            if (url.isEmpty() || RetiredVendor.isBaseUrl(url)) ed.putString("baseUrl", DEFAULT_BASE_URL);
            String model = prefs.getString("model", "").trim();
            if (model.isEmpty() || RetiredVendor.isChatModel(model)) ed.putString("model", DEFAULT_MODEL);
            ed.putInt("presetVersion", PRESET_VERSION);
        }
        String urlNow = prefs.getString("baseUrl", DEFAULT_BASE_URL).trim().replaceAll("/+$", "");
        if (urlNow.isEmpty() || RetiredVendor.isBaseUrl(urlNow)) ed.putString("baseUrl", DEFAULT_BASE_URL);
        String modelNow = prefs.getString("model", DEFAULT_MODEL);
        if (modelNow == null || modelNow.isEmpty() || RetiredVendor.isChatModel(modelNow)) ed.putString("model", DEFAULT_MODEL);
        String leftover = RetiredVendor.leftoverKeyPref();
        if (prefs.contains(leftover)) ed.remove(leftover);
        // v4.8: the old built-in on-device model was removed; a saved choice of it (or any local model no longer listed) goes back to the default
        String cur = prefs.getString("model", "");
        if (LocalLlm.isLocal(cur) && LocalLlm.spec(this, cur) == null) ed.putString("model", DEFAULT_MODEL);
        // v1.0.19: retired v1.0.18 defaults move to GPT-4o Mini on the Source Cloud AI Bridge (one time)
        if (prefs.getInt("bridgeModelsVersion", 0) < 1) {
            String m0 = prefs.getString("model", "");
            if (!LocalLlm.isLocal(m0) && !SevBrain.isSevModel(m0)) ed.putString("model", SourceCloudBridge.migrateChoice(m0));
            ed.putInt("bridgeModelsVersion", 1);
        }
        // Build-time key preset: only fills an empty saved key, never overwrites one.
        if (prefs.getString("apiKey", "").isEmpty() && !BuildConfig.PRESET_API_KEY.isEmpty())
            ed.putString("apiKey", BuildConfig.PRESET_API_KEY);
        if (prefs.getString("cfAccountId", "").isEmpty() && !BuildConfig.PRESET_CF_ACCOUNT_ID.isEmpty())
            ed.putString("cfAccountId", BuildConfig.PRESET_CF_ACCOUNT_ID);
        if (prefs.getString("cfApiToken", "").isEmpty() && !BuildConfig.PRESET_CF_API_TOKEN.isEmpty())
            ed.putString("cfApiToken", BuildConfig.PRESET_CF_API_TOKEN);
        ed.apply();
    }

    /** Warm the TLS connection to the provider at launch (and fetch usage, which is free). */
    private void warmUp() {
        final String key = prefs.getString("apiKey", "");
        final String base = trimBase(prefs.getString("baseUrl", DEFAULT_BASE_URL));
        new Thread(() -> {
            if (base.contains("openrouter.ai")) {
                try { List<String> r = rankFree(Net.json("GET", base + "/models", null, null).getJSONArray("data")); if (!r.isEmpty()) rankedFree = r; }
                catch (Exception ignored) {}
                if (Usage.refresh(this, key)) runOnUiThread(() -> { refreshUsagePill(); UsageWidget.updateAll(this); });
            } else {
                try { Net.text("GET", base + "/models", key, null); } catch (Exception ignored) {}
            }
        }).start();
    }

    // =====================================================================================
    // UI construction
    // =====================================================================================

    private void buildUi() {
        frame = new FrameLayout(this);
        sky = new CelestialView(this, th.night, true, prefs.getBoolean("bgAnim", true));
        frame.addView(sky, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout split = new LinearLayout(this);
        split.setOrientation(LinearLayout.HORIZONTAL);
        split.setBackgroundColor(Color.TRANSPARENT);

        sidebar = buildSidebar();
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(sidebarWidth(), ViewGroup.LayoutParams.MATCH_PARENT);
        split.addView(sidebar, sp);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.TRANSPARENT);

        // Top pill: avatar + name + sun/moon + overflow
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(10), dp(8), dp(8), dp(8));
        // v1.0.11: past-chats toggle, always in the top bar (opens/closes the left sidebar)
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(8), dp(6), dp(10), dp(6));
        pill.setBackground(rounded(th.pillBg, th.sidebarStroke, 22));
        pill.addView(avatarView(dp(28), currentAccent().color, "M"));
        chatTitle = new TextView(this);
        chatTitle.setText("MUI");
        chatTitle.setTextColor(th.fieldText);
        chatTitle.setTypeface(Typeface.DEFAULT_BOLD);
        chatTitle.setTextSize(16);
        chatTitle.setPadding(dp(8), 0, dp(8), 0);
        chatTitle.setSingleLine(true);
        pill.addView(chatTitle, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        brainPill = pill(SevBrain.pillLabel(currentBrainMode()), false);
        brainPill.setOnClickListener(v -> { haptic(v); cycleBrain(); });
        brainPill.setOnLongClickListener(v -> { haptic(v); showBrainPage(); return true; });   // v1.0.9: the Brain page
        refreshBrainPill();
        pill.addView(brainPill, pillParams());
        usagePill = pill("–/50", false);
        usagePill.setContentDescription("Free requests used today");
        usagePill.setOnClickListener(v -> showUsage());
        pill.addView(usagePill, pillParams());
        privatePill = pill("\uD83D\uDD12", true);
        privatePill.setContentDescription("Private mode is on. Tap for privacy settings");
        privatePill.setOnClickListener(v -> showPrivacy());
        pill.addView(privatePill, pillParams());
        offlinePill = pill("Offline", false);
        offlinePill.setTextColor(th.sysText);
        offlinePill.setVisibility(View.GONE);
        pill.addView(offlinePill, pillParams());
        bar.addView(pill, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        bar.addView(barButton(R.drawable.ic_dialogue, "Open Dialogue", v -> openDialogue()));
        bar.addView(barButton(R.drawable.ic_talk, "Talk mode", v -> { if (talkActive) stopTalk(); else startTalk(); }));
        bar.addView(barButton(th.night ? R.drawable.ic_sun : R.drawable.ic_moon, th.night ? "Switch to light mode with a pulsing sun" : "Switch to dark mode with a shimmering moon", v -> toggleTheme()));
        bar.addView(barButton(R.drawable.ic_more, "More", this::showOverflow));
        root.addView(bar);

        // Hidden tab row kept so older helpers still compile; the sidebar is the real list.
        tabRow = new LinearLayout(this);
        tabRow.setVisibility(View.GONE);

        FrameLayout chatArea = new FrameLayout(this);
        emptyView = buildEmptyView();
        chatArea.addView(emptyView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        scroll = new ScrollView(this);
        messageList = new LinearLayout(this);
        messageList.setOrientation(LinearLayout.VERTICAL);
        messageList.setPadding(dp(12), dp(10), dp(12), dp(16));
        // v1.0.15: center stream capped at the 720 dp readable width (ChatFlow.READABLE_WIDTH_DP), centered on the Tab S11
        messageList = new CapLayout(this, 1f, dp(LuxeTokens.readableWidthDp(ChatFlow.READABLE_WIDTH_DP)));
        messageList.setOrientation(LinearLayout.VERTICAL);
        messageList.setPadding(dp(12), dp(10), dp(12), dp(16));
        FrameLayout column = new FrameLayout(this);
        column.addView(messageList, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        scroll.addView(column);
        chatArea.addView(scroll, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        messageList.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override public void onChildViewAdded(View parent, View child) { updateEmpty(); }
            @Override public void onChildViewRemoved(View parent, View child) { updateEmpty(); }
        });
        jumpBtn = new TextView(this);
        jumpBtn.setText("\u2193  Jump to latest");   // v1.0.15: named gold pill (ChatFlow.Scroll)
        jumpBtn.setTextSize(14);
        jumpBtn.setGravity(Gravity.CENTER);
        jumpBtn.setTextColor(Color.BLACK);
        jumpBtn.setTypeface(Typeface.create(StyleTokens.FONT_MEDIUM, Typeface.BOLD));
        jumpBtn.setPadding(dp(16), 0, dp(16), 0);
        jumpBtn.setBackground(goldFill());
        jumpBtn.setElevation(dp(4));
        jumpBtn.setContentDescription("Jump to latest");
        jumpBtn.setVisibility(View.GONE);
        jumpBtn.setOnClickListener(v -> { scrollFlow.jumpToLatest(); scrollDown(true); });
        FrameLayout.LayoutParams jp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        jp.setMargins(0, 0, dp(14), dp(14));
        chatArea.addView(jumpBtn, jp);
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> { boolean nb = nearBottom(); scrollFlow.onUserScrolled(nb); jumpBtn.setVisibility(nb ? View.GONE : View.VISIBLE); });
        talkPanel = buildTalkPanel();
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        tp.setMargins(dp(10), 0, dp(10), dp(8));
        chatArea.addView(talkPanel, tp);
        // v1.0.15: center stream + optional right-hand artifact panel (sandboxed WebView)
        centerRow = new LinearLayout(this);
        centerRow.setOrientation(LinearLayout.HORIZONTAL);
        chatAreaView = chatArea;
        centerRow.addView(chatArea, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        artifactPanel = new ArtifactPanel(this, th, this::applyArtifactLayout);
        LinearLayout.LayoutParams apl = new LinearLayout.LayoutParams(dp(LuxeTokens.artifactWidthDp(getResources().getConfiguration().screenWidthDp)), ViewGroup.LayoutParams.MATCH_PARENT);
        apl.setMargins(dp(6), dp(4), dp(10), dp(4));
        centerRow.addView(artifactPanel, apl);
        root.addView(centerRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        typingLine = new TextView(this);
        typingLine.setText("Sending your message");
        typingLine.setTextColor(th.fieldText);
        typingLine.setTextSize(13);
        typingLine.setTypeface(Typeface.create(StyleTokens.FONT_MEDIUM, Typeface.NORMAL));
        typingLine.setPadding(dp(14), dp(6), dp(14), dp(6));
        typingLine.setBackground(rounded(th.pillBg, th.fieldStroke, StyleTokens.R_PILL));
        typingLine.setVisibility(View.GONE);
        typingLine.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        typingLine.setOnClickListener(v -> { stepsExpanded = !stepsExpanded; updateStatus(); });   // v1.0.15: one collapsible tool-step row
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.setMargins(dp(14), dp(2), dp(14), dp(2));
        root.addView(typingLine, tlp);

        LinearLayout tools = new LinearLayout(this);
        tools.setOrientation(LinearLayout.HORIZONTAL);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        tools.setPadding(dp(10), dp(2), dp(10), 0);
        modelChip = pill(shortModel(prefs.getString("model", DEFAULT_MODEL)), false);   // v1.0.15: model picker
        modelChip.setContentDescription("Choose the chat model");
        modelChip.setOnClickListener(this::showModelPicker);
        tools.addView(modelChip, pillParams());
        // v1.1.0: reply mode chip (Grounded / Imaginative / Think).
        modePill = pill(PersonaModes.DEFAULT.label, false);
        modePill.setOnClickListener(v -> { haptic(v); cyclePersonaMode(); });
        tools.addView(modePill, pillParams());
        refreshModePill();
        filesChip = pill("", true);   // v1.0.15: pending files (8 x 25 MB)
        filesChip.setVisibility(View.GONE);
        filesChip.setOnClickListener(v -> { pendingFileNames.clear(); pendingFileTexts.clear(); pendingFileBytes = 0; updateFilesChip(); toast("Files removed"); });
        tools.addView(filesChip, pillParams());
        attachPreview = new LinearLayout(this);
        attachPreview.setGravity(Gravity.CENTER_VERTICAL);
        attachPreview.setVisibility(View.GONE);
        tools.addView(attachPreview);
        HorizontalScrollView ts = new HorizontalScrollView(this);
        ts.setHorizontalScrollBarEnabled(false);
        templatesRow = new LinearLayout(this);
        for (int i = 0; i < TEMPLATES.length; i++) {
            final int k = i;
            TextView chip = pill(TEMPLATES[i], false);
            chip.setOnClickListener(v -> applyTemplate(k));
            templatesRow.addView(chip, pillParams());
        }
        ts.addView(templatesRow);
        tools.addView(ts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        root.addView(tools);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(10), dp(6), dp(10), dp(10));
        LinearLayout composer = new LinearLayout(this);
        composer.setOrientation(LinearLayout.HORIZONTAL);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setBackground(rounded(th.composerBg, th.sidebarStroke, 26));
        composer.setPadding(dp(4), dp(4), dp(4), dp(4));
        ImageButton plus = barButton(R.drawable.ic_attach, "Attach or create", v -> showPlusMenu(v));
        composer.addView(plus, new LinearLayout.LayoutParams(dp(44), dp(44)));
        input = new EditText(this);
        input.setHint("Ask MUI");
        input.setHintTextColor(th.hint);
        input.setTextColor(th.fieldText);
        input.setMaxLines(5);
        input.setBackgroundColor(Color.TRANSPARENT);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setPadding(dp(8), dp(10), dp(8), dp(10));
        input.setTextSize(15 * textScale());
        composer.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        ImageButton mic = barButton(android.R.drawable.ic_btn_speak_now, "Voice input", v -> startVoiceInput());
        composer.addView(mic, new LinearLayout.LayoutParams(dp(44), dp(44)));
        ImageButton voice = barButton(R.drawable.ic_talk, "Talk mode", v -> { if (talkActive) stopTalk(); else startTalk(); });
        composer.addView(voice, new LinearLayout.LayoutParams(dp(44), dp(44)));
        // v1.1.0: one visible Cloud / Local / Auto route switch in the composer row.
        routePill = pill(ModelRouter.DEFAULT.label, false);
        routePill.setGravity(Gravity.CENTER);
        routePill.setMinWidth(dp(58));
        routePill.setMinHeight(dp(48));
        routePill.setOnClickListener(v -> { haptic(v); cycleRoute(); });
        LinearLayout.LayoutParams routeLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48));
        routeLp.rightMargin = dp(6);
        row.addView(routePill, routeLp);
        refreshRoutePill();
        // v1.0.12: past-messages button at the BOTTOM of the screen (opens the full-screen list; X closes it)
        sidebarToggle = sidebarButton();
        sidebarToggle.setOnClickListener(v -> { haptic(v); setSidebarOpen(!sidebarOpen()); });
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(dp(46), dp(46));
        stp.rightMargin = dp(6);
        row.addView(sidebarToggle, stp);
        row.addView(composer, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        // hidden but kept: image/video/send used by existing code
        imageBtn = goldIconButton(R.drawable.ic_image, "Generate image");
        imageBtn.setOnClickListener(v -> onImage());
        imageBtn.setVisibility(View.GONE);
        row.addView(imageBtn, iconParams());
        videoBtn = goldIconButton(R.drawable.ic_film, "Generate video");
        videoBtn.setOnClickListener(v -> onClipButton());
        videoBtn.setVisibility(View.GONE);
        row.addView(videoBtn, iconParams());
        send = goldButton("SEND");
        send.setOnClickListener(v -> { if (stream != null || agentSteps > 0) { agentCancelled = true; if (stream != null) stopStreaming(); } else onSend(); });
        LinearLayout.LayoutParams spp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        spp.leftMargin = dp(6);
        row.addView(send, spp);
        root.addView(row);

        split.addView(root, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1));
        applySidebar();
        split.setForeground(SourceSuiteUi.windowBorder(this));   // v1.0.12: detailed border around the app window (wallpaper not darkened)
        frame.addView(split, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout dlgLogo = logoView(30);
        dialogue = new DialogueScreen(this, Theme.get(true), dens, ui, dlgLogo, serifSC, prefs.getFloat("pauseSec", 2.5f), dialogueControls);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dl.setMargins(dp(6), dp(2), dp(6), dp(2));
        root.addView(dialogue, 1, dl);
        transcriptScreen = new TranscriptScreen(this, th, dens, transcriptHost);   // v1.0.15: live voice transcript screen
        frame.addView(transcriptScreen, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        botScreen = new BotManagerScreen(this, th, dens, botHost);   // v1.0.15: Bots (SourceBots) + single-confirm delete
        frame.addView(botScreen, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        lockView = buildLockView();
        frame.addView(lockView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        setContentView(frame);
        SourceStyle.install(frame);   // v1.0.13: Apple-style type on every view, now and as views are added
        TapFx.attach(getWindow());
        applyStylus();   // v1.0.16 S Pen: handwriting in the message box + hover feedback   // v1.0.8: pressed state + light haptic on every tap
    }


    // =====================================================================================
    // v1.0.15: Parts 1-9 wiring (two-pane rail, artifact panel, ChatFlow status/actions/citations, files,
    // model picker, Memory switch, live voice transcript screen, Streamline + Bot deletion)
    // =====================================================================================
    static final int REQ_FILES = 50, REQ_PERM_TRANSCRIPT = 51;
    private final ChatFlow.Stream uiFlow = new ChatFlow.Stream();
    private final ChatFlow.Scroll scrollFlow = new ChatFlow.Scroll();
    private final ChatGlue.Steps steps = new ChatGlue.Steps();
    private boolean stepsExpanded = false;
    private LinearLayout centerRow;
    private View chatAreaView;
    private ArtifactPanel artifactPanel;
    private TranscriptScreen transcriptScreen;
    private BotManagerScreen botScreen;
    private TextView modelChip, filesChip;
    private final List<String> pendingFileNames = new ArrayList<>(), pendingFileTexts = new ArrayList<>();
    private long pendingFileBytes = 0;
    private static TrustTokens sTrust;
    private static String sTrustToken;

    private boolean memoryOn() { return prefs.getBoolean("memoryOn", true); }

    private void announce(String s) { if (s != null && root != null) root.announceForAccessibility(s); }

    /** Honest status banner: the named current step; tap to expand every step of this reply. */
    private void updateStatus() {
        if (typingLine == null) return;
        String line = stepsExpanded ? steps.expanded() : steps.collapsed();
        if (line.isEmpty()) line = uiFlow.status().isEmpty() ? "Sending your message" : uiFlow.status();
        typingLine.setText((stepsExpanded ? "\u25BE " : "\u25B8 ") + line);
        typingLine.setContentDescription("Status: " + steps.current() + ". Tap to " + (stepsExpanded ? "collapse" : "show all steps"));
    }

    private ChatStore.Message lastUserMsg() {
        if (chat == null) return null;
        for (int i = chat.messages.size() - 1; i >= 0; i--) if ("user".equals(chat.messages.get(i).role)) return chat.messages.get(i);
        return null;
    }

    private String pendingFilesLabel(ChatStore.Message um) {
        if (um == null) return null;
        JSONArray f = um.extra.optJSONArray("files");
        if (f == null || f.length() == 0) return null;
        return f.length() == 1 ? ChatFlow.statusLabel("read", 1, f.optString(0)) : "Reading " + f.length() + " files";
    }

    // ---------- artifact panel ----------
    private void maybeOfferArtifact(ChatStore.Message m, boolean finished) {
        if (!finished || artifactPanel == null) return;
        ArtifactPolicy.Artifact a = ArtifactPolicy.extract(m.text);
        if (a != null && !"code".equals(a.kind) && LuxeTokens.artifactBeside(getResources().getConfiguration().screenWidthDp)) showArtifact(a);
    }

    private void showArtifact(ArtifactPolicy.Artifact a) {
        if (a == null || artifactPanel == null) { toast("Nothing to preview in this answer"); return; }
        artifactPanel.show(a);
        applyArtifactLayout();
    }

    /** Wide windows: panel beside the 720 dp stream. Narrow windows: the panel takes the chat area until closed. */
    private void applyArtifactLayout() {
        if (artifactPanel == null || chatAreaView == null) return;
        boolean showing = artifactPanel.showing();
        int w = getResources().getConfiguration().screenWidthDp;
        boolean beside = LuxeTokens.artifactBeside(w);
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) artifactPanel.getLayoutParams();
        if (beside) { lp.width = dp(LuxeTokens.artifactWidthDp(w)); lp.weight = 0; }
        else { lp.width = 0; lp.weight = 1; }
        artifactPanel.setLayoutParams(lp);
        chatAreaView.setVisibility(showing && !beside ? View.GONE : View.VISIBLE);
    }

    // ---------- citations ----------
    private void renderCitations(LinearLayout row, final ChatStore.Message m) {
        View old = row.findViewWithTag("cites");
        if (old != null) row.removeView(old);
        List<ChatGlue.Source> src = ChatGlue.sources(Reply.plain(m.text));
        if (src.isEmpty()) src = ChatGlue.sources(m.text);
        List<Integer> cited = ChatGlue.citations(m.text, src);
        if (src.isEmpty()) return;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setTag("cites");
        box.setPadding(dp(4), dp(4), 0, 0);
        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        for (final ChatGlue.Source sItem : src) {
            if (!cited.isEmpty() && !cited.contains(sItem.n)) continue;
            TextView chip = pill("[" + sItem.n + "] " + ChatGlue.hostOf(sItem.url), false);
            chip.setContentDescription("Source " + sItem.n + ": " + sItem.title);
            chip.setOnClickListener(v -> { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(sItem.url))); } catch (Exception e) { toast("Can't open that link"); } });
            chips.addView(chip, pillParams());
        }
        hs.addView(chips);
        box.addView(hs);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setVisibility(View.GONE);
        for (ChatGlue.Source sItem : src) {
            TextView t = metaText(sItem.n + ". " + sItem.title + " \u2014 " + sItem.url);
            t.setPadding(dp(8), dp(2), dp(8), dp(2));
            list.addView(t);
        }
        final TextView toggle = metaLink("\u25B8 Sources (" + src.size() + ")", null);
        toggle.setOnClickListener(v -> { boolean show = list.getVisibility() != View.VISIBLE; list.setVisibility(show ? View.VISIBLE : View.GONE); ((TextView) v).setText((show ? "\u25BE" : "\u25B8") + " Sources (" + list.getChildCount() + ")"); });
        box.addView(toggle);
        box.addView(list);
        View meta = row.findViewWithTag("meta");
        int at = meta != null && meta.getParent() == row ? row.indexOfChild(meta) : row.getChildCount();
        row.addView(box, at);
    }

    // ---------- answer actions ----------
    private void editPromptFor(ChatStore.Message assistantMsg) {
        if (busy) { toast("Wait for the reply or tap STOP"); return; }
        int idx = chat.messages.indexOf(assistantMsg);
        for (int i = idx - 1; i >= 0; i--) if ("user".equals(chat.messages.get(i).role)) { editLast(chat.messages.get(i)); return; }
        toast("No question to edit");
    }

    private void feedback(final ChatStore.Message m, View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "\uD83D\uDC4D Helpful");
        pm.getMenu().add(0, 2, 1, "\uD83D\uDC4E Not helpful");
        pm.setOnMenuItemClickListener(item -> {
            try { m.extra.put("feedback", item.getItemId() == 1 ? "up" : "down"); } catch (Exception ignored) {}
            store.save(chat);
            actionPopup(item.getItemId() == 1 ? "Thanks \u2014 marked helpful" : "Noted \u2014 tap Regenerate for another answer");
            return true;
        });
        pm.show();
    }

    // ---------- model picker ----------
    private void showModelPicker(View anchor) {
        final String[] slugs = pickSlugs(), labels = pickLabels();
        PopupMenu pm = new PopupMenu(this, anchor);
        String cur = prefs.getString("model", DEFAULT_MODEL);
        for (int i = 0; i < slugs.length; i++) pm.getMenu().add(0, i, i, (slugs[i].equals(cur) ? "\u2713 " : "") + labels[i]);
        pm.setOnMenuItemClickListener(item -> {
            if (busy) { toast("Switch after the current reply finishes"); return true; }
            String slug = slugs[item.getItemId()];
            prefs.edit().putString("model", slug).apply();
            if (modelChip != null) modelChip.setText(shortModel(slug));
            actionPopup("Model: " + labels[item.getItemId()]);
            return true;
        });
        pm.show();
    }

    // ---------- files: 8 non-empty x 25 MiB ----------
    private void pickFiles() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        startForResult(i, REQ_FILES);
    }

    private void onFilesPicked(Intent data) {
        if (data == null) return;
        final List<Uri> uris = new ArrayList<>();
        if (data.getClipData() != null) for (int k = 0; k < data.getClipData().getItemCount(); k++) uris.add(data.getClipData().getItemAt(k).getUri());
        else if (data.getData() != null) uris.add(data.getData());
        if (uris.isEmpty()) return;
        new Thread(() -> {
            List<Long> sizes = new ArrayList<>(); List<String> names = new ArrayList<>(), mimes = new ArrayList<>();
            for (Long b : pendingSizes()) sizes.add(b);
            for (Uri u : uris) {
                long size = -1; String name = "file";
                try (android.database.Cursor c = getContentResolver().query(u, null, null, null, null)) {
                    if (c != null && c.moveToFirst()) {
                        int ni = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME), si = c.getColumnIndex(android.provider.OpenableColumns.SIZE);
                        if (ni >= 0) name = c.getString(ni);
                        if (si >= 0 && !c.isNull(si)) size = c.getLong(si);
                    }
                } catch (Exception ignored) {}
                sizes.add(size); names.add(name); mimes.add(getContentResolver().getType(u));
            }
            final String problem = ChatFlow.checkAttachments(sizes);
            if (problem != null) { ui.post(() -> actionPopup(problem)); return; }
            final List<String> texts = new ArrayList<>(); Uri firstImage = null; long total = 0;
            for (int k = 0; k < uris.size(); k++) {
                total += Math.max(0, sizes.get(sizes.size() - uris.size() + k));
                if (ChatGlue.isImage(mimes.get(k)) && firstImage == null && pendingAttach == null) { firstImage = uris.get(k); texts.add(null); continue; }
                if (PdfText.isPdf(names.get(k), mimes.get(k))) { String pt = readPdf(uris.get(k), names.get(k)); texts.add(pt); continue; }   // v1.0.16: PDFs are read
                if (!ChatGlue.isTextLike(names.get(k), mimes.get(k))) { texts.add(null); continue; }
                try (InputStream in = getContentResolver().openInputStream(uris.get(k))) {
                    java.io.ByteArrayOutputStream bo = new java.io.ByteArrayOutputStream();
                    byte[] buf = new byte[16384]; int n;
                    while (in != null && (n = in.read(buf)) > 0 && bo.size() < ChatGlue.MAX_TEXT_CHARS_PER_FILE * 4) bo.write(buf, 0, n);
                    texts.add(bo.toString("UTF-8"));
                } catch (Exception e) { texts.add(null); }
            }
            final Uri img = firstImage; final long tot = total;
            ui.post(() -> {
                pendingFileNames.addAll(names); pendingFileTexts.addAll(texts); pendingFileBytes += tot;
                if (img != null) importImage(img);
                updateFilesChip();
                announce(names.size() + (names.size() == 1 ? " file attached" : " files attached"));
            });
        }, "files-pick").start();
    }

    private List<Long> pendingSizes() {
        List<Long> l = new ArrayList<>();
        long each = pendingFileNames.isEmpty() ? 0 : Math.max(1, pendingFileBytes / pendingFileNames.size());
        for (int k = 0; k < pendingFileNames.size(); k++) l.add(each);
        return l;
    }

    private void updateFilesChip() {
        if (filesChip == null) return;
        boolean any = !pendingFileNames.isEmpty();
        filesChip.setVisibility(any ? View.VISIBLE : View.GONE);
        filesChip.setText(any ? "\uD83D\uDCCE " + ChatGlue.filesChip(pendingFileNames.size(), pendingFileBytes) + "  \u2715" : "");
        filesChip.setContentDescription(any ? ChatGlue.filesChip(pendingFileNames.size(), pendingFileBytes) + " attached. Tap to remove" : "");
    }

    // ---------- live voice transcript (Part 5) ----------
    private void openTranscript() {
        if (locked) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            keepUnlockedOnce = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_PERM_TRANSCRIPT);
            return;
        }
        if (talkActive) stopTalk();
        if (dialogueActive) endDialogue(false);
        transcriptScreen.open();
    }

    private final TranscriptScreen.Host transcriptHost = new TranscriptScreen.Host() {
        @Override public void submitTurn(String text) {
            String del = EcosystemClient.deleteRequestName(text);
            if (del != null) { openBots(del); return; }   // "delete bot Robert" opens the single confirmation, never auto-deletes
            if (busy) { reportNote("Still finishing the last answer."); return; }
            submitUserMessage(text, SRC_TALK);
        }
        @Override public void bargeIn() {
            stopSpeaking();
            if (stream != null || agentSteps > 0) { agentCancelled = true; if (stream != null) stopStreaming(); }
        }
        @Override public void deleteConfirmationHeard() {
            if (botScreen != null && botScreen.hasPending()) botScreen.confirmPending("voice");
            else actionPopup("Nothing is waiting to be deleted");
        }
        @Override public void closed() { stopSpeaking(); }
    };

    // ---------- Streamline SSO + Bot deletion ----------
    private void ensureTrust() {
        if (sTrust != null) return;
        byte[] key = new byte[32];
        new java.security.SecureRandom().nextBytes(key);
        String sid = java.util.UUID.randomUUID().toString();
        sTrust = new TrustTokens(key, sid);
        try {
            java.util.Set<String> scopes = new java.util.HashSet<>(java.util.Arrays.asList("bots:read", "bots:invoke", "status:read", EcosystemClient.DELETE_SCOPE));
            sTrustToken = sTrust.mint("greatsourceai", scopes, PinSession.isUnlocked() || BuildConfig.TEST_HOOKS);
        } catch (Exception e) { sTrust = null; sTrustToken = null; }
    }

    private void openBots(String deleteName) {
        if (locked) return;
        ensureTrust();
        botScreen.open();
        if (deleteName != null) botScreen.askDeleteByName(deleteName);
    }

    private final BotManagerScreen.Host botHost = new BotManagerScreen.Host() {
        @Override public String sourceBotsToken() {
            String own = prefs.getString("sourceBotsToken", "");
            if (own != null && !own.trim().isEmpty()) return own.trim();
            return EcosystemTokenSync.sourceBotsRuntimeToken(MainActivity.this);
        }
        @Override public void saveSourceBotsToken(String token) {
            String t = token == null ? "" : token.trim();
            prefs.edit().putString("sourceBotsToken", t).apply();
            actionPopup(t.isEmpty() ? "Override cleared: using SourceBots automatically" : "Token override saved on this tablet");
        }
        @Override public TrustTokens.Verdict deleteVerdict() {
            if (locked || sTrust == null) return TrustTokens.Verdict.DENY;
            return sTrust.check(sTrustToken, EcosystemClient.DELETE_SCOPE, PinSession.isUnlocked() || BuildConfig.TEST_HOOKS);
        }
        @Override public void popup(String msg) { actionPopup(msg); }
        @Override public void closed() {}
    };

    private LinearLayout buildSidebar() {
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setBackground(rounded(th.sidebarBg, th.sidebarStroke, 0));
        side.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        // v1.0.11: collapse button inside the sidebar (chat goes full screen)
        sidebarClose = sidebarButton();
        sidebarClose.setText("\u2715");
        sidebarClose.setContentDescription("Close past messages (back to full-screen chat)");
        sidebarClose.setOnClickListener(v -> { haptic(v); setSidebarOpen(false); });
        LinearLayout.LayoutParams scp = new LinearLayout.LayoutParams(dp(44), dp(44));
        scp.rightMargin = dp(8);
        top.addView(sidebarClose, scp);
        sidebarSearch = new EditText(this);
        sidebarSearch.setHint("Search");
        sidebarSearch.setHintTextColor(th.hint);
        sidebarSearch.setTextColor(th.fieldText);
        sidebarSearch.setSingleLine(true);
        sidebarSearch.setBackground(rounded(th.fieldBg, th.sidebarStroke, 16));
        sidebarSearch.setPadding(dp(12), dp(8), dp(12), dp(8));
        sidebarSearch.setTextSize(14);
        sidebarSearch.setContentDescription("Search chats");
        sidebarSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { fillSidebar(); }
        });
        top.addView(sidebarSearch, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView nw = pill("+", true);
        nw.setTextSize(18);
        nw.setContentDescription("New chat");
        nw.setOnClickListener(v -> { haptic(v); newChat(); });
        LinearLayout.LayoutParams np = pillParams();
        np.leftMargin = dp(8);
        top.addView(nw, np);
        side.addView(top);
        ScrollView sv = new ScrollView(this);
        sidebarList = new LinearLayout(this);
        sidebarList.setOrientation(LinearLayout.VERTICAL);
        sidebarList.setPadding(0, dp(8), 0, 0);
        sv.addView(sidebarList);
        side.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        return side;
    }

    // ---------- v1.0.11: collapsible past-chats sidebar ----------
    private TextView sidebarToggle, sidebarClose;

    private TextView sidebarButton() {
        TextView b = new TextView(this);
        b.setText("\u2630");
        b.setTextSize(20);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(th.fieldText);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(rounded(th.pillBg, th.sidebarStroke, 22));
        b.setMinimumWidth(dp(44));
        b.setMinimumHeight(dp(44));
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    /** Below 600 dp the open sidebar takes the whole window (so chat never gets squeezed into a thin column). */
    /** v1.0.12: Save / Delete / Download / Sent pop-up card (SourceSuiteUi). */
    void actionPopup(String msg) { SourceSuiteUi.actionPopup(frame, msg, th.night); }

    private boolean narrowWindow() { return getResources().getConfiguration().screenWidthDp < 600; }

    private int sidebarWidth() {
        int w = getResources().getConfiguration().screenWidthDp;
        return dp(Math.max(220, Math.min(300, (int) (w * 0.38f))));
    }

    private boolean sidebarOpen() { return prefs.getBoolean("sidebarOpen2", dockRail()); }   // v1.0.15: rail open by default on wide windows
    /** v1.0.15: wide windows (840 dp+, Tab S11 landscape / DeX) dock the collapsible conversation rail beside the chat. */
    private boolean dockRail() { return LuxeTokens.twoPane(getResources().getConfiguration().screenWidthDp) && prefs.getBoolean("railDocked", true); }

    private void setSidebarOpen(boolean open) {
        prefs.edit().putBoolean("sidebarOpen2", open).apply();
        applySidebar();
    }

    private void applySidebar() {
        if (sidebar == null || root == null) return;
        boolean open = sidebarOpen();
        boolean full = open && !dockRail();   // v1.0.15: Tab S11 two-pane (rail docked beside chat); narrow windows keep the full-screen list
        sidebar.setVisibility(open ? View.VISIBLE : View.GONE);
        ViewGroup.LayoutParams lp = sidebar.getLayoutParams();
        if (lp instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams l = (LinearLayout.LayoutParams) lp;
            l.width = full ? 0 : (dockRail() ? dp(LuxeTokens.railWidthDp(getResources().getConfiguration().screenWidthDp)) : sidebarWidth());
            l.weight = full ? 1 : 0;
            sidebar.setLayoutParams(l);
        }
        root.setVisibility(full ? View.GONE : View.VISIBLE);
        if (sidebarToggle != null) {
            sidebarToggle.setText("\uD83D\uDD58");
            sidebarToggle.setContentDescription("Past messages");
        }
        if (open) fillSidebar();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration nc) {
        super.onConfigurationChanged(nc);
        applySidebar();
        applyArtifactLayout();
        applyHighRefresh();
    }

    /** v1.0.11: a bubble row that never gets wider than frac of the chat width (and maxDp), and never narrower than it needs. */
    static final class CapLayout extends LinearLayout {
        final float frac; final int maxPx;
        CapLayout(Context c, float frac, int maxPx) { super(c); this.frac = frac; this.maxPx = maxPx; setOrientation(VERTICAL); }
        @Override protected void onMeasure(int ws, int hs) {
            int mode = MeasureSpec.getMode(ws), size = MeasureSpec.getSize(ws);
            if (mode != MeasureSpec.UNSPECIFIED && size > 0) {
                int cap = Math.min(size, Math.min(maxPx, Math.max((int) (size * frac), Math.min(size, maxPx / 3))));
                ws = MeasureSpec.makeMeasureSpec(cap, mode);
            }
            super.onMeasure(ws, hs);
        }
    }

    private Accent.Swatch currentAccent() { return Accent.get(chat != null ? Accent.ofChat(chat) : Accent.DEFAULT); }

    private View avatarView(int size, int color, String letter) {
        TextView a = new TextView(this);
        a.setWidth(size); a.setHeight(size);
        a.setGravity(Gravity.CENTER);
        a.setText(letter == null || letter.isEmpty() ? "M" : letter.substring(0, 1).toUpperCase(Locale.US));
        a.setTextColor(Accent.textOn(color));
        a.setTextSize(size > dp(36) ? 16 : 12);
        a.setTypeface(Typeface.DEFAULT_BOLD);
        a.setBackground(circleColor(color));
        a.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return a;
    }

    private GradientDrawable circleColor(int color) {
        GradientDrawable g = new GoldTrim();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        return g;
    }

    private GradientDrawable circleAccent() {
        GradientDrawable g = new GoldTrim();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(currentAccent().color);
        return g;
    }

    private void showPlusMenu(View anchor) {
        haptic(anchor);
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Attach a photo");
        pm.getMenu().add(0, 2, 1, "Take a photo");
        pm.getMenu().add(0, 8, 1, "Paste image");
        pm.getMenu().add(0, 5, 2, "Draw a picture (FLUX, 1024×1024)");
        pm.getMenu().add(0, 6, 3, "Picture library");
        pm.getMenu().add(0, 7, 3, "Animated clip from pictures (free)");
        pm.getMenu().add(0, 3, 4, "Create a picture (other models)");
        pm.getMenu().add(0, 4, 5, "Create a video");
        pm.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: chooseAttachment(); break;
                case 2: takePhoto(); break;
                case 8: pasteImage(); break;
                case 5: onFluxPicture(); break;
                case 6: showPictureLibrary(); break;
                case 7: onClipButton(); break;
                case 3: onImage(); break;
                default: onClipButton(); break;
            }
            return true;
        });
        pm.show();
    }

    private void takePhoto() {
        startForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE), REQ_CAMERA);
    }

    /** v4.5: one-tap day/night switch (saved in the "theme" pref, so it persists across launches). */
    private void toggleTheme() {
        if (busy || videoRunning) { toast("Switch after the current reply finishes"); return; }
        if (NetPolicy.modelDownload) { toast("Switch after the model download finishes"); return; }
        prefs.edit().putString("theme", "night".equals(prefs.getString("theme", "night")) ? "light" : "night").apply();   // v1.0.18: flip the saved choice
        saveDraft();
        skipLockOnRecreate = true;
        recreate();
    }

    private LinearLayout.LayoutParams iconParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(44), dp(44));
        p.leftMargin = dp(4);
        return p;
    }

    private LinearLayout.LayoutParams pillParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(30));
        p.leftMargin = dp(4);
        return p;
    }

    private TextView pill(String label, boolean active) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(13);
        t.setSingleLine(true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(10), 0, dp(10), 0);
        t.setTextColor(active ? Color.BLACK : (th.night ? c("#F3E2B3") : th.fieldText));
        t.setBackground(active ? goldFill() : rounded(th.night ? c("#99000000") : c("#FFFFFDF8"), th.fieldStroke, 15));
        return t;
    }

    private GradientDrawable circleGold() {
        GradientDrawable g = new GoldTrim(GradientDrawable.Orientation.TOP_BOTTOM, StyleTokens.GOLD_FILL);
        g.setShape(GradientDrawable.OVAL);
        g.setStroke(dp(1), c("#FFE9A8"));
        return g;
    }

    private View hexagramView() {
        View v = new View(this);
        v.setBackground(new Sacred.Art(Sacred.Kind.HEXAGRAM, 0.95f, Sacred.Place.CENTER, 0.9f, dens, 1.2f, th.night ? 0xD4AF37 : 0xA8842A));
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(13), dp(13)));
        return v;
    }

    /** Gold-gradient text with a soft gold outer glow. */
    private TextView goldText(String text, Typeface tf, float sizeSp) {
        final TextView t = new TextView(this);
        t.setText(text);
        t.setTypeface(tf);
        t.setTextSize(sizeSp);
        t.setTextColor(c(GOLD));
        t.setSingleLine(true);
        t.setShadowLayer(th.night ? 12f : 8f, 0f, 0f, th.night ? Color.argb(190, 212, 175, 55) : Color.argb(150, 230, 196, 106));
        t.addOnLayoutChangeListener((v, l, tp, r, b, ol, ot, or, ob) -> {
            int h = b - tp;
            if (h <= 0) return;
            t.getPaint().setShader(new LinearGradient(0, t.getPaddingTop(), 0, h - t.getPaddingBottom(),
                    th.logo, new float[]{0f, 0.3f, 0.65f, 1f}, Shader.TileMode.CLAMP));
            t.invalidate();
        });
        return t;
    }

    /** Logo: "Great Source" in Italianno script + "AI" in Cormorant SC small caps. */
    private LinearLayout logoView(float sizeSp) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        TextView a = goldText("Great Source", script, sizeSp);
        a.setPadding(dp(4), 0, dp(3), 0);
        TextView b = goldText("AI", serifSC, sizeSp * 0.6f);
        b.setLetterSpacing(0.06f);
        b.setPadding(dp(1), dp(3), dp(4), 0);
        l.addView(a);
        l.addView(b);
        return l;
    }

    private View buildEmptyView() {
        LinearLayout ev = new LinearLayout(this);
        ev.setOrientation(LinearLayout.VERTICAL);
        ev.setGravity(Gravity.CENTER);
        View seed = new View(this);
        seed.setBackground(new Sacred.Art(Sacred.Kind.SEED_OF_LIFE, th.night ? 0.20f : 0.28f, Sacred.Place.CENTER, 1f, dens, 1.2f, th.lineRgb));
        ev.addView(seed, new LinearLayout.LayoutParams(dp(170), dp(170)));
        TextView t = goldText("Ask the Great Source", script, 40);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(8), dp(10), dp(8), 0);
        ev.addView(t);
        // v1.0.15: clickable example prompts (tap sends it)
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.VERTICAL);
        chips.setGravity(Gravity.CENTER_HORIZONTAL);
        chips.setPadding(0, dp(18), 0, 0);
        LinearLayout line = null;
        for (int i = 0; i < ChatGlue.EXAMPLE_PROMPTS.size(); i++) {
            if (i % 2 == 0) { line = new LinearLayout(this); line.setGravity(Gravity.CENTER); chips.addView(line); }
            final String p = ChatGlue.EXAMPLE_PROMPTS.get(i);
            TextView chip = LuxeUi.chip(this, th, p);
            chip.setContentDescription("Example: " + p);
            chip.setOnClickListener(v -> { if (!busy) submitUserMessage(p, SRC_TYPED); });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cl.setMargins(dp(5), dp(5), dp(5), dp(5));
            line.addView(chip, cl);
        }
        ev.addView(chips);
        return ev;
    }

    private void updateEmpty() {
        if (emptyView != null) emptyView.setVisibility(messageList.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    private ImageButton barButton(int icon, String desc, View.OnClickListener l) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(icon);
        b.setBackground(rounded(Color.TRANSPARENT, th.fieldStroke, StyleTokens.R_BUTTON));   // v1.0.8: gold outline; v1.0.13: Apple-round gold trim
        b.setColorFilter(th.icon);
        b.setContentDescription(desc);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(44), dp(48));
        blp.leftMargin = dp(3);
        b.setLayoutParams(blp);   // v0.5.0: 48dp touch target
        return b;
    }

    private GradientDrawable goldFill() {
        GradientDrawable g = new GoldTrim(GradientDrawable.Orientation.TOP_BOTTOM, StyleTokens.GOLD_FILL);   // v1.0.13: metallic gold, Apple pill
        g.setCornerRadius(dp(StyleTokens.R_BUTTON));
        g.setStroke(dp(1), th.night ? c("#FFE9A8") : c("#A8842A"));
        return g;
    }

    private Button goldButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextColor(Color.BLACK);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setMinWidth(dp(64));
        b.setMinimumWidth(dp(64));
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setBackground(goldFill());
        return b;
    }

    private ImageButton goldIconButton(int icon, String desc) {
        ImageButton b = new ImageButton(this);
        b.setImageResource(icon);
        b.setContentDescription(desc);
        b.setBackground(goldFill());
        b.setScaleType(ImageView.ScaleType.CENTER);
        return b;
    }

    private GradientDrawable rounded(int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GoldTrim();   // v1.0.13: gold trim outline, 16 dp minimum roundness
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(1), stroke);
        return g;
    }

    private GradientDrawable bubbleBg(boolean assistant) {
        int ac = currentAccent().color;
        GradientDrawable g = new GoldTrim(GradientDrawable.Orientation.TL_BR,
                assistant ? new int[]{th.asstA, th.asstB} : new int[]{ac, ac});
        g.setCornerRadius(dp(20));   // v1.0.11 polish: softer bubble corners
        if (assistant) g.setStroke(Math.max(1, (int) (1f * dens)), th.asstStroke);
        else g.setStroke(0, ac);
        return g;
    }

    private TextView brainPill;
    private TextView routePill;
    private TextView modePill;

    private String currentBrainMode() {
        return SevBrain.modeOf(prefs.getBoolean(SevBrain.PREF_ALWAYS, SevBrain.DEFAULT_ALWAYS), prefs.getBoolean(SevBrain.PREF_FALLBACK, SevBrain.DEFAULT_FALLBACK));
    }

    private void refreshBrainPill() {
        if (brainPill == null) return;
        String mode = currentBrainMode();
        brainPill.setText(SevBrain.pillLabel(mode));
        brainPill.setContentDescription("Brain: " + SevBrain.pillExplain(mode) + " Tap to switch, long-press for the Brain page.");
    }

    /** v1.0.8: one tap switches Auto -> Online only -> Sev only; no Save step. The next reply uses it. */
    private void cycleBrain() {
        if (busy) { toast("Switch after the current reply finishes"); return; }
        String next = SevBrain.nextMode(currentBrainMode());
        boolean[] sw = SevBrain.switchesFor(next, prefs.getBoolean(SevBrain.PREF_FALLBACK, SevBrain.DEFAULT_FALLBACK));
        prefs.edit().putBoolean(SevBrain.PREF_ALWAYS, sw[0]).putBoolean(SevBrain.PREF_FALLBACK, sw[1]).apply();
        refreshBrainPill();
        toast(SevBrain.pillExplain(next));
    }

    /** v1.1.0: Grounded / Imaginative / Think reply mode. The next reply uses it. */
    private void refreshModePill() {
        if (modePill == null) return;
        PersonaModes.Mode m = PersonaModes.parse(prefs.getString(PersonaModes.PREF_KEY, "grounded"));
        modePill.setText(m.label);
        modePill.setContentDescription("Reply mode: " + PersonaModes.explain(m) + " Tap to switch.");
    }

    private void cyclePersonaMode() {
        PersonaModes.Mode next = PersonaModes.next(PersonaModes.parse(prefs.getString(PersonaModes.PREF_KEY, "grounded")));
        prefs.edit().putString(PersonaModes.PREF_KEY, next.name().toLowerCase(Locale.US)).apply();
        refreshModePill();
        toast(PersonaModes.explain(next));
    }

    /** v1.1.0: Cloud (default) / Local / Auto. Local never sends prompts to the cloud. */
    private void refreshRoutePill() {
        if (routePill == null) return;
        ModelRouter.Mode m = ModelRouter.parse(prefs.getString("routeMode", "cloud"));
        routePill.setText(m.label);
        routePill.setContentDescription("Route: " + ModelRouter.explain(m) + " Tap to switch.");
        String active;
        if (m == ModelRouter.Mode.LOCAL) active = Models.firstLocal(this, true);
        else active = resolveModel(prefs.getString("model", DEFAULT_MODEL));
        if (input != null) input.setHint(m == ModelRouter.Mode.LOCAL
                ? "Ask MUI \u00b7 Local model"
                : "Ask MUI \u00b7 " + m.label + (active == null || active.isEmpty() ? "" : " \u00b7 " + shortModel(active)));
    }

    private void cycleRoute() {
        if (busy) { toast("Switch after the current reply finishes"); return; }
        final ModelRouter.Mode cur = ModelRouter.parse(prefs.getString("routeMode", "cloud"));
        final boolean localAvail = Features.LOCAL && Models.firstLocal(this, true) != null && LocalLlm.unsupportedReason() == null;
        ModelRouter.Mode next = ModelRouter.next(cur, localAvail);
        String currentModel = prefs.getString("model", DEFAULT_MODEL);
        String cloudModel = prefs.getString("cloudModel", "");
        if (!LocalLlm.isLocal(currentModel) && !currentModel.trim().isEmpty()) cloudModel = currentModel.trim();
        if (next == ModelRouter.Mode.LOCAL && (!localAvail || Models.firstLocal(this, true) == null)) {
            toast("Local mode needs an on-device model. Add one in Settings \u203a Add a model first.");
            return;
        }
        SharedPreferences.Editor ed = prefs.edit().putString("routeMode", next.name().toLowerCase(Locale.US));
        if (!cloudModel.isEmpty() && !LocalLlm.isLocal(cloudModel)) ed.putString("cloudModel", cloudModel);
        if (next == ModelRouter.Mode.LOCAL) {
            ed.putString("model", Models.firstLocal(this, true));
        } else {
            String cloud = cloudModel.isEmpty() || LocalLlm.isLocal(cloudModel) ? DEFAULT_MODEL : cloudModel;
            ed.putString("model", cloud);
            ed.putBoolean(SevBrain.PREF_ALWAYS, false);
            ed.putBoolean(SevBrain.PREF_FALLBACK, next == ModelRouter.Mode.AUTO);
        }
        ed.apply();
        refreshBrainPill();
        refreshRoutePill();
        toast(ModelRouter.explain(next));
    }

    /** Ask once for Android 13+ notifications with a clear reason; never blocks chat when declined. */
    private void maybeAskNotificationPermission() {
        if (!EcoNotify.shouldAskPermission(this)) return;
        ui.postDelayed(() -> {
            if (isFinishing() || isDestroyed() || !EcoNotify.shouldAskPermission(this)) return;
            showThemed(themedDialog("Allow notifications?")
                    .setView(dialogText("Great Source AI can notify you when a long reply or image/video is ready, a handoff finishes, or Source Hub has an issue warning. Notifications never contain keys, emails or personal data. Chat still works if you say Not now."))
                    .setPositiveButton("Allow", (d, w) -> {
                        EcoNotify.markPermissionAsked(this);
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_PERM_NOTIFY);
                    })
                    .setNegativeButton("Not now", (d, w) -> EcoNotify.markPermissionAsked(this)));
        }, 1200);
    }

    private void haptic(View v) {
        if (v != null) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
    }

    private void setBusy(boolean b) {
        busy = b;
        if (!b && uiFlow.state() == ChatFlow.Stream.State.STREAMING) { uiFlow.finish(); announce(ChatGlue.announcement(uiFlow.state())); }
        if (b && uiFlow.state() != ChatFlow.Stream.State.STREAMING && stream == null) { steps.reset(); steps.add("Running your request"); }
        if (typingLine != null) { typingLine.setVisibility(b ? View.VISIBLE : View.GONE); if (b) updateStatus(); }
        if (imageBtn != null) { imageBtn.setEnabled(!b); imageBtn.setAlpha(b ? 0.5f : 1f); }
        if (send != null) {
            boolean stop = stream != null || (b && agentSteps > 0);
            send.setText(stop ? "STOP" : "SEND");
            send.setContentDescription(stop ? "Stop the reply" : "Send message");
            send.setEnabled(!b || stream != null || agentSteps > 0);
            send.setAlpha(send.isEnabled() ? 1f : 0.5f);
        }
        if (b) startMuiService();
        else if (!videoRunning && !talkActive) stopMuiService();
    }

    // =====================================================================================
    // Password gate
    // =====================================================================================

    private View buildLockView() {
        // v0.5.0 facelift: framed card, clearer type, TalkBack labels. Unlock logic still uses SHA-256; v1.0.1 may use a saved lockHash if Kate changed the code.
        LinearLayout lv = new LinearLayout(this);
        lv.setOrientation(LinearLayout.VERTICAL);
        lv.setGravity(Gravity.CENTER);
        lv.setBackground(new Backdrop(th, Backdrop.Kind.LOCK, dens, new AkkadianMotifs()).setMotion(prefs.getBoolean("bgAnim", true)));
        lv.setClickable(true); // swallow touches so the chat beneath can't be used
        lv.setFocusable(true);
        lv.setPadding(dp(32), dp(40), dp(32), dp(40));
        LinearLayout t = logoView(56);
        t.setGravity(Gravity.CENTER);
        lv.addView(t, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable cardBg = new GoldTrim(GradientDrawable.Orientation.TOP_BOTTOM,
                th.night ? new int[]{c("#D9DFC68E"), c("#E6E7BF9C")} : new int[]{c("#EBFFFDF8"), c("#E6F7EEDA")});
        cardBg.setCornerRadius(dp(StyleTokens.R_CARD));
        cardBg.setStroke(dp(1), th.fieldStroke);
        card.setBackground(cardBg);
        card.setElevation(dp(6));
        card.setPadding(dp(24), dp(20), dp(24), dp(22));

        TextView sub = new TextView(this);
        sub.setText("Enter your password");
        if (serifSC != null) sub.setTypeface(serifSC);
        sub.setTextSize(19);
        sub.setLetterSpacing(0.06f);
        sub.setTextColor(th.dialogAccent);
        sub.setGravity(Gravity.CENTER);
        sub.setPadding(0, 0, 0, dp(14));
        card.addView(sub, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        codeInput = new EditText(this);
        codeInput.setId(View.generateViewId());
        codeInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        codeInput.setTextColor(th.fieldText);
        codeInput.setHintTextColor(th.hint);
        codeInput.setHint("\u2022 \u2022 \u2022 \u2022");
        codeInput.setContentDescription("Password");
        codeInput.setGravity(Gravity.CENTER);
        codeInput.setTextSize(24);
        codeInput.setLetterSpacing(0.35f);
        codeInput.setSingleLine(true);
        codeInput.setTransformationMethod(android.text.method.PasswordTransformationMethod.getInstance()); // setSingleLine resets masking
        codeInput.setBackground(rounded(c("#F2E7BF9C"), th.fieldStroke, StyleTokens.R_INPUT));
        codeInput.setPadding(dp(14), dp(12), dp(14), dp(12));
        codeInput.setOnEditorActionListener((v, a, e) -> { tryUnlock(); return true; });
        sub.setLabelFor(codeInput.getId());
        card.addView(codeInput, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button b = goldButton("UNLOCK");
        b.setContentDescription("Unlock");
        b.setTextSize(16);
        b.setLetterSpacing(0.12f);
        GradientDrawable bb = goldFill();
        bb.setCornerRadius(dp(StyleTokens.R_BUTTON));
        b.setBackground(bb);
        b.setOnClickListener(v -> tryUnlock());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        bp.topMargin = dp(16);
        card.addView(b, bp);

        lockMsg = new TextView(this);
        lockMsg.setTextColor(th.night ? c("#FF8A8A") : c("#A3261A"));
        lockMsg.setTypeface(Typeface.DEFAULT_BOLD);
        lockMsg.setGravity(Gravity.CENTER);
        lockMsg.setPadding(0, dp(12), 0, 0);
        lockMsg.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        card.addView(lockMsg, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(320), ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.topMargin = dp(22);
        lv.addView(card, cp);

        TextView foot = new TextView(this);
        foot.setText("Private \u00B7 on this device");
        foot.setTextColor(th.meta);
        foot.setTextSize(12);
        foot.setLetterSpacing(0.08f);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(16), 0, 0);
        lv.addView(foot);
        return lv;
    }

    private void showLock() {
        PinSession.lock();
        sTrust = null; sTrustToken = null;   // v1.0.15: lock ends the Streamline session (all trust tokens die)
        if (transcriptScreen != null) transcriptScreen.stopMic();
        locked = true;
        setPagesLocked(true);
        lockView.setVisibility(View.VISIBLE);
        lockView.bringToFront();
        codeInput.setText("");
        lockMsg.setText("");
        codeInput.requestFocus();
    }

    private void tryUnlock() {
        String entered = codeInput.getText().toString();
        codeInput.setText("");
        if (sha256(entered).equals(currentLockHash())) {
            applyUnlock();
            runPendingAction();
        } else {
            lockMsg.setText("Access denied");
            codeInput.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        }
    }

    /** SHA-256 hex of the current lock code; the compile-time default (0110) unless Kate changed it. */
    private String currentLockHash() {
        String h = prefs.getString("lockHash", "");
        return (h == null || h.isEmpty()) ? CODE_HASH : h;
    }

    private void applyUnlock() {
        PinSession.markUnlocked();
        ensureTrust();
        locked = false;
        ui.postDelayed(this::maybePromptMuiAccessibility, 400);
        if (lockMsg != null) lockMsg.setText("");
        if (lockView != null) lockView.setVisibility(View.GONE);
        setPagesLocked(false);
        ui.post(this::resumeQueuedTurns);   // v1.0.16
        if (codeInput != null) {
            codeInput.setText("");
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(codeInput.getWindowToken(), 0);
        }
    }

    private static String sha256(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder();
            for (byte x : d) sb.append(String.format("%02x", x));
            return sb.toString();
        } catch (Exception e) { return ""; }
    }

    // =====================================================================================
    // Message views
    // =====================================================================================

    private boolean nearBottom() {
        View child = scroll.getChildAt(0);
        if (child == null) return true;
        return child.getBottom() - (scroll.getHeight() + scroll.getScrollY()) < dp(120);
    }

    private void scrollDown(boolean force) {
        if (force) scrollFlow.jumpToLatest();   // v1.0.15: ChatFlow.Scroll re-anchors at the bottom
        if (!force && !nearBottom()) { jumpBtn.setVisibility(View.VISIBLE); return; }
        scroll.post(() -> { scroll.fullScroll(View.FOCUS_DOWN); jumpBtn.setVisibility(View.GONE); });
    }

    private LinearLayout.LayoutParams rowParams(boolean right) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        lp.gravity = right ? Gravity.END : Gravity.START;
        if (right) lp.leftMargin = dp(48); else lp.rightMargin = dp(24);
        return lp;
    }

    private void renderAll() {
        messageList.removeAllViews();
        rowOf.clear(); boxOf.clear(); moreOf.clear(); expanded.clear();
        for (ChatStore.Message m : chat.messages) addMessageView(m, true);
        followupRow = null;
        if (!chat.messages.isEmpty() && "assistant".equals(chat.messages.get(chat.messages.size() - 1).role))
            showFollowupChips(chat.messages.get(chat.messages.size() - 1));
        scrollDown(true);
    }

    private final Map<ChatStore.Message, TextView> moreOf = new IdentityHashMap<>();

    private void addMessageView(final ChatStore.Message m, boolean complete) {
        View row;
        switch (m.role) {
            case "user": row = userRow(m); break;
            case "assistant": row = assistantRow(m, complete); break;
            case "image": row = imageRow(m); break;
            case "video": row = m.extra != null && m.extra.optBoolean("clip") ? clipRow(m) : videoRow(m); break;
            default: row = systemRow(m.text, null); break;
        }
        rowOf.put(m, row);
        messageList.addView(row);
        if (Features.THOUGHTS_RELOAD && "assistant".equals(m.role)) renderAssistant(m, complete);   // v4.7: rowOf is set now, so saved Thoughts show after a reload
    }

    private View userRow(final ChatStore.Message m) {
        LinearLayout b = new CapLayout(this, 0.85f, dp(720));   // v1.0.11: wraps text across up to 85% of the chat width
        b.setOrientation(LinearLayout.VERTICAL);
        b.setBackground(bubbleBg(false));
        b.setPadding(dp(13), dp(9), dp(13), dp(9));
        if (m.attach != null) {
            ImageView iv = new ImageView(this);
            iv.setAdjustViewBounds(true);
            iv.setMaxHeight(dp(180));
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            final File f = store.mediaFile(m.attach);
            Bitmap bm = ImageCache.decode(f.getAbsolutePath(), 600);
            if (bm != null) { iv.setImageBitmap(bm); iv.setOnClickListener(v -> openImage(ImageCache.decode(f.getAbsolutePath(), ImageCache.FULL_4K), "Attached photo")); }
            b.addView(iv, new LinearLayout.LayoutParams(dp(180), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (m.text != null && !m.text.isEmpty()) {
            TextView tv = new TextView(this);
            tv.setText(m.text);
            tv.setTextColor(Accent.textOn(currentAccent().color));
            tv.setTextSize(15 * textScale());
            tv.setTextIsSelectable(false);
            tv.setLineSpacing(dp(2), 1f);
            b.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        b.setOnLongClickListener(v -> { userMenu(m, v); return true; });
        b.setLayoutParams(rowParams(true));
        return b;
    }

    private void userMenu(final ChatStore.Message m, View anchor) {
        haptic(anchor);
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Copy");
        boolean last = lastUserIndex() == chat.messages.indexOf(m);
        if (last) pm.getMenu().add(0, 2, 1, "Edit & resend");
        pm.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) copy(m.text);
            else editLast(m);
            return true;
        });
        pm.show();
    }

    private int lastUserIndex() {
        for (int i = chat.messages.size() - 1; i >= 0; i--) if ("user".equals(chat.messages.get(i).role)) return i;
        return -1;
    }

    private void editLast(ChatStore.Message m) {
        if (busy) { toast("Wait for the reply or tap STOP"); return; }
        int idx = chat.messages.indexOf(m);
        if (idx < 0) return;
        while (chat.messages.size() > idx) {
            ChatStore.Message r = chat.messages.remove(chat.messages.size() - 1);
            View v = rowOf.remove(r);
            if (v != null) messageList.removeView(v);
        }
        store.save(chat);
        input.setText(m.text);
        input.setSelection(input.getText().length());
        if (m.attach != null) setAttachment(m.attach);
        input.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(input, 0);
    }

    private View assistantRow(final ChatStore.Message m, boolean complete) {
        // v1.0.11: the reply is a full-width text box (up to 960 dp) instead of a wrap-content column that could shrink to a thin line
        LinearLayout outer = new CapLayout(this, 1f, dp(960));
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setBackground(bubbleBg(true));
        b.setPadding(dp(13), dp(9), dp(13), dp(9));
        b.setOnClickListener(v -> bubbleTap(m, v));
        // v4.6: collapsible "Thoughts" (a model's <think> reasoning), hidden by default
        final TextView thinkToggle = metaLink("\u25B8 Thoughts", null);
        thinkToggle.setTag("thinkToggle");
        thinkToggle.setPadding(dp(6), dp(2), dp(6), dp(4));
        final TextView thinkBody = new TextView(this);
        thinkBody.setTag("thinkBody");
        thinkBody.setTextSize(13 * textScale());
        thinkBody.setTextColor(th.night ? c("#C8C8C8") : th.hint);
        thinkBody.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
        thinkBody.setBackground(rounded(th.night ? c("#66000000") : c("#B3FFFDF8"), th.fieldStroke, 10));
        thinkBody.setPadding(dp(10), dp(6), dp(10), dp(6));
        thinkBody.setVisibility(View.GONE);
        thinkToggle.setOnClickListener(v -> {
            boolean show = thinkBody.getVisibility() != View.VISIBLE;
            thinkBody.setVisibility(show ? View.VISIBLE : View.GONE);
            thinkToggle.setText(show ? "\u25BE Thoughts" : "\u25B8 Thoughts");
        });
        thinkToggle.setVisibility(View.GONE);
        outer.addView(thinkToggle);
        LinearLayout.LayoutParams tbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tbp.bottomMargin = dp(4);
        outer.addView(thinkBody, tbp);
        outer.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        boxOf.put(m, b);
        // meta row: model badge · Copy · Share · Speak · Show more
        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.HORIZONTAL);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        meta.setPadding(dp(4), dp(3), 0, 0);
        TextView badge = metaText(shortModel(m.model));
        badge.setBackground(rounded(th.night ? c("#66000000") : c("#CCFFFDF8"), th.fieldStroke, 8));
        badge.setPadding(dp(6), dp(1), dp(6), dp(1));
        if (m.model == null || m.model.isEmpty()) badge.setVisibility(View.GONE);
        meta.addView(badge);
        TextView ttft = metaText("");
        ttft.setTag("ttft");
        meta.addView(ttft);
        meta.addView(metaLink("Copy", v -> { haptic(v); copy(Reply.plain(m.text)); }));
        // v1.0.15: ChatFlow answer actions (Copy / Edit / Retry / Feedback / Regenerate) + Preview
        meta.addView(metaLink("Edit", v -> editPromptFor(m)));
        meta.addView(metaLink("Retry", v -> { if (!busy) requestReply(m, null); }));
        meta.addView(metaLink("Regenerate", v -> { if (!busy) requestReply(m, REGENERATE_NOTE); }));
        meta.addView(metaLink("Feedback", v -> feedback(m, v)));
        TextView prev = metaLink("Preview", v -> showArtifact(ArtifactPolicy.extract(m.text)));
        prev.setTag("previewLink");
        prev.setVisibility(ArtifactPolicy.extract(m.text) != null ? View.VISIBLE : View.GONE);
        meta.addView(prev);
        meta.addView(metaLink("Share", v -> shareText(Reply.plain(m.text))));
        meta.addView(metaLink("Send to SourceBots", v -> { haptic(v); sendToSourceBots(Reply.plain(m.text)); }));
        meta.addView(metaLink("Send to Sevz", v -> { haptic(v); actionPopup(sendToSev(Reply.plain(m.text))); }));
        meta.addView(metaLink("Speak", v -> speak(Reply.plain(m.text), null)));
        TextView more = metaLink("Show more", v -> {
            if (expanded.contains(m)) expanded.remove(m); else expanded.add(m);
            renderAssistant(m, true);
        });
        more.setVisibility(View.GONE);
        meta.addView(more);
        moreOf.put(m, more);
        meta.setTag("meta");
        meta.setVisibility(complete ? View.VISIBLE : View.GONE);
        outer.addView(meta);
        LinearLayout.LayoutParams olp = rowParams(false);
        olp.width = ViewGroup.LayoutParams.MATCH_PARENT;
        olp.rightMargin = dp(8);
        outer.setLayoutParams(olp);
        renderAssistant(m, complete);
        return outer;
    }

    private void renderAssistant(ChatStore.Message m, boolean complete) {
        LinearLayout b = boxOf.get(m);
        if (b == null) return;
        boolean isLong = Reply.render(this, b, m, complete, !expanded.contains(m), this);
        TextView more = moreOf.get(m);
        if (more != null) {
            more.setVisibility(isLong ? View.VISIBLE : View.GONE);
            more.setText(expanded.contains(m) ? "Show less" : "Show more");
        }
        View row = rowOf.get(m);
        if (row instanceof LinearLayout) {
            String think = m.extra.optString("think", "");
            TextView tt = row.findViewWithTag("thinkToggle"), tb = row.findViewWithTag("thinkBody");
            if (tt != null && tb != null) {
                tt.setVisibility(think.isEmpty() ? View.GONE : View.VISIBLE);
                if (think.isEmpty()) tb.setVisibility(View.GONE);
                tb.setText(think);
                if (!complete && !think.isEmpty() && m.text.isEmpty()) tt.setText(tb.getVisibility() == View.VISIBLE ? "\u25BE Thinking\u2026" : "\u25B8 Thinking\u2026");
                else tt.setText(tb.getVisibility() == View.VISIBLE ? "\u25BE Thoughts" : "\u25B8 Thoughts");
            }
        }
        if (row instanceof LinearLayout) {   // v4.7 owner rule (C): visible label on unverified factual replies
            boolean uv = complete && m.extra.optBoolean("unverified", false);
            TextView ul = row.findViewWithTag("unverified");
            if (uv && ul == null) {
                ul = new TextView(this);
                ul.setTag("unverified");
                ul.setText("\u26A0 " + OwnerRules.UNVERIFIED);
                ul.setTextSize(12 * textScale());
                ul.setTypeface(Typeface.DEFAULT_BOLD);
                ul.setTextColor(th.night ? c("#F3D27A") : c("#8A6A12"));
                ul.setPadding(dp(6), dp(3), dp(6), dp(1));
                ul.setContentDescription(OwnerRules.UNVERIFIED);
                LinearLayout lr = (LinearLayout) row;
                View meta0 = lr.findViewWithTag("meta");
                int at = meta0 != null && meta0.getParent() == lr ? lr.indexOfChild(meta0) : lr.getChildCount();
                lr.addView(ul, at);
            }
            if (ul != null) ul.setVisibility(uv ? View.VISIBLE : View.GONE);
        }
        if (row instanceof LinearLayout && complete) renderCitations((LinearLayout) row, m);   // v1.0.15: citation chips + sources
        if (row instanceof LinearLayout && complete) {
            View meta = ((LinearLayout) row).findViewWithTag("meta");
            if (meta != null) {
                meta.setVisibility(View.VISIBLE);
                View pv = meta.findViewWithTag("previewLink");
                if (pv != null) pv.setVisibility(ArtifactPolicy.extract(m.text) != null ? View.VISIBLE : View.GONE);
                TextView badge = (TextView) ((LinearLayout) meta).getChildAt(0);
                badge.setText(shortModel(m.model));
                badge.setVisibility(m.model == null || m.model.isEmpty() ? View.GONE : View.VISIBLE);
                View speed = meta.findViewWithTag("ttft");
                if (speed instanceof TextView) {
                    long ms = m.extra.optLong("ttft_ms", 0L);
                    TextView st = (TextView) speed;
                    st.setText(ms > 0 ? String.format(Locale.US, "%.1fs", ms / 1000f) : "");
                    st.setVisibility(ms > 0 ? View.VISIBLE : View.GONE);
                    st.setContentDescription(ms > 0 ? "First token after " + String.format(Locale.US, "%.1f", ms / 1000f) + " seconds" : "");
                }
            }
        }
    }

    private static String shortModel(String model) {
        if (model == null) return "";
        if (SevBrain.isSevModel(model)) return SevBrain.LABEL;
        String s = model;
        int slash = s.lastIndexOf('/');
        if (slash >= 0) s = s.substring(slash + 1);
        return s.length() > 28 ? s.substring(0, 27) + "…" : s;
    }

    private TextView metaText(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(11);
        t.setTextColor(th.meta);
        return t;
    }

    private TextView metaLink(String s, View.OnClickListener l) {
        TextView t = metaText(s);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(9), dp(4), dp(9), dp(4));
        t.setBackground(rounded(Color.TRANSPARENT, th.fieldStroke, 10));   // v1.0.8: thin gold outline on actions
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.leftMargin = dp(5);
        t.setLayoutParams(mlp);
        t.setOnClickListener(l);
        return t;
    }

    static final String CREDITS_URL = "https://openrouter.ai/settings/credits";
    static final String CREDIT_LINE = "All Source Cloud models are busy or out of quota right now. Great Source AI tried every cloud model and the tablet brain. Start Sev's brain in Termux, or download an on-device model in Settings > Add a model, for unlimited offline chat. Tap here to open credits only if you want to add more.";

    /** v4.7: only opens OpenRouter's credits page in the browser; she pays there. No payment code in the app. */
    private void openCredits() {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(CREDITS_URL))); }
        catch (Exception ex) { toast("No browser found. Open " + CREDITS_URL); }
    }

    private void addCreditLine() {
        View row = systemRow(CREDIT_LINE, null);
        row.setClickable(true);
        row.setContentDescription("Add $10 OpenRouter credit. Opens openrouter.ai in your browser.");
        row.setOnClickListener(v -> { haptic(v); openCredits(); });
        messageList.addView(row);
        scrollDown(true);
    }

    private View systemRow(String text, final Runnable retry) {
        LinearLayout b = new CapLayout(this, 0.85f, dp(720));   // v1.0.20: error / notice bubbles wrap across up to 85% of the chat width
        b.setOrientation(LinearLayout.VERTICAL);
        b.setBackground(rounded(th.sysBg, th.sysStroke, 14));
        b.setPadding(dp(13), dp(9), dp(13), dp(9));
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(th.sysText);
        tv.setTextSize(14 * textScale());
        tv.setLineSpacing(dp(2), 1f);
        // v1.0.20: the text fills the bubble width so long errors wrap normally instead of collapsing into a narrow strip
        b.addView(tv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (retry != null) {
            TextView r = Reply.chip(this, th, "\u21BB Retry");
            r.setOnClickListener(v -> { haptic(v); messageList.removeView(b); retry.run(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(6);
            b.addView(r, lp);
        }
        LinearLayout.LayoutParams slp = rowParams(false);
        slp.width = ViewGroup.LayoutParams.MATCH_PARENT;   // v1.0.20: capped at 85% by CapLayout, never squeezed by WRAP_CONTENT
        b.setLayoutParams(slp);
        return b;
    }

    /** Errors are shown but not saved into the chat. */
    private void addSystem(String text, Runnable retry) {
        messageList.addView(systemRow(text, retry));
        scrollDown(true);
        if (talkActive) { setTalkState("Problem — listening again…", false); ui.postDelayed(this::talkListen, 2500); }
    }

    private TextView addStatus(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(th.asstText);
        tv.setTextSize(14 * textScale());
        tv.setBackground(bubbleBg(true));
        tv.setPadding(dp(13), dp(9), dp(13), dp(9));
        tv.setLayoutParams(rowParams(false));
        messageList.addView(tv);
        scrollDown(true);
        return tv;
    }

    private View imageRow(final ChatStore.Message m) {
        final File f = store.mediaFile(m.media);
        String alt = m.text == null || m.text.trim().isEmpty() ? "picture" : m.text.trim();
        Uri already = (f != null) ? FluxPictures.find(this, f.getName()) : null;
        LinearLayout box = PictureCard.chatCard(this, pictureHost(), f, alt, already, () -> deleteImageMessage(m));
        LinearLayout.LayoutParams lp = rowParams(false);
        lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.gravity = Gravity.START;
        box.setLayoutParams(lp);
        return box;
    }

    private View videoRow(final ChatStore.Message m) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(bubbleBg(true));
        box.setPadding(dp(6), dp(6), dp(6), dp(6));
        final File f = store.mediaFile(m.media);
        if (f == null || !f.exists()) {
            TextView t = new TextView(this);
            t.setText("[video] " + m.text + " (file no longer available)");
            t.setTextColor(th.asstText);
            box.addView(t);
        } else {
            final VideoView vv = new VideoView(this);
            vv.setVideoPath(f.getAbsolutePath());
            vv.setOnPreparedListener(mp -> { mp.setLooping(true); vv.seekTo(1); });
            vv.setOnErrorListener((mp, what, extra) -> { addSystem("Video playback error (" + what + ")", null); return true; });
            vv.setOnTouchListener((v, ev) -> {
                if (ev.getAction() == MotionEvent.ACTION_UP) { if (vv.isPlaying()) vv.pause(); else vv.start(); }
                return true;
            });
            vv.setContentDescription("Video: " + m.text);
            box.addView(vv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(320)));
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView hint = new TextView(this);
            hint.setText("Tap video to play / pause");
            hint.setTextColor(th.asstText);
            hint.setTextSize(12);
            row.addView(hint, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            hint.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            final Button play = goldButton("Play");   // v0.5.0: a real button, so TalkBack can play / pause
            play.setContentDescription("Play video");
            play.setOnClickListener(v -> {
                if (vv.isPlaying()) { vv.pause(); play.setText("Play"); play.setContentDescription("Play video"); }
                else { vv.start(); play.setText("Pause"); play.setContentDescription("Pause video"); }
            });
            row.addView(play, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)));
            addMediaButtons(row, f, true);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(6);
            box.addView(row, rp);
        }
        LinearLayout.LayoutParams lp = rowParams(false);
        lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
        box.setLayoutParams(lp);
        return box;
    }

    // =====================================================================================
    // Sending + streaming
    // =====================================================================================

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private static String errText(Exception ex) { return ex.getMessage() == null ? ex.toString() : ex.getMessage(); }
    static String trimBase(String base) { return base == null ? "" : base.trim().replaceAll("/+$", ""); }
    static String endpoint(String base) {
        String ep = trimBase(base);
        if (!ep.endsWith("/chat/completions")) ep += "/chat/completions";
        return ep;
    }

    /** A friendly sentence for common failures. */
    private String friendly(Exception e) {
        if (e instanceof NetPolicy.Blocked)
            return NetPolicy.privateMode() ? "Private mode is on, so nothing can go online. Turn it off in Privacy to use cloud features."
                    : "Blocked by the privacy allowlist (" + ((NetPolicy.Blocked) e).host + ").";
        if (e instanceof Net.HttpError && ((Net.HttpError) e).code == 404 && String.valueOf(e.getMessage()).toLowerCase(Locale.US).contains("data policy"))
            return "No provider for this model meets the \u201Cdon't store or train on my data\u201D rule (404). Pick another model, or relax it in Privacy.";
        if (e instanceof Net.HttpError) {
            int code = ((Net.HttpError) e).code;
            String detail = errText(e);
            switch (code) {
                case 401: return "Your API key was not accepted (401). Check it in Settings.";
                case 402: return "That model's cloud quota is empty (402). Great Source AI is trying the next cloud model and then the tablet brain.";
                case 403: return "The provider refused this request (403). " + detail;
                case 404: return "Model or address not found (404). Check the model name and base URL in Settings.";
                case 408: return "The provider timed out (408). Try again.";
                case 429: return "That model is rate-limited or out of quota (429). Great Source AI is trying the next cloud model and then the tablet brain.";
                default:
                    if (code >= 500) return "The provider had a problem (" + code + "). Try again in a moment.";
                    return detail;
            }
        }
        if (e instanceof SocketTimeoutException) return "The request timed out. Check your connection and try again.";
        if (e instanceof UnknownHostException || !online) return "No internet connection. Reconnect and tap Retry.";
        if (e instanceof java.io.IOException) return "Network problem: " + errText(e);
        return errText(e);
    }

    /** Typed send (SEND button, follow-up chips, test hook): the one send path. */
    private void onSend() { submitUserMessage(input.getText().toString(), SRC_TYPED); }

    static final int SRC_TYPED = 0, SRC_TALK = 1, SRC_LIVE = 2;

    /** A status/error line, shown the same way for typed and live chat: in the chat list, plus the live bar when live. */
    private void reportNote(String msg) {
        addSystem(msg, null);
        if (dialogueActive) dialogue.addNote(msg);
    }

    /**
     * v4.7 THE single send path for typed chat, talk mode and live chat (Open Dialogue): memory commands, title, store,
     * message view, busy handling and requestReply all happen here and nowhere else.
     */
    private boolean submitUserMessage(String raw, int source) {
        agentSteps = 0;
        agentCancelled = false;
        final String text = raw == null ? "" : raw.trim();
        final boolean typed = source == SRC_TYPED;
        final String attach = typed ? pendingAttach : null;
        if (text.isEmpty() && attach == null && !(typed && !pendingFileNames.isEmpty())) return false;
        final boolean live = dialogueActive && dialogueChat != null;
        if (live && chat != dialogueChat) showChat(dialogueChat);
        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "submit source=" + (typed ? "typed" : source == SRC_TALK ? "talk" : "live") + " live=" + live + " busy=" + busy + " chat=" + chat.id);
        if (live) dialogue.userSaid(text);
        if (busy && typed) return false;   // the SEND button is STOP while a reply streams
        // Source Music handoff: "play X on Source Music" / "send this to Source Music" never goes to the chat model.
        final MusicHandoff.Request musicCmd = attach == null ? MusicHandoff.parse(text) : null;
        if (musicCmd != null) {
            if (typed) { haptic(send); input.setText(""); chat.draft = ""; }
            String lastReply = null, prevUser = null;
            for (int k = chat.messages.size() - 1; k >= 0; k--) {
                ChatStore.Message mm = chat.messages.get(k);
                if (lastReply == null && "assistant".equals(mm.role)) lastReply = Reply.plain(mm.text);
                if (prevUser == null && "user".equals(mm.role)) prevUser = mm.text;
                if (lastReply != null && prevUser != null) break;
            }
            sendToSourceMusic(MusicHandoff.content(musicCmd, lastReply, prevUser));
            if (live) dialogueResume();
            else if (source == SRC_TALK && talkActive) ui.postDelayed(this::talkListen, 400);
            return true;
        }
        // v1.0.9: "send that to my bot Robert" goes to SourceBots, never to the chat model
        final BotCommand.Parsed botCmd = attach == null ? BotCommand.parse(text) : null;
        if (botCmd != null && botCmd.botName.matches("(?i)sev|sevz|sev z")) {   // v1.0.11: "send that to Sev" -> Sevz (SEND_TO_SEV)
            if (typed) { haptic(send); input.setText(""); chat.draft = ""; }
            String lastReply = null, prevUser = null;
            for (int k = chat.messages.size() - 1; k >= 0; k--) {
                ChatStore.Message mm = chat.messages.get(k);
                if (lastReply == null && "assistant".equals(mm.role)) lastReply = Reply.plain(mm.text);
                if (prevUser == null && "user".equals(mm.role)) prevUser = mm.text;
                if (lastReply != null && prevUser != null) break;
            }
            reportNote(sendToSev(BotCommand.content(botCmd, lastReply, prevUser)));
            if (live) dialogueResume();
            return true;
        }
        if (botCmd != null) {
            if (typed) { haptic(send); input.setText(""); chat.draft = ""; }
            sendToNamedBot(botCmd);
            if (live) dialogueResume();
            else if (source == SRC_TALK && talkActive) ui.postDelayed(this::talkListen, 400);
            return true;
        }
        // v1.0.11: "draw a portrait of ..." -> picture (free); "show me photos of ..." -> safe photo search. No chat model call.
        final PicAsk.Ask picAsk = attach == null && ClipMaker.parse(text) == null ? PicAsk.parse(text) : null;
        if (picAsk != null && !busy) {
            if (typed) { haptic(send); input.setText(""); chat.draft = ""; }
            if (picAsk.kind == PicAsk.DRAW) confirmFluxPicture(picAsk.subject, () -> startFluxPicture(picAsk.subject));
            else startPhotoSearch(text, picAsk.subject);
            if (live) dialogueResume();
            return true;
        }
        // v1.0.5: "make a video of X" / "animate my last picture" -> free animated clip made on the tablet (no chat model call)
        final ClipMaker.Request clipReq = attach == null ? ClipMaker.parse(text) : null;
        if (clipReq != null && !busy) {
            if (typed) { haptic(send); input.setText(""); chat.draft = ""; }
            ChatStore.Message cum = new ChatStore.Message("user", text);
            chat.messages.add(cum);
            chat.updated = System.currentTimeMillis();
            store.save(chat);
            addMessageView(cum, true);
            scrollDown(true);
            requestClip(clipReq);
            if (live) dialogueResume();
            return true;
        }
        String missing = missingKeyNow();
        if (missing != null) {
            reportNote(missing);
            if (live) dialogueResume();
            return false;
        }
        if (typed) haptic(send);
        handleMemoryCommand(text);
        ChatStore.Message um = new ChatStore.Message("user", text);
        um.attach = attach;
        if (typed && !pendingFileNames.isEmpty()) {   // v1.0.15: up to 8 files x 25 MB ride with this message
            try { um.extra.put("filesCtx", ChatGlue.filesContext(pendingFileNames, pendingFileTexts)); um.extra.put("files", new JSONArray(pendingFileNames)); } catch (Exception ignored) {}
            pendingFileNames.clear(); pendingFileTexts.clear(); pendingFileBytes = 0; updateFilesChip();
        }
        if (typed) { clearAttachment(false); input.setText(""); chat.draft = ""; }
        chat.messages.add(um);
        if (!chat.customTitle && lastUserIndex() == chat.messages.indexOf(um) && countRole("user") == 1) {
            String t = text.isEmpty() ? "Photo" : text.replaceAll("\\s+", " ");
            chat.title = t.length() > 28 ? t.substring(0, 27) + "\u2026" : t;
            renderTabs();
        }
        chat.updated = System.currentTimeMillis();
        store.save(chat);
        turnQueue.enqueue(chat.id, text, source, um.time);   // v1.0.16: on disk before anything else can fail
        if (memoryOn()) ltm.rememberAsync("user", text);
        bus.turnUpdated(chat.id, chat.title, "user");
        addMessageView(um, true);
        scrollDown(true);
        if (busy) { reportNote("Still finishing the last answer; I'll include this next time."); return true; }
        if (live) dialogue.setState(OrbView.THINKING, "Thinking", null);
        requestReply(null, live || talkActive || !typed ? VOICE_NOTE : null);
        return true;
    }

    private int countRole(String role) {
        int n = 0;
        for (ChatStore.Message m : chat.messages) if (role.equals(m.role)) n++;
        return n;
    }

    /** Builds the API message list from the chat up to (not including) index end. */
    private JSONArray apiMessages(int end, String extra) throws Exception { return apiMessages(end, extra, false); }

    /** Context budgets (characters of verbatim history) for cloud and on-device models. */
    static final int CLOUD_HISTORY_CHARS = 60000, CLOUD_SUMMARY_CHARS = 6000;

    static String nowLine() {
        java.util.TimeZone tz = java.util.TimeZone.getDefault();
        SimpleDateFormat f = new SimpleDateFormat("EEEE, MMMM d, yyyy, h:mm a", Locale.US);
        f.setTimeZone(tz);
        return "Current date and time for the user: " + f.format(new Date()) + " (" + tz.getID() + ").";
    }

    private JSONArray apiMessages(int end, String extra, boolean local) throws Exception {
        JSONArray arr = new JSONArray();
        String sys = prefs.getString("system", DEFAULT_SYSTEM);
        boolean voiceTurn = extra != null && extra.startsWith(VOICE_NOTE);
        // v4.6 smarter context: older turns beyond the budget become a compressed digest in the system prompt
        List<ContextTrim.Turn> turns = new ArrayList<>();
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < end && i < chat.messages.size(); i++) {
            ChatStore.Message m = chat.messages.get(i);
            if (!"user".equals(m.role) && !"assistant".equals(m.role)) continue;
            turns.add(new ContextTrim.Turn(m.role, m.text)); idx.add(i);
        }
        ContextTrim.Result trimmed = local ? ContextTrim.trim(turns, LocalLlm.PROMPT_BUDGET_CHARS - 2200, 1500, 2)
                : ContextTrim.trim(turns, CLOUD_HISTORY_CHARS, CLOUD_SUMMARY_CHARS, 4);
        int startAt = trimmed.firstKept < idx.size() ? idx.get(trimmed.firstKept) : end;
        StringBuilder full = new StringBuilder(PERSONA).append("\n\n").append(CONVERSATION_FLOW).append("\n\n");
        PersonaModes.Mode replyMode = PersonaModes.parse(prefs.getString(PersonaModes.PREF_KEY, "grounded"));
        full.append(PersonaModes.prompt(replyMode)).append("\n\n");
        if (sys != null && !sys.trim().isEmpty()) full.append(sys.trim()).append("\n\n");
        full.append(nowLine()).append("\n\n");
        String mem = memoryOn() ? Memory.promptBlock(this) : "";   // v1.0.15: global Memory opt-in/opt-out
        if (!mem.isEmpty()) full.append(mem).append("\n\n");
        String ltmBlock = memoryOn() ? longTermBlock(end, local) : "";   // v1.0.16 long-term memory (+ SEVZ)
        if (!ltmBlock.isEmpty()) full.append(ltmBlock).append("\n\n");
        if (!trimmed.summary.isEmpty()) full.append(trimmed.summary).append("\n\n");
        if (!voiceTurn && !local) full.append(VISUALS_ADDENDUM).append("\n\n");
        if (Features.FOLLOWUPS && !voiceTurn && !local && prefs.getBoolean("followups", true)) full.append(FOLLOWUP_NOTE);
        arr.put(new JSONObject().put("role", "system").put("content", OwnerRules.PROMPT));   // v4.7: ALWAYS the first message, every model and mode
        String pack = KnowledgePack.text(this);
        if (local && pack.length() > 1800) pack = pack.substring(0, 1800) + "\n…(shortened for the on-device model)";
        arr.put(new JSONObject().put("role", "system").put("content", pack));
        if (muiOn()) full.append("\n\n").append(AiControl.catalog());
        arr.put(new JSONObject().put("role", "system").put("content", full.toString().trim()));
        int lastUser = -1;
        for (int i = 0; i < end && i < chat.messages.size(); i++) if ("user".equals(chat.messages.get(i).role)) lastUser = i;
        int lastAttach = -1;   // v1.0.8: only the newest picture is sent; older ones become a short note
        for (int i = startAt; i < end && i < chat.messages.size(); i++) { ChatStore.Message am0 = chat.messages.get(i); if ("user".equals(am0.role) && am0.attach != null) lastAttach = i; }
        for (int i = startAt; i < end && i < chat.messages.size(); i++) {
            ChatStore.Message m = chat.messages.get(i);
            if (!"user".equals(m.role) && !"assistant".equals(m.role)) continue;
            String text = m.text == null ? "" : m.text;
            if ("user".equals(m.role) && m.extra.has("filesCtx")) text = text + "\n\n" + m.extra.optString("filesCtx");   // v1.0.15: attached files
            if (i == lastUser && extra != null) text = text + "\n\n" + extra;
            if ("user".equals(m.role) && m.attach != null && i != lastAttach) {
                arr.put(new JSONObject().put("role", "user").put("content", (text.isEmpty() ? "" : text + "\n\n") + "[A picture was attached here earlier.]"));
            } else if ("user".equals(m.role) && m.attach != null) {
                JSONArray parts = new JSONArray();
                parts.put(new JSONObject().put("type", "text").put("text", text.isEmpty() ? Vision.DIAGNOSE_PROMPT : text));
                String data = attachmentDataUrl(m.attach);
                if (data != null) parts.put(new JSONObject().put("type", "image_url").put("image_url", new JSONObject().put("url", data)));
                arr.put(new JSONObject().put("role", "user").put("content", parts));
            } else {
                arr.put(new JSONObject().put("role", m.role).put("content", text));
            }
        }
        return arr;
    }

    private String attachmentDataUrl(String name) {
        try {
            Bitmap b = ImageCache.decode(store.mediaFile(name).getAbsolutePath(), Vision.MAX_SIDE);
            if (b == null) return null;
            int[] wh = Vision.fit(b.getWidth(), b.getHeight(), Vision.MAX_SIDE);   // v1.0.8: longest side <= 1568 px, JPEG
            if (wh[0] != b.getWidth() || wh[1] != b.getHeight()) b = Bitmap.createScaledBitmap(b, wh[0], wh[1], true);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 85, bo);
            return "data:image/jpeg;base64," + Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP);
        } catch (Exception e) { return null; }
    }

    /**
     * Streams a reply. target == null appends a new assistant message; otherwise the target is regenerated in place
     * (extra = Longer/Shorter instruction).
     */
    private void requestReply(final ChatStore.Message target, final String extra) {
        requestReply(target, extra, null);
    }

    /** forcedModel != null: the one automatic fallback attempt after an error / empty reply. */
    private static final class SevDown extends Exception {
        SevDown() { super(SevBrain.START_SEV_MESSAGE); }
    }

    /** v1.0.8: brains already tried on this turn (reset when a new turn starts), so no brain is tried twice and nothing loops. */
    private final List<String> turnModels = new ArrayList<>();
    static volatile List<String> visionFree = null;
    static volatile long visionAt = 0;
    private static final java.util.Map<String, String> ocrCache = new java.util.HashMap<>();

    private void requestReply(final ChatStore.Message target, final String extra, final String forcedModel) {
        if (busy) return;
        if (forcedModel == null) turnModels.clear();
        final boolean sevAlways = prefs.getBoolean(SevBrain.PREF_ALWAYS, SevBrain.DEFAULT_ALWAYS);
        final boolean sevFallback = prefs.getBoolean(SevBrain.PREF_FALLBACK, SevBrain.DEFAULT_FALLBACK);
        final boolean localAvail = Features.LOCAL && Models.firstLocal(this, true) != null && LocalLlm.unsupportedReason() == null;
        final String routeSaved = prefs.getString("routeMode", "cloud");
        final String chosen;
        if (forcedModel != null) {
            chosen = forcedModel;
        } else if (ModelRouter.parse(routeSaved) == ModelRouter.Mode.LOCAL) {
            String loc = localAvail ? Models.firstLocal(this, true) : null;
            if (loc == null) {
                reportNote("Local mode needs a downloaded on-device model. Add one in Settings \u203a Add a model, or switch the route to Cloud.");
                if (dialogueActive && chat == dialogueChat) dialogueResume();
                return;
            }
            chosen = loc;
        } else {
            // Optimistic Sev reachability so the UI thread is not blocked; the worker checks for real.
            SevBrain.Decision pick = SevBrain.decide(sevAlways, sevFallback, !online, NetPolicy.privateMode(),
                    false, null, null, true, localAvail, false, false);
            if (pick.source == SevBrain.Source.NONE) {
                reportNote(pick.message != null ? pick.message : SevBrain.START_SEV_MESSAGE);
                if (dialogueActive && chat == dialogueChat) dialogueResume();
                return;
            } else if (pick.source == SevBrain.Source.SEV) {
                chosen = SevBrain.MODEL_ID;
            } else if (pick.source == SevBrain.Source.LOCAL) {
                String loc = Models.firstLocal(this, true);
                if (loc == null) {
                    reportNote(SevBrain.START_SEV_MESSAGE);
                    if (dialogueActive && chat == dialogueChat) dialogueResume();
                    return;
                }
                chosen = loc;
            } else {
                chosen = resolveModel(prefs.getString("model", DEFAULT_MODEL));
            }
        }
        final String model = chosen;
        turnModels.add(model);
        final boolean sev = SevBrain.isSevModel(model);
        final boolean local = !sev && LocalLlm.isLocal(model);
        String missing = missingKeyFor(model);
        if (missing != null) {
            reportNote(missing);
            EcoIssueReporter.reportAsync(this, "error", "network", "MODEL_NOT_READY", missing, "chat", "request", "", 0);
            if (dialogueActive && chat == dialogueChat) dialogueResume();
            return;
        }
        final LocalLlm.Spec lspec = local ? LocalLlm.spec(this, model) : null;
        if (local && lspec == null) {
            reportNote("This on-device model isn't in your model list any more. Pick another one in Settings \u203a Choose model.");
            if (dialogueActive && chat == dialogueChat) dialogueResume();
            return;
        }
        if (local && !LocalLlm.downloaded(this, lspec)) {
            String why = "The on-device model isn't downloaded yet (" + lspec.sizeText() + ", one time).";
            addSystem(why, () -> confirmModelDownload(lspec, true));
            if (dialogueActive && chat == dialogueChat) { dialogue.addNote(why); dialogueResume(); }
            return;
        }
        final SourceCloudBridge.Route route = SourceCloudBridge.route(model, prefs.getString("baseUrl", DEFAULT_BASE_URL),
                prefs.getString("apiKey", ""), prefs.getString(SourceCloudBridge.ONEAI_PREF, ""));
        final String base = route.bridge ? SourceCloudBridge.BRIDGE_URL : prefs.getString("baseUrl", DEFAULT_BASE_URL);
        final String key = route.bearer == null ? "" : route.bearer;
        final String wireModel = model;
        final ChatStore.Chat owner = chat;
        final int end = target == null ? chat.messages.size() : chat.messages.indexOf(target);
        if (end < 0) return;
        final long turnStarted = System.currentTimeMillis();
        turnQueue.markInFlight(owner.id, turnStarted);   // v1.0.16
        final JSONObject body;
        final JSONArray msgs;
        final String attName = lastAttachName(end);
        try {
            msgs = apiMessages(end, extra, local || sev);
            body = new JSONObject().put("model", sev ? SevBrain.WIRE_MODEL : wireModel).put("messages", msgs).put("stream", true);
            // v4.6 privacy: on OpenRouter only use providers that don't store or train on prompts
            if (sev) body.put("max_tokens", SevBrain.MAX_TOKENS);   // v1.0.8: leave room in Sev's 2048-token window
            if (!local && !sev && !route.bridge && !route.oneAiDirect && trimBase(base).contains("openrouter.ai") && prefs.getBoolean("denyDataCollection", true))
                body.put("provider", new JSONObject().put("data_collection", "deny"));
            if (route.bridge) SourceCloudBridge.tuneBridgeBody(body);
        } catch (Exception e) { addSystem("Could not build the request: " + errText(e), null); return; }
        if (BuildConfig.TEST_HOOKS) testLogRequest(model, body);
        final String oldText = target == null ? null : target.text;
        final String oldModel = target == null ? null : target.model;
        final String oldThink = target == null ? null : target.extra.optString("think", null);
        final ChatStore.Message am;
        if (target == null) {
            am = new ChatStore.Message("assistant", "");
            am.model = sev ? SevBrain.LABEL : model;
            chat.messages.add(am);
            addMessageView(am, false);
        } else {
            am = target;
            am.text = "";
            am.model = sev ? SevBrain.LABEL : model;
            am.extra.remove("think");
            am.extra.remove("followups");
            expanded.remove(am);
            LinearLayout box = boxOf.get(am);
            if (box != null) Reply.reset(box);
            renderAssistant(am, false);
        }
        clearFollowupChips();
        stopSpeaking();
        scrollDown(true);
        final Net.Stream s = new Net.Stream();
        stream = s;
        String startLbl = pendingFilesLabel(target == null ? lastUserMsg() : null);
        if (startLbl == null) startLbl = ChatGlue.startLabel(false, attName != null, "your picture", local || sev);
        uiFlow.start(startLbl);
        steps.reset();
        steps.add(startLbl);
        announce(ChatGlue.announcement(uiFlow.state()));
        setBusy(true);
        if (talkActive) setTalkState(sev ? "Asking Sev on this tablet…" : (local && !LocalLlm.loaded(model) ? "Loading the on-device model…" : "Thinking…"), false);
        if (local && !LocalLlm.loaded(model)) toast("Loading the on-device model (a few seconds the first time)…");
        final StringBuilder acc = new StringBuilder();
        final boolean[] queued = {false};
        final long[] firstDeltaAt = {0L};
        final Runnable paint = () -> {
            queued[0] = false;
            if (chat != owner) return;
            String raw;
            synchronized (acc) { raw = acc.toString(); }
            String[] parts = splitReply(raw);
            am.text = ChatGlue.sanitizeMarkdown(AiControl.strip(parts[0]));   // v1.0.15: combined-output sanitizing
            setThink(am, parts[1]);
            if (!am.text.isEmpty() && !"Writing".equals(steps.current())) { steps.add("Writing"); updateStatus(); }
            renderAssistant(am, false);
            if (scrollFlow.onNewContent()) scrollDown(false); else jumpBtn.setVisibility(View.VISIBLE);
            if (dialogueActive && owner == dialogueChat) dialogue.aiPartial(Reply.plain(am.text));
        };
        final Mock mock = BuildConfig.TEST_HOOKS ? testMock : null;
        new Thread(() -> {
            String full = null; Exception err = null;
            Net.StreamListener sink = piece -> {
                if (firstDeltaAt[0] == 0L) firstDeltaAt[0] = System.currentTimeMillis();
                synchronized (acc) { acc.append(piece); }
                uiFlow.append(piece);
                if (!queued[0]) { queued[0] = true; ui.postDelayed(paint, 60); }
            };
            try {
                if (mock != null) full = mock.run(model, s, sink);
                else if (sev) {
                    if (!SevClient.isReachable()) throw new SevDown();
                    body.put("messages", prepareForTablet(msgs, attName, true));   // v1.0.8: no image parts, fits n_ctx
                    full = s.run(SevBrain.COMPLETIONS_URL, null, body, sink);
                } else if (local) full = runLocal(lspec, prepareForTablet(msgs, attName, false), s, sink);
                else {
                    if (Vision.anyImage(msgs) && onOpenRouter() && !route.bridge) prepareOnlinePicture(body, msgs, model, base, attName, am);
                    full = s.run(route.bridge || route.oneAiDirect ? route.url : endpoint(base), key, body, sink);
                }
            } catch (Exception e) { err = e; }
            final String f = full; final Exception e = err;
            runOnUiThread(() -> {
                ui.removeCallbacks(paint);
                stream = null;
                setBusy(false);
                onTurnFinished(owner, turnStarted, e == null && !s.isCancelled(), f != null ? f : acc.toString());   // v1.0.16
                if (!local && !sev && mock == null) Usage.countRequest(this, model);   // on-device, Sev, and mocked turns never count
                boolean stopped = s.isCancelled();
                String[] parts = splitReply(f != null ? f : acc.toString());
                String got = parts[0];
                // v4.7 OWNER RULES, code gates (same for typed / talk / live, cloud / on-device)
                final boolean obeyRetry = extra != null && extra.contains(OwnerRules.OBEY_NOTE);
                if (e == null && !stopped && !got.trim().isEmpty() && OwnerRules.isRefusal(got)) {
                    if (!obeyRetry && chat == owner) {
                        // (A) one automatic retry: an on-device model she added, when one is downloaded, else the same model with the order restated
                        String retryModel = !local && Features.LOCAL && Models.firstLocal(this, true) != null && LocalLlm.unsupportedReason() == null ? Models.firstLocal(this, true) : model;
                        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "gate A: refusal from " + model + " -> retry with " + retryModel);
                        am.text = OwnerRules.REFUSED;   // if the retry errors out, this (not the refusal) is what stays
                        am.model = model;
                        store.save(owner);
                        requestReply(am, extra == null ? OwnerRules.OBEY_NOTE : extra + "\n\n" + OwnerRules.OBEY_NOTE, retryModel);
                        return;
                    }
                    if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "gate A: still refused after retry -> shown as refused");
                    got = OwnerRules.REFUSED;
                }
                boolean unverified = false;
                java.util.List<AiControl.Action> parsedActs = java.util.Collections.emptyList();
                if (e == null && !got.trim().isEmpty()) {
                    parsedActs = AiControl.parse(got);
                    got = AiControl.strip(got);
                }
                final java.util.List<AiControl.Action> acts = parsedActs;
                if (e == null && !got.trim().isEmpty()) {
                    OwnerRules.Performed perf = new OwnerRules.Performed();
                    String lastUserText = "";
                    for (int k = Math.min(end, owner.messages.size()) - 1; k >= 0; k--) if ("user".equals(owner.messages.get(k).role)) { lastUserText = owner.messages.get(k).text; break; }
                    if (Memory.command(lastUserText) != null) perf.add("saved", "stored", "added", "do");
                    boolean willLookup = false;
                    for (AiControl.Action a : acts) if ("web_search".equals(a.name) || "read_page".equals(a.name)) willLookup = true;
                    if (!willLookup) {
                        String guarded = OwnerRules.guardLiveData(lastUserText, got);
                        if (!guarded.equals(got) && BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "gate C+: live-data question answered with numbers -> replaced with honest answer");
                        got = guarded;
                    }
                    boolean webVerified = extra != null && extra.contains("ACTION RESULTS");
                    got = OwnerRules.guardSourceClaims(got, willLookup || webVerified);
                    OwnerRules.ActionResult ar = OwnerRules.stripFalseActions(got, perf);
                    if (!ar.blocked.isEmpty() && BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "gate B: blocked false action claims " + ar.blocked);
                    got = ar.text;
                    got = ConversationFlow.cleanOpener(got);   // v1.0.21: drop scripted openers ("Certainly!", "As an AI...")
                    unverified = !OwnerRules.REFUSED.equals(got.trim()) && OwnerRules.hasUnverifiedFacts(got) && !willLookup;
                    if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "gate C: unverified=" + unverified);
                }
                final boolean uv = unverified;
                if (e == null && (!got.trim().isEmpty() || stopped)) {
                    am.text = got.trim().isEmpty() ? "(stopped)" : ChatGlue.sanitizeMarkdown(got.trim());
                    try {
                        if (uv) am.extra.put("unverified", true); else am.extra.remove("unverified");
                        if (firstDeltaAt[0] > 0L) am.extra.put("ttft_ms", Math.max(0L, firstDeltaAt[0] - turnStarted));
                        else am.extra.remove("ttft_ms");
                    } catch (Exception ignored) {}
                    setThink(am, parts[1]);
                    setFollowups(am, parts[2]);
                    owner.updated = System.currentTimeMillis();
                    store.save(owner);
                    if (wasStopped || !hasWindowFocus()) {
                        EcoNotify.status(this, EcoNotify.STATUS_ID, "Reply ready", "Your reply in Great Source AI is finished.");
                    }
                    if (chat == owner) {
                        renderAssistant(am, true);
                        maybeOfferArtifact(am, !stopped);
                        showFollowupChips(am);
                        maybeSuggestMemory(owner, end);
                        scrollDown(false);
                        haptic(send);
                        if (!stopped && muiOn() && !locked && !acts.isEmpty())
                            ui.post(() -> runMuiActions(acts, owner));
                    }
                    if (dialogueActive && owner == dialogueChat) {
                        String plain = OwnerRules.spoken(Reply.plain(am.text), uv);
                        dialogue.aiDone(plain);
                        if (stopped) dialogueResume();
                        else speakInDialogue(plain);
                    } else if (talkActive && !stopped && chat == owner) speak(OwnerRules.spoken(Reply.plain(am.text), uv), this::talkListenAgain);
                    else if (talkActive && stopped && listenOwner == OWNER_TALK) talkListenAgain();
                    else if (transcriptScreen != null && transcriptScreen.showing() && !stopped && chat == owner) {   // v1.0.15: live transcript screen speaks, barge-in can cut it
                        transcriptScreen.botSpeaking(true);
                        speak(OwnerRules.spoken(Reply.plain(am.text), uv), () -> { if (transcriptScreen != null) transcriptScreen.botSpeaking(false); });
                    }
                    else if (prefs.getBoolean("autoRead", false) && !stopped) speak(OwnerRules.spoken(Reply.plain(am.text), uv), null);
                    if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "final reply" + (uv ? " [" + OwnerRules.UNVERIFIED + "]" : "") + ": " + am.text.replace('\n', ' '));
                } else {
                    Integer errCode = (e instanceof Net.HttpError) ? Integer.valueOf(((Net.HttpError) e).code) : null;
                    String errMsg = e != null ? String.valueOf(e.getMessage()) : null;
                    // v1.0.8: what was already tried on THIS turn (not just what this one request was)
                    boolean triedOnline = false, triedSev = false, triedLocal = false;
                    int onlineTries = 0;
                    for (String tm : turnModels) {
                        if (SevBrain.isSevModel(tm)) triedSev = true;
                        else if (LocalLlm.isLocal(tm)) triedLocal = true;
                        else { triedOnline = true; onlineTries++; }
                    }
                    // v1.1.1: on quota/limit/error, try every remaining Source Cloud model before the tablet brain.
                    final String onlineFb = (!stopped && !local && !sev && online
                            && !(e instanceof NetPolicy.Blocked) && !(e instanceof UnknownHostException)
                            && !(e instanceof Net.HttpError && ((Net.HttpError) e).code == 401)
                            && (route.bridge || SourceCloudBridge.isOneAiModel(model)))
                            ? nextOnlineFallback(model, turnModels) : null;
                    if (onlineFb != null) {
                        if (target == null) {
                            owner.messages.remove(am);
                            View v = rowOf.remove(am);
                            if (v != null) messageList.removeView(v);
                        } else { am.text = oldText; am.model = oldModel; }
                        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "fallback chain: " + model + " failed (" + (e == null ? "empty reply" : e.getClass().getSimpleName()) + ") -> " + onlineFb);
                        if (chat == owner) {
                            toast("No answer from " + shortModel(model) + "; trying " + shortModel(onlineFb));
                            requestReply(target, extra, onlineFb);
                            return;
                        }
                    }
                    boolean freeRetryDone = true;
                    SevBrain.Decision nextBrain = SevBrain.decide(sevAlways, sevFallback,
                            !online || (e instanceof UnknownHostException), NetPolicy.privateMode(),
                            triedOnline, errCode, errMsg,
                            !triedSev, localAvail, triedSev, triedLocal, freeRetryDone);
                    String tabletNext = null;
                    if (!stopped && nextBrain.source == SevBrain.Source.SEV) tabletNext = SevBrain.MODEL_ID;
                    else if (!stopped && nextBrain.source == SevBrain.Source.LOCAL) tabletNext = Models.firstLocal(MainActivity.this, true);
                    if (tabletNext != null && !tabletNext.equals(model)) {
                        if (target == null) {
                            owner.messages.remove(am);
                            View v = rowOf.remove(am);
                            if (v != null) messageList.removeView(v);
                        } else { am.text = oldText; am.model = oldModel; }
                        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "sev-fallback: " + model + " failed (" + (e == null ? "empty reply" : e.getClass().getSimpleName()) + ") -> " + tabletNext);
                        if (chat == owner) {
                            toast(SevBrain.isSevModel(tabletNext) ? "Switching to Sev on this tablet" : "Sev isn't running; using the on-device model");
                            requestReply(target, extra, tabletNext);
                            return;
                        }
                    }
                    if (!stopped && nextBrain.source == SevBrain.Source.NONE && nextBrain.message != null) {
                        if (target == null) {
                            owner.messages.remove(am);
                            View v = rowOf.remove(am);
                            if (v != null) messageList.removeView(v);
                        } else {
                            am.text = oldText; am.model = oldModel;
                            if (oldThink != null) setThink(am, oldThink);
                            LinearLayout box = boxOf.get(am);
                            if (box != null) Reply.reset(box);
                            if (chat == owner) renderAssistant(am, true);
                        }
                        store.save(owner);
                        // v1.0.8: when Sev itself answered with an error (not "isn't running"), show that error with Retry
                        final String shown = (sev && e != null && !(e instanceof SevDown)) ? friendly(e) : nextBrain.message;
                        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "error shown for sev fallback: " + shown);
                        if (chat == owner) addSystem(shown, () -> requestReply(target, extra));
                        if (dialogueActive && owner == dialogueChat) { dialogue.aiFailed(); dialogue.addNote(shown); dialogueResume(); }
                        else if (talkActive && listenOwner == OWNER_TALK) talkListenAgain();
                        if (!local && !sev) refreshUsageAsync();
                        return;
                    }
                    // v1.1.1: the online model chain above tries every remaining cloud model before the tablet brain.
                    // failure: restore previous state, keep the user's message, offer Retry
                    if (target == null) {
                        owner.messages.remove(am);
                        View v = rowOf.remove(am);
                        if (v != null) messageList.removeView(v);
                    } else {
                        am.text = oldText; am.model = oldModel;
                        if (oldThink != null) setThink(am, oldThink);
                        LinearLayout box = boxOf.get(am);
                        if (box != null) Reply.reset(box);
                        if (chat == owner) renderAssistant(am, true);
                    }
                    store.save(owner);
                    String oneAiMsg = e == null ? null : SourceCloudBridge.friendlyOneAiError(model, route.bridge, e.getMessage());
                    String msg = e instanceof SevDown ? SevBrain.START_SEV_MESSAGE
                            : oneAiMsg != null ? oneAiMsg
                            : (e != null ? friendly(e) : "The model sent an empty reply. Try again or pick another model.");
                    if (BuildConfig.TEST_HOOKS && e != null) Log.i("GSAI-TEST", "error shown for " + e.getClass().getSimpleName() + ": " + (isDailyLimit(e) && !sevFallback ? CREDIT_LINE : msg));
                    // v1.1.0: real IssueEvent + local warning (no prompt text, no secrets) and an error notification.
                    String errName = e == null ? "EMPTY_REPLY" : e.getClass().getSimpleName();
                    EcoIssueReporter.reportAsync(this, "error", e == null ? "logic" : "network", errName, msg,
                            "chat", "reply", e == null ? "" : Log.getStackTraceString(e), System.currentTimeMillis() - turnStarted);
                    if (GitHubPatStore.has(this)) EcoNotify.issue(this, EcoNotify.ISSUE_ID + 2, "Reply failed", "A reply failed. Open Great Source AI for details and Retry.");
                    if (e != null && isDailyLimit(e) && !sevFallback) {   // fallback off: keep the old credit line
                        msg = CREDIT_LINE;
                        if (chat == owner) addCreditLine();
                    } else if (chat == owner) addSystem(msg, () -> requestReply(target, extra));
                    if (dialogueActive && owner == dialogueChat) { dialogue.aiFailed(); dialogue.addNote(msg); dialogueResume(); }
                    else if (talkActive && listenOwner == OWNER_TALK) talkListenAgain();
                }
                if (!local) refreshUsageAsync();
            });
        }).start();
    }

    /** v1.0.8: file name of the newest picture attached to a user message before index end, or null. */
    private String lastAttachName(int end) {
        String n = null;
        for (int i = 0; i < end && i < chat.messages.size(); i++) { ChatStore.Message m = chat.messages.get(i); if ("user".equals(m.role) && m.attach != null) n = m.attach; }
        return n;
    }

    /** v1.0.8 (worker thread): text read from the attached picture on this tablet (ML Kit), cached per file. */
    private String ocrOf(String attName) {
        if (attName == null) return "";
        synchronized (ocrCache) { String c = ocrCache.get(attName); if (c != null) return c; }
        String t = "";
        try { t = Ocr.read(store.mediaFile(attName).getAbsolutePath()); } catch (Throwable ex) { t = ""; }
        synchronized (ocrCache) { ocrCache.put(attName, t); }
        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "ocr chars=" + t.length() + " text=[" + t.replace('\n', '|') + "]");
        return t;
    }

    /** v1.0.8 (worker thread): Sev / on-device request: pictures become recognized text; Sev's request is fitted to its context window. */
    private JSONArray prepareForTablet(JSONArray msgs, String attName, boolean forSev) throws Exception {
        JSONArray m = msgs;
        if (Vision.anyImage(m)) {
            runOnUiThread(() -> toast("Only the text in the picture was read (this brain can't see pictures)"));
            m = Vision.withOcr(m, ocrOf(attName));
        }
        if (forSev) m = SevFit.fit(m, SevClient.contextSize(), SevBrain.MAX_TOKENS);
        if (BuildConfig.TEST_HOOKS) { try { Log.i("GSAI-TEST", "prepared for tablet: " + m.length() + " msgs, ~" + SevFit.promptTokens(m) + " tokens, last=[" + m.getJSONObject(m.length() - 1).optString("content").replace('\n', '|') + "]"); } catch (Exception ignored) {} }
        return m;
    }

    /** v1.0.8 (worker thread): a picture goes online only to a free vision model; else its text is read on the tablet. */
    private void prepareOnlinePicture(JSONObject body, JSONArray msgs, String model, String base, String attName, final ChatStore.Message am) throws Exception {
        List<String> vis = freeVisionModels(base);
        String vm = Vision.resolve(model, vis);
        if (vm == null) {
            body.put("messages", Vision.withOcr(msgs, ocrOf(attName)));
            runOnUiThread(() -> toast("No free vision model available: only the text in the picture was read"));
        } else if (!vm.equals(model)) {
            body.put("model", vm);
            runOnUiThread(() -> { am.model = vm; toast(Vision.switchNote(vm)); });
        }
    }

    /** Live list of free OpenRouter models that accept images (ranked), refreshed every 30 minutes. */
    private List<String> freeVisionModels(String base) {
        long now = System.currentTimeMillis();
        if (visionFree != null && now - visionAt < 30 * 60_000L) return visionFree;
        try {
            List<String> r = rankFree(Vision.filterFreeVision(Net.json("GET", trimBase(base) + "/models", null, null).getJSONArray("data")));
            visionFree = r; visionAt = now;
        } catch (Exception ignored) {}
        return visionFree;
    }

    /** Null when the model can be used now, else what's missing. */
    private String missingKeyFor(String model) {
        if (SevBrain.isSevModel(model) || LocalLlm.isLocal(model)) return null;
        if (NetPolicy.privateMode()) return "Private mode is on: only the on-device model can answer.";
        // v1.0.19: with no custom key, chat goes through the Source Cloud AI Bridge automatically.
        return null;
    }

    private String missingKeyNow() {
        if (prefs.getBoolean(SevBrain.PREF_ALWAYS, SevBrain.DEFAULT_ALWAYS)) return null;
        boolean fb = prefs.getBoolean(SevBrain.PREF_FALLBACK, SevBrain.DEFAULT_FALLBACK);
        if (fb && (!online || NetPolicy.privateMode())) return null;
        return missingKeyFor(resolveModel(prefs.getString("model", DEFAULT_MODEL)));
    }

    /** Runs the on-device model on this (background) thread, streaming text pieces. */
    private String runLocal(LocalLlm.Spec spec, JSONArray msgs, Net.Stream s, Net.StreamListener l) throws Exception {
        long tl = System.currentTimeMillis();
        boolean wasLoaded = LocalLlm.loaded(spec.slug);
        LocalLlm.ensureLoaded(this, spec);
        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "local: load " + (wasLoaded ? "already loaded" : (System.currentTimeMillis() - tl) + " ms"));
        String prompt = LocalLlm.chatml(msgs, prefs.getBoolean("localThink", false));
        final long[] firstAt = {0};
        final StringBuilder out = new StringBuilder();
        final boolean[] cancelSent = {false};
        long t0 = System.currentTimeMillis();
        final int[] pieces = {0};
        LocalLlm.generate(prompt, prefs.getBoolean("localThink", false) ? 1200 : LocalLlm.MAX_REPLY_TOKENS, bytes -> {
            if (s.isCancelled()) { if (!cancelSent[0]) { cancelSent[0] = true; LocalLlm.cancel(); } return; }
            String p = LocalLlm.utf8(bytes);
            out.append(p);
            if (pieces[0] == 0) firstAt[0] = System.currentTimeMillis();
            pieces[0]++;
            l.onDelta(p);
        });
        if (BuildConfig.TEST_HOOKS) {
            long tEnd = System.currentTimeMillis();
            Log.i("GSAI-TEST", "local: " + pieces[0] + " pieces in " + (tEnd - t0) + " ms, prompt chars " + prompt.length()
                    + ", first piece after " + (firstAt[0] > 0 ? (firstAt[0] - t0) + " ms" : "none")
                    + ", decode " + (firstAt[0] > 0 && pieces[0] > 1 ? String.format(Locale.US, "%.2f", (pieces[0] - 1) * 1000.0 / Math.max(1, tEnd - firstAt[0])) : "n/a") + " pieces/s");
            Log.i("GSAI-TEST", "local reply: " + out.toString().replace('\n', ' '));
        }
        return out.toString();
    }

    /** [visible text, thoughts, follow-ups] from a raw (possibly still streaming) reply. */
    static String[] splitReply(String raw) {
        if (raw == null) raw = "";
        StringBuilder think = new StringBuilder();
        String t = raw;
        // a reply that starts inside a think block (template-opened) only has the closing tag
        int close0 = t.indexOf("</think>"), open0 = t.indexOf("<think>");
        if (close0 >= 0 && (open0 < 0 || close0 < open0)) { think.append(t.substring(0, close0)); t = t.substring(close0 + 8); }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?s)<think>(.*?)</think>").matcher(t);
        StringBuffer sb = new StringBuffer();
        while (m.find()) { think.append(think.length() > 0 ? "\n" : "").append(m.group(1)); m.appendReplacement(sb, ""); }
        m.appendTail(sb);
        t = sb.toString();
        int open = t.indexOf("<think>");
        if (open >= 0) { think.append(think.length() > 0 ? "\n" : "").append(t.substring(open + 7)); t = t.substring(0, open); }
        String follow = "";
        int fm = t.indexOf(FOLLOWUP_MARK);
        if (fm >= 0) { follow = t.substring(fm + FOLLOWUP_MARK.length()); t = t.substring(0, fm); }
        else {   // hide a partially streamed marker
            for (int k = Math.min(FOLLOWUP_MARK.length() - 1, t.length()); k >= 3; k--)
                if (t.endsWith(FOLLOWUP_MARK.substring(0, k))) { t = t.substring(0, t.length() - k); break; }
        }
        return new String[]{t.trim(), think.toString().trim(), follow.trim()};
    }

    private static void setThink(ChatStore.Message m, String think) {
        try { if (think == null || think.trim().isEmpty()) m.extra.remove("think"); else m.extra.put("think", think.trim()); } catch (Exception ignored) {}
    }

    private static void setFollowups(ChatStore.Message m, String block) {
        try {
            JSONArray a = new JSONArray();
            if (block != null) for (String line : block.split("\n")) {
                String q = line.replaceAll("^[\\s\\-*•\\d.)]+", "").trim();
                if (q.length() >= 3 && q.length() <= 120 && a.length() < 3) a.put(q);
            }
            if (a.length() == 0) m.extra.remove("followups"); else m.extra.put("followups", a);
        } catch (Exception ignored) {}
    }

    // =====================================================================================
    // v4.6: follow-up chips, memory suggestions, thoughts, test hooks
    // =====================================================================================

    private View followupRow;

    private void clearFollowupChips() {
        if (followupRow != null) { messageList.removeView(followupRow); followupRow = null; }
    }

    /** 2–3 tappable next questions under the newest reply (never spoken; stripped from the text). */
    private void showFollowupChips(ChatStore.Message m) {
        clearFollowupChips();
        JSONArray a = m.extra.optJSONArray("followups");
        if (a == null || a.length() == 0 || dialogueActive) return;
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < a.length(); i++) {
            final String q = a.optString(i);
            TextView chip = Reply.chip(this, th, "\u2197 " + q);
            chip.setContentDescription("Ask: " + q);
            chip.setOnClickListener(v -> {
                if (busy) { toast("Wait for the reply or tap STOP"); return; }
                haptic(v);
                input.setText(q);
                onSend();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = dp(4);
            col.addView(chip, lp);
        }
        LinearLayout.LayoutParams rp = rowParams(false);
        col.setLayoutParams(rp);
        followupRow = col;
        messageList.addView(col);
    }

    /** After a reply: offer to remember a personal fact the user just mentioned ("my name is …"). */
    private void maybeSuggestMemory(ChatStore.Chat owner, int userEnd) {
        ChatStore.Message u = null;
        for (int i = Math.min(userEnd, owner.messages.size()) - 1; i >= 0; i--)
            if ("user".equals(owner.messages.get(i).role)) { u = owner.messages.get(i); break; }
        if (u == null) return;
        final String fact = Memory.suggestion(this, u.text);
        if (fact == null) return;
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setBackground(rounded(th.night ? c("#99000000") : c("#F2FFFDF8"), th.fieldStroke, 12));
        b.setPadding(dp(10), dp(6), dp(6), dp(6));
        TextView t = new TextView(this);
        t.setText("Remember this? \u201C" + fact + "\u201D");
        t.setTextColor(th.night ? Color.WHITE : th.fieldText);
        t.setTextSize(13);
        b.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView yes = Reply.chip(this, th, "Remember");
        yes.setOnClickListener(v -> { rememberFact(fact); messageList.removeView(b); toast("Remembered: " + fact); });
        b.addView(yes);
        TextView no = Reply.chip(this, th, "\u2715");
        no.setContentDescription("No thanks");
        no.setOnClickListener(v -> messageList.removeView(b));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        np.leftMargin = dp(4);
        b.addView(no, np);
        b.setLayoutParams(rowParams(false));
        messageList.addView(b);
    }

    /** "Remember that …" typed or spoken: save it (the message still goes to the model, which can acknowledge it). */
    private void handleMemoryCommand(String text) {
        String fact = Memory.command(text);
        if (fact == null) return;
        if (rememberFact(fact)) toast("Remembered: " + fact);
        else toast("Already remembered");
    }

    private void showMemory() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), 0);
        box.addView(dialogTextSmall("Things the assistant remembers about you. They're sent with every conversation (to the model you use), "
                + "stored only on this phone and never put in backups. Say or type \u201CRemember that …\u201D to add one."));
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        box.addView(list);
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            list.removeAllViews();
            List<String> items = Memory.all(this);
            if (items.isEmpty()) list.addView(dialogText("Nothing saved yet."));
            for (int i = 0; i < items.size(); i++) {
                final int k = i;
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                TextView t = new TextView(this);
                t.setText("\u2022 " + items.get(i));
                t.setTextColor(th.dialogText);
                t.setTextSize(14);
                t.setPadding(0, dp(6), dp(6), dp(6));
                row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                TextView del = Reply.chip(this, th, "\u2715");
                del.setContentDescription("Delete " + items.get(i));
                del.setOnClickListener(v -> showThemed(themedDialog("Delete this memory?")
                        .setView(dialogText("Remove \u201C" + items.get(k) + "\u201D from memory?"))
                        .setPositiveButton("Delete", (d, w) -> { auditDeletion("memory", items.get(k), "tap-x", true); Memory.remove(this, k); fill[0].run(); })
                        .setNegativeButton("Cancel", null)));
                row.addView(del);
                list.addView(row);
            }
        };
        fill[0].run();
        final EditText add = field(box, "Add a memory", "", false);
        smallButton(box, "Add", v -> {
            if (rememberFact(add.getText().toString())) { add.setText(""); fill[0].run(); }
        });
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        showPage(page("Memory").setView(sv).setPositiveButton("Done", null));
    }

    // ---- test hooks (only compiled in when built with -PtestHooks; never in the delivered APK) ----

    /** Scripted model replies for logic tests: no network. A model slug containing "/fail" throws a 503. */
    static final class Mock {
        final String reply;
        Mock(String r) { reply = r; }
        String run(String model, Net.Stream s, Net.StreamListener l) throws Exception {
            Thread.sleep(400);
            if (model.contains("/fail")) throw new Net.HttpError(503, "mock provider failure");
            if (reply.startsWith("MOCK400") && !SevBrain.isSevModel(model)) throw new Net.HttpError(400, "Provider returned error");
            if (reply.startsWith("MOCK429")) throw new Net.HttpError(429, "Rate limit exceeded: free-models-per-day. Add 10 credits to unlock 1000 free model requests per day");
            for (int i = 0; i < reply.length() && !s.isCancelled(); i += 12) {
                l.onDelta(reply.substring(i, Math.min(reply.length(), i + 12)));
                Thread.sleep(40);
            }
            return reply;
        }
    }

    static volatile Mock testMock = null;

    private void testLogRequest(String model, JSONObject body) {
        try {
            JSONArray m = body.getJSONArray("messages");
            String sys = m.getJSONObject(0).optString("content");
            Log.i("GSAI-TEST", "request model=" + model + " wire=" + body.optString("model") + " messages=" + m.length()
                    + " provider=" + body.optJSONObject("provider"));
            for (int i = 0; i < sys.length(); i += 900) Log.i("GSAI-TEST", "system[" + i + "]: " + sys.substring(i, Math.min(sys.length(), i + 900)));
            for (int i = 0; i < m.length(); i++) {
                JSONObject mi = m.getJSONObject(i);
                String ct = String.valueOf(mi.opt("content"));
                Log.i("GSAI-TEST", "msg[" + i + "] " + mi.optString("role") + ": " + (ct.length() > 300 ? ct.substring(0, 300) + "\u2026" : ct).replace('\n', ' '));
            }
        } catch (Exception ignored) {}
    }

    /** Test hook: run the three owner-rule gates on an injected reply and log the verdicts. */
    private void testGate(String reply) {
        if (!BuildConfig.TEST_HOOKS || reply == null) return;
        reply = reply.replace("\\n", "\n");
        OwnerRules.ActionResult ar = OwnerRules.stripFalseActions(reply, new OwnerRules.Performed());
        Log.i("GSAI-TEST", "testGate in=[" + reply + "] refusal=" + OwnerRules.isRefusal(reply) + " blocked=" + ar.blocked
                + " out=[" + ar.text + "] unverified=" + OwnerRules.hasUnverifiedFacts(ar.text) + " spoken=[" + OwnerRules.spoken(Reply.plain(ar.text), OwnerRules.hasUnverifiedFacts(ar.text)) + "]");
    }

    private void handleTestIntent(Intent i) {
        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "models chat=" + prefs.getString("model", DEFAULT_MODEL) + " pictures=" + prefs.getString("imageModel", DEFAULT_IMAGE_MODEL));
        if (!BuildConfig.TEST_HOOKS || i == null || i.getExtras() == null) return;
        Bundle x = i.getExtras();
        if (x.containsKey("test_model")) { prefs.edit().putString("model", x.getString("test_model")).apply(); Log.i("GSAI-TEST", "model set " + x.getString("test_model")); }
        if (x.containsKey("test_pref_bool")) { String[] kv = x.getString("test_pref_bool").split("="); prefs.edit().putBoolean(kv[0], Boolean.parseBoolean(kv[1])).apply(); Log.i("GSAI-TEST", "pref " + kv[0] + "=" + kv[1]); }
        if (x.containsKey("test_pref_str")) { String v = x.getString("test_pref_str"); int k = v.indexOf('='); prefs.edit().putString(v.substring(0, k), v.substring(k + 1)).apply(); Log.i("GSAI-TEST", "pref set " + v.substring(0, k)); }
        if (x.containsKey("test_mock")) { String m = x.getString("test_mock"); testMock = m == null || m.isEmpty() ? null : new Mock(m.replace("\\n", "\n")); Log.i("GSAI-TEST", "mock " + (testMock != null)); }
        if (x.containsKey("test_attach")) { importImage(Uri.fromFile(new File(x.getString("test_attach")))); Log.i("GSAI-TEST", "attach hook " + x.getString("test_attach")); }
        if (x.containsKey("test_send")) { input.setText(x.getString("test_send")); onSend(); }
        if (x.containsKey("test_gate")) testGate(x.getString("test_gate"));
        if (x.containsKey("test_clip")) testClip(x.getInt("test_clip", 3));
        if (x.containsKey("test_dialogue")) openDialogue();
        if (x.containsKey("test_speaking")) {   // simulate the AI speaking in Open Dialogue (no TTS needed)
            spokenNow = x.getString("test_speaking");
            dialogue.setState(OrbView.SPEAKING, "Speaking", "Talk to interrupt");
            Log.i("GSAI-TEST", "simulated speaking");
        }
        if (x.containsKey("test_heard")) listenCb.onHeard(x.getString("test_heard"));
        if (x.containsKey("test_utter")) listenCb.onUtterance(x.getString("test_utter"));
        if (x.containsKey("test_net")) {   // try an arbitrary URL through the allowlist
            final String url = x.getString("test_net");
            new Thread(() -> {
                try { Net.text("GET", url, null, null); Log.i("GSAI-TEST", "net allowed " + NetPolicy.host(url)); }
                catch (NetPolicy.Blocked b) { Log.i("GSAI-TEST", "net BLOCKED " + b.getMessage()); }
                catch (Exception e) { Log.i("GSAI-TEST", "net allowed but failed " + NetPolicy.host(url) + " " + e.getClass().getSimpleName()); }
            }).start();
        }
        if (x.containsKey("test_memory_dump")) Log.i("GSAI-TEST", "memory=" + Memory.all(this));
        if (x.containsKey("test_split")) {
            String[] sp = splitReply(x.getString("test_split").replace("\\n", "\n"));
            Log.i("GSAI-TEST", "split visible=[" + sp[0] + "] think=[" + sp[1] + "] follow=[" + sp[2] + "]");
        }
    }

    /** v4.5: hide a model's raw <think>…</think> reasoning (also an unfinished block while streaming). */
    static String stripThink(String t) {
        if (t == null || !t.contains("<think>")) return t;
        String s = t.replaceAll("(?s)<think>.*?</think>", "");
        int open = s.indexOf("<think>");
        if (open >= 0) s = s.substring(0, open);
        return s.replaceFirst("^\\s+", "");
    }

    private static boolean isDailyLimit(Exception e) {
        if (!(e instanceof Net.HttpError) || ((Net.HttpError) e).code != 429) return false;
        String m = String.valueOf(e.getMessage()).toLowerCase(Locale.US);
        return m.contains("per-day") || m.contains("per day") || m.contains("daily");
    }

    private void stopStreaming() {
        if (uiFlow.state() == ChatFlow.Stream.State.STREAMING) { uiFlow.stop(); announce(ChatGlue.announcement(uiFlow.state())); }   // v1.0.15: one tap, no confirm
        Net.Stream s = stream;
        if (s != null) { s.cancel(); haptic(send); }
        LocalLlm.cancel();
    }

    /** Tap on an assistant bubble: Longer / Shorter / Try again / Copy / Share. */
    public void bubbleTap(final ChatStore.Message m, View anchor) {
        if (!"assistant".equals(m.role)) return;
        if (busy) { toast("Wait for the reply or tap STOP"); return; }
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Longer");
        pm.getMenu().add(0, 2, 1, "Shorter");
        pm.getMenu().add(0, 3, 2, "Try again");
        pm.getMenu().add(0, 4, 3, "Copy");
        pm.getMenu().add(0, 5, 4, "Share");
        pm.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: requestReply(m, LONGER); break;
                case 2: requestReply(m, SHORTER); break;
                case 3: requestReply(m, null); break;
                case 4: copy(Reply.plain(m.text)); break;
                default: shareText(Reply.plain(m.text)); break;
            }
            return true;
        });
        pm.show();
    }

    private void copy(String s) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) { cm.setPrimaryClip(ClipData.newPlainText("Great Source AI", s)); toast("Copied"); }
    }

    /**
     * v1.0.8/1.0.9: opens SourceBots with the reply text as a draft (she picks the bot and taps SEND there).
     * v1.0.9: a brand-new Intent on every tap, its own task (FLAG_ACTIVITY_NEW_TASK), a unique identity and request id,
     * and the text in both EXTRA_TEXT and ClipData, so SourceBots can never be handed an older or empty extra.
     */
    private void sendToSourceBots(String reply) {
        String text = SbLink.clean(reply);
        if (text.isEmpty()) { toast("Nothing to send"); return; }
        if (!sourceBotsInstalled()) { toast(SbLink.NOT_INSTALLED); return; }
        Intent i = freshSendIntent(text);
        attachIdeaBrief(i, text);
        keepUnlockedOnce = true;
        try {
            startActivity(i);
            EcoNotify.status(this, EcoNotify.STATUS_ID + 1, "Sent to Source Bots", "Pick a bot to review the draft in Source Bots.");
        } catch (Exception e) { keepUnlockedOnce = false; toast("Couldn't open SourceBots. Update it to 0.7.1 or newer."); }
    }

    /** Adds a validated IdeaBrief alongside the existing text handoff; older SourceBots ignores the extra. */
    private void attachIdeaBrief(Intent i, String assistantText) {
        if (i == null || chat == null) return;
        String userText = "";
        for (int k = chat.messages.size() - 1; k >= 0; k--) {
            ChatStore.Message m = chat.messages.get(k);
            if ("user".equals(m.role)) { userText = m.text == null ? "" : m.text; break; }
        }
        JSONObject brief = EcosystemProtocol.ideaBriefFromChat(chat.id, chat.title, userText, assistantText == null ? "" : assistantText,
                System.currentTimeMillis());
        if (EcosystemProtocol.validateIdeaBrief(brief).isEmpty()) i.putExtra(EcosystemProtocol.EXTRA_IDEA_BRIEF, brief.toString());
    }

    /** v1.0.11: 3-app bridge sender. Text goes straight to Sevz (com.sourceai.sevz.action.SEND_TO_SEV); Sevz checks this app's cert. */
    String sendToSev(String text) {
        if (text == null || text.trim().isEmpty()) return "Nothing to send to Sevz yet.";
        Intent i = new Intent("com.sourceai.sevz.action.SEND_TO_SEV");
        i.setPackage("com.sourceai.sevz");
        String t = text.trim();
        if (t.length() > 4000) t = t.substring(0, 4000);
        i.putExtra("text", t);
        i.putExtra("source", "great-source-ai");
        i.putExtra("start", true);
        keepUnlockedOnce = true;
        try {
            Bundle opts = null;
            if (Build.VERSION.SDK_INT >= 34) opts = android.app.ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle();
            startActivityForResult(i, 7322, opts);   // for a result, so Sevz can see the caller is Great Source AI
            return "Sent to Sevz.";
        } catch (android.content.ActivityNotFoundException e) {
            keepUnlockedOnce = false;
            return "Sevz isn't installed or is too old to take messages from Great Source AI.";
        } catch (Exception e) {
            keepUnlockedOnce = false;
            return "Couldn't send to Sevz: " + e.getMessage();
        }
    }

    private boolean sourceBotsInstalled() {
        try { getPackageManager().getPackageInfo(SbLink.PACKAGE, 0); return true; } catch (Exception e) { return false; }
    }

    private Intent freshSendIntent(String text) {
        String id = java.util.UUID.randomUUID().toString();
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.setPackage(SbLink.PACKAGE);
        i.putExtra(Intent.EXTRA_TEXT, text);
        i.putExtra(BotCommand.EXTRA_REQUEST_ID, id);
        i.putExtra(BotCommand.EXTRA_SOURCE, BotCommand.SOURCE);
        i.setClipData(ClipData.newPlainText("Great Source AI", text));
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (Build.VERSION.SDK_INT >= 29) i.setIdentifier(id);
        return i;
    }

    /** v1.0.9: "send that to my bot NAME". Explicit intent to SourceBots (contract in NOTES-v1.0.9.md); falls back to the share picker. */
    private void sendToNamedBot(BotCommand.Parsed cmd) {
        String lastReply = null, prevUser = null;
        for (int k = chat.messages.size() - 1; k >= 0; k--) {
            ChatStore.Message mm = chat.messages.get(k);
            if (lastReply == null && "assistant".equals(mm.role)) lastReply = Reply.plain(mm.text);
            if (prevUser == null && "user".equals(mm.role)) prevUser = mm.text;
            if (lastReply != null && prevUser != null) break;
        }
        String text = BotCommand.content(cmd, lastReply, prevUser);
        if (text.isEmpty()) { reportNote("There's nothing to send to " + cmd.botName + " yet. Ask me something first, or say \u201Csend this to my bot " + cmd.botName + ": \u2026\u201D."); return; }
        if (!sourceBotsInstalled()) { reportNote(SbLink.NOT_INSTALLED); return; }
        if (busy && !lastReplyComplete()) toast("The reply is still coming in; sending what's there now");
        String id = java.util.UUID.randomUUID().toString();
        Intent i = new Intent(BotCommand.ACTION);
        i.setPackage(SbLink.PACKAGE);
        i.putExtra(BotCommand.EXTRA_BOT_NAME, cmd.botName);
        i.putExtra(BotCommand.EXTRA_TEXT, text);
        i.putExtra(BotCommand.EXTRA_SOURCE, BotCommand.SOURCE);
        i.putExtra(BotCommand.EXTRA_START, true);
        i.putExtra(BotCommand.EXTRA_REQUEST_ID, id);
        if (Build.VERSION.SDK_INT >= 29) i.setIdentifier(id);
        boolean handled = i.resolveActivity(getPackageManager()) != null;
        if (!handled) i = freshSendIntent(text);   // older SourceBots: plain share (it shows its own bot picker)
        attachIdeaBrief(i, text);
        keepUnlockedOnce = true;
        try {
            if (handled) {
                // SourceBots 0.7.9 auto-starts only when it can tell the caller is Great Source: started for a result
                // (no NEW_TASK, so getCallingPackage() works) and, on Android 14+, with the caller identity shared.
                Bundle opts = null;
                if (Build.VERSION.SDK_INT >= 34) opts = android.app.ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle();
                startActivityForResult(i, REQ_SOURCEBOTS, opts);
            } else startActivity(i);
            if (handled) {
                reportNote(BotCommand.confirmLine(cmd.botName)); toast("Sending to " + cmd.botName + " in SourceBots");
                EcoNotify.status(this, EcoNotify.STATUS_ID + 1, "Sent to " + cmd.botName, "Open Source Bots to review and approve the plan.");
            }
            else reportNote("Your SourceBots is too old to pick \u201C" + cmd.botName + "\u201D by name, so it opened its bot picker instead. Update SourceBots to send to a bot by name.");
        } catch (Exception e) { keepUnlockedOnce = false; reportNote("Couldn't open SourceBots. Update it to the newest version."); }
    }

    /** True when the newest assistant reply is not still streaming. */
    private boolean lastReplyComplete() { return stream == null; }

    private void shareText(String s) {
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, s);
        keepUnlockedOnce = true;
        try { startActivity(Intent.createChooser(i, "Share")); } catch (Exception e) { keepUnlockedOnce = false; toast("No app to share with"); }
    }

    private void applyTemplate(int k) {
        String cur = input.getText().toString();
        String p = TEMPLATE_PREFIX[k];
        for (String t : TEMPLATE_PREFIX) if (cur.startsWith(t)) { cur = cur.substring(t.length()); break; }
        input.setText(p + cur);
        input.setSelection(input.getText().length());
        input.requestFocus();
    }

    // =====================================================================================
    // Tabs + history
    // =====================================================================================

    private void loadTabs() {
        openTabs.clear();
        try {
            JSONArray a = new JSONArray(prefs.getString("tabs", "[]"));
            for (int i = 0; i < a.length(); i++) {
                String id = a.getString(i);
                if (store.exists(id) && !openTabs.contains(id)) openTabs.add(id);   // v4.8: no full parse of every tab at start
            }
        } catch (Exception ignored) {}
        String active = prefs.getString("activeTab", null);
        ChatStore.Chat c = active != null && openTabs.contains(active) ? store.load(active) : null;
        if (c == null && !openTabs.isEmpty()) c = store.load(openTabs.get(openTabs.size() - 1));
        if (c == null) { c = store.create(); openTabs.add(c.id); }
        showChat(c);
    }

    private void saveTabs() {
        JSONArray a = new JSONArray();
        for (String id : openTabs) a.put(id);
        prefs.edit().putString("tabs", a.toString()).putString("activeTab", chat == null ? null : chat.id).apply();
    }

    private void saveDraft() {
        if (chat == null || input == null) return;
        String d = input.getText().toString();
        if (!d.equals(chat.draft)) { chat.draft = d; store.save(chat); }
    }

    private void showChat(ChatStore.Chat c) {
        if (chat != null && chat != c) saveDraft();
        chat = c;
        if (!openTabs.contains(c.id)) openTabs.add(c.id);
        stopSpeaking();
        renderAll();
        input.setText(c.draft == null ? "" : c.draft);
        input.setSelection(input.getText().length());
        clearAttachment(false);
        renderTabs();
        saveTabs();
    }

    private boolean guardBusy() {
        if (busy || videoRunning) { toast(videoRunning ? "Wait for the video to finish" : "Wait for the reply or tap STOP"); return true; }
        return false;
    }

    private void newChat() {
        if (guardBusy()) return;
        if (chat != null && chat.messages.isEmpty() && input.getText().toString().trim().isEmpty()) { input.requestFocus(); return; }
        ChatStore.Chat c = store.create();
        openTabs.add(c.id);
        showChat(c);
        input.requestFocus();
    }

    private void renderTabs() {
        tabRow.removeAllViews();
        for (final String id : openTabs) {
            final boolean cur = id.equals(chat.id);
            final ChatStore.Meta mt = cur ? null : store.meta(id);   // v4.8: cached title/pin, no full parse per render
            if (!cur && mt == null) continue;
            final boolean pinned = cur ? chat.pinned : mt.pinned;
            final String title = cur ? chat.title : mt.title;
            String t = (pinned ? "\u2605 " : "") + (title == null || title.isEmpty() ? "New chat" : title);
            if (t.length() > 22) t = t.substring(0, 21) + "…";
            TextView tab = pill(t, id.equals(chat.id));
            tab.setOnClickListener(v -> {
                if (id.equals(chat.id) || guardBusy()) return;
                haptic(v);
                ChatStore.Chat x = store.load(id);
                if (x != null) showChat(x);
            });
            tab.setOnLongClickListener(v -> { ChatStore.Chat c = id.equals(chat.id) ? chat : store.load(id); if (c != null) tabMenu(c, v); return true; });
            tabRow.addView(tab, pillParams());
            if (id.equals(chat.id)) {
                final View tv = tab;
                // tab row is hidden in v1; sidebar is filled below
            }
        }
        if (chatTitle != null) chatTitle.setText(chat == null || chat.title == null || chat.title.isEmpty() ? "MUI" : chat.title);
        fillSidebar();
    }

    private void fillSidebar() {
        if (sidebarList == null) return;
        sidebarList.removeAllViews();
        String q = sidebarSearch == null ? "" : sidebarSearch.getText().toString().trim().toLowerCase(Locale.US);
        List<ChatStore.Chat> all = new ArrayList<>();
        try { all.addAll(store.all()); } catch (Exception ignored) {}
        if (chat != null) {
            boolean have = false;
            for (ChatStore.Chat c : all) if (c.id.equals(chat.id)) { have = true; break; }
            if (!have) all.add(0, chat);
        }
        int shown = 0;
        // v1.0.15: Pinned, projects, then recency groups (RailModel); untitled chats get an auto-title
        List<RailModel.Item> items = new ArrayList<>();
        Map<String, ChatStore.Chat> byId = new HashMap<>();
        for (ChatStore.Chat c : all) {
            if (!q.isEmpty() && !c.haystack().contains(q)) continue;
            String first = "";
            for (ChatStore.Message mm : c.messages) if ("user".equals(mm.role)) { first = mm.text; break; }
            items.add(new RailModel.Item(c.id, c.title, first, c.updated, c.pinned));
            byId.put(c.id, c);
        }
        List<ChatStore.Chat> ordered = new ArrayList<>();
        Map<String, String> headerAt = new HashMap<>(), titleOf = new HashMap<>();
        for (Map.Entry<String, List<RailModel.Item>> g : RailModel.group(items, System.currentTimeMillis()).entrySet()) {
            boolean firstInGroup = true;
            for (RailModel.Item it : g.getValue()) {
                if (firstInGroup) { headerAt.put(it.id, g.getKey()); firstInGroup = false; }
                titleOf.put(it.id, RailModel.displayTitle(it));
                ordered.add(byId.get(it.id));
            }
        }
        for (final ChatStore.Chat c : ordered) {
            shown++;
            if (headerAt.containsKey(c.id)) {
                TextView hdr = new TextView(this);
                hdr.setText(headerAt.get(c.id).toUpperCase(Locale.US));
                hdr.setTextSize(11);
                hdr.setLetterSpacing(0.08f);
                hdr.setTypeface(Typeface.create(StyleTokens.FONT_MEDIUM, Typeface.BOLD));
                hdr.setTextColor(th.night ? c("#F3D27A") : c("#7A5A12"));
                hdr.setPadding(dp(8), dp(shown == 1 ? 4 : 14), dp(8), dp(4));
                if (Build.VERSION.SDK_INT >= 28) hdr.setAccessibilityHeading(true);   // API 28+ (minSdk is 24)
                sidebarList.addView(hdr);
            }
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(8), dp(8), dp(8));
            boolean cur = chat != null && c.id.equals(chat.id);
            row.setBackground(rounded(cur ? th.pillBg : Color.TRANSPARENT, Color.TRANSPARENT, 14));
            Accent.Swatch ac = Accent.get(Accent.ofChat(c));
            String letter = c.title == null || c.title.isEmpty() ? "M" : c.title.substring(0, 1);
            row.addView(avatarView(dp(36), ac.color, letter));
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setPadding(dp(8), 0, 0, 0);
            TextView name = new TextView(this);
            name.setText((c.pinned ? "★ " : "") + (titleOf.containsKey(c.id) ? titleOf.get(c.id) : (c.title == null || c.title.isEmpty() ? "New chat" : c.title)));
            name.setTextColor(th.fieldText);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setTextSize(14);
            name.setSingleLine(true);
            col.addView(name);
            TextView sub = new TextView(this);
            String time = new SimpleDateFormat("h:mm a", Locale.US).format(new Date(c.updated));
            String prev = snippet(c, q);
            if (prev.length() > 42) prev = prev.substring(0, 41) + "…";
            sub.setText(time + (prev.isEmpty() ? "" : "  ·  " + prev));
            sub.setTextColor(th.hint);
            sub.setTextSize(11);
            sub.setSingleLine(true);
            col.addView(sub);
            row.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.setOnClickListener(v -> {
                if (guardBusy()) return;
                haptic(v);
                ChatStore.Chat x = c.id.equals(chat.id) ? chat : store.load(c.id);
                if (x != null) {
                    if (!openTabs.contains(x.id)) openTabs.add(x.id);
                    showChat(x);
                    if (!dockRail()) setSidebarOpen(false);   // v1.0.12: picking a past chat closes the full-screen list (docked rail stays)
                }
            });
            row.setOnLongClickListener(v -> { tabMenu(c, v); return true; });
            sidebarList.addView(row);
        }
        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText(q.isEmpty() ? "No chats yet" : "No chats match");
            empty.setTextColor(th.hint);
            empty.setPadding(dp(8), dp(16), dp(8), dp(8));
            sidebarList.addView(empty);
        }
    }

    private void tabMenu(final ChatStore.Chat c, View anchor) {
        haptic(anchor);
        PopupMenu pm = new PopupMenu(this, anchor);
        pm.getMenu().add(0, 1, 0, "Rename");
        pm.getMenu().add(0, 2, 1, c.pinned ? "Unpin" : "Pin");
        pm.getMenu().add(0, 3, 2, "Close tab");
        pm.getMenu().add(0, 4, 3, "Delete chat…");
        pm.setOnMenuItemClickListener(item -> {
            ChatStore.Chat live = c.id.equals(chat.id) ? chat : store.load(c.id);
            if (live == null) return true;
            switch (item.getItemId()) {
                case 1: renameChat(live); break;
                case 2: live.pinned = !live.pinned; store.save(live); renderTabs(); break;
                case 3: closeTab(live); break;
                default: confirmDelete(live); break;
            }
            return true;
        });
        pm.show();
    }

    private void renameChat(final ChatStore.Chat c) {
        final EditText e = new EditText(this);
        e.setText(c.title);
        e.setSelectAllOnFocus(true);
        styleField(e);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(20), dp(8), dp(20), 0);
        box.addView(e, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        showThemed(themedDialog("Rename chat").setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String t = e.getText().toString().trim();
                    if (!t.isEmpty()) { c.title = t; c.customTitle = true; store.save(c); renderTabs(); }
                })
                .setNegativeButton("Cancel", null));
    }

    private void closeTab(ChatStore.Chat c) {
        if (c.id.equals(chat.id) && guardBusy()) return;
        if (c.id.equals(chat.id)) saveDraft();
        int idx = openTabs.indexOf(c.id);
        openTabs.remove(c.id);
        if (c.messages.isEmpty() && !c.customTitle && (c.draft == null || c.draft.trim().isEmpty())) store.delete(c);
        if (c.id.equals(chat.id)) {
            ChatStore.Chat next = null;
            if (!openTabs.isEmpty()) next = store.load(openTabs.get(Math.max(0, Math.min(idx, openTabs.size()) - 1)));
            if (next == null) { next = store.create(); openTabs.add(next.id); }
            chat = null;
            showChat(next);
        } else { renderTabs(); saveTabs(); }
    }

    private void confirmDelete(final ChatStore.Chat c) {
        if (c.id.equals(chat.id) && guardBusy()) return;
        showThemed(themedDialog("Delete this chat?")
                .setView(dialogText("Delete \u201C" + (c.title == null ? "this chat" : c.title) + "\u201D and its messages? This cannot be undone."))
                .setPositiveButton("Delete", (d, w) -> {
                    store.delete(c);
                    auditDeletion("chat", c.title, "tap-menu", true); turnQueue.forget(c.id);
                    if (openTabs.contains(c.id)) {
                        c.messages.clear();
                        closeTab(c);
                    }
                    fillSidebar();
                    actionPopup("\uD83D\uDDD1 Chat deleted");
                })
                .setNegativeButton("Cancel", null));
    }

    private void showHistory() {
        final List<ChatStore.Chat> all = new ArrayList<>();
        for (ChatStore.Chat c : store.all()) if (!c.messages.isEmpty() || c.customTitle) all.add(c);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(4), dp(16), 0);
        final EditText search = new EditText(this);
        search.setHint("Search all chats");
        search.setSingleLine(true);
        styleField(search);
        box.addView(search, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        box.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));   // v1.0.9: fills the All chats page
        final Page[] dlg = new Page[1];
        final Runnable fill = new Runnable() {
            @Override public void run() {
                list.removeAllViews();
                String q = search.getText().toString().trim().toLowerCase(Locale.US);
                int shown = 0;
                for (final ChatStore.Chat c : all) {
                    if (!q.isEmpty() && !c.haystack().contains(q)) continue;
                    shown++;
                    LinearLayout row = new LinearLayout(this_());
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(dp(8), dp(10), dp(8), dp(10));
                    TextView t = new TextView(this_());
                    t.setText((c.pinned ? "\u2605 " : "") + c.title);
                    t.setTextColor(th.dialogText);
                    t.setTypeface(Typeface.DEFAULT_BOLD);
                    t.setTextSize(15);
                    row.addView(t);
                    TextView sub = new TextView(this_());
                    String snip = snippet(c, q);
                    sub.setText(new SimpleDateFormat("MMM d, h:mm a", Locale.US).format(new Date(c.updated)) + "  ·  " + c.messages.size() + " messages" + (snip.isEmpty() ? "" : "\n" + snip));
                    sub.setTextColor(th.night ? c("#B0B0B0") : th.hint);
                    sub.setTextSize(12);
                    sub.setMaxLines(3);
                    row.addView(sub);
                    row.setOnClickListener(v -> {
                        if (guardBusy()) return;
                        if (dlg[0] != null) dlg[0].dismiss();
                        ChatStore.Chat x = c.id.equals(chat.id) ? chat : store.load(c.id);
                        if (x != null) showChat(x);
                    });
                    row.setOnLongClickListener(v -> {
                        if (dlg[0] != null) dlg[0].dismiss();
                        tabMenu(c, scroll);
                        return true;
                    });
                    list.addView(row);
                    View sep = new View(this_());
                    sep.setBackgroundColor(Color.argb(60, 212, 175, 55));
                    list.addView(sep, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
                }
                if (shown == 0) list.addView(dialogText(all.isEmpty() ? "No saved chats yet." : "No chats match."));
            }
        };
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { fill.run(); }
        });
        fill.run();
        dlg[0] = showPage(page("All chats").setView(box).fill()
                .setPositiveButton("New chat", (d, w) -> newChat())
                .setNegativeButton("Close", null));
    }

    private Context this_() { return this; }

    private static String snippet(ChatStore.Chat c, String q) {
        for (ChatStore.Message m : c.messages) {
            if (m.text == null || m.text.isEmpty()) continue;
            String plain = Reply.plain(m.text).replaceAll("\\s+", " ");
            if (q.isEmpty()) return plain.length() > 90 ? plain.substring(0, 89) + "…" : plain;
            int i = plain.toLowerCase(Locale.US).indexOf(q);
            if (i >= 0) {
                int s = Math.max(0, i - 30), e = Math.min(plain.length(), i + q.length() + 50);
                return (s > 0 ? "…" : "") + plain.substring(s, e) + (e < plain.length() ? "…" : "");
            }
        }
        return "";
    }

    // =====================================================================================
    // Attachments, share-in, shortcuts/widgets
    // =====================================================================================

    private void chooseAttachment() {
        PopupMenu pm = new PopupMenu(this, input);
        pm.getMenu().add(0, 1, 0, "Choose a photo");
        pm.getMenu().add(0, 2, 1, "Take a photo");
        pm.getMenu().add(0, 4, 1, "Paste image");
        pm.getMenu().add(0, 5, 1, "Choose files (up to 8 × 25 MB)");   // v1.0.15
        if (pendingAttach != null) pm.getMenu().add(0, 3, 2, "Remove photo");
        pm.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                i.setType("image/*");
                startForResult(Intent.createChooser(i, "Choose a photo"), REQ_GALLERY);
            } else if (item.getItemId() == 2) {
                startForResult(new Intent(MediaStore.ACTION_IMAGE_CAPTURE), REQ_CAMERA);
            } else if (item.getItemId() == 4) {
                pasteImage();
            } else if (item.getItemId() == 5) {
                pickFiles();
            } else clearAttachment(true);
            return true;
        });
        pm.show();
    }

    /** v1.0.8: attach a picture (for example a screenshot) from the clipboard. */
    private void pasteImage() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            ClipData cd = cm == null ? null : cm.getPrimaryClip();
            if (cd != null && cd.getItemCount() > 0) {
                ClipData.Item it = cd.getItemAt(0);
                Uri u = it.getUri();
                boolean img = cd.getDescription() != null && cd.getDescription().hasMimeType("image/*");
                if (u != null && (img || String.valueOf(getContentResolver().getType(u)).startsWith("image/"))) { importImage(u); return; }
            }
        } catch (Exception ignored) {}
        toast("There's no picture on the clipboard. Copy or screenshot a picture first.");
    }

    private void startForResult(Intent i, int req) {
        keepUnlockedOnce = true;
        try { startActivityForResult(i, req); }
        catch (Exception e) { keepUnlockedOnce = false; toast("No app available for this"); }
    }

    private void importImage(Uri uri) {
        new Thread(() -> {
            String name = null, err = null;
            try (InputStream is = getContentResolver().openInputStream(uri)) {
                if (is == null) throw new Exception("could not open");
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[32768]; int n; long total = 0;
                while ((n = is.read(buf)) > 0) { total += n; if (total > 25L * 1024 * 1024) throw new Exception("photo is too large"); bo.write(buf, 0, n); }
                File tmp = new File(getCacheDir(), "import.tmp");
                ChatStore.write(tmp, bo.toByteArray());
                Bitmap b = ImageCache.decode(tmp.getAbsolutePath(), Vision.MAX_SIDE * 2);
                tmp.delete();
                if (b == null) throw new Exception("not a picture");
                name = saveScaled(b);
            } catch (Exception e) { err = errText(e); }
            final String fn = name, fe = err;
            runOnUiThread(() -> { if (fn != null) setAttachment(fn); else toast("Couldn't attach photo: " + fe); });
        }).start();
    }

    /** Saves a bitmap (max 1600 px) as JPEG in the media folder; returns the file name. */
    private String saveScaled(Bitmap b) throws Exception {
        int[] wh = Vision.fit(b.getWidth(), b.getHeight(), Vision.MAX_SIDE);   // v1.0.8: 1568 px longest side
        if (wh[0] != b.getWidth() || wh[1] != b.getHeight()) b = Bitmap.createScaledBitmap(b, wh[0], wh[1], true);
        String name = store.newMediaName(".jpg");
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 88, bo);
        ChatStore.write(store.mediaFile(name), bo.toByteArray());
        return name;
    }

    private void setAttachment(String name) {
        pendingAttach = name;
        attachPreview.removeAllViews();
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap b = ImageCache.decode(store.mediaFile(name).getAbsolutePath(), 200);
        iv.setImageBitmap(b);
        iv.setBackground(rounded(Color.TRANSPARENT, th.fieldStroke, 4));
        attachPreview.addView(iv, new LinearLayout.LayoutParams(dp(30), dp(30)));
        TextView x = metaLink("\u2715", v -> clearAttachment(true));
        attachPreview.addView(x);
        attachPreview.setVisibility(View.VISIBLE);
        toast("Photo attached — pick a vision model if replies ignore it");
    }

    private void clearAttachment(boolean deleteFile) {
        if (deleteFile && pendingAttach != null) store.mediaFile(pendingAttach).delete();
        pendingAttach = null;
        if (attachPreview != null) { attachPreview.removeAllViews(); attachPreview.setVisibility(View.GONE); }
    }

    private void handleIntent(Intent i) {
        if (i == null) return;
        String a = i.getAction();
        if (MusicHandoff.ACTION.equals(a)) {
            String q = i.getStringExtra(MusicHandoff.EXTRA_QUERY);
            if (q != null && !q.trim().isEmpty()) {
                pendingMusicQuery = q.trim();
                pendingAction = MusicHandoff.ACTION;
            }
            i.setAction(null);
            if (!locked) runPendingAction();
            return;
        }
        if (EcosystemEvents.ACTION_HANDOFF.equals(a)) {
            String caller = bridgeCaller(i);
            String raw = i.getStringExtra(EcosystemEvents.EXTRA_HANDOFF);
            if (raw == null || raw.isEmpty()) raw = i.getStringExtra("handoff");
            long now = System.currentTimeMillis();
            EcosystemEvents.Handoff h = EcosystemEvents.decodeHandoff(raw, caller, now);
            if (h == null && raw != null && caller == null) {
                String named = EcosystemEvents.peekSender(raw);
                if (named != null && EcosystemBus.pinned(this, named)) h = EcosystemEvents.decodeHandoff(raw, named, now);
            }
            if (h != null) {
                pendingHandoff = h;
                pendingAction = EcosystemEvents.ACTION_HANDOFF;
                if (locked) { PinSession.markUnlocked(); locked = false; if (lockView != null) lockView.setVisibility(View.GONE); setPagesLocked(false); }
            }
        } else if (ACTION_SEND_TO_GSAI.equals(a)) {
            String t = i.getStringExtra("text");
            if (t == null || t.trim().isEmpty()) return;
            if (bridgeCaller(i) != null) { bridgeText = t.trim(); pendingAction = ACTION_SEND_TO_GSAI; }
            else { sharedText = t.trim(); pendingAction = "send"; }   // unverified caller: draft only
        } else if (Intent.ACTION_SEND.equals(a)) {
            String type = i.getType() == null ? "" : i.getType();
            final String text = i.getStringExtra(Intent.EXTRA_TEXT);
            final Uri stream = i.getParcelableExtra(Intent.EXTRA_STREAM);
            pendingAction = "send";
            final String subj = i.getStringExtra(Intent.EXTRA_SUBJECT);
            sharedText = text != null ? text : subj;
            sharedImage = type.startsWith("image/") ? stream : null;
            if (type.startsWith("video/") && stream != null) { sharedMedia = new ArrayList<>(); sharedMedia.add(stream); }
        } else if (Intent.ACTION_SEND_MULTIPLE.equals(a)) {   // v0.5.0: several pictures / videos at once
            ArrayList<Uri> l = i.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            pendingAction = "send";
            sharedText = i.getStringExtra(Intent.EXTRA_TEXT);
            sharedImage = null;
            sharedMedia = l;
        } else if (ACTION_NEW_CHAT.equals(a) || ACTION_TALK.equals(a) || ACTION_IMAGE.equals(a) || ACTION_MIC.equals(a) || ACTION_DIALOGUE.equals(a)) {
            pendingAction = a;
        } else return;
        i.setAction(null); // don't repeat on rotation/recreate
        if (!locked) runPendingAction();
    }

    private String sharedText;
    private String pendingMusicQuery;
    private Uri sharedImage;
    private ArrayList<Uri> sharedMedia;

    private void runPendingAction() {
        String a = pendingAction;
        pendingAction = null;
        if (a == null) return;
        if (EcosystemEvents.ACTION_HANDOFF.equals(a)) {
            EcosystemEvents.Handoff h = pendingHandoff; pendingHandoff = null;
            if (h == null) return;
            ChatStore.Chat c = store.create();
            if (h.title != null && !h.title.isEmpty()) { c.title = h.title; c.customTitle = true; }
            if (h.summary != null && !h.summary.isEmpty()) {
                ChatStore.Message ctxMsg = new ChatStore.Message("assistant", "Continued from " + LtmCore.appLabel(h.from) + ":\n" + h.summary);
                c.messages.add(ctxMsg);
            }
            store.save(c);
            showChat(c);
            new Thread(() -> { try { ltm.syncFromSevz(30); } catch (Exception ignored) {} }, "handoff-sync").start();
            toast("Continued from " + LtmCore.appLabel(h.from));
            return;
        }
        if (ACTION_SEND_TO_GSAI.equals(a)) {
            String t = bridgeText; bridgeText = null;
            if (t == null) return;
            if (busy) { ChatStore.Chat c = store.create(); showChat(c); input.setText(t); input.setSelection(input.getText().length()); toast("Busy: the message from your app is in a new chat draft"); return; }
            ChatStore.Chat c = (chat != null && chat.messages.isEmpty()) ? chat : store.create();
            showChat(c);
            input.setText(t);
            onSend();
            return;
        }
        if (MusicHandoff.ACTION.equals(a)) {
            String q = pendingMusicQuery; pendingMusicQuery = null;
            if (q != null && !q.isEmpty()) sendToSourceMusic(q);
            return;
        }
        if ("send".equals(a)) {
            if (busy) { toast("Shared content is in a new chat draft"); }
            ChatStore.Chat c = (chat != null && chat.messages.isEmpty()) ? chat : store.create();
            showChat(c);
            if (sharedText != null) { input.setText(sharedText); input.setSelection(input.getText().length()); }
            if (sharedImage != null) { importImage(sharedImage); if (sharedText == null) { input.setText(Vision.DIAGNOSE_PROMPT); input.setSelection(input.getText().length()); } }
            if (sharedMedia != null) importMedia(sharedMedia);
            sharedText = null; sharedImage = null; sharedMedia = null;
        } else if (ACTION_NEW_CHAT.equals(a)) {
            newChat();
        } else if (ACTION_TALK.equals(a)) {
            if (!talkActive) startTalk();
        } else if (ACTION_IMAGE.equals(a)) {
            input.requestFocus();
            input.setHint("Describe an image, then tap the picture button");
            toast("Describe the image, then tap the picture button");
        } else if (ACTION_MIC.equals(a)) {
            startVoiceInput();
        } else if (ACTION_DIALOGUE.equals(a)) {
            openDialogue();
        }
    }

    // =====================================================================================
    // Network + usage
    // =====================================================================================

    private void registerNetwork() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (cm == null) return;
        try {
            online = isOnline(cm);
            updateOffline();
            netCb = new ConnectivityManager.NetworkCallback() {
                @Override public void onAvailable(Network n) { post(cm); }
                @Override public void onLost(Network n) { post(cm); }
                @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) { post(cm); }
            };
            if (Build.VERSION.SDK_INT >= 24) cm.registerDefaultNetworkCallback(netCb);
        } catch (Exception ignored) {}
    }

    private void post(ConnectivityManager cm) {
        ui.post(() -> {
            boolean was = online;
            online = isOnline(cm);
            updateOffline();
            if (!was && online) warmUp();
        });
    }

    private static boolean isOnline(ConnectivityManager cm) {
        try {
            Network n = cm.getActiveNetwork();
            if (n == null) return false;
            NetworkCapabilities c = cm.getNetworkCapabilities(n);
            return c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) { return true; }
    }

    private void updateOffline() {
        if (offlinePill != null) offlinePill.setVisibility(online ? View.GONE : View.VISIBLE);
    }

    private void refreshUsagePill() {
        if (usagePill == null) return;
        usagePill.setText(Usage.used(this) + "/" + Usage.limit(this));
    }

    private void refreshUsageAsync() {
        refreshUsagePill();
        final String key = prefs.getString("apiKey", "");
        if (!trimBase(prefs.getString("baseUrl", DEFAULT_BASE_URL)).contains("openrouter.ai")) { UsageWidget.updateAll(this); return; }
        new Thread(() -> {
            Usage.refresh(this, key);
            runOnUiThread(() -> { refreshUsagePill(); UsageWidget.updateAll(this); });
        }).start();
    }

    private void showUsage() {
        int used = Usage.used(this), limit = Usage.limit(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(8), dp(20), dp(4));
        box.addView(dialogText("Free-model requests today: " + used + " of " + limit));
        android.widget.ProgressBar pb = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        pb.setMax(limit);
        pb.setProgress(Math.min(used, limit));
        pb.setProgressTintList(ColorStateList.valueOf(c(GOLD)));
        pb.setProgressBackgroundTintList(ColorStateList.valueOf(th.night ? c("#33FFFFFF") : c("#33A8842A")));
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        pp.setMargins(dp(20), dp(4), dp(20), dp(4));
        box.addView(pb, pp);
        box.addView(dialogText("Resets at 00:00 UTC (" + Usage.resetLocal() + " your time).\n" + Usage.creditsText(this)
                + "\nThis app counted " + Usage.localCount(this) + " today; OpenRouter " + Usage.updatedText(this) + "."));
        showPage(page("Usage").setView(box)
                .setPositiveButton("Refresh", (d, w) -> refreshUsageAsync())
                .setNegativeButton("Close", null));
    }

    // =====================================================================================
    // Themed dialogs
    // =====================================================================================

    private AlertDialog.Builder themedDialog(String titleText) {
        TextView t = new TextView(this);
        t.setText(titleText);
        t.setTextColor(th.dialogAccent);
        t.setTextSize(20);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(20), dp(16), dp(20), dp(4));
        int style = th.night ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert;
        return new AlertDialog.Builder(this, style).setCustomTitle(t);
    }

    private AlertDialog showThemed(AlertDialog.Builder b) {
        final AlertDialog d = b.create();
        d.setOnShowListener(x -> {
            if (d.getWindow() != null) { d.getWindow().setBackgroundDrawable(rounded(th.dialogBg, c(GOLD), StyleTokens.R_CARD)); SourceStyle.install(d.getWindow().getDecorView()); }
            for (int w : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
                Button btn = d.getButton(w);
                if (btn != null) btn.setTextColor(th.dialogAccent);
            }
        });
        d.show();
        TapFx.attach(d.getWindow());   // v1.0.8: pressed state + haptic tick in dialogs too
        return d;
    }

    // =====================================================================================
    // v1.0.9: full-screen pages (Kate's "separate pages" order). Slide in from the right, Back slides out.
    // =====================================================================================

    private final List<Page> pages = new ArrayList<>();

    private Page.Builder page(String title) { return new Page.Builder(title); }

    private Page showPage(final Page.Builder b) {
        final Page pg = new Page(b.title, this::closePage);
        pg.onDismiss = b.onDismiss;
        FrameLayout host = new FrameLayout(this);
        host.setBackground(new Backdrop(th, Backdrop.Kind.PLAIN, dens, null).setMotion(prefs.getBoolean("bgAnim", true)));   // the same peach sky as the chat
        host.setClickable(true);       // nothing under the page can be tapped
        host.setFocusable(true);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(10), dp(6), dp(10), dp(10));
        host.addView(col, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = new TextView(this);
        back.setText("\u2039  Back");   // v1.0.21: clearly labelled Back button on every page
        back.setTextSize(17);
        back.setGravity(Gravity.CENTER);
        back.setTextColor(th.night ? c("#F3E2B3") : th.fieldText);
        back.setBackground(rounded(Color.TRANSPARENT, th.fieldStroke, 12));   // gold outline like the top-bar buttons
        back.setContentDescription("Back");
        back.setClickable(true);
        back.setOnClickListener(v -> { haptic(v); pg.dismiss(); });
        back.setPadding(dp(12), 0, dp(14), 0);
        bar.addView(back, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
        TextView t = goldText(b.title, serifSC != null ? serifSC : Typeface.DEFAULT_BOLD, 24);
        t.setPadding(dp(12), 0, dp(8), 0);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        col.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(th.dialogBg, c(GOLD), 18));
        card.setElevation(dp(6));   // v1.0.21: subtle executive card elevation, crisp hairline metallic gold trim
        card.setPadding(dp(2), dp(10), dp(2), dp(10));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1);
        cp.topMargin = dp(8);
        col.addView(card, cp);
        View content;
        if (b.items != null) {
            LinearLayout list = new LinearLayout(this);
            list.setOrientation(LinearLayout.VERTICAL);
            list.setPadding(dp(14), dp(4), dp(14), dp(4));
            for (int k = 0; k < b.items.length; k++) {
                final int which = k;
                TextView row = new TextView(this);
                row.setText(b.items[k]);
                row.setTextSize(15);
                row.setTextColor(th.dialogText);
                row.setPadding(dp(14), dp(12), dp(14), dp(12));
                row.setBackground(rounded(Color.TRANSPARENT, th.fieldStroke, 12));
                row.setClickable(true);
                row.setOnClickListener(v -> { haptic(v); if (b.itemsListener != null) b.itemsListener.onClick(pg, which); pg.dismiss(); });
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rp.bottomMargin = dp(6);
                list.addView(row, rp);
            }
            ScrollView sv = new ScrollView(this);
            sv.addView(list);
            content = sv;
        } else if (b.view == null) {
            content = new View(this);
        } else if (b.fill || b.view instanceof ScrollView) {
            content = b.view;
        } else {
            ScrollView sv = new ScrollView(this);
            sv.addView(b.view);
            content = sv;
        }
        if (content.getParent() instanceof ViewGroup) ((ViewGroup) content.getParent()).removeView(content);
        card.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        if (b.pos != null || b.neg != null || b.neu != null) {
            LinearLayout btns = new LinearLayout(this);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setGravity(Gravity.CENTER_VERTICAL | Gravity.END);
            btns.setPadding(0, dp(8), 0, 0);
            if (b.neu != null) btns.addView(pageButton(pg, b.neu, b.neuL, DialogInterface.BUTTON_NEUTRAL, false));
            View gap = new View(this);
            btns.addView(gap, new LinearLayout.LayoutParams(0, 1, 1));
            if (b.neg != null) btns.addView(pageButton(pg, b.neg, b.negL, DialogInterface.BUTTON_NEGATIVE, false));
            if (b.pos != null) btns.addView(pageButton(pg, b.pos, b.posL, DialogInterface.BUTTON_POSITIVE, true));
            col.addView(btns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        pg.root = host;
        pages.add(pg);
        int at = lockView != null && lockView.getParent() == frame ? frame.indexOfChild(lockView) : frame.getChildCount();
        frame.addView(host, at, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (locked) host.setVisibility(View.INVISIBLE);
        float w = frame.getWidth() > 0 ? frame.getWidth() : getResources().getDisplayMetrics().widthPixels;
        host.setTranslationX(w);
        host.animate().translationX(0f).setDuration(260).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();
        hideKeyboard();
        return pg;
    }

    private View pageButton(final Page pg, String label, final DialogInterface.OnClickListener l, final int which, boolean primary) {
        TextView btn;
        if (primary) btn = goldButton(label);
        else {
            btn = pill(label, false);
            btn.setTextSize(14);
        }
        btn.setClickable(true);
        btn.setOnClickListener(v -> { haptic(v); if (l != null) l.onClick(pg, which); pg.dismiss(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        lp.leftMargin = dp(8);
        btn.setLayoutParams(lp);
        return btn;
    }

    private void closePage(final Page pg, boolean animate) {
        if (pg.closed) return;
        pg.closed = true;
        pages.remove(pg);
        final View v = pg.root;
        hideKeyboard();
        if (v != null) {
            if (animate && v.getVisibility() == View.VISIBLE && v.getWidth() > 0) {
                v.animate().translationX(v.getWidth()).setDuration(220).setInterpolator(new android.view.animation.AccelerateInterpolator(1.4f))
                        .withEndAction(() -> { if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v); }).start();
            } else if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
        }
        if (pg.onDismiss != null) try { pg.onDismiss.onDismiss(pg); } catch (Exception ignored) {}
        refreshSettingsSummaries();   // v1.0.21: every closed sub-page (voices, memory, privacy, all-in-one) refreshes the Settings hub
    }

    /** Pages hide under the app lock (and are skipped by TalkBack) and come back after the code. */
    private void setPagesLocked(boolean lockedNow) {
        for (Page p : pages) if (p.root != null) {
            p.root.setVisibility(lockedNow ? View.INVISIBLE : View.VISIBLE);
            p.root.setImportantForAccessibility(lockedNow ? View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null && frame != null) imm.hideSoftInputFromWindow(frame.getWindowToken(), 0);
        } catch (Exception ignored) {}
    }

    private TextView dialogText(String s) {
        TextView m = new TextView(this);
        m.setText(s);
        m.setTextColor(th.dialogText);
        m.setTextSize(15);
        m.setPadding(dp(20), dp(8), dp(20), dp(8));
        return m;
    }

    private void styleField(EditText e) {
        e.setTextColor(th.dialogText);
        e.setHintTextColor(th.night ? c("#B0B0B0") : th.hint);
        e.setBackgroundTintList(ColorStateList.valueOf(c(GOLD)));
    }

    private EditText field(LinearLayout parent, String label, String value, boolean password) {
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(th.dialogAccent);
        l.setPadding(0, dp(10), 0, 0);
        l.setTag("fieldLabel");
        parent.addView(l);
        EditText e = new EditText(this);
        e.setText(value);
        styleField(e);
        e.setSingleLine(!label.startsWith("System") && !label.startsWith("Response style"));
        if (password) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        parent.addView(e, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return e;
    }

    /** v1.0.11: live "Search settings" field above the Settings rows, with a clear button. */
    private View settingsWithSearch(final LinearLayout box, ScrollView sv) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(4), dp(20), dp(6));
        final EditText q = new EditText(this);
        q.setHint("\uD83D\uDD0D Search settings");
        q.setSingleLine(true);
        q.setTextSize(15);
        styleField(q);
        q.setBackground(rounded(th.fieldBg, th.sidebarStroke, 16));
        q.setPadding(dp(14), dp(10), dp(14), dp(10));
        q.setContentDescription("Search settings");
        row.addView(q, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        final TextView clear = pill("\u2715", false);
        clear.setTextSize(16);
        clear.setContentDescription("Clear settings search");
        clear.setVisibility(View.GONE);
        clear.setOnClickListener(v -> { haptic(v); q.setText(""); });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(44), dp(44));
        cp.leftMargin = dp(8);
        row.addView(clear, cp);
        outer.addView(row);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        q.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                String t = s.toString().trim().toLowerCase(Locale.US);
                clear.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE);
                filterSettings(box, t);
            }
        });
        return outer;
    }

    private static String viewText(View v) {
        StringBuilder sb = new StringBuilder();
        if (v instanceof TextView) {
            TextView tv = (TextView) v;
            if (tv.getText() != null) sb.append(tv.getText()).append(' ');
            if (tv.getHint() != null) sb.append(tv.getHint()).append(' ');
        }
        if (v.getContentDescription() != null) sb.append(v.getContentDescription()).append(' ');
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) sb.append(viewText(g.getChildAt(i))); }
        return sb.toString();
    }

    /** Shows only the rows whose words match (a field label stays with its field; a section shows when any row in it matches or its title does). */
    private void filterSettings(LinearLayout box, String q) {
        int n = box.getChildCount();
        int secStart = -1; boolean secTitleHit = false, secAny = false;
        List<View> secHeader = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            View v = i < n ? box.getChildAt(i) : null;
            boolean isSec = v != null && "section".equals(v.getTag());
            if (v == null || isSec) {
                for (View h : secHeader) h.setVisibility(q.isEmpty() || secAny || secTitleHit ? View.VISIBLE : View.GONE);
                if (v == null) break;
                secHeader.clear();
                secHeader.add(v);
                if (i + 1 < n && "sectionLine".equals(box.getChildAt(i + 1).getTag())) secHeader.add(box.getChildAt(i + 1));
                secTitleHit = !q.isEmpty() && viewText(v).toLowerCase(Locale.US).contains(q);
                secAny = false;
                continue;
            }
            if ("sectionLine".equals(v.getTag())) continue;
            if ("fieldLabel".equals(v.getTag()) && i + 1 < n) {
                View f = box.getChildAt(i + 1);
                boolean hit = q.isEmpty() || secTitleHit || (viewText(v) + viewText(f)).toLowerCase(Locale.US).contains(q);
                v.setVisibility(hit ? View.VISIBLE : View.GONE);
                f.setVisibility(hit ? View.VISIBLE : View.GONE);
                if (hit) secAny = true;
                i++;
                continue;
            }
            boolean hit = q.isEmpty() || secTitleHit || viewText(v).toLowerCase(Locale.US).contains(q);
            v.setVisibility(hit ? View.VISIBLE : View.GONE);
            if (hit) secAny = true;
        }
    }

    private TextView section(LinearLayout parent, String title) {
        TextView t = new TextView(this);
        t.setTag("section");
        t.setLetterSpacing(0.03f);
        t.setText(title);
        t.setTextColor(th.dialogAccent);
        t.setTypeface(serifSC);
        t.setTextSize(19);
        t.setPadding(0, dp(18), 0, dp(2));
        parent.addView(t);
        View line = new View(this);
        line.setBackgroundColor(Color.argb(110, 212, 175, 55));
        line.setTag("sectionLine");
        parent.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return t;
    }

    private Button smallButton(LinearLayout parent, String label, View.OnClickListener l) {
        Button b = goldButton(label);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40));
        pp.topMargin = dp(6);
        parent.addView(b, pp);
        return b;
    }

    // =====================================================================================
    // Image generation (always confirmed with a price) + Wikimedia + fullscreen viewer
    // =====================================================================================

    interface ImageDone { void done(String fileName, String caption, String error); }

    private String imageKey() {
        String k = prefs.getString("imageApiKey", "");
        return k.isEmpty() ? prefs.getString("apiKey", "") : k;
    }

    /** "~$0.04" from OpenRouter's public model list (cached). */
    public String imagePriceLabel() {
        if (Features.FREE_PICTURES_ONLY) return "free";
        if (imagePriceCache != null) return imagePriceCache;
        new Thread(() -> { String p = fetchImagePrice(); if (p != null) imagePriceCache = p; }).start();
        return "price shown before creating";
    }

    private String fetchImagePrice() {
        try {
            String base = trimBase(prefs.getString("imageBaseUrl", DEFAULT_IMAGE_BASE_URL));
            if (!base.contains("openrouter.ai")) return null;
            String model = prefs.getString("imageModel", DEFAULT_IMAGE_MODEL);
            JSONArray d = Net.json("GET", base + "/models?output_modalities=image", null, null).getJSONArray("data");
            for (int i = 0; i < d.length(); i++) {
                JSONObject m = d.getJSONObject(i);
                if (!model.equals(m.optString("id"))) continue;
                JSONObject p = m.optJSONObject("pricing");
                if (p == null) return null;
                double perImg = p.optDouble("image_output", 0) * 1290 + p.optDouble("completion", 0) * 100 + p.optDouble("prompt", 0) * 100;
                if (perImg <= 0) return "free";
                return String.format(Locale.US, perImg < 0.01 ? "~$%.3f" : "~$%.2f", perImg);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void confirmImage(final String prompt, final Runnable go) {
        if (LocalLlm.isLocal(prefs.getString("imageModel", DEFAULT_IMAGE_MODEL))) { addSystem("Pictures from an on-device model: not connected yet. Pick a cloud pictures model in Settings \u203a Pictures model.", null); return; }
        if (imageKey().isEmpty()) { addSystem("No API key yet. Tap the gear icon to add one.", null); return; }
        toast("Checking price…");
        new Thread(() -> {
            String p = fetchImagePrice();
            if (p != null) imagePriceCache = p;
            final String price = p;
            runOnUiThread(() -> showThemed(themedDialog("Create this image?")
                    .setView(dialogText("Prompt: " + prompt + "\n\nModel: " + prefs.getString("imageModel", DEFAULT_IMAGE_MODEL)
                            + "\nPrice: " + (price != null ? price + " per image (estimate)" : "unknown, check your provider")
                            + "\n\nCharged to your account when the image is made."))
                    .setPositiveButton("Create image", (d, w) -> go.run())
                    .setNegativeButton("Cancel", null)));
        }).start();
    }

    private void generateImage(final String prompt, final ImageDone cb) {
        final String key = imageKey();
        final String base = prefs.getString("imageBaseUrl", DEFAULT_IMAGE_BASE_URL);
        final String model = prefs.getString("imageModel", DEFAULT_IMAGE_MODEL);
        new Thread(() -> {
            String name = null, caption = null; String error = null;
            try {
                JSONArray arr = new JSONArray().put(new JSONObject().put("role", "user").put("content", prompt));
                JSONObject body = new JSONObject().put("model", model).put("messages", arr)
                        .put("modalities", new JSONArray().put("image").put("text")).put("stream", false);
                if (trimBase(base).contains("openrouter.ai") && prefs.getBoolean("denyDataCollection", true))
                    body.put("provider", new JSONObject().put("data_collection", "deny"));
                JSONObject j = Net.json("POST", endpoint(base), key, body);
                JSONObject message = j.getJSONArray("choices").getJSONObject(0).getJSONObject("message");
                caption = message.optString("content", "");
                JSONArray images = message.optJSONArray("images");
                if (images == null || images.length() == 0)
                    throw new Exception("No image returned" + (caption.isEmpty() || "null".equals(caption) ? "" : ": " + caption));
                JSONObject first = images.getJSONObject(0);
                JSONObject iu = first.optJSONObject("image_url");
                String url = iu != null ? iu.optString("url", "") : first.optString("url", "");
                byte[] data = decodeImageUrl(url);
                Bitmap test = BitmapFactory.decodeByteArray(data, 0, data.length);
                if (test == null) throw new Exception("could not decode image");
                name = store.newMediaName(isJpeg(data) ? ".jpg" : ".png");
                ChatStore.write(store.mediaFile(name), data);
            } catch (Exception ex) { error = ex instanceof Net.HttpError ? friendly(ex) : errText(ex); }
            final String n = name, cpt = caption, e = error;
            runOnUiThread(() -> cb.done(n, cpt, e));
        }).start();
    }

    private void onImage() {
        if (busy) return;
        if (Features.FREE_PICTURES_ONLY) { onFluxPicture(); return; }   // v1.0.11: free pictures only, never the paid image model
        final String prompt = input.getText().toString().trim();
        if (prompt.isEmpty()) { toast("Type an image prompt first"); input.requestFocus(); return; }
        confirmImage(prompt, () -> {
            if (busy) return;
            input.setText("");
            input.setHint("Ask anything...");
            final ChatStore.Chat owner = chat;
            ChatStore.Message um = new ChatStore.Message("user", "[image] " + prompt);
            chat.messages.add(um);
            addMessageView(um, true);
            final TextView pending = addStatus("Creating image…");
            setBusy(true);
            generateImage(prompt, (name, caption, err) -> {
                setBusy(false);
                messageList.removeView(pending);
                if (name != null) {
                    ChatStore.Message im = new ChatStore.Message("image", prompt);
                    im.media = name;
                    owner.messages.add(im);
                    if (chat == owner) addMessageView(im, true);
                    if (caption != null && !caption.trim().isEmpty() && !"null".equals(caption)) {
                        ChatStore.Message cm = new ChatStore.Message("assistant", caption.trim());
                        cm.model = prefs.getString("imageModel", DEFAULT_IMAGE_MODEL);
                        owner.messages.add(cm);
                        if (chat == owner) addMessageView(cm, true);
                    }
                    owner.updated = System.currentTimeMillis();
                    store.save(owner);
                    scrollDown(true);
                    refreshUsageAsync();
                } else {
                    store.save(owner);
                    addSystem("Image error: " + err, null);
                }
            });
        });
    }

    /** "Generate image" chip under an [[image: …]] idea. Never automatic: always asks with a price first. */
    public void imageChip(final ChatStore.Message m, final String desc, final LinearLayout slot, final View btn) {
        String done = m.extra.optString("gen:" + desc, "");
        if (!done.isEmpty() && store.mediaFile(done).exists()) { showFileInSlot(slot, done, desc); return; }
        if (busy) { toast("Wait for the current reply"); return; }
        final ChatStore.Chat owner = chat;
        if (Features.FREE_PICTURES_ONLY) {   // v1.0.11: the chip draws for free (Cloudflare FLUX or the free no-key service)
            confirmFluxPicture(desc, () -> {
                btn.setEnabled(false);
                btn.setAlpha(0.5f);
                final TextView status = Reply.chip(this, th, "Drawing picture…");
                slot.addView(status);
                new Thread(() -> {
                    String name = null, err = null;
                    try {
                        Drawn r = drawPicture(desc);
                        name = store.newMediaName("." + r.ext);
                        ChatStore.write(store.mediaFile(name), r.data);
                        try { FluxPictures.saveOriginal(this, r.data, store.mediaFile(name).getName(), r.mime); } catch (Exception ignored) {}
                    } catch (Exception ex) { err = errText(ex); }
                    final String fn = name, fe = err;
                    ui.post(() -> {
                        slot.removeView(status);
                        btn.setEnabled(true);
                        btn.setAlpha(1f);
                        if (fn != null) {
                            try { m.extra.put("gen:" + desc, fn); } catch (Exception ignored) {}
                            store.save(owner);
                            showFileInSlot(slot, fn, desc);
                        } else addSystem("Picture error: " + fe, null);
                    });
                }, "chip-pic").start();
            });
            return;
        }
        confirmImage(desc, () -> {
            btn.setEnabled(false);
            btn.setAlpha(0.5f);
            final TextView status = Reply.chip(this, th, "Creating image…");
            slot.addView(status);
            generateImage(desc, (name, caption, err) -> {
                slot.removeView(status);
                btn.setEnabled(true);
                btn.setAlpha(1f);
                if (name != null) {
                    try { m.extra.put("gen:" + desc, name); } catch (Exception ignored) {}
                    store.save(owner);
                    showFileInSlot(slot, name, desc);
                    refreshUsageAsync();
                } else addSystem("Image error: " + err, null);
            });
        });
    }

    private void showFileInSlot(LinearLayout slot, final String name, final String caption) {
        final File f = store.mediaFile(name);
        Bitmap b = ImageCache.decode(f.getAbsolutePath(), 1200);
        if (b == null) return;
        slot.removeAllViews();
        ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setImageBitmap(b);
        iv.setOnClickListener(v -> openImage(ImageCache.decode(f.getAbsolutePath(), ImageCache.FULL_4K), caption));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        slot.addView(iv, lp);
    }

    /** Free option: first matching photo from Wikimedia Commons, with its licence and author. */
    public void wikimedia(final ChatStore.Message m, final String desc, final LinearLayout slot) {
        JSONObject saved = m.extra.optJSONObject("wm:" + desc);
        if (saved != null) { showWikimedia(slot, saved); return; }
        final ChatStore.Chat owner = chat;
        final TextView status = Reply.chip(this, th, "Searching Wikimedia Commons…");
        slot.removeAllViews();
        slot.addView(status);
        new Thread(() -> {
            JSONObject found = null; String err = null;
            try {
                String q = Uri.encode(desc + " filetype:bitmap");
                String url = "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=8"
                        + "&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=900&gsrsearch=" + q;
                Net.PURPOSE.set("webimage");
                JSONObject j;
                try { j = Net.json("GET", url, null, null); } finally { Net.PURPOSE.remove(); }
                JSONObject pages = j.optJSONObject("query") == null ? null : j.getJSONObject("query").optJSONObject("pages");
                if (pages != null) {
                    List<JSONObject> list = new ArrayList<>();
                    Iterator<String> it = pages.keys();
                    while (it.hasNext()) list.add(pages.getJSONObject(it.next()));
                    Collections.sort(list, (a, b) -> Integer.compare(a.optInt("index", 99), b.optInt("index", 99)));
                    for (JSONObject p : list) {
                        JSONArray ii = p.optJSONArray("imageinfo");
                        if (ii == null || ii.length() == 0) continue;
                        JSONObject info = ii.getJSONObject(0);
                        String thumb = info.optString("thumburl", "");
                        if (thumb.isEmpty()) continue;
                        JSONObject meta = info.optJSONObject("extmetadata");
                        String lic = meta != null && meta.optJSONObject("LicenseShortName") != null ? meta.getJSONObject("LicenseShortName").optString("value") : "";
                        String artist = meta != null && meta.optJSONObject("Artist") != null ? meta.getJSONObject("Artist").optString("value") : "";
                        artist = artist.replaceAll("<[^>]*>", "").trim();
                        String title = p.optString("title", "").replaceFirst("^File:", "").replaceAll("\\.[A-Za-z]{3,4}$", "");
                        found = new JSONObject().put("thumb", thumb).put("title", title).put("license", lic)
                                .put("artist", artist).put("page", info.optString("descriptionurl", ""));
                        break;
                    }
                }
                if (found == null) err = "No free photo found for \"" + desc + "\".";
            } catch (Exception e) { err = "Wikimedia search failed: " + friendly(e); }
            final JSONObject res = found; final String fe = err;
            runOnUiThread(() -> {
                slot.removeView(status);
                if (res != null) {
                    try { m.extra.put("wm:" + desc, res); } catch (Exception ignored) {}
                    store.save(owner);
                    showWikimedia(slot, res);
                } else {
                    slot.addView(Reply.chip(this, th, fe));
                }
            });
        }).start();
    }

    private void showWikimedia(final LinearLayout slot, final JSONObject r) {
        slot.removeAllViews();
        final ImageView iv = new ImageView(this);
        iv.setAdjustViewBounds(true);
        iv.setMaxHeight(dp(320));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        slot.addView(iv, lp);
        final TextView cap = new TextView(this);
        String artist = r.optString("artist");
        if (artist.length() > 60) artist = artist.substring(0, 59) + "…";
        final String credit = r.optString("title") + "  ·  " + (r.optString("license").isEmpty() ? "see licence" : r.optString("license"))
                + (artist.isEmpty() ? "" : "  ·  " + artist) + "  ·  Wikimedia Commons";
        cap.setText("loading…");
        cap.setTextColor(th.asstText);
        cap.setTextSize(11);
        slot.addView(cap);
        final String page = r.optString("page");
        cap.setOnClickListener(v -> {
            if (page.isEmpty()) return;
            keepUnlockedOnce = true;
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(page))); } catch (Exception e) { keepUnlockedOnce = false; }
        });
        ImageCache.load(this, r.optString("thumb"), (b, err) -> {
            if (b != null) {
                iv.setImageBitmap(b);
                cap.setText(credit + "  ·  tap caption for source");
                iv.setOnClickListener(v -> openImage(b, credit));
            } else cap.setText("Photo could not be loaded (" + err + ")");
        });
    }

    /** Full-screen viewer with Save and Share. */
    public void openImage(final Bitmap b, final String caption) {
        if (b == null) { toast("Image not available"); return; }
        final Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(Color.BLACK);
        ImageView iv = new ImageView(this);
        iv.setImageBitmap(b);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setOnClickListener(v -> d.dismiss());
        f.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(8), dp(12), dp(16));
        bar.setBackgroundColor(Color.argb(150, 0, 0, 0));
        TextView cap = new TextView(this);
        cap.setText(caption == null ? "" : caption);
        cap.setTextColor(Color.WHITE);
        cap.setTextSize(12);
        cap.setMaxLines(3);
        bar.addView(cap, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button save = goldButton("Save");
        save.setOnClickListener(v -> saveBitmap(b, false));
        bar.addView(save, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)));
        if (Build.VERSION.SDK_INT >= 29) {
            Button share = goldButton("Share");
            share.setOnClickListener(v -> saveBitmap(b, true));
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38));
            sp.leftMargin = dp(8);
            bar.addView(share, sp);
        }
        f.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        d.setContentView(f);   SourceStyle.install(d.getWindow() != null ? d.getWindow().getDecorView() : null);
        TapFx.attach(d.getWindow());
        d.show();
    }

    private void saveBitmap(final Bitmap b, final boolean share) {
        new Thread(() -> {
            try {
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                b.compress(Bitmap.CompressFormat.PNG, 100, bo);
                final Uri uri = publishMedia(new ByteArrayInputStream(bo.toByteArray()), "image/png");
                runOnUiThread(() -> {
                    if (share && uri != null) { ArrayList<Uri> l = new ArrayList<>(); l.add(uri); shareUris(l, "image/png"); }
                    else actionPopup("\u2B07 Saved to " + mediaLabel(false));
                });
            } catch (Exception e) { final String er = errText(e); runOnUiThread(() -> toast("Save error: " + er)); }
        }).start();
    }

    private static byte[] decodeImageUrl(String url) throws Exception {
        if (url.startsWith("data:")) {
            int comma = url.indexOf(',');
            if (comma < 0) throw new Exception("Bad image data URL");
            return Base64.decode(url.substring(comma + 1), Base64.DEFAULT);
        }
        if (url.startsWith("http")) {
            File tmp = File.createTempFile("img", ".bin");
            try { Net.download(url, null, tmp, 20L * 1024 * 1024); return ChatStore.read(tmp); } finally { tmp.delete(); }
        }
        throw new Exception("Unrecognized image URL");
    }

    private static boolean isJpeg(byte[] b) { return b != null && b.length > 2 && (b[0] & 0xff) == 0xFF && (b[1] & 0xff) == 0xD8; }
    private static String stamp() { return new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()); }

    // =====================================================================================
    // Downloads
    // =====================================================================================

    private static String downloadsLabel() { return Build.VERSION.SDK_INT >= 29 ? "Download/GreatSourceAI" : "the app's Downloads folder"; }

    /** Android 10+: public Downloads/GreatSourceAI. Android 7-9: the app's own Downloads folder. */
    private Uri writeDownloadUri(String name, String mime, byte[] data) throws Exception {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
            cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
            cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/GreatSourceAI");
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new Exception("Could not create " + name);
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os == null) throw new Exception("Could not open " + name);
                os.write(data);
            }
            return uri;
        } else {
            File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            if (dir == null) dir = getFilesDir();
            dir.mkdirs();
            try (FileOutputStream fo = new FileOutputStream(new File(dir, name))) { fo.write(data); }
            return null;
        }
    }

    private void saveMedia(File f, String mime, String ext) {
        routeFiles(Collections.singletonList(f), false);
    }

    // =====================================================================================
    // v0.5.0 media routing (free): local copy in Pictures/GreatSourceAI or Movies/GreatSourceAI via MediaStore,
    // and the Android share sheet (ACTION_SEND / ACTION_SEND_MULTIPLE) to any app on the tablet. No in-app cloud upload.
    // =====================================================================================
    static final String MEDIA_FOLDER = "GreatSourceAI";

    private static String mediaLabel(boolean video) {
        return Build.VERSION.SDK_INT >= 29 ? (video ? "Movies/" : "Pictures/") + MEDIA_FOLDER : "the app's own folder";
    }

    private static String extFor(String mime) {
        switch (mime) {
            case "image/png": return ".png";
            case "image/webp": return ".webp";
            case "image/gif": return ".gif";
            case "image/jpeg": return ".jpg";
            case "video/webm": return ".webm";
            case "video/3gpp": return ".3gp";
            case "video/x-matroska": return ".mkv";
            case "video/quicktime": return ".mov";
            default: return mime.startsWith("video/") ? ".mp4" : mime.startsWith("image/") ? ".jpg" : ".bin";
        }
    }

    /** Mime type from the file name, else from the first bytes. */
    private static String mimeFor(File f) {
        String l = f.getName().toLowerCase(Locale.US);
        if (l.endsWith(".png")) return "image/png";
        if (l.endsWith(".webp")) return "image/webp";
        if (l.endsWith(".gif")) return "image/gif";
        if (l.endsWith(".jpg") || l.endsWith(".jpeg")) return "image/jpeg";
        if (l.endsWith(".mp4") || l.endsWith(".m4v")) return "video/mp4";
        if (l.endsWith(".webm")) return "video/webm";
        if (l.endsWith(".3gp")) return "video/3gpp";
        if (l.endsWith(".mkv")) return "video/x-matroska";
        if (l.endsWith(".mov")) return "video/quicktime";
        byte[] h = new byte[16]; int n = 0;
        try (FileInputStream in = new FileInputStream(f)) { n = in.read(h); } catch (Exception ignored) {}
        if (n >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G') return "image/png";
        if (n >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8) return "image/jpeg";
        if (n >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F' && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') return "image/webp";
        if (n >= 6 && h[0] == 'G' && h[1] == 'I' && h[2] == 'F') return "image/gif";
        if (n >= 8 && h[4] == 'f' && h[5] == 't' && h[6] == 'y' && h[7] == 'p') return "video/mp4";
        if (n >= 4 && (h[0] & 0xFF) == 0x1A && (h[1] & 0xFF) == 0x45 && (h[2] & 0xFF) == 0xDF && (h[3] & 0xFF) == 0xA3) return "video/webm";
        return "application/octet-stream";
    }

    /** Copies media into Pictures/GreatSourceAI (images) or Movies/GreatSourceAI (videos). Returns a content:// Uri
     *  other apps can read (Android 10+), or null on older Android (then it is kept in the app's own folder). */
    private Uri publishMedia(InputStream in, String mime) throws Exception {
        boolean video = mime.startsWith("video/");
        String name = "GreatSourceAI-" + stamp() + "-" + Integer.toHexString((int) (System.nanoTime() & 0xFFFFF)) + extFor(mime);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
                cv.put(MediaStore.MediaColumns.MIME_TYPE, mime);
                cv.put(MediaStore.MediaColumns.RELATIVE_PATH, (video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES) + "/" + MEDIA_FOLDER);
                cv.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri coll = video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI;
                Uri uri = getContentResolver().insert(coll, cv);
                if (uri == null) throw new Exception("Could not create " + name);
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    if (os == null) throw new Exception("Could not open " + name);
                    byte[] buf = new byte[65536]; int n;
                    while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
                } catch (Exception e) {
                    try { getContentResolver().delete(uri, null, null); } catch (Exception ignored) {}
                    throw e;
                }
                ContentValues done = new ContentValues();
                done.put(MediaStore.MediaColumns.IS_PENDING, 0);
                getContentResolver().update(uri, done, null, null);
                return uri;
            }
            File dir = getExternalFilesDir(video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES);
            if (dir == null) dir = getFilesDir();
            dir.mkdirs();
            try (FileOutputStream fo = new FileOutputStream(new File(dir, name))) {
                byte[] buf = new byte[65536]; int n;
                while ((n = in.read(buf)) > 0) fo.write(buf, 0, n);
            }
            return null;
        } finally { try { in.close(); } catch (Exception ignored) {} }
    }

    /** Opens the Android share sheet for one or more media Uris. */
    private void shareUris(ArrayList<Uri> uris, String mime) {
        if (uris.isEmpty()) { toast("Nothing to share"); return; }
        Intent i;
        if (uris.size() == 1) { i = new Intent(Intent.ACTION_SEND); i.putExtra(Intent.EXTRA_STREAM, uris.get(0)); }
        else { i = new Intent(Intent.ACTION_SEND_MULTIPLE); i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris); }
        i.setType(mime);
        ClipData cd = ClipData.newRawUri("", uris.get(0));
        for (int k = 1; k < uris.size(); k++) cd.addItem(new ClipData.Item(uris.get(k)));
        i.setClipData(cd);
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        keepUnlockedOnce = true;
        try { startActivity(Intent.createChooser(i, uris.size() == 1 ? "Send to\u2026" : "Send " + uris.size() + " files to\u2026")); }
        catch (Exception e) { keepUnlockedOnce = false; toast("No app to share with"); }
    }

    /** Saves chat media files to Pictures/Movies GreatSourceAI, then optionally opens the share sheet. */
    private void routeFiles(final List<File> files, final boolean share) {
        if (share && Build.VERSION.SDK_INT < 29) { toast("Sharing pictures and videos needs Android 10 or newer"); return; }
        toast(share ? "Preparing to share\u2026" : "Saving\u2026");
        new Thread(() -> {
            final ArrayList<Uri> uris = new ArrayList<>();
            String err = null, single = null;
            boolean anyVideo = false, anyImage = false;
            int saved = 0;
            for (File f : files) {
                try {
                    if (f == null || !f.exists()) continue;
                    if (f.length() > 500L * 1024 * 1024) throw new Exception(f.getName() + " is too large");
                    String mime = mimeFor(f);
                    if (!mime.startsWith("image/") && !mime.startsWith("video/")) continue;
                    if (mime.startsWith("video/")) anyVideo = true; else anyImage = true;
                    Uri u = publishMedia(new FileInputStream(f), mime);
                    saved++;
                    single = mime;
                    if (u != null) uris.add(u);
                } catch (Exception e) { err = errText(e); }
            }
            final String fe = err, one = single;
            final int n = saved;
            final boolean v = anyVideo, im = anyImage;
            runOnUiThread(() -> {
                if (fe != null) addSystem("Save error: " + fe, null);
                if (n == 0) { if (fe == null) toast("No pictures or videos to save"); return; }
                if (share) shareUris(uris, uris.size() == 1 ? one : (v && im ? "*/*" : v ? "video/*" : "image/*"));
                else toast((n == 1 ? "Saved to " : "Saved " + n + " files to ") + (v && im ? "Pictures and Movies/" + MEDIA_FOLDER : mediaLabel(v)));
            });
        }).start();
    }

    /** Save + Share buttons for a picture or video in the chat. */
    private void addMediaButtons(LinearLayout row, final File f, boolean video) {
        Button save = goldButton("Save");
        save.setContentDescription(video ? "Save video to " + mediaLabel(true) : "Save picture to " + mediaLabel(false));
        save.setOnClickListener(v -> { haptic(v); routeFiles(Collections.singletonList(f), false); });
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
        p1.leftMargin = dp(8);
        row.addView(save, p1);
        if (Build.VERSION.SDK_INT >= 29) {
            Button share = goldButton("Share");
            share.setContentDescription(video ? "Share video with another app" : "Share picture with another app");
            share.setOnClickListener(v -> { haptic(v); routeFiles(Collections.singletonList(f), true); });
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44));
            p2.leftMargin = dp(8);
            row.addView(share, p2);
        }
    }

    /** Overflow: share every picture and video in the current chat at once. */
    private void shareAllMedia() {
        if (chat == null) return;
        List<File> files = new ArrayList<>();
        for (ChatStore.Message m : chat.messages) {
            if (("image".equals(m.role) || "video".equals(m.role)) && m.media != null) files.add(store.mediaFile(m.media));
            if (m.attach != null) files.add(store.mediaFile(m.attach));
        }
        if (files.isEmpty()) { toast("No pictures or videos in this chat"); return; }
        routeFiles(files, true);
    }

    /** Pictures / videos shared INTO the app (one video, or several files): each becomes a message with Save / Share. */
    private void importMedia(final List<Uri> uris) {
        final ChatStore.Chat owner = chat;
        if (owner == null || uris == null || uris.isEmpty()) return;
        new Thread(() -> {
            final List<ChatStore.Message> added = new ArrayList<>();
            String err = null;
            for (Uri u : uris) {
                if (u == null) continue;
                try {
                    String mime = getContentResolver().getType(u);
                    if (mime == null) mime = "";
                    boolean video = mime.startsWith("video/");
                    if (!video && !mime.startsWith("image/")) continue;
                    long cap = video ? 500L * 1024 * 1024 : 25L * 1024 * 1024;
                    String name = store.newMediaName(extFor(mime));
                    File out = store.mediaFile(name);
                    try (InputStream is = getContentResolver().openInputStream(u); FileOutputStream fo = new FileOutputStream(out)) {
                        if (is == null) throw new Exception("could not open a shared file");
                        byte[] buf = new byte[65536]; int n; long total = 0;
                        while ((n = is.read(buf)) > 0) { total += n; if (total > cap) throw new Exception("a shared file is too large"); fo.write(buf, 0, n); }
                    } catch (Exception e) { out.delete(); throw e; }
                    ChatStore.Message m = new ChatStore.Message(video ? "video" : "image", video ? "Shared video" : "Shared picture");
                    m.media = name;
                    added.add(m);
                } catch (Exception e) { err = errText(e); }
            }
            final String fe = err;
            runOnUiThread(() -> {
                for (ChatStore.Message m : added) {
                    owner.messages.add(m);
                    if (chat == owner) addMessageView(m, true);
                }
                if (!added.isEmpty()) {
                    owner.updated = System.currentTimeMillis();
                    try { store.save(owner); } catch (Exception ignored) {}
                    if (chat == owner) scrollDown(true);
                    toast(added.size() == 1 ? "Added 1 shared file: use Save or Share under it" : "Added " + added.size() + " shared files: use Save or Share under each");
                }
                if (fe != null) addSystem("Couldn't add a shared file: " + fe, null);
            });
        }).start();
    }

    // =====================================================================================
    // Voice input, Talk mode, speech output
    // =====================================================================================

    private void startVoiceInput() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        if (NetPolicy.privateMode()) i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);   // v4.6 Private mode: on-device recognition
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask the Great Source");
        keepUnlockedOnce = true;
        try { startActivityForResult(i, REQ_VOICE); }
        catch (Exception e) { keepUnlockedOnce = false; toast("Voice input is not available on this device"); }
    }

    private View buildTalkPanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.HORIZONTAL);
        p.setGravity(Gravity.CENTER_VERTICAL);
        p.setBackground(rounded(th.night ? c("#E6000000") : c("#F7FFFDF8"), c(GOLD), 18));
        p.setPadding(dp(14), dp(8), dp(8), dp(8));
        p.setElevation(dp(6));
        TextView orb = new TextView(this);
        orb.setText("\u25C9");
        orb.setTextSize(22);
        orb.setTextColor(c(GOLD));
        p.addView(orb);
        talkState = new TextView(this);
        talkState.setTextColor(th.night ? Color.WHITE : th.fieldText);
        talkState.setTextSize(16);
        talkState.setTypeface(Typeface.DEFAULT_BOLD);
        talkState.setPadding(dp(10), 0, dp(10), 0);
        p.addView(talkState, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Button stop = goldButton("STOP");
        stop.setOnClickListener(v -> stopTalk());
        p.addView(stop, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42)));
        p.setVisibility(View.GONE);
        p.setTag(orb);
        return p;
    }

    private void setTalkState(String s, boolean pulse) {
        if (talkState == null) return;
        talkState.setText(s);
        View orb = (View) talkPanel.getTag();
        orb.animate().cancel();
        orb.setAlpha(1f);
        if (pulse) orb.animate().alpha(0.3f).setDuration(600).withEndAction(() -> { if (talkActive) setTalkState(talkState.getText().toString(), talkState.getText().toString().startsWith("Listening")); }).start();
    }

    private int talkMisses = 0;

    private void startTalk() {
        if (locked) { pendingAction = ACTION_TALK; return; }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { toast("Speech recognition is not available on this device"); return; }
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            keepUnlockedOnce = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_PERM_AUDIO);
            return;
        }
        talkActive = true;
        talkMisses = 0;
        talkPanel.setVisibility(View.VISIBLE);
        talkPanel.bringToFront();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (continuousMic() && listener != null) {
            // v4.4: buffered pause detection, the mic stays open until STOP
            listenOwner = OWNER_TALK;
            listener.setSilenceMs(pauseMs());
            listener.setSilenceBeep(prefs.getBoolean("muteBeep", true));
            setTalkState("Listening…", true);
            listener.start();
            return;
        }
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle b) { setTalkState("Listening…", true); }
                @Override public void onBeginningOfSpeech() { setTalkState("Listening…", true); }
                @Override public void onRmsChanged(float v) {}
                @Override public void onBufferReceived(byte[] b) {}
                @Override public void onEndOfSpeech() { setTalkState("Thinking…", false); }
                @Override public void onError(int error) {
                    if (!talkActive) return;
                    boolean silence = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
                    if (silence && ++talkMisses < 4) { ui.postDelayed(MainActivity.this::talkListen, 300); return; }
                    if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) { ui.postDelayed(MainActivity.this::talkListen, 800); return; }
                    stopTalk();
                    toast(silence ? "Talk mode stopped: didn't hear anything" : "Talk mode stopped (speech error " + error + ")");
                }
                @Override public void onResults(Bundle b) {
                    if (!talkActive) return;
                    ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    String said = r == null || r.isEmpty() ? "" : r.get(0).trim();
                    if (said.isEmpty()) { talkListen(); return; }
                    talkMisses = 0;
                    submitUserMessage(said, SRC_TALK);
                }
                @Override public void onPartialResults(Bundle b) {
                    ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (r != null && !r.isEmpty() && !r.get(0).isEmpty()) setTalkState("\u201C" + r.get(0) + "\u201D", false);
                }
                @Override public void onEvent(int t, Bundle b) {}
            });
        }
        talkListen();
    }

    private void talkListen() {
        if (!talkActive) return;
        if (listenOwner == OWNER_TALK && listener != null) {
            if (busy) { setTalkState("Thinking…", false); return; }
            setTalkState("Listening…", true);
            listener.resume();
            return;
        }
        if (recognizer == null) return;
        if (busy) { setTalkState("Thinking…", false); return; }
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        if (NetPolicy.privateMode()) i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);   // v4.6 Private mode: on-device recognition
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        i.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
        setTalkState("Listening…", true);
        try { recognizer.startListening(i); } catch (Exception e) { stopTalk(); toast("Couldn't start listening"); }
    }

    private void talkListenAgain() { if (talkActive) ui.postDelayed(this::talkListen, 250); }

    private void stopTalk() {
        boolean was = talkActive;
        talkActive = false;
        if (recognizer != null) try { recognizer.cancel(); } catch (Exception ignored) {}
        if (listenOwner == OWNER_TALK && listener != null) { listener.stop(); listenOwner = OWNER_NONE; }
        if (talkPanel != null) talkPanel.setVisibility(View.GONE);
        if (!dialogueActive) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (was) stopSpeaking();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        keepUnlockedOnce = false;
        if (requestCode == REQ_PERM_TRANSCRIPT) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) openTranscript();
            else toast("The live transcript needs microphone permission");
            return;
        }
        if (requestCode == REQ_PERM_AUDIO) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) startTalk();
            else toast("Talk mode needs microphone permission");
        } else if (requestCode == REQ_PERM_DIALOGUE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) openDialogue();
            else toast("Open Dialogue needs microphone permission");
        }
    }


    private boolean continuousMic() { return !"tap".equals(prefs.getString("micMode", "continuous")); }
    private long pauseMs() { return Math.round(Math.max(1.5f, Math.min(6f, prefs.getFloat("pauseSec", 2.5f))) * 1000); }

    private void stopSpeaking() {
        if (player != null) { try { player.stop(); } catch (Exception ignored) {} player.release(); player = null; }
        speakToken++;
    }

    private int speakToken = 0;

    private void toggleReadAloud() {
        boolean speaking = (player != null && player.isPlaying());
        if (speaking) { stopSpeaking(); return; }
        String last = null;
        for (int i = chat.messages.size() - 1; i >= 0; i--) {
            if ("assistant".equals(chat.messages.get(i).role)) { last = Reply.plain(chat.messages.get(i).text); break; }
        }
        if (last == null) { toast("No reply to read"); return; }
        speak(last, null);
    }

    /** v1.0.20: every spoken reply goes through the Studio Cloud Voice (selected in Settings > Voices). */
    private void speak(final String text, final Runnable onDone) {
        stopSpeaking();
        if (text == null || text.trim().isEmpty()) { if (onDone != null) onDone.run(); return; }
        if (talkActive) setTalkState("Speaking…", false);
        if (dialogueActive && dialogue != null) dialogue.setState(OrbView.SPEAKING, "Speaking", "Tap the orb to interrupt");
        studioSpeak(text, onDone, StudioVoice.normalize(prefs.getString(StudioVoice.PREF, StudioVoice.DEFAULT)));
    }

    /**
     * v1.0.20 Studio Cloud Voice: the Source Cloud AI Bridge (/ai/voice-turn) reads the reply word for word in the
     * selected studio voice and returns MP3. There is no phone-voice, Google, ElevenLabs or Termux fallback.
     */
    private void studioSpeak(final String rawText, final Runnable onDone, final String voice) {
        final String text = VoiceText.clean(rawText);
        if (text.isEmpty()) { if (onDone != null) onDone.run(); return; }
        if (NetPolicy.privateMode()) {
            toast("Private mode is on, so the Studio Cloud Voice is paused.");
            if (onDone != null) onDone.run();
            return;
        }
        final int token = speakToken;
        if (talkActive) setTalkState("Speaking… (preparing voice)", false);
        new Thread(() -> {
            byte[] audio = null; String err = null;
            try {
                String clip = text.length() > 3000 ? text.substring(0, 3000) : text;
                audio = SourceCloudBridge.voiceBytes(Net.text("POST", SourceCloudBridge.VOICE_URL, null, StudioVoice.body(clip, voice)));
                if (audio.length < 200) audio = null;
            } catch (Exception ex) { err = errText(ex); }
            final byte[] a = audio; final String fe = err;
            ui.post(() -> {
                if (token != speakToken) return;
                if (a == null) {
                    toast("Studio Cloud Voice couldn't play right now" + (fe == null ? "" : " (" + fe + ")") + ". Try again in a moment.");
                    if (onDone != null) onDone.run();
                    return;
                }
                try {
                    if (token != speakToken) return;
                    File out = new File(getCacheDir(), "studio-speech-" + token + "-" + System.nanoTime() + ".mp3");
                    ChatStore.write(out, a);
                    if (player != null) { try { player.release(); } catch (Exception ignored) {} }
                    player = new MediaPlayer();
                    player.setDataSource(out.getAbsolutePath());
                    player.setOnCompletionListener(mp -> { try { out.delete(); } catch (Exception ignored) {} if (token == speakToken && onDone != null) onDone.run(); });
                    player.setOnErrorListener((mp, what, extra) -> { try { out.delete(); } catch (Exception ignored) {} if (token == speakToken && onDone != null) onDone.run(); return true; });
                    player.prepare();
                    player.start();
                } catch (Exception ex) {
                    toast("Couldn't play the Studio Cloud Voice audio.");
                    if (onDone != null) onDone.run();
                }
            });
        }, "studio-voice").start();
    }

    // =====================================================================================
    // v4.4: Open Dialogue (full-screen live conversation) + shared continuous listener
    // =====================================================================================

    private final Listener.Callback listenCb = new Listener.Callback() {
        @Override public void onListenState(int state, String detail) {
            if (listenOwner == OWNER_TALK) {
                if (state == Listener.LISTENING) setTalkState("Listening…", true);
                else if (state == Listener.RECONNECTING) setTalkState(detail, false);
                else if (state == Listener.UNAVAILABLE || state == Listener.NO_PERMISSION) { stopTalk(); toast(detail); }
            } else if (listenOwner == OWNER_DIALOGUE && dialogueActive) {
                if (state == Listener.LISTENING) {
                    if (!dialogue.isMuted() && dialogue.state() != OrbView.THINKING && dialogue.state() != OrbView.SPEAKING)
                        dialogue.setState(OrbView.LISTENING, "Listening", listenHint());
                } else if (state == Listener.RECONNECTING) dialogue.setState(OrbView.IDLE, "Reconnecting", detail);
                else if (state == Listener.UNAVAILABLE || state == Listener.NO_PERMISSION)
                    dialogue.setState(OrbView.IDLE, "Mic unavailable", detail + ". Tap STOP to close.");
            }
        }
        @Override public void onLevel(float rmsDb) { if (listenOwner == OWNER_DIALOGUE && dialogueActive) dialogue.setLevel(rmsDb); }
        @Override public void onHeard(String soFar) {
            if (listenOwner == OWNER_TALK) { if (talkState != null) talkState.setText("\u201C" + soFar + "\u201D"); }
            else if (listenOwner == OWNER_DIALOGUE && dialogueActive) {
                if (spokenNow != null && dialogue.state() == OrbView.SPEAKING) {
                    if (wordCount(soFar) < 2 || isEcho(soFar, spokenNow)) {
                        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "barge-in: ignored (echo or too short)");
                        return;
                    }
                    bargeIn();
                }
                dialogue.userHeard(soFar);
            }
        }
        @Override public void onUtterance(String text) {
            if (listenOwner == OWNER_TALK && talkActive) {
                submitUserMessage(text, SRC_TALK);
                if (!busy) talkListenAgain(); // not sent (e.g. no key): keep listening
            } else if (listenOwner == OWNER_DIALOGUE && dialogueActive) {
                if (spokenNow != null && isEcho(text, spokenNow)) {   // the phone heard its own voice: ignore
                    if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "barge-in: echo utterance ignored");
                    if (listener != null) listener.resume();
                    return;
                }
                if (spokenNow != null) bargeIn();
                submitUserMessage(text, SRC_LIVE);
            }
        }
    };

    // ---- v4.6 barge-in: while the reply is spoken the mic keeps listening; real speech stops the voice ----
    private String spokenNow = null;

    private void speakInDialogue(String plain) {
        spokenNow = plain;
        speak(plain, () -> { spokenNow = null; dialogueResume(); });
        if (Features.BARGE_IN && prefs.getBoolean("bargeIn", true) && listener != null && listenOwner == OWNER_DIALOGUE && !dialogue.isMuted())
            ui.postDelayed(() -> {
                if (dialogueActive && spokenNow != null && !dialogue.isMuted() && listenOwner == OWNER_DIALOGUE) listener.resume();
            }, 700);
    }

    private void bargeIn() {
        spokenNow = null;
        stopSpeaking();
        dialogue.setState(OrbView.LISTENING, "Listening", "Go ahead, I stopped");
        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "barge-in: user spoke, speech stopped");
    }

    private static int wordCount(String s) { return s == null || s.trim().isEmpty() ? 0 : s.trim().split("\\s+").length; }

    /** True when most heard words are words of the reply being spoken (the mic picking up the speaker). */
    static boolean isEcho(String heard, String spoken) {
        if (heard == null || spoken == null) return false;
        String[] hw = heard.toLowerCase(Locale.US).replaceAll("[^a-z0-9' ]", " ").trim().split("\\s+");
        java.util.HashSet<String> sw = new java.util.HashSet<>(Arrays.asList(spoken.toLowerCase(Locale.US).replaceAll("[^a-z0-9' ]", " ").trim().split("\\s+")));
        int in = 0;
        for (String w : hw) if (sw.contains(w)) in++;
        return hw.length > 0 && in >= Math.ceil(hw.length * 0.7);
    }

    private String listenHint() {
        return String.format(Locale.US, "I answer after a %.1f s pause", pauseMs() / 1000f);
    }

    private final DialogueScreen.Controls dialogueControls = new DialogueScreen.Controls() {
        @Override public void onStopDialogue() { endDialogue(true); }
        @Override public void onMuteChanged(boolean muted) {
            if (!dialogueActive) return;
            if (muted) {
                if (listenOwner == OWNER_DIALOGUE) listener.pause();
                dialogue.userCancelLive();
                if (dialogue.state() != OrbView.THINKING && dialogue.state() != OrbView.SPEAKING)
                    dialogue.setState(OrbView.IDLE, "Mic muted", "Tap the mic button to talk again");
            } else if (!busy && dialogue.state() != OrbView.SPEAKING) dialogueResume();
        }
        @Override public void onPauseLengthChanged(float seconds) {
            prefs.edit().putFloat("pauseSec", seconds).apply();
            if (listener != null) listener.setSilenceMs(pauseMs());
            if (dialogueActive && dialogue.state() == OrbView.LISTENING) dialogue.setState(OrbView.LISTENING, "Listening", listenHint());
        }
        @Override public void onOrbTapped() {
            if (!dialogueActive) return;
            if (dialogue.state() == OrbView.SPEAKING) { stopSpeaking(); dialogueResume(); }
        }
    };

    private boolean dialogueInNewChat = false;

    private void openDialogue() {
        if (locked) { pendingAction = ACTION_DIALOGUE; return; }
        if (dialogueActive || dialogue == null) return;
        if (guardBusy()) return;
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            keepUnlockedOnce = true;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_PERM_DIALOGUE);
            return;
        }
        stopTalk();
        stopSpeaking();
        saveDraft();
        // v4.5: continue the CURRENT chat tab (same history, model and prompt as typing); "new chat" only when asked
        ChatStore.Chat c;
        if (dialogueInNewChat || chat == null) {
            c = store.create(); openTabs.add(c.id);
            c.title = "Dialogue " + new SimpleDateFormat("MMM d, h:mm a", Locale.US).format(new Date());
            c.customTitle = true;
            c.updated = System.currentTimeMillis();
            store.save(c);
            showChat(c);
        } else c = chat;
        dialogueInNewChat = false;
        dialogueChat = c;
        dialogueActive = true;
        dialogue.open();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (missingKeyNow() != null) reportNote(missingKeyNow());
        dialogue.setState(OrbView.IDLE, "Starting", null);
        listenOwner = OWNER_DIALOGUE;
        listener.setSilenceMs(pauseMs());
        listener.setSilenceBeep(prefs.getBoolean("muteBeep", true));
        listener.start();
    }

    /** After a reply was spoken (or failed): go back to listening unless the mic is muted. */
    private void dialogueResume() {
        if (!dialogueActive) return;
        if (dialogue.isMuted()) { dialogue.setState(OrbView.IDLE, "Mic muted", "Tap the mic button to talk again"); return; }
        dialogue.setState(OrbView.LISTENING, "Listening", listenHint());
        ui.postDelayed(() -> {
            if (dialogueActive && !dialogue.isMuted() && !busy && listenOwner == OWNER_DIALOGUE && listener != null) listener.resume();
        }, 300); // a short gap so the end of the reply isn't picked up
    }

    private void endDialogue(boolean announce) {
        if (!dialogueActive) return;
        dialogueActive = false;
        if (listenOwner == OWNER_DIALOGUE && listener != null) { listener.stop(); listenOwner = OWNER_NONE; }
        stopSpeaking();
        if (dialogue != null) dialogue.close();
        if (!talkActive) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ChatStore.Chat c = dialogueChat;
        dialogueChat = null;
        if (c == null) return;
        if (c.messages.isEmpty() && c.customTitle && c.title != null && c.title.startsWith("Dialogue ")) {
            // nothing was said in a fresh dialogue tab: turn it back into an ordinary empty chat (nothing is deleted)
            c.title = "New chat";
            c.customTitle = false;
            store.save(c);
            if (chat == c) renderTabs();
        } else {
            store.save(c);
            if (announce) toast("Conversation saved in \u201C" + c.title + "\u201D");
        }
    }

    // =====================================================================================
    // Voice picker
    /** v1.0.20: Settings > Voices / menu > Voice. Six Studio Cloud Voices, one tap to switch, with Test / Preview. */
    private void showVoicePicker() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), 0);
        section(box, "Studio Cloud Voices");
        box.addView(dialogTextSmall("Replies are spoken by the Studio Cloud Voice through your Source Cloud AI Bridge. "
                + "Tap a voice to switch; it is saved right away and used for every spoken reply."));
        final String[] chosen = {StudioVoice.normalize(prefs.getString(StudioVoice.PREF, StudioVoice.DEFAULT))};
        final TextView current = dialogText("");
        current.setPadding(0, dp(4), 0, dp(4));
        box.addView(current);
        final TextView[] marks = new TextView[StudioVoice.IDS.length];
        final Runnable refresh = () -> {
            current.setText("Selected: " + StudioVoice.label(chosen[0]));
            for (int i = 0; i < marks.length; i++) marks[i].setText(StudioVoice.IDS[i].equals(chosen[0]) ? "\u2713  " + StudioVoice.label(StudioVoice.IDS[i]) : "     " + StudioVoice.label(StudioVoice.IDS[i]));
        };
        for (int i = 0; i < StudioVoice.IDS.length; i++) {
            final String id = StudioVoice.IDS[i];
            TextView row = dialogText("");
            row.setTextSize(15);
            row.setPadding(dp(4), dp(10), dp(4), dp(10));
            row.setContentDescription("Studio voice " + StudioVoice.name(id));
            row.setOnClickListener(x -> {
                chosen[0] = id;
                prefs.edit().putString(StudioVoice.PREF, id).apply();
                refresh.run();
                haptic(x);
                previewStudioVoice(id);
            });
            marks[i] = row;
            box.addView(row);
        }
        refresh.run();
        smallButton(box, "\u25B6 Test / Preview voice", v -> previewStudioVoice(chosen[0]));
        box.addView(dialogTextSmall("Test / Preview plays \u201C" + StudioVoice.PREVIEW_TEXT + "\u201D in the selected voice."));
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        showPage(page("Voices").setView(sv).setPositiveButton("Done", (d, w) -> stopSpeaking()));
    }

    /** Plays the preview sentence in the given studio voice (stops anything currently speaking first). */
    private void previewStudioVoice(String id) {
        stopSpeaking();
        studioSpeak(StudioVoice.PREVIEW_TEXT, null, StudioVoice.normalize(id));
    }

    private TextView dialogTextSmall(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(12);
        t.setTextColor(th.night ? c("#C8C8C8") : th.hint);
        t.setPadding(0, dp(6), 0, dp(4));
        return t;
    }

    // =====================================================================================
    // Settings
    // =====================================================================================


    // =====================================================================================
    // v1.0.21: Settings hub. Every Settings item is a tappable row that opens its own dedicated,
    // interactive sub-page (full-screen page with a Back button). Changes save right away.
    // The classic all-in-one Settings page (with Save / Cancel) stays available unchanged.
    // =====================================================================================

    private void showSettings() {
        settingsSummaries.clear();   // v1.0.21: drop views from an older Settings page
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(4), dp(16), dp(8));
        box.addView(dialogTextSmall(prefs.getString("apiKey", "").trim().isEmpty()
                ? SourceCloudBridge.CONNECTED + ". Tap any item to open its own page."
                : "Using the API key saved in Settings. Tap any item to open its own page."));
        final List<View[]> rows = new ArrayList<>();   // {row, sectionHeader or null}
        final List<View> headers = new ArrayList<>();
        String lastSection = null;
        View header = null;
        for (final SettingsCatalog.Item it : SettingsCatalog.ALL) {
            if (!it.section.equals(lastSection)) {
                header = section(box, it.section);
                headers.add(header);
                lastSection = it.section;
            }
            LinearLayout row = settingsRow(it, header);
            box.addView(row);
            rows.add(new View[]{row, header});
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout srow = new LinearLayout(this);
        srow.setOrientation(LinearLayout.HORIZONTAL);
        srow.setGravity(Gravity.CENTER_VERTICAL);
        srow.setPadding(dp(16), dp(4), dp(16), dp(6));
        final EditText q = new EditText(this);
        q.setHint("\uD83D\uDD0D Search settings");
        q.setSingleLine(true);
        q.setTextSize(15);
        styleField(q);
        q.setBackground(rounded(th.fieldBg, th.sidebarStroke, 16));
        q.setPadding(dp(14), dp(10), dp(14), dp(10));
        q.setContentDescription("Search settings");
        srow.addView(q, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        outer.addView(srow);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        q.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                String t = s.toString();
                java.util.Set<View> shown = new java.util.HashSet<>();
                for (int i = 0; i < rows.size(); i++) {
                    boolean m = SettingsCatalog.matches(SettingsCatalog.ALL[i], t);
                    rows.get(i)[0].setVisibility(m ? View.VISIBLE : View.GONE);
                    if (m) shown.add(rows.get(i)[1]);
                }
                for (View h : headers) {
                    h.setVisibility(shown.contains(h) ? View.VISIBLE : View.GONE);
                    ViewGroup par = (ViewGroup) h.getParent();
                    int idx = par.indexOfChild(h);
                    if (idx + 1 < par.getChildCount() && "sectionLine".equals(par.getChildAt(idx + 1).getTag()))
                        par.getChildAt(idx + 1).setVisibility(shown.contains(h) ? View.VISIBLE : View.GONE);
                }
            }
        });
        showPage(page("Settings").setView(outer).fill());
    }

    private final Map<String, TextView> settingsSummaries = new HashMap<>();

    private LinearLayout settingsRow(final SettingsCatalog.Item it, View header) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(14), dp(12));
        row.setBackground(rounded(th.pillBg, c(GOLD), 16));
        row.setElevation(dp(2));   // v1.0.21: subtle executive card elevation
        row.setClickable(true);
        row.setFocusable(true);
        row.setContentDescription(it.title);
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText(it.title);
        title.setTextSize(16);
        title.setTextColor(th.dialogText);
        title.setTypeface(SourceStyle.MEDIUM);
        texts.addView(title);
        TextView sum = new TextView(this);
        sum.setTextSize(12.5f);
        sum.setTextColor(th.night ? c("#C8C8C8") : th.hint);
        sum.setText(settingsSummary(it.id));
        settingsSummaries.put(it.id, sum);
        texts.addView(sum);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView chev = new TextView(this);
        chev.setText("\u203A");
        chev.setTextSize(24);
        chev.setTextColor(c("#7D5512"));
        chev.setPadding(dp(10), 0, 0, 0);
        row.addView(chev);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(4); rp.bottomMargin = dp(4);
        row.setLayoutParams(rp);
        row.setMinimumHeight(dp(56));
        row.setOnClickListener(v -> { haptic(v); openSettingsItem(it.id); });
        return row;
    }

    private void refreshSettingsSummaries() {
        for (Map.Entry<String, TextView> e : settingsSummaries.entrySet()) {
            TextView t = e.getValue();
            if (t.isAttachedToWindow()) t.setText(settingsSummary(e.getKey()));
        }
    }

    private String modelLabelFor(String slug) {
        for (int i = 0; i < MODEL_SLUGS.length; i++) if (MODEL_SLUGS[i].equals(slug)) return MODEL_LABELS[i];
        return slug;
    }

    private String onOff(boolean b) { return b ? "On" : "Off"; }

    private String settingsSummary(String id) {
        switch (id) {
            case "connection_status": return prefs.getString("apiKey", "").trim().isEmpty() ? "Connected automatically (Source Cloud AI Bridge)" : "Using your saved API key";
            case "api_key": return prefs.getString("apiKey", "").trim().isEmpty() ? "Not set (not needed)" : "Saved";
            case "oneai_key": return prefs.getString(SourceCloudBridge.ONEAI_PREF, "").trim().isEmpty() ? "Not set" : "Saved";
            case "base_url": return prefs.getString("baseUrl", DEFAULT_BASE_URL);
            case "credits": return "Opens openrouter.ai in your browser";
            case "chat_model": return modelLabelFor(resolveModel(prefs.getString("model", DEFAULT_MODEL)));
            case "pictures_model": return prefs.getString("imageModel", DEFAULT_IMAGE_MODEL);
            case "add_model": return "OpenRouter id or Hugging Face .gguf link";
            case "delete_model": return Models.visible(this).size() + " models in your list";
            case "local_think": return onOff(prefs.getBoolean("localThink", false));
            case "response_style": { String s = prefs.getString("system", DEFAULT_SYSTEM).trim(); return s.isEmpty() ? "Default" : s; }
            case "followups": return onOff(prefs.getBoolean("followups", true));
            case "auto_read": return onOff(prefs.getBoolean("autoRead", false));
            case "mui_control": return onOff(prefs.getBoolean("muiControl", true));
            case "mui_secrets": return onOff(prefs.getBoolean("muiManageSecrets", true));
            case "web_tools": return onOff(prefs.getBoolean("webTools", true));
            case "accessibility": return muiAccessibilityEnabled() ? "On" : "Off (tap to turn on)";
            case "sev_fallback": return onOff(prefs.getBoolean(SevBrain.PREF_FALLBACK, SevBrain.DEFAULT_FALLBACK));
            case "sev_always": return onOff(prefs.getBoolean(SevBrain.PREF_ALWAYS, SevBrain.DEFAULT_ALWAYS));
            case "memory": return Memory.all(this).size() + " remembered";
            case "ltm": return ltm == null ? "" : ltm.count() + " kept";
            case "privacy": return prefs.getBoolean("privateMode", false) ? "Private mode on" : "Private mode off";
            case "audit": return "Every deletion, with time and outcome";
            case "voices": return "Studio Cloud Voice: " + StudioVoice.label(prefs.getString(StudioVoice.PREF, StudioVoice.DEFAULT));
            case "mic_mode": return continuousMic() ? "Continuous" : "Tap to talk";
            case "pause": return String.format(Locale.US, "%.1f s", Math.max(1.5f, Math.min(6f, prefs.getFloat("pauseSec", 2.5f))));
            case "barge_in": return onOff(prefs.getBoolean("bargeIn", true));
            case "mute_beep": return prefs.getBoolean("muteBeep", true) ? "Hidden" : "Shown";
            case "theme": return "night".equals(prefs.getString("theme", "night")) ? "Night" : "Day";
            case "text_size": { float s = textScale(); for (int i = 0; i < TEXT_SCALES.length; i++) if (Math.abs(TEXT_SCALES[i] - s) < 0.01f) return TEXT_SCALE_NAMES[i]; return "Normal"; }
            case "chat_color": return chat != null ? Accent.get(Accent.ofChat(chat)).label : Accent.get(Accent.DEFAULT).label;
            case "bg_anim": return onOff(prefs.getBoolean("bgAnim", true));
            case "lock": return "Asked once when the app starts";
            case "lock_now": return "Locks the app until your PIN";
            case "image_base_url": return prefs.getString("imageBaseUrl", DEFAULT_IMAGE_BASE_URL);
            case "image_api_key": return prefs.getString("imageApiKey", "").trim().isEmpty() ? "Blank (uses the API key)" : "Saved";
            case "flux": return "Through the Source Cloud AI Bridge";
            case "export": return "Save this chat as .txt / .md";
            case "backup": return "Save chats & settings to a file";
            case "restore": return "Load a backup file";
            case "usage": return "Tokens and cost";
            case "github": return GitHubPatStore.sourceLabel(this);
            case "boot": return onOff(prefs.getBoolean("startOnBoot", false));
            case "about": return "Version " + ReleaseInfo.VERSION;
            case "all_in_one": return "The classic Settings list with Save / Cancel";
        }
        return "";
    }

    private LinearLayout subBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), dp(12));
        return box;
    }

    private Page showSubPage(String title, View box) {
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        return showPage(page(title).setView(sv).setOnDismissListener(d -> refreshSettingsSummaries()));
    }

    private void openSettingsItem(String id) {
        SettingsCatalog.Item it = SettingsCatalog.find(id);
        if (it == null) return;
        switch (id) {
            case "voices": showVoicePicker(); return;
            case "memory": showMemory(); return;
            case "ltm": showLongTermMemory(); return;
            case "privacy": showPrivacy(); return;
            case "audit": showDeletionAudit(); return;
            case "usage": showUsage(); return;
            case "about": showAbout(); return;
            case "all_in_one": showSettingsAllInOne(); return;
            case "chat_model": showModelChoicePage(it.title, true); return;
            case "pictures_model": showModelChoicePage(it.title, false); return;
            case "add_model": showAddModel(null); return;
            case "delete_model": showDeleteModel(null, null); return;
            case "github": showGitHubSettings(); return;
        }
        LinearLayout box = subBox();
        switch (id) {
            case "connection_status": {
                boolean custom = !prefs.getString("apiKey", "").trim().isEmpty();
                box.addView(dialogText(custom ? "Using the API key saved in Settings." : SourceCloudBridge.CONNECTED + "."));
                box.addView(dialogTextSmall("Chat (" + modelLabelFor(resolveModel(prefs.getString("model", DEFAULT_MODEL))) + "), AI tools, FLUX pictures and the Studio Cloud Voice all go through "
                        + SourceCloudBridge.BRIDGE_HOST + ". No key pasting, no setup."));
                smallButton(box, "Test the connection", v -> testBridgeConnection((Button) v));
                final TextView res = dialogText("");
                res.setTag("bridgeTestResult");
                box.addView(res);
                smallButton(box, "API key (optional override)\u2026", v -> openSettingsItem("api_key"));
                break;
            }
            case "api_key":
                textSettingPage(box, "Optional. Leave it blank to keep using the Source Cloud AI Bridge automatically.", "apiKey", "", true, null);
                break;
            case "oneai_key":
                textSettingPage(box, "Only needed for One AI API Key models. Every Source Cloud model works without it.", SourceCloudBridge.ONEAI_PREF, "", true, null);
                break;
            case "base_url":
                textSettingPage(box, "OpenAI-compatible base URL. Default: " + DEFAULT_BASE_URL, "baseUrl", DEFAULT_BASE_URL, false, DEFAULT_BASE_URL);
                break;
            case "image_base_url":
                textSettingPage(box, "Base URL used for picture models.", "imageBaseUrl", DEFAULT_IMAGE_BASE_URL, false, DEFAULT_IMAGE_BASE_URL);
                break;
            case "image_api_key":
                textSettingPage(box, "Blank = use the API key from Connection.", "imageApiKey", "", true, null);
                break;
            case "response_style": {
                box.addView(dialogTextSmall("How MUI answers: tone, length, speed. MUI always keeps its warm, natural conversation style on top of this."));
                final EditText sys = field(box, "Response style & custom instructions (how MUI answers: tone, length, speed)", prefs.getString("system", DEFAULT_SYSTEM), false);
                sys.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                sys.setMinLines(3); sys.setMaxLines(10);
                smallButton(box, "Save", v -> { prefs.edit().putString("system", sys.getText().toString()).apply(); toast("Saved"); });
                smallButton(box, "Reset to default", v -> { sys.setText(DEFAULT_SYSTEM); prefs.edit().putString("system", DEFAULT_SYSTEM).apply(); toast("Reset"); });
                break;
            }
            case "credits":
                box.addView(dialogText("Adds $10 of OpenRouter credit on openrouter.ai, in your browser. The Source Cloud AI Bridge works without this."));
                smallButton(box, "Add $10 OpenRouter credit (opens openrouter.ai in your browser)\u2026", v -> openCredits());
                break;
            case "accessibility":
                box.addView(dialogText("MUI controls are on by default. Android needs one switch from you: turn on Great Source AI in Accessibility, then MUI can use other apps with your confirm."));
                box.addView(dialogText("Status: " + (muiAccessibilityEnabled() ? "On" : "Off")));
                smallButton(box, "Open Accessibility settings\u2026", v -> openMuiAccessibilitySettings());
                break;
            case "local_think": boolSettingPage(box, "On-device model: think step by step first (slower; shows Thoughts)", "localThink", false, null); break;
            case "followups": boolSettingPage(box, "Suggest follow-up questions after replies", "followups", true, null); break;
            case "auto_read": boolSettingPage(box, "Read every reply aloud automatically", "autoRead", false, null); break;
            case "mui_control": boolSettingPage(box, "Let MUI control this app (on by default; confirms for delete/share/spend)", "muiControl", true, null); break;
            case "mui_secrets": boolSettingPage(box, "Let MUI manage keys & passwords (on by default)", "muiManageSecrets", true, null); break;
            case "web_tools": boolSettingPage(box, "Web tools: MUI may search the whole web and read https pages (blocked in Private mode)", "webTools", true, null); break;
            case "bg_anim": boolSettingPage(box, "Moving background (pulsing sun / shimmering moon). Off, or Android \u201CRemove animations\u201D, draws a still sky.", "bgAnim", true,
                        () -> { if (sky != null) sky.setAllowMotion(prefs.getBoolean("bgAnim", true)); }); break;
            case "boot": boolSettingPage(box, "Start the background runner after reboot (off by default; shows a notification)", "startOnBoot", false, null); break;
            case "barge_in": boolSettingPage(box, "Open Dialogue: stop talking when I start speaking (barge-in)", "bargeIn", true, null); break;
            case "sev_fallback":
                box.addView(dialogTextSmall("When the free online limit runs out, or you are offline, Great Source can answer with Sev's brain running on this tablet (in Termux run: sh ~/sev/sev-start). The two apps stay separate. Replies are marked \u201CSev on tablet\u201D."));
                boolSettingPage(box, "Use Sev's brain when the online limit runs out", SevBrain.PREF_FALLBACK, SevBrain.DEFAULT_FALLBACK, null); break;
            case "sev_always":
                box.addView(dialogTextSmall("Chat model now: " + modelLabelFor(resolveModel(prefs.getString("model", DEFAULT_MODEL)))));
                boolSettingPage(box, "Always use Sev's brain", SevBrain.PREF_ALWAYS, SevBrain.DEFAULT_ALWAYS, null); break;
            case "mute_beep": boolSettingPage(box, "Hide the mic restart beep (briefly mutes notification/system sounds)", "muteBeep", true, null); break;
            case "mic_mode": {
                box.addView(dialogTextSmall("Continuous keeps the mic open in Talk mode and Open Dialogue and only answers after you pause. "
                        + "Tap to talk is the old behaviour (Talk mode sends at the first pause)."));
                choiceRows(box, new String[]{"Continuous", "Tap to talk"}, continuousMic() ? 0 : 1,
                        w -> prefs.edit().putString("micMode", w == 0 ? "continuous" : "tap").apply());
                break;
            }
            case "pause": {
                final float[] pauseS = {Math.max(1.5f, Math.min(6f, prefs.getFloat("pauseSec", 2.5f)))};
                final TextView pauseL = dialogText("");
                box.addView(pauseL);
                SeekBar pauseBar = new SeekBar(this);
                pauseBar.setMax(45);
                pauseBar.setProgress(Math.round((pauseS[0] - 1.5f) * 10));
                pauseBar.setProgressTintList(ColorStateList.valueOf(c(GOLD)));
                pauseBar.setThumbTintList(ColorStateList.valueOf(c(GOLD)));
                pauseBar.setProgressBackgroundTintList(ColorStateList.valueOf(th.night ? c("#99F3D27A") : c("#99A8842A")));
                pauseL.setText(String.format(Locale.US, "Pause before answering: %.1f s", pauseS[0]));
                pauseBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                    @Override public void onProgressChanged(SeekBar sb, int pr, boolean u) { pauseS[0] = 1.5f + pr / 10f; pauseL.setText(String.format(Locale.US, "Pause before answering: %.1f s", pauseS[0])); }
                    @Override public void onStartTrackingTouch(SeekBar sb) {}
                    @Override public void onStopTrackingTouch(SeekBar sb) { prefs.edit().putFloat("pauseSec", pauseS[0]).apply(); }
                });
                box.addView(pauseBar);
                box.addView(dialogTextSmall("How long MUI waits after you stop speaking before it answers. Saved as soon as you let go."));
                break;
            }
            case "theme": {
                box.addView(dialogTextSmall("Day / Night applies right away. The approved v7 gold-to-peach look stays the same in both."));
                final boolean night = "night".equals(prefs.getString("theme", "night"));
                choiceRows(box, new String[]{"Day", "Night"}, night ? 1 : 0, w -> {
                    boolean wantNight = w == 1;
                    if (wantNight == "night".equals(prefs.getString("theme", "night"))) return;
                    if (busy || videoRunning) { toast("Switch after the current reply finishes"); return; }
                    if (NetPolicy.modelDownload) { toast("Switch after the model download finishes"); return; }
                    prefs.edit().putString("theme", wantNight ? "night" : "light").apply();
                    saveDraft();
                    skipLockOnRecreate = true;
                    recreate();
                });
                break;
            }
            case "text_size": {
                int cur = 1; float cs = textScale();
                for (int i = 0; i < TEXT_SCALES.length; i++) if (Math.abs(TEXT_SCALES[i] - cs) < 0.01f) cur = i;
                choiceRows(box, TEXT_SCALE_NAMES, cur, w -> {
                    if (Math.abs(TEXT_SCALES[w] - textScale()) < 0.01f) return;
                    if (busy || videoRunning) { toast("Text size will apply after the current task"); return; }
                    prefs.edit().putFloat("textScale", TEXT_SCALES[w]).apply();
                    saveDraft();
                    skipLockOnRecreate = true;
                    recreate();
                });
                break;
            }
            case "lock": {
                box.addView(dialogTextSmall("Your 0110 PIN is asked once when the app starts. Switching apps, Home or screen-off never asks again. Use Lock now to lock it yourself."));
                prefs.edit().remove("lockTimeout").apply();   // v1.0.21: the old leave-timeout lock is retired (process-lifetime 0110 lock)
                smallButton(box, "Lock now", v -> { while (!pages.isEmpty()) pages.get(pages.size() - 1).dismiss(); showLock(); });
                break;
            }
            case "chat_color": {
                String[] labels = new String[Accent.ALL.length];
                int cur = 0; String now = chat != null ? Accent.ofChat(chat) : Accent.DEFAULT;
                for (int i = 0; i < Accent.ALL.length; i++) { labels[i] = Accent.ALL[i].label; if (Accent.ALL[i].id.equals(now)) cur = i; }
                box.addView(dialogTextSmall("Your bubbles and the avatar in this chat."));
                choiceRows(box, labels, cur, w -> { if (chat != null) { chat.accent = Accent.ALL[w].id; store.save(chat); } });
                break;
            }
            case "lock_now":
                box.addView(dialogText("Locks Great Source AI now. Enter your PIN to unlock."));
                smallButton(box, "Lock now", v -> { while (!pages.isEmpty()) pages.get(pages.size() - 1).dismiss(); showLock(); });
                break;
            case "flux":
                box.addView(dialogTextSmall("Draws a native 1024\u00D71024 picture with Cloudflare Workers AI FLUX.1 schnell. No upscaling. Uses the Workers AI free tier (Sev: resets daily at 00:00 UTC). Needs CF_ACCOUNT_ID and CF_API_TOKEN \u2014 not the OpenRouter key."));
                final EditText cfAcct = field(box, "Cloudflare account ID (CF_ACCOUNT_ID)", prefs.getString("cfAccountId", ""), false);
                final EditText cfTok = field(box, "Cloudflare API token (CF_API_TOKEN)", prefs.getString("cfApiToken", ""), true);
                smallButton(box, "Save", v -> { prefs.edit().putString("cfAccountId", cfAcct.getText().toString().trim()).putString("cfApiToken", cfTok.getText().toString().trim()).apply(); toast("Saved"); });
                box.addView(dialogTextSmall("Clips are free and made on this tablet only (5 Dec 2026): they animate pictures with a slow zoom and pan and 1-second crossfades. 8 seconds, 1024\u00D71024, no sound. Not true AI video. There is no paid cloud video path."));
                break;
            case "export": box.addView(dialogText("Save this chat as a .txt or .md file.")); smallButton(box, "Export this chat (.txt / .md)\u2026", v -> exportChat()); break;
            case "backup": box.addView(dialogText("Save all chats and settings to one backup file.")); smallButton(box, "Back up chats & settings\u2026", v -> startBackup()); break;
            case "restore": box.addView(dialogText("Load chats and settings from a backup file.")); smallButton(box, "Restore from a backup\u2026", v -> startRestore()); break;
            default: return;
        }
        showSubPage(it.title, box);
    }

    private void textSettingPage(LinearLayout box, String note, final String key, String def, boolean password, final String blankFallback) {
        box.addView(dialogTextSmall(note));
        final EditText f = field(box, SettingsCatalog.find(keyToItem(key)).title, prefs.getString(key, def), password);
        smallButton(box, "Save", v -> {
            String t = f.getText().toString().trim();
            if (t.isEmpty() && blankFallback != null) t = blankFallback;
            if ("baseUrl".equals(key) && RetiredVendor.isBaseUrl(t)) t = DEFAULT_BASE_URL;
            prefs.edit().putString(key, t).apply();
            imagePriceCache = null;
            refreshBrainPill();
            toast("Saved");
        });
        if (password || blankFallback != null) smallButton(box, "Clear", v -> {
            String t = blankFallback == null ? "" : blankFallback;
            f.setText(t);
            prefs.edit().putString(key, t).apply();
            toast("Cleared");
        });
    }

    private static String keyToItem(String key) {
        if ("apiKey".equals(key)) return "api_key";
        if (SourceCloudBridge.ONEAI_PREF.equals(key)) return "oneai_key";
        if ("baseUrl".equals(key)) return "base_url";
        if ("imageBaseUrl".equals(key)) return "image_base_url";
        if ("imageApiKey".equals(key)) return "image_api_key";
        return key;
    }

    private void boolSettingPage(LinearLayout box, String text, final String key, boolean def, final Runnable after) {
        final CheckBox cb = checkbox(box, text, prefs.getBoolean(key, def));
        cb.setTextSize(16);
        cb.setPadding(dp(4), dp(12), dp(4), dp(12));
        cb.setOnCheckedChangeListener((b, on) -> {
            prefs.edit().putBoolean(key, on).apply();
            if (after != null) after.run();
            refreshSettingsSummaries();
        });
        box.addView(dialogTextSmall("Saved as soon as you tap."));
    }

    /** Tappable single-choice rows; the chosen one is marked with a check and saved right away. */
    private void choiceRows(LinearLayout box, final String[] labels, int current, final java.util.function.IntConsumer onPick) {
        final TextView[] rows = new TextView[labels.length];
        final int[] cur = {current};
        for (int i = 0; i < labels.length; i++) {
            final int w = i;
            TextView row = new TextView(this);
            row.setTextSize(16);
            row.setTextColor(th.dialogText);
            row.setPadding(dp(16), dp(14), dp(16), dp(14));
            row.setBackground(rounded(th.pillBg, c(GOLD), 16));
            row.setClickable(true);
            row.setContentDescription(labels[i]);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(4); rp.bottomMargin = dp(4);
            box.addView(row, rp);
            rows[i] = row;
            row.setOnClickListener(v -> {
                haptic(v);
                cur[0] = w;
                for (int k = 0; k < rows.length; k++) rows[k].setText((k == cur[0] ? "\u2713  " : "     ") + labels[k]);
                onPick.accept(w);
                refreshSettingsSummaries();
            });
        }
        for (int k = 0; k < rows.length; k++) rows[k].setText((k == cur[0] ? "\u2713  " : "     ") + labels[k]);
    }

    /** Chat / Pictures model: one tap picks and saves the model. Add / Delete stay available. */
    private void showModelChoicePage(String title, final boolean chatKind) {
        LinearLayout box = subBox();
        fillModelChoicePage(box, title, chatKind);
        showSubPage(title, box);
    }

    /** Rebuilds the model list in place after Add / Delete, so removed rows can't be tapped again. */
    private void fillModelChoicePage(final LinearLayout box, final String title, final boolean chatKind) {
        box.removeAllViews();
        final String key = chatKind ? "model" : "imageModel";
        final String def = chatKind ? DEFAULT_MODEL : DEFAULT_IMAGE_MODEL;
        box.addView(dialogTextSmall(chatKind ? "Tap a model to use it for chat. It is saved right away." : "Tap a model to use it for pictures. It is saved right away."));
        final List<String> slugs = new ArrayList<>(Arrays.asList(pickSlugs()));
        final List<String> labels = new ArrayList<>(Arrays.asList(pickLabels()));
        if (!chatKind && def != null && !def.isEmpty() && !slugs.contains(def)) { slugs.add(0, def); labels.add(0, def + " (default pictures model)"); }
        String current = prefs.getString(key, def);
        if (chatKind) current = resolveModel(current);
        final String cur = current;
        final TextView[] rows = new TextView[slugs.size()];
        for (int i = 0; i < slugs.size(); i++) {
            final String sl = slugs.get(i);
            final String lb = labels.get(i);
            TextView row = new TextView(this);
            row.setTextSize(15);
            row.setTextColor(th.dialogText);
            row.setPadding(dp(16), dp(14), dp(16), dp(14));
            row.setBackground(rounded(th.pillBg, c(GOLD), 16));
            row.setClickable(true);
            row.setContentDescription("Model " + lb);
            row.setText((sl.equals(cur) ? "\u2713  " : "     ") + lb);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(4); rp.bottomMargin = dp(4);
            box.addView(row, rp);
            rows[i] = row;
            row.setOnClickListener(v -> {
                haptic(v);
                if (!chatKind && LocalLlm.isLocal(sl)) { toast("On-device models only chat. Pictures from an on-device model: not connected yet"); return; }
                prefs.edit().putString(key, sl).apply();
                for (int k = 0; k < rows.length; k++) rows[k].setText((slugs.get(k).equals(sl) ? "\u2713  " : "     ") + labels.get(k));
                refreshBrainPill();
                refreshSettingsSummaries();
                if (chatKind && LocalLlm.isLocal(sl)) {
                    LocalLlm.Spec sp = LocalLlm.spec(this, sl);
                    if (sp != null && !LocalLlm.downloaded(this, sp)) confirmModelDownload(sp, true);
                }
                toast("Using " + lb);
            });
        }
        LinearLayout brow = new LinearLayout(this);
        brow.setOrientation(LinearLayout.HORIZONTAL);
        box.addView(brow);
        final Runnable rebuild = () -> fillModelChoicePage(box, title, chatKind);
        smallButton(brow, "Add a model\u2026", v -> showAddModel(null, key, chatKind, rebuild));
        smallButton(brow, "Delete a model\u2026", v -> showDeleteModel(null, chatKind ? null : def, rebuild));
    }

    private void testBridgeConnection(final Button b) {
        b.setEnabled(false);
        b.setText("Testing\u2026");
        new Thread(() -> {
            String msg;
            try {
                JSONObject body = new JSONObject().put("model", SourceCloudBridge.DEFAULT_MODEL)
                        .put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", "Reply with OK")))
                        .put("max_tokens", 5);
                String r = Net.text("POST", SourceCloudBridge.CHAT_URL, null, body);
                msg = r != null && r.contains("choices") ? "Connected: the Source Cloud AI Bridge answered." : "The bridge answered, but not with a chat reply.";
            } catch (Exception e) { msg = "Couldn't reach the Source Cloud AI Bridge: " + errText(e); }
            final String m = msg;
            ui.post(() -> {
                b.setEnabled(true);
                b.setText("Test the connection");
                ViewGroup root = (ViewGroup) b.getParent();
                if (root != null) for (int i = 0; i < root.getChildCount(); i++) if ("bridgeTestResult".equals(root.getChildAt(i).getTag()) && root.getChildAt(i) instanceof TextView) ((TextView) root.getChildAt(i)).setText(m);
            });
        }, "bridge-test").start();
    }

    private void showSettingsAllInOne() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(0), dp(20), dp(0));

        section(box, "Connection");
        final EditText key = field(box, "API key (optional override)", prefs.getString("apiKey", ""), true);
        box.addView(dialogTextSmall(prefs.getString("apiKey", "").trim().isEmpty()
                ? SourceCloudBridge.CONNECTED + ". Chat, AI tools, pictures and studio voice are ready."
                : "Using the API key saved here. Clear it to go back to: " + SourceCloudBridge.CONNECTED + "."));
        final EditText oneAiKey = field(box, "One AI API Key (optional, only for One AI API Key models)", prefs.getString(SourceCloudBridge.ONEAI_PREF, ""), true);
        final EditText url = field(box, "Base URL (OpenAI-compatible)", prefs.getString("baseUrl", DEFAULT_BASE_URL), false);
        // Chat and Pictures model selectors (each with Add / Delete). Paid cloud video was removed 5 Dec 2026.
        final EditText model = modelSelector(box, "Chat", prefs.getString("model", DEFAULT_MODEL), DEFAULT_MODEL);
        final EditText imgModel = modelSelector(box, "Pictures", prefs.getString("imageModel", DEFAULT_IMAGE_MODEL), DEFAULT_IMAGE_MODEL);
        smallButton(box, "Add $10 OpenRouter credit (opens openrouter.ai in your browser)\u2026", v -> openCredits());
        final CheckBox localThink = checkbox(Features.LOCAL ? box : new LinearLayout(this), "On-device model: think step by step first (slower; shows Thoughts)", prefs.getBoolean("localThink", false));
        final CheckBox followups = checkbox(Features.FOLLOWUPS ? box : new LinearLayout(this), "Suggest follow-up questions after replies", prefs.getBoolean("followups", true));
        final CheckBox muiCtl = checkbox(box, "Let MUI control this app (hidden action tags, with confirms for delete/share/spend)", prefs.getBoolean("muiControl", true));
        final CheckBox muiSecrets = checkbox(box, "Let MUI manage keys & passwords", prefs.getBoolean("muiManageSecrets", true));
        final CheckBox webTools = checkbox(box, "Web tools: MUI may search the whole web and read https pages (blocked in Private mode)", prefs.getBoolean("webTools", true));
        final CheckBox bgAnim = checkbox(box, "Moving background (pulsing sun / shimmering moon). Off, or Android “Remove animations”, draws a still sky.", prefs.getBoolean("bgAnim", true));
        final CheckBox boot = checkbox(box, "Start the background runner after reboot (off by default; shows a notification)", prefs.getBoolean("startOnBoot", false));
        smallButton(box, "Other apps (Accessibility)…", v -> openMuiAccessibilitySettings());
        // accent picker
        final String[] accentHold = { chat != null ? Accent.ofChat(chat) : Accent.DEFAULT };
        final Button accentBtn = smallButton(box, "This chat's color: " + Accent.get(accentHold[0]).label, null);
        accentBtn.setOnClickListener(v -> {
            String[] labels = new String[Accent.ALL.length];
            for (int i = 0; i < Accent.ALL.length; i++) labels[i] = Accent.ALL[i].label;
            showThemed(themedDialog("Chat color (your bubbles and the avatar)").setItems(labels, (d, w) -> {
                accentHold[0] = Accent.ALL[w].id;
                accentBtn.setText("This chat's color: " + Accent.ALL[w].label);
            }));
        });
        final EditText sys = field(box, "Response style & custom instructions (how MUI answers: tone, length, speed)", prefs.getString("system", DEFAULT_SYSTEM), false);   // v1.0.12: clearer name for the system prompt
        sys.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        sys.setMinLines(3);
        sys.setMaxLines(8);

        section(box, "Sev's brain");
        box.addView(dialogTextSmall("When the free online limit runs out, or you are offline, Great Source can answer with Sev's brain running on this tablet (in Termux run: sh ~/sev/sev-start). The two apps stay separate. Replies are marked “Sev on tablet”."));
        final CheckBox sevFallbackBox = checkbox(box, "Use Sev's brain when the online limit runs out", prefs.getBoolean(SevBrain.PREF_FALLBACK, SevBrain.DEFAULT_FALLBACK));
        final CheckBox sevAlwaysBox = checkbox(box, "Always use Sev's brain", prefs.getBoolean(SevBrain.PREF_ALWAYS, SevBrain.DEFAULT_ALWAYS));

        section(box, "Memory & privacy");
        smallButton(box, "Memory (" + Memory.all(this).size() + ")…", v -> showMemory());
        smallButton(box, Features.PRIVATE_MODE ? "Privacy & Private mode…" : "Privacy…", v -> showPrivacy());
        smallButton(box, "Long-term memory (" + ltm.count() + ")…", v -> showLongTermMemory());   // v1.0.16
        smallButton(box, "Deletion audit log…", v -> showDeletionAudit());   // v1.0.16
        final CheckBox barge = checkbox(Features.BARGE_IN ? box : new LinearLayout(this), "Open Dialogue: stop talking when I start speaking (barge-in)", prefs.getBoolean("bargeIn", true));

        section(box, "Voices");
        final TextView svNow = dialogText("Studio Cloud Voice: " + StudioVoice.label(prefs.getString(StudioVoice.PREF, StudioVoice.DEFAULT)));
        box.addView(svNow);
        smallButton(box, "Choose Studio Cloud Voice (Eve, Ara, Rex, Sal, Leo, Una)…", v -> showVoicePicker());
        final CheckBox autoRead = new CheckBox(this);
        autoRead.setText("Read every reply aloud automatically");
        autoRead.setTextColor(th.dialogText);
        autoRead.setButtonTintList(ColorStateList.valueOf(c(GOLD)));
        autoRead.setChecked(prefs.getBoolean("autoRead", false));
        box.addView(autoRead);

        section(box, "Microphone");
        final boolean[] contMic = {continuousMic()};
        final Button micBtn = smallButton(box, "", null);
        final Runnable micLabel = () -> micBtn.setText(contMic[0] ? "Mic mode: Continuous" : "Mic mode: Tap to talk");
        micLabel.run();
        micBtn.setOnClickListener(v -> { contMic[0] = !contMic[0]; micLabel.run(); });
        box.addView(dialogTextSmall("Continuous keeps the mic open in Talk mode and Open Dialogue and only answers after you pause. "
                + "Tap to talk is the old behaviour (Talk mode sends at the first pause)."));
        final float[] pauseS = {Math.max(1.5f, Math.min(6f, prefs.getFloat("pauseSec", 2.5f)))};
        final TextView pauseL = dialogText("");
        pauseL.setPadding(0, dp(8), 0, 0);
        box.addView(pauseL);
        final SeekBar pauseBar = new SeekBar(this);
        pauseBar.setMax(45);
        pauseBar.setProgress(Math.round((pauseS[0] - 1.5f) * 10));
        pauseBar.setProgressTintList(ColorStateList.valueOf(c(GOLD)));
        pauseBar.setThumbTintList(ColorStateList.valueOf(c(GOLD)));
        pauseBar.setProgressBackgroundTintList(ColorStateList.valueOf(th.night ? c("#99F3D27A") : c("#99A8842A")));
        pauseL.setText(String.format(Locale.US, "Pause before answering: %.1f s", pauseS[0]));
        pauseBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int pr, boolean u) { pauseS[0] = 1.5f + pr / 10f; pauseL.setText(String.format(Locale.US, "Pause before answering: %.1f s", pauseS[0])); }
            @Override public void onStartTrackingTouch(SeekBar sb) {}
            @Override public void onStopTrackingTouch(SeekBar sb) {}
        });
        box.addView(pauseBar);
        final CheckBox muteBeep = new CheckBox(this);
        muteBeep.setText("Hide the mic restart beep (briefly mutes notification/system sounds)");
        muteBeep.setTextColor(th.dialogText);
        muteBeep.setButtonTintList(ColorStateList.valueOf(c(GOLD)));
        muteBeep.setChecked(prefs.getBoolean("muteBeep", true));
        box.addView(muteBeep);
        section(box, "Appearance");
        final boolean[] night = {th.night};
        final Button themeBtn = smallButton(box, "", null);
        themeBtn.setText(night[0] ? "Theme: Night (black & gold)" : "Theme: Light (white & gold)");
        themeBtn.setOnClickListener(v -> { night[0] = !night[0]; themeBtn.setText(night[0] ? "Theme: Night (black & gold)" : "Theme: Light (white & gold)"); });
        final int[] scaleIdx = {1};
        float curScale = textScale();
        for (int i = 0; i < TEXT_SCALES.length; i++) if (Math.abs(TEXT_SCALES[i] - curScale) < 0.01f) scaleIdx[0] = i;
        final Button sizeBtn = smallButton(box, "Text size: " + TEXT_SCALE_NAMES[scaleIdx[0]], null);
        sizeBtn.setOnClickListener(v -> showThemed(themedDialog("Text size").setItems(TEXT_SCALE_NAMES, (d, w) -> {
            scaleIdx[0] = w; sizeBtn.setText("Text size: " + TEXT_SCALE_NAMES[w]);
        })));

        section(box, "Security");
        final int[] lockIdx = {0};
        int curLock = prefs.getInt("lockTimeout", 0);
        for (int i = 0; i < LOCK_TIMEOUTS.length; i++) if (LOCK_TIMEOUTS[i] == curLock) lockIdx[0] = i;
        final Button lockBtn = smallButton(box, "Lock: " + LOCK_TIMEOUT_NAMES[lockIdx[0]], null);
        lockBtn.setOnClickListener(v -> showThemed(themedDialog("Lock when I leave the app").setItems(LOCK_TIMEOUT_NAMES, (d, w) -> {
            lockIdx[0] = w; lockBtn.setText("Lock: " + LOCK_TIMEOUT_NAMES[w]);
        })));

        section(box, "Images & video");
        final EditText imgUrl = field(box, "Image base URL", prefs.getString("imageBaseUrl", DEFAULT_IMAGE_BASE_URL), false);
        final EditText imgKey = field(box, "Image API key (blank = use API key above)", prefs.getString("imageApiKey", ""), true);
        section(box, "FLUX schnell pictures (same as Sev)");
        box.addView(dialogTextSmall("Draws a native 1024×1024 picture with Cloudflare Workers AI FLUX.1 schnell. No upscaling. Uses the Workers AI free tier (Sev: resets daily at 00:00 UTC). Needs CF_ACCOUNT_ID and CF_API_TOKEN — not the OpenRouter key."));
        final EditText cfAcct = field(box, "Cloudflare account ID (CF_ACCOUNT_ID)", prefs.getString("cfAccountId", ""), false);
        final EditText cfTok = field(box, "Cloudflare API token (CF_API_TOKEN)", prefs.getString("cfApiToken", ""), true);
        box.addView(dialogTextSmall("Clips are free and made on this tablet only (5 Dec 2026): they animate pictures with a slow zoom and pan and 1-second crossfades. 8 seconds, 1024×1024, no sound. Not true AI video. There is no paid cloud video path."));

        section(box, "Your data");
        smallButton(box, "Export this chat (.txt / .md)…", v -> exportChat());
        smallButton(box, "Back up chats & settings…", v -> startBackup());
        smallButton(box, "Restore from a backup…", v -> startRestore());
        smallButton(box, "Usage…", v -> showUsage());
        smallButton(box, "About Great Source AI", v -> showAbout());
        box.addView(dialogTextSmall("OpenRouter (default): https://openrouter.ai/api/v1\nAny OpenAI-compatible service works; type any model slug."));

        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        showPage(page("Settings").setView(settingsWithSearch(box, sv)).fill()
                .setPositiveButton("Save", (d, w) -> {
                    float newScale = TEXT_SCALES[scaleIdx[0]];
                    boolean recreateNeeded = night[0] != th.night || Math.abs(newScale - textScale()) > 0.01f;
                    String chatModel = model.getText().toString().trim();
                    if (chatModel.isEmpty() || RetiredVendor.isChatModel(chatModel)) chatModel = DEFAULT_MODEL;
                    String bUrl = url.getText().toString().trim();
                    if (bUrl.isEmpty() || RetiredVendor.isBaseUrl(bUrl)) bUrl = DEFAULT_BASE_URL;
                    prefs.edit()
                            .putString("apiKey", key.getText().toString().trim())
                            .putString(SourceCloudBridge.ONEAI_PREF, oneAiKey.getText().toString().trim())
                            .putString("baseUrl", bUrl)
                            .putString("model", chatModel)
                            .putString("system", sys.getText().toString())
                            .putBoolean("autoRead", autoRead.isChecked())
                            .putString("micMode", contMic[0] ? "continuous" : "tap")
                            .putFloat("pauseSec", pauseS[0])
                            .putBoolean("muteBeep", muteBeep.isChecked())
                            .putBoolean("localThink", localThink.isChecked())
                            .putBoolean(SevBrain.PREF_FALLBACK, sevFallbackBox.isChecked())
                            .putBoolean(SevBrain.PREF_ALWAYS, sevAlwaysBox.isChecked())
                            .putBoolean("followups", followups.isChecked())
                            .putBoolean("muiControl", muiCtl.isChecked())
                            .putBoolean("muiManageSecrets", muiSecrets.isChecked())
                            .putBoolean("webTools", webTools.isChecked())
                            .putBoolean("bgAnim", bgAnim.isChecked())
                            .putBoolean("startOnBoot", boot.isChecked())
                            .putBoolean("bargeIn", barge.isChecked())
                            .putString("theme", night[0] ? "night" : "light")
                            .putFloat("textScale", newScale)
                            .putInt("lockTimeout", LOCK_TIMEOUTS[lockIdx[0]])
                            .putString("imageModel", imgModel.getText().toString().trim())
                            .putString("imageBaseUrl", imgUrl.getText().toString().trim())
                            .putString("imageApiKey", imgKey.getText().toString().trim())
                            .putString("cfAccountId", cfAcct.getText().toString().trim())
                            .putString("cfApiToken", cfTok.getText().toString().trim())
                            .remove(RetiredVendor.leftoverKeyPref())
                            .apply();
                    if (chat != null) { chat.accent = accentHold[0]; store.save(chat); }
                    imagePriceCache = null;
                    refreshBrainPill();
                    if (sky != null) sky.setAllowMotion(bgAnim.isChecked());
                    if (recreateNeeded) {
                        if (busy || videoRunning) { toast("Theme/text size will apply after the current task — reopen Settings and Save"); return; }
                        saveDraft();
                        skipLockOnRecreate = true;
                        recreate();
                    }
                })
                .setNegativeButton("Cancel", null));
    }

    // =====================================================================================
    // v4.6: on-device model setup, Privacy
    // =====================================================================================

    /** One selector: "<kind> model" field, Choose (same overall list), Add / Delete. Saved on Settings › Save into its own key. */
    private final List<EditText> selectorFields = new ArrayList<>();   // Chat / Video / Pictures fields of the open Settings

    private EditText modelSelector(LinearLayout box, final String kind, String current, final String kindDefault) {
        final EditText f = field(box, kind + " model", current, false);
        final boolean chat = "Chat".equals(kind);
        if (chat) selectorFields.clear();          // a new Settings dialog: forget the old one's fields
        f.setTag(chat ? null : kindDefault);       // what this selector falls back to if its model is deleted
        selectorFields.add(f);
        smallButton(box, "Choose " + kind.toLowerCase(Locale.US) + " model\u2026", v -> {
            final List<String> slugs = new ArrayList<>(Arrays.asList(pickSlugs()));
            final List<String> labels = new ArrayList<>(Arrays.asList(pickLabels()));
            if (!chat && kindDefault != null && !kindDefault.isEmpty() && !slugs.contains(kindDefault)) { slugs.add(0, kindDefault); labels.add(0, kindDefault + " (default " + kind.toLowerCase(Locale.US) + " model)"); }
            showPage(page(kind + " model").setItems(labels.toArray(new String[0]), (d, which) -> {
                String sl = slugs.get(which);
                f.setText(sl);
                if (chat && LocalLlm.isLocal(sl)) {
                    LocalLlm.Spec sp = LocalLlm.spec(this, sl);
                    if (sp != null && !LocalLlm.downloaded(this, sp)) confirmModelDownload(sp, true);
                }
                if (!chat && LocalLlm.isLocal(sl)) toast("On-device models only chat. " + kind + " from an on-device model: not connected yet");
            }));
        });
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        box.addView(row);
        smallButton(row, "Add a model\u2026", v -> showAddModel(f));
        smallButton(row, "Delete a model\u2026", v -> showDeleteModel(f, chat ? null : kindDefault));
        return f;
    }

    private String[] pickSlugs() {
        List<String> o = new ArrayList<>();
        for (Models.Entry e : Models.visible(this)) o.add(e.slug);
        return o.toArray(new String[0]);
    }

    private String[] pickLabels() {
        List<String> o = new ArrayList<>();
        for (Models.Entry e : Models.visible(this)) o.add(e.label);
        return o.toArray(new String[0]);
    }

    // ---- v4.8: Add a model / Delete a model ----

    private void showAddModel(final EditText modelField) { showAddModel(modelField, "model", true, null); }

    /** prefsKey: where an added model is saved when there is no in-page selector ("model" for Chat, "imageModel" for Pictures). */
    private void showAddModel(final EditText modelField, final String prefsKey, final boolean chatKind, final Runnable afterDone) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), 0);
        box.addView(dialogTextSmall("OpenRouter model: type its id, e.g. meta-llama/llama-3.3-70b-instruct:free (free ones end in :free; others use your paid credits).\n\n"
                + "On-device model: paste a Hugging Face link to a .gguf file. It downloads once (size shown first) and runs on this phone. "
                + "Small chat models (about 0.5\u20132B, Q4_K_M) in the ChatML format, like Qwen, work best."));
        final EditText id = field(box, "Model id or Hugging Face .gguf link", "", false);
        final EditText sha = field(box, "sha256 of the .gguf (optional, on-device only)", "", false);
        List<String> hid = Models.hidden(this);
        AlertDialog.Builder b = themedDialog("Add a model").setView(box)
                .setPositiveButton("Add", (d, w) -> {
                    String t = id.getText().toString().trim();
                    if (t.startsWith("http")) {
                        try {
                            LocalLlm.Spec sp = Models.addLocal(this, t, sha.getText().toString());
                            if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "model added local " + sp.slug + " url=" + sp.url);
                            boolean chatRow = modelField == null ? chatKind : modelField.getTag() == null;   // Video / Pictures rows carry their default as the tag
                            if (modelField != null && chatRow) modelField.setText(sp.slug);
                            else if (modelField == null && chatKind) prefs.edit().putString(prefsKey, sp.slug).apply();   // v1.0.21 Settings hub
                            else if (modelField == null) toast("Added. On-device models only chat: pick it under Chat model.");   // Pictures page never switches to an on-device model
                            else toast("Added. On-device models only chat: pick it under Chat model. Video/pictures from it: not connected yet");
                            confirmModelDownload(sp, chatRow);
                        } catch (Exception ex) { if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "model add failed raw=[" + t + "] " + ex.getMessage()); showThemed(themedDialog("Couldn't add it").setView(dialogText(errText(ex))).setPositiveButton("OK", null)); }
                    } else {
                        String err = Models.addCloud(this, t);
                        if (err != null) { showThemed(themedDialog("Couldn't add it").setView(dialogText(err)).setPositiveButton("OK", null)); return; }
                        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "model added cloud " + t);
                        if (modelField != null) { modelField.setText(t); toast("Added " + t + ". Tap Save to use it."); }
                        else {
                            prefs.edit().putString(prefsKey, t).apply();   // v1.0.21 Settings hub: use it right away, on the key for this page
                            toast(chatKind ? "Added " + t + " and using it for chat." : "Added " + t + " and using it for pictures.");
                        }
                    }
                    refreshSettingsSummaries();
                    if (afterDone != null) afterDone.run();
                })
                .setNegativeButton("Cancel", null);
        if (!hid.isEmpty()) b.setNeutralButton("Restore hidden (" + hid.size() + ")", (d, w) -> { Models.restoreHidden(this); toast("Built-in models restored"); });
        showThemed(b);
    }

    private void showDeleteModel(final EditText modelField, final String fallback) { showDeleteModel(modelField, fallback, null); }

    private void showDeleteModel(final EditText modelField, final String fallback, final Runnable afterDone) {
        final List<Models.Entry> vis = Models.visible(this);
        if (vis.size() <= 1) {
            showThemed(themedDialog("Delete a model").setView(dialogText("You need at least one model, so the last one can't be deleted. Add another model first."))
                    .setPositiveButton("OK", null));
            return;
        }
        String[] labels = new String[vis.size()];
        for (int i = 0; i < vis.size(); i++) labels[i] = vis.get(i).label;
        showThemed(themedDialog("Delete a model").setItems(labels, (d, which) -> {
            final Models.Entry e = vis.get(which);
            LocalLlm.Spec sp = e.local ? LocalLlm.spec(this, e.slug) : null;
            long bytes = 0;
            if (sp != null) for (File f : new File[]{LocalLlm.modelFile(this, sp), new File(LocalLlm.modelFile(this, sp).getPath() + ".part")}) if (f.exists()) bytes += f.length();
            String msg = "Delete " + e.label + "?\n\n\u2022 It's removed from your model list."
                    + (e.local ? (bytes > 0 ? "\n\u2022 Its downloaded file (" + String.format(Locale.US, "%,d MB", bytes / 1048576) + ") is deleted to free space." : "\n\u2022 It has no downloaded file on this phone.") : "")
                    + (e.builtin ? "\n\u2022 It's a built-in model: you can bring it back with Add a model \u203a Restore hidden." : "");
            showThemed(themedDialog("Delete " + e.label + "?")
                    .setView(dialogText(msg))
                    .setPositiveButton("Delete", (dlg, w) -> {
                        Models.Removal r = Models.remove(this, e.slug);
                        if (r.error != null) { showThemed(themedDialog("Not deleted").setView(dialogText(r.error)).setPositiveButton("OK", null)); return; }
                        if (BuildConfig.TEST_HOOKS) Log.i("GSAI-TEST", "model deleted " + e.slug + " freed=" + r.freed + " now=" + prefs.getString("model", ""));
                        for (EditText sf : selectorFields) if (e.slug.equals(sf.getText().toString().trim()))   // every selector that showed it, not just this one
                            sf.setText(sf.getTag() instanceof String ? (String) sf.getTag() : prefs.getString("model", Models.visible(this).get(0).slug));
                        toast("Deleted" + (r.freed > 0 ? " (" + String.format(Locale.US, "%,d MB", r.freed / 1048576) + " freed)" : ""));
                        refreshSettingsSummaries();
                        if (afterDone != null) afterDone.run();
                    })
                    .setNegativeButton("Cancel", null));
        }));
    }

    /** Download confirmation for an added on-device model: shows the size first, then uses the same resumable, verified downloader. */
    private void confirmModelDownload(final LocalLlm.Spec sp, final boolean select) {
        if (LocalLlm.unsupportedReason() != null) { showThemed(themedDialog("On-device model").setView(dialogText(LocalLlm.unsupportedReason())).setPositiveButton("OK", null)); return; }
        final TextView t = dialogText("Checking the file size on Hugging Face\u2026");
        final AlertDialog dlg = showThemed(themedDialog("Download " + sp.label + "?").setView(t)
                .setPositiveButton("Download", (d, w) -> startModelDownload(sp, select))
                .setNegativeButton("Not now", null));
        new Thread(() -> {
            long size = sp.size;
            if (size <= 0) {
                NetPolicy.modelDownload = true;   // the allowlist opens huggingface.co only for this check
                try { size = LocalLlm.probeSize(sp.url); } finally { NetPolicy.modelDownload = false; }
                if (size > 0) { sp.size = size; Models.saveSize(this, sp.slug, size); }
            }
            final long fs = size;
            runOnUiThread(() -> t.setText("\u2022 Size: " + (fs > 0 ? sp.sizeText() + " (one time)" : "unknown (Hugging Face didn't say; shown when the download starts)")
                    + ", from Hugging Face (huggingface.co).\n\u2022 " + (sp.sha256 != null ? "Checked against the sha256 you entered after download." : "No sha256 given: only the GGUF format and size are checked.")
                    + "\n\u2022 Runs on this phone, free, offline, no daily limit. Wi-Fi recommended."));
        }).start();
    }

    private void startModelDownload(final LocalLlm.Spec spec, final boolean select) {
        if (NetPolicy.modelDownload) { toast("The download is already running"); return; }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), 0);
        final TextView label = dialogText("Starting…");
        box.addView(label);
        final android.widget.ProgressBar bar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(1000);
        bar.setProgressTintList(ColorStateList.valueOf(c(GOLD)));
        box.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24)));
        box.addView(dialogTextSmall("Keep the app open. If it stops, tap Download again and it resumes where it left off."));
        final boolean[] cancel = {false};
        final AlertDialog dlg = showThemed(themedDialog("Downloading the on-device model").setView(box)
                .setNegativeButton("Cancel", (d, w) -> cancel[0] = true));
        if (dlg != null) dlg.setCancelable(false);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        NetPolicy.modelDownload = true;
        new Thread(() -> {
            String err = null;
            try {
                LocalLlm.download(this, spec, new LocalLlm.Progress() {
                    @Override public void onProgress(long done, long total) {
                        runOnUiThread(() -> {
                            if (total <= 0) { bar.setIndeterminate(true); label.setText(String.format(Locale.US, "%.0f MB downloaded", done / 1048576.0)); return; }
                            bar.setIndeterminate(false);
                            bar.setProgress((int) (done * 1000 / Math.max(1, total)));
                            label.setText(String.format(Locale.US, "%.0f of %.0f MB (%d%%)", done / 1048576.0, total / 1048576.0, done * 100 / Math.max(1, total)));
                        });
                    }
                    @Override public boolean cancelled() { return cancel[0]; }
                });
            } catch (InterruptedException ie) { err = "cancelled"; }
            catch (Exception e) { err = e instanceof Net.HttpError ? friendly(e) : errText(e); }
            finally { NetPolicy.modelDownload = false; }
            final String fe = err;
            runOnUiThread(() -> {
                if (!talkActive && !dialogueActive) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                if (dlg != null && dlg.isShowing()) try { dlg.dismiss(); } catch (Exception ignored) {}
                if (fe == null) {
                    if (select) prefs.edit().putString("model", spec.slug).apply();   // only when started for Chat; never touches Video / Pictures
                    showThemed(themedDialog("Ready").setView(dialogText(select ? "The on-device model is downloaded and selected. Ask anything; the first answer takes a few extra seconds while it loads."
                            : "The on-device model is downloaded. To use it, pick it under Settings \u203a Chat model."))
                            .setPositiveButton("OK", null));
                } else if (!"cancelled".equals(fe)) {
                    showThemed(themedDialog("Download stopped").setView(dialogText(fe + "\n\nTap Download again to resume."))
                            .setPositiveButton("Try again", (d, w) -> startModelDownload(spec, select)).setNegativeButton("Close", null));
                } else toast("Download paused; it resumes next time");
            });
        }).start();
    }

    private void refreshPrivatePill() {
        if (privatePill == null) return;
        boolean on = NetPolicy.privateMode();
        privatePill.setVisibility(on ? View.VISIBLE : View.GONE);
        if (usagePill != null) usagePill.setVisibility(on ? View.GONE : View.VISIBLE);
    }

    private void showPrivacy() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), 0);
        final CheckBox priv = checkbox(Features.PRIVATE_MODE ? box : new LinearLayout(this), "\uD83D\uDD12 Private mode: on-device model only, no network at all (except the one-time model download), offline speech recognition, and the Studio Cloud Voice is paused", prefs.getBoolean("privateMode", false));
        final CheckBox deny = checkbox(box, "OpenRouter: only use providers that don't store or train on my prompts (data_collection: deny)", prefs.getBoolean("denyDataCollection", true));
        final CheckBox web = checkbox(box, "Allow pictures from the web (image links in replies, Wikimedia Commons). Off = blocked", prefs.getBoolean("allowWebImages", true));   // v1.0.11: on by default (https only, safe search on)
        box.addView(dialogTextSmall("Honest note: with a cloud model, what you type or say is sent to OpenRouter and the model's provider to get an answer. "
                + (Features.PRIVATE_MODE ? "Only the on-device model (or Private mode) keeps everything on the phone. speech recognition "
                + "sends audio to your speech service. Spoken replies use the Studio Cloud Voice through the Source Cloud AI Bridge. "
                : Features.LOCAL ? "Only the on-device model keeps your chat on the phone (Settings \u203A Choose model). "
                + "Speech recognition sends audio to your speech service. Spoken replies use the Studio Cloud Voice through the Source Cloud AI Bridge. "
                : "Speech recognition sends audio to your speech service. Spoken replies use the Studio Cloud Voice through the Source Cloud AI Bridge. "
                + "A fully on-device, offline mode is coming in the next update. ")
                + "The app has no analytics, ads or crash reporting."));
        section(box, "Allowed right now");
        StringBuilder sb = new StringBuilder();
        for (String h : NetPolicy.allowedNow()) sb.append("\u2022 ").append(h).append('\n');
        box.addView(dialogTextSmall(sb.length() == 0 ? "Nothing (Private mode)." : sb.toString().trim()));
        section(box, "Recently blocked");
        List<String> bl = NetPolicy.recentBlocks();
        StringBuilder bs = new StringBuilder();
        for (String b : bl) bs.append(b).append('\n');
        box.addView(dialogTextSmall(bl.isEmpty() ? "Nothing blocked since the app started." : bs.toString().trim()));
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        showPage(page("Privacy").setView(sv)
                .setPositiveButton("Save", (d, w) -> {
                    boolean turningOn = priv.isChecked() && !prefs.getBoolean("privateMode", false);
                    prefs.edit().putBoolean("privateMode", priv.isChecked()).putBoolean("denyDataCollection", deny.isChecked())
                            .putBoolean("allowWebImages", web.isChecked()).apply();
                    refreshPrivatePill();
                    if (turningOn && Models.firstLocal(this, true) == null) showThemed(themedDialog("Private mode").setView(dialogText("Private mode answers only with an on-device model, and none is downloaded yet. Add one in Settings \u203a Add a model (paste a Hugging Face .gguf link).")).setPositiveButton("OK", null));
                    else toast(priv.isChecked() ? "Private mode on" : "Saved");
                })
                .setNegativeButton("Cancel", null));
    }

    private CheckBox checkbox(LinearLayout box, String text, boolean checked) {
        CheckBox cb = new CheckBox(this);
        cb.setText(text);
        cb.setTextColor(th.dialogText);
        cb.setButtonTintList(ColorStateList.valueOf(c(GOLD)));
        cb.setChecked(checked);
        box.addView(cb);
        return cb;
    }

    private void showOverflow(View anchor) {
        PopupMenu pm = new PopupMenu(this, anchor);
        String[] items = {"New chat", "All chats", "Export this chat", "Usage", "Voices", "Settings", "About", "Lock now", "Open Dialogue in a new chat", "Memory", "Privacy", "Share all pictures & videos in this chat", "Picture library", "Brain", "Manual",
                "Live voice transcript", "Bots (SourceBots)", "Choose model", memoryOn() ? "Memory: on (tap to turn off)" : "Memory: off (tap to turn on)", dockRail() || !LuxeTokens.twoPane(getResources().getConfiguration().screenWidthDp) ? "Rail: docked" : "Rail: full screen", "Deletion audit log", "Long-term memory", "Hand off to SEVZ", "Hand off to SourceBots", "Hand off to Source Hub", "Send to Source Music"};
        for (int i = 0; i < items.length; i++) pm.getMenu().add(0, i, i, items[i]);
        pm.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 0: newChat(); break;
                case 1: showHistory(); break;
                case 2: exportChat(); break;
                case 3: showUsage(); break;
                case 4: showVoicePicker(); break;
                case 5: showSettings(); break;
                case 6: showAbout(); break;
                case 8: dialogueInNewChat = true; openDialogue(); break;
                case 9: showMemory(); break;
                case 10: showPrivacy(); break;
                case 11: shareAllMedia(); break;
                case 12: showPictureLibrary(); break;
                case 13: showBrainPage(); break;
                case 14: showManual(); break;
                case 15: openTranscript(); break;
                case 16: openBots(null); break;
                case 17: showModelPicker(modelChip != null ? modelChip : anchor); break;
                case 18: prefs.edit().putBoolean("memoryOn", !memoryOn()).apply(); actionPopup(memoryOn() ? "Memory on" : "Memory off — nothing remembered is sent"); break;
                case 20: showDeletionAudit(); break;
                case 21: showLongTermMemory(); break;
                case 22: handOff(EcosystemPins.SEVZ); break;
                case 23: handOff(EcosystemPins.SOURCEBOTS); break;
                case 24: handOff(EcosystemPins.SOURCEHUB); break;
                case 25: sendToSourceMusic(musicRequestText()); break;
                case 19: prefs.edit().putBoolean("railDocked", !prefs.getBoolean("railDocked", true)).apply(); applySidebar(); break;
                default: stopTalk(); showLock(); break;
            }
            return true;
        });
        pm.show();
    }

    // =====================================================================================
    // Export, backup/restore, about
    // =====================================================================================

    private void exportChat() {
        if (chat.messages.isEmpty()) { toast("Nothing to export yet"); return; }
        showThemed(themedDialog("Export this chat").setItems(new String[]{"Plain text (.txt)", "Markdown (.md)"}, (d, w) -> {
            boolean md = w == 1;
            StringBuilder sb = new StringBuilder();
            SimpleDateFormat f = new SimpleDateFormat("MMM d, yyyy h:mm a", Locale.US);
            sb.append(md ? "# " : "").append(chat.title).append("\n").append("Great Source AI · exported ").append(f.format(new Date())).append("\n\n");
            for (ChatStore.Message m : chat.messages) {
                switch (m.role) {
                    case "user": sb.append(md ? "**You:** " : "You: ").append(m.text).append(m.attach != null ? " [photo attached]" : "").append("\n\n"); break;
                    case "assistant": sb.append(md ? "**Great Source" + (m.model != null ? " (" + m.model + ")" : "") + ":**\n\n" + m.text : "Great Source: " + Reply.plain(m.text)).append("\n\n"); break;
                    case "image": sb.append("[image generated] prompt: ").append(m.text).append("\n\n"); break;
                    case "video": sb.append("[video generated] prompt: ").append(m.text).append("\n\n"); break;
                    default: break;
                }
            }
            String safe = chat.title.replaceAll("[^A-Za-z0-9 _-]", "").trim().replace(' ', '-');
            if (safe.isEmpty()) safe = "chat";
            if (safe.length() > 40) safe = safe.substring(0, 40);
            String name = "GreatSourceAI-" + safe + "-" + stamp() + (md ? ".md" : ".txt");
            try {
                writeDownloadUri(name, md ? "text/markdown" : "text/plain", sb.toString().getBytes("UTF-8"));
                toast("Saved " + name + " to " + downloadsLabel());
            } catch (Exception e) { addSystem("Export error: " + errText(e), null); }
        }));
    }

    private static final String[] SECRET_PREFS = {"apiKey", "oneAiKey", "imageApiKey", "elevenKey", "gcloudKey", "cfApiToken", "cfAccountId"};
    private static boolean isSecretPrefName(String k) {
        if (k == null) return false;
        if (k.equals(RetiredVendor.leftoverKeyPref())) return true;
        for (String s : SECRET_PREFS) if (s.equals(k)) return true;
        return false;
    }

    private void startBackup() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/zip");
        i.putExtra(Intent.EXTRA_TITLE, "GreatSourceAI-backup-" + stamp() + ".zip");
        startForResult(i, REQ_BACKUP);
    }

    private void startRestore() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        startForResult(i, REQ_RESTORE);
    }

    private void writeBackup(final Uri uri) {
        saveDraft();
        new Thread(() -> {
            String err = null; int chats = 0;
            try (OutputStream os = getContentResolver().openOutputStream(uri);
                 java.util.zip.ZipOutputStream zo = new java.util.zip.ZipOutputStream(os)) {
                JSONObject s = new JSONObject();
                for (Map.Entry<String, ?> e : prefs.getAll().entrySet()) {
                    if (isSecretPrefName(e.getKey())) continue; // keys are never put in backups
                    Object v = e.getValue();
                    s.put(e.getKey(), new JSONObject().put("t", v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Float ? "f" : v instanceof Long ? "l" : "s").put("v", String.valueOf(v)));
                }
                zo.putNextEntry(new java.util.zip.ZipEntry("settings.json"));
                zo.write(s.toString(2).getBytes("UTF-8"));
                zo.closeEntry();
                File[] cs = new File(getFilesDir(), "chats").listFiles();
                if (cs != null) for (File f : cs) {
                    if (!f.getName().endsWith(".json")) continue;
                    zo.putNextEntry(new java.util.zip.ZipEntry("chats/" + f.getName()));
                    zo.write(ChatStore.read(f));
                    zo.closeEntry();
                    chats++;
                }
                File[] ms = store.mediaDir().listFiles();
                if (ms != null) for (File f : ms) {
                    zo.putNextEntry(new java.util.zip.ZipEntry("media/" + f.getName()));
                    zo.write(ChatStore.read(f));
                    zo.closeEntry();
                }
            } catch (Exception e) { err = errText(e); }
            final String fe = err; final int n = chats;
            runOnUiThread(() -> toast(fe == null ? "Backed up " + n + " chats + settings (API keys are not included)" : "Backup failed: " + fe));
        }).start();
    }

    private void confirmRestore(final Uri uri) {
        if (guardBusy()) return;
        showThemed(themedDialog("Restore this backup?")
                .setView(dialogText("Chats in the backup are added (same chats are replaced) and settings are restored. Your API keys stay as they are."))
                .setPositiveButton("Restore", (d, w) -> readBackup(uri))
                .setNegativeButton("Cancel", null));
    }

    private void readBackup(final Uri uri) {
        new Thread(() -> {
            String err = null; int chats = 0;
            try (InputStream is = getContentResolver().openInputStream(uri);
                 java.util.zip.ZipInputStream zi = new java.util.zip.ZipInputStream(is)) {
                java.util.zip.ZipEntry e;
                boolean sawSettings = false;
                while ((e = zi.getNextEntry()) != null) {
                    String n = e.getName();
                    if (e.isDirectory() || n.contains("..") || n.contains("\\")) continue;
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[32768]; int r;
                    while ((r = zi.read(buf)) > 0) bo.write(buf, 0, r);
                    byte[] data = bo.toByteArray();
                    String base = n.substring(n.lastIndexOf('/') + 1);
                    if (base.isEmpty()) continue;
                    if (n.equals("settings.json")) {
                        sawSettings = true;
                        JSONObject s = new JSONObject(new String(data, "UTF-8"));
                        SharedPreferences.Editor ed = prefs.edit();
                        Iterator<String> it = s.keys();
                        while (it.hasNext()) {
                            String k = it.next();
                            if (isSecretPrefName(k)) continue;
                            JSONObject o = s.getJSONObject(k);
                            String t = o.optString("t"), v = o.optString("v");
                            switch (t) {
                                case "b": ed.putBoolean(k, Boolean.parseBoolean(v)); break;
                                case "i": ed.putInt(k, Integer.parseInt(v)); break;
                                case "f": ed.putFloat(k, Float.parseFloat(v)); break;
                                case "l": ed.putLong(k, Long.parseLong(v)); break;
                                default: ed.putString(k, v);
                            }
                        }
                        ed.apply();
                    } else if (n.startsWith("chats/") && base.endsWith(".json")) {
                        new JSONObject(new String(data, "UTF-8")); // validate
                        ChatStore.write(new File(new File(getFilesDir(), "chats"), base), data);
                        chats++;
                    } else if (n.startsWith("media/")) {
                        ChatStore.write(store.mediaFile(base), data);
                    }
                }
                if (!sawSettings && chats == 0) throw new Exception("this file is not a Great Source AI backup");
            } catch (Exception e) { err = errText(e); }
            final String fe = err; final int n = chats;
            runOnUiThread(() -> {
                if (fe != null) { toast("Restore failed: " + fe); return; }
                toast("Restored " + n + " chats");
                skipLockOnRecreate = true;
                chat = null;
                recreate();
            });
        }).start();
    }

    /** v1.0.9: Brain page. The three brain modes with what each does; one tap picks it (same switches as the pill). */
    private void showBrainPage() {
        final LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(4), dp(16), dp(8));
        final Page[] holder = new Page[1];
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            box.removeAllViews();
            box.addView(dialogTextSmall("Which brain answers your chats. Only free models are used online. You can also tap the brain pill on the chat screen to switch."));
            String cur = currentBrainMode();
            for (final String mode : new String[]{SevBrain.MODE_AUTO, SevBrain.MODE_ONLINE, SevBrain.MODE_SEV}) {
                boolean on = mode.equals(cur);
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(14), dp(12), dp(14), dp(12));
                row.setBackground(on ? goldFill() : rounded(Color.TRANSPARENT, th.fieldStroke, 12));
                TextView t = new TextView(this);
                t.setText((on ? "\u2713 " : "") + SevBrain.pillLabel(mode));
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setTextSize(16);
                t.setTextColor(on ? Color.BLACK : th.dialogText);
                row.addView(t);
                TextView d = new TextView(this);
                d.setText(SevBrain.pillExplain(mode));
                d.setTextSize(13);
                d.setTextColor(on ? Color.BLACK : th.dialogText);
                row.addView(d);
                row.setClickable(true);
                row.setContentDescription(SevBrain.pillExplain(mode) + (on ? " Selected." : ""));
                row.setOnClickListener(v -> {
                    haptic(v);
                    if (busy) { toast("Switch after the current reply finishes"); return; }
                    boolean[] sw = SevBrain.switchesFor(mode, prefs.getBoolean(SevBrain.PREF_FALLBACK, SevBrain.DEFAULT_FALLBACK));
                    prefs.edit().putBoolean(SevBrain.PREF_ALWAYS, sw[0]).putBoolean(SevBrain.PREF_FALLBACK, sw[1]).apply();
                    refreshBrainPill();
                    fill[0].run();
                });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(8);
                box.addView(row, lp);
            }
            box.addView(dialogTextSmall("Sev's brain runs on this tablet (in Termux: sh ~/sev/sev-start). Chat model now: " + prefs.getString("model", DEFAULT_MODEL)));
            smallButton(box, "Change the chat model in Settings\u2026", v -> { if (holder[0] != null) holder[0].dismiss(); showSettings(); });
        };
        fill[0].run();
        holder[0] = showPage(page("Brain").setView(box).setPositiveButton("Done", null));
    }

    /** v1.0.9: the manual for this version, as its own page (assets/gsai_manual.txt). */
    private void showManual() {
        String text;
        StringBuilder sb = new StringBuilder();
        try (java.io.BufferedReader br = new java.io.BufferedReader(new java.io.InputStreamReader(getAssets().open("gsai_manual.txt"), "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            text = sb.toString().trim();
        } catch (Exception e) { text = "The manual couldn't be opened."; }
        TextView tv = dialogText(text);
        tv.setTextIsSelectable(true);
        showPage(page("Manual").setView(tv).setPositiveButton("Close", null));
    }

    private void showAbout() {
        String text = "Great Source AI " + BuildConfig.VERSION_NAME + " (build " + BuildConfig.VERSION_CODE + ")\n\n" + ReleaseInfo.NEW_IN + "\n\n" + tabletLine() + "\n\n"
                + "New in 1.0.9: Settings, Brain, Manual, About, All chats, Memory, Usage, Voice, Privacy and the picture and video libraries are now their own pages that slide in (Back closes them). Say or type \u201Csend that to my bot Robert\u201D to send the last reply to that SourceBots bot (needs SourceBots with send-by-name; older versions open their bot picker).\n\n"
                + "v1.0.6: paid cloud video was removed on 5 Dec 2026 at Kate's request. The only clips are free, made on this tablet from pictures (slow zoom and pan, 1-second crossfades, 8 s, 1024×1024, no sound). Pictures stay native 1024×1024 FLUX.1 schnell, no upscaling.\n\n"
                + "A private chat app for OpenAI-compatible services (OpenRouter by default). Chats stay on this phone; "
                + "the app is locked with your password and hidden from screenshots.\n\n"
                + "Fonts: Italianno and Cormorant SC, SIL Open Font License 1.1.\n"
                + "Free photos: Wikimedia Commons (licence and author shown with each photo).\n"
                + "Motifs: sacred geometry and Akkadian-inspired art (eight-pointed star, rosettes, ziggurats, wedge frieze, winged sun) — decorative, not real script.\n\n"
                + "Free models allow 50 requests a day; the limit resets at 00:00 UTC (" + Usage.resetLocal() + " your time).";
        showPage(page("About").setView(dialogText(text)).setPositiveButton("Close", null));
    }

    // =====================================================================================
    // Activity results
    // =====================================================================================

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        keepUnlockedOnce = false;
        if (resultCode != RESULT_OK) return;
        if (requestCode == REQ_FILES) { onFilesPicked(data); return; }
        switch (requestCode) {
            case REQ_VOICE: {
                ArrayList<String> r = data == null ? null : data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (r != null && !r.isEmpty()) {
                    String cur = input.getText().toString();
                    input.setText(cur.isEmpty() ? r.get(0) : cur + " " + r.get(0));
                    input.setSelection(input.getText().length());
                }
                break;
            }
            case REQ_GALLERY:
                if (data != null && data.getData() != null) importImage(data.getData());
                break;
            case REQ_CAMERA: {
                Object o = data == null || data.getExtras() == null ? null : data.getExtras().get("data");
                if (o instanceof Bitmap) {
                    try { setAttachment(saveScaled((Bitmap) o)); } catch (Exception e) { toast("Couldn't attach photo"); }
                } else toast("No photo returned by the camera app");
                break;
            }
            case REQ_BACKUP:
                if (data != null && data.getData() != null) writeBackup(data.getData());
                break;
            case REQ_RESTORE:
                if (data != null && data.getData() != null) confirmRestore(data.getData());
                break;
            case REQ_INSTALL:
                if (data != null && data.getData() != null) installFromUri(data.getData());
                break;
            default: break;
        }
    }

    // =====================================================================================
    // v1.0.0 MUI control, service, intents
    // =====================================================================================

    private boolean muiOn() { return prefs.getBoolean("muiControl", true); }

    private void startMuiService() {
        try {
            Intent i = new Intent(this, MuiService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        } catch (Exception ignored) {}
    }

    private void stopMuiService() {
        try { stopService(new Intent(this, MuiService.class)); } catch (Exception ignored) {}
    }

    private void runMuiActions(final java.util.List<AiControl.Action> acts, final ChatStore.Chat owner) {
        runMuiStep(acts, 0, new StringBuilder(), owner);
    }

    private void runMuiStep(final java.util.List<AiControl.Action> acts, final int i, final StringBuilder results, final ChatStore.Chat owner) {
        if (agentCancelled) { agentSteps = 0; agentCancelled = false; return; }
        if (i < acts.size()) {
            String nm = acts.get(i).name;
            boolean lockAct = "lock_now".equals(nm) || "unlock_now".equals(nm) || "set_lock_code".equals(nm) || "set_lock_timeout".equals(nm);
            if (locked && !lockAct) { agentSteps = 0; return; }
        }
        if (i >= acts.size()) {
            if (results.length() > 0 && !agentCancelled && agentSteps < 8 && chat == owner && muiOn()) {
                agentSteps++;
                requestReply(null, "ACTION RESULTS (from the app, not the user):\n" + results + "\nTell Kate honestly what was done or cancelled. You may issue more [[ACTION:]] tags if needed, or stop.");
            } else agentSteps = 0;
            return;
        }
        final AiControl.Action a = acts.get(i);
        final Runnable go = () -> {
            final boolean net = "web_search".equals(a.name) || "read_page".equals(a.name) || "find_photos".equals(a.name);
            if (net) {
                new Thread(() -> {
                    String r;
                    try { r = execMuiAction(a); } catch (Exception ex) { r = "Failed: " + errText(ex); }
                    final String rr = r;
                    ui.post(() -> {
                        results.append("- ").append(a.name).append(": ").append(rr).append('\n');
                        runMuiStep(acts, i + 1, results, owner);
                    });
                }, "mui-web").start();
            } else {
                String r;
                try { r = execMuiAction(a); } catch (Exception ex) { r = "Failed: " + errText(ex); }
                results.append("- ").append(a.name).append(": ").append(r).append('\n');
                runMuiStep(acts, i + 1, results, owner);
            }
        };
        boolean secretField = ("type_text".equals(a.name) && MuiAccessibilityService.focusedIsSecret())
                || ("tap_text".equals(a.name) && MuiAccessibilityService.targetIsSecret(a.get("value") != null ? a.get("value") : a.get("text")));
        if (a.confirm || secretField) {
            String body = a.body == null || a.body.isEmpty() ? ("MUI wants to " + a.name.replace('_', ' ') + ".") : a.body;
            if (secretField) body = "MUI wants to type or tap in a password, PIN, or card field. Confirm only if you asked for this.\n\n" + body;
            String title = a.title == null || a.title.isEmpty() ? "Do this?" : a.title;
            if (secretField) title = "Type or tap a password, PIN, or card field?";
            final String positive = AiControl.isKeyReadAction(a.name) ? "Reveal" : "Do this";
            showThemed(themedDialog(title)
                    .setView(dialogText(body))
                    .setPositiveButton(positive, (d, w) -> go.run())
                    .setNegativeButton("Cancel", (d, w) -> {
                        results.append("- ").append(a.name).append(": cancelled by Kate\n");
                        runMuiStep(acts, i + 1, results, owner);
                    }));
        } else go.run();
    }

    private String execMuiAction(AiControl.Action a) {
        try {
            String v = a.get("value"); if (v == null) v = a.get("on"); if (v == null) v = a.get("text"); if (v == null) v = a.get("q"); if (v == null) v = a.get("url"); if (v == null) v = a.get("name");
            switch (a.name) {
                case "set_private_mode": prefs.edit().putBoolean("privateMode", on(a)).apply(); refreshPrivatePill(); return "Private mode " + (on(a) ? "on" : "off");
                case "set_barge_in": prefs.edit().putBoolean("bargeIn", on(a)).apply(); return "Barge-in " + (on(a) ? "on" : "off");
                case "set_followups": prefs.edit().putBoolean("followups", on(a)).apply(); return "Follow-ups " + (on(a) ? "on" : "off");
                case "set_twinkle":
                case "set_bg_anim": prefs.edit().putBoolean("bgAnim", on(a)).apply(); if (sky != null) sky.setAllowMotion(on(a)); return "Moving background " + (on(a) ? "on" : "off");
                case "set_auto_read": prefs.edit().putBoolean("autoRead", on(a)).apply(); return "Auto-read " + (on(a) ? "on" : "off");
                case "set_mic_mode": prefs.edit().putString("micMode", (v != null && v.toLowerCase(Locale.US).contains("tap")) ? "tap" : "continuous").apply(); return "Mic mode saved";
                case "set_pause":
                    try { prefs.edit().putFloat("pauseSec", Math.max(1.5f, Math.min(6f, Float.parseFloat(v)))).apply(); } catch (Exception e) { return "Need a pause in seconds (1.5–6)"; }
                    return "Pause set";
                case "set_mute_beep": prefs.edit().putBoolean("muteBeep", on(a)).apply(); return "Mic beep " + (on(a) ? "hidden" : "on");
                case "set_local_think": prefs.edit().putBoolean("localThink", on(a)).apply(); return "On-device think " + (on(a) ? "on" : "off");
                case "set_web_images": prefs.edit().putBoolean("allowWebImages", on(a)).apply(); return "Web pictures " + (on(a) ? "on" : "off");
                case "set_web_tools": prefs.edit().putBoolean("webTools", on(a)).apply(); return "Web tools " + (on(a) ? "on" : "off");
                case "set_deny_data": prefs.edit().putBoolean("denyDataCollection", on(a)).apply(); return "Data-collection deny " + (on(a) ? "on" : "off");
                case "set_theme":
                    boolean night = v == null || !v.toLowerCase(Locale.US).contains("light");
                    if (night != th.night) toggleTheme();
                    return night ? "Dark mode" : "Light mode";
                case "set_text_size":
                    int idx = 1;
                    for (int i = 0; i < TEXT_SCALE_NAMES.length; i++) if (TEXT_SCALE_NAMES[i].equalsIgnoreCase(v) || String.valueOf(TEXT_SCALES[i]).equals(v)) idx = i;
                    prefs.edit().putFloat("textScale", TEXT_SCALES[idx]).apply();
                    return "Text size " + TEXT_SCALE_NAMES[idx] + " (applies after you leave Settings or reopen the app)";
                case "set_accent":
                    if (chat == null) return "No chat";
                    chat.accent = Accent.get(v).id; store.save(chat); renderTabs(); renderAll();
                    return "Accent set to " + Accent.get(v).label;
                case "list_models": {
                    StringBuilder sb = new StringBuilder();
                    for (Models.Entry e : Models.visible(this)) sb.append("- ").append(e.label).append('\n');
                    return sb.toString();
                }
                case "switch_model":
                    if (v == null || v.isEmpty()) return "No model given";
                    prefs.edit().putString("model", v).apply();
                    return "Chat model set to " + v;
                case "add_cloud_model": {
                    String err = Models.addCloud(this, v); return err == null ? "Added " + v : err;
                }
                case "add_local_model":
                    try { Models.addLocal(this, v, a.get("sha256")); return "Added on-device model. Kate still has to confirm the download."; }
                    catch (Exception ex) { return errText(ex); }
                case "remove_model": {
                    Models.Removal r = Models.remove(this, v); return r.error != null ? r.error : "Removed " + v;
                }
                case "list_memory": {
                    java.util.List<String> items = Memory.all(this);
                    if (items.isEmpty()) return "Memory is empty";
                    StringBuilder sb = new StringBuilder();
                    for (int i = 0; i < items.size(); i++) sb.append(i + 1).append(". ").append(items.get(i)).append('\n');
                    return sb.toString();
                }
                case "add_memory": return rememberFact(v) ? "Remembered: " + v : "Already remembered or empty";
                case "remove_memory":
                    try { int mi = Integer.parseInt(v) - 1; java.util.List<String> ml = Memory.all(this); String mt = mi >= 0 && mi < ml.size() ? ml.get(mi) : v; Memory.remove(this, mi); auditDeletion("memory", mt, "assistant", true); return "Removed memory " + v; }
                    catch (Exception ex) { return "Give the memory number from the list"; }
                case "clear_memory":
                    while (!Memory.all(this).isEmpty()) { auditDeletion("memory", Memory.all(this).get(0), "assistant", true); Memory.remove(this, 0); }
                    return "All memory cleared";
                case "new_chat": newChat(); return "Opened a new chat";
                case "open_chat":
                case "search_chats": {
                    String q = v == null ? "" : v.toLowerCase(Locale.US);
                    for (ChatStore.Chat c : store.all()) if (c.haystack().contains(q) || (c.title != null && c.title.toLowerCase(Locale.US).contains(q))) {
                        if (!openTabs.contains(c.id)) openTabs.add(c.id);
                        showChat(c);
                        return "Opened “" + c.title + "”";
                    }
                    return "No chat matched";
                }
                case "rename_chat":
                    if (chat == null || v == null || v.trim().isEmpty()) return "No title";
                    chat.title = v.trim(); chat.customTitle = true; store.save(chat); renderTabs(); return "Renamed to " + chat.title;
                case "pin_chat":
                    if (chat == null) return "No chat";
                    chat.pinned = v == null || on(a) || !"unpin".equalsIgnoreCase(v);
                    store.save(chat); renderTabs(); return chat.pinned ? "Pinned" : "Unpinned";
                case "close_tab":
                    if (chat != null) closeTab(chat);
                    return "Closed the tab";
                case "delete_chat":
                    if (chat != null) { ChatStore.Chat c = chat; store.delete(c); auditDeletion("chat", c.title, "assistant", true); turnQueue.forget(c.id); c.messages.clear(); closeTab(c); return "Chat deleted"; }
                    return "No chat";
                case "export_chat": exportChat(); return "Opened the export picker";
                case "backup": startBackup(); return "Opened the backup picker";
                case "restore": startRestore(); return "Opened the restore picker";
                case "save_media":
                case "save_all_media": shareAllOrSave(false); return "Saving pictures and videos from this chat";
                case "share_media":
                case "share_all_media": shareAllMedia(); return "Opened the share sheet";
                case "share_text":
                    shareText(v != null ? v : (chat != null && !chat.messages.isEmpty() ? Reply.plain(chat.messages.get(chat.messages.size()-1).text) : ""));
                    return "Opened the share sheet for text";
                case "offer_image":
                    if (v != null) confirmImage(v, () -> {});
                    onImage();
                    return "Opened the picture prompt (price confirm still required)";
                case "offer_video": onClipButton(); return "Opened the free animated-clip prompt";
                case "start_talk": startTalk(); return "Talk mode started";
                case "stop_talk": stopTalk(); return "Talk mode stopped";
                case "open_dialogue": openDialogue(); return "Open Dialogue started";
                case "close_dialogue": endDialogue(true); return "Open Dialogue closed";
                case "stop_speaking": stopSpeaking(); return "Stopped speaking";
                case "read_aloud":
                    if (chat != null && !chat.messages.isEmpty()) speak(Reply.plain(chat.messages.get(chat.messages.size()-1).text), null);
                    return "Reading the last reply";
                case "read_system_prompt": return prefs.getString("system", DEFAULT_SYSTEM);
                case "set_system_prompt": prefs.edit().putString("system", v == null ? "" : v).apply(); return "System prompt updated";
                case "open_settings": showSettings(); return "Opened Settings";
                case "open_memory": showMemory(); return "Opened Memory";
                case "open_history": showHistory(); return "Opened All chats";
                case "open_usage": showUsage(); return "Opened Usage";
                case "open_about": showAbout(); return "Opened About";
                case "open_privacy": showPrivacy(); return "Opened Privacy";
                case "open_voice": showVoicePicker(); return "Opened Voice";
                case "lock_now": stopTalk(); showLock(); return "Locked the app";
                case "unlock_now":
                    if (!muiSecretsOn()) return "Kate turned off “Let MUI manage keys & passwords.”";
                    applyUnlock();
                    return "Unlocked the app";
                case "set_lock_code": {
                    if (!muiSecretsOn()) return "Kate turned off “Let MUI manage keys & passwords.”";
                    if (v == null || v.isEmpty()) return "No new lock code given";
                    String hash = sha256(v);
                    if (hash.isEmpty()) return "Couldn't store the new lock code";
                    prefs.edit().putString("lockHash", hash).apply();
                    return "Lock code updated. The previous code no longer works.";
                }
                case "list_keys":
                    if (!muiSecretsOn()) return "Kate turned off “Let MUI manage keys & passwords.”";
                    return listKeysForMui();
                case "get_key":
                    if (!muiSecretsOn()) return "Kate turned off “Let MUI manage keys & passwords.”";
                    return getKeyForMui(a.get("name") != null ? a.get("name") : v);
                case "set_key": {
                    if (!muiSecretsOn()) return "Kate turned off “Let MUI manage keys & passwords.”";
                    String kn = resolveKeyPref(a.get("name"));
                    String kv = a.get("value"); if (kv == null) kv = a.get("key"); if (kv == null) kv = a.get("text");
                    if (kn == null) return "Unknown key name";
                    if (kv == null) return "No key value given";
                    prefs.edit().putString(kn, kv).apply();
                    return "Set " + kn + " to " + AiControl.maskSecret(kv) + ". Do not recite the full value in the visible reply.";
                }
                case "get_base_url": {
                    if (!muiSecretsOn()) return "Kate turned off “Let MUI manage keys & passwords.”";
                    String un = resolveUrlPref(a.get("name") != null ? a.get("name") : v);
                    if (un == null) return "Unknown base URL name";
                    String def = "baseUrl".equals(un) ? DEFAULT_BASE_URL : "";
                    return un + "=" + prefs.getString(un, def);
                }
                case "set_base_url": {
                    if (!muiSecretsOn()) return "Kate turned off “Let MUI manage keys & passwords.”";
                    String un = resolveUrlPref(a.get("name"));
                    String uv = a.get("value"); if (uv == null) uv = a.get("url"); if (uv == null) uv = v;
                    if (un == null) return "Unknown base URL name";
                    if (uv == null || uv.trim().isEmpty()) return "No URL given";
                    prefs.edit().putString(un, uv.trim()).apply();
                    return "Set " + un + " to " + uv.trim();
                }
                case "set_manage_secrets":
                    prefs.edit().putBoolean("muiManageSecrets", on(a)).apply();
                    return "Let MUI manage keys & passwords: " + (on(a) ? "on" : "off");
                case "set_lock_timeout": {
                    int sec = 0;
                    if (v != null) {
                        if (v.contains("30")) sec = 30; else if (v.contains("1 min")) sec = 60; else if (v.contains("5")) sec = 300; else if (v.contains("15")) sec = 900;
                        else try { sec = Integer.parseInt(v.replaceAll("[^0-9]", "")); } catch (Exception ignored) {}
                    }
                    prefs.edit().putInt("lockTimeout", sec).apply();
                    return "Lock timeout saved";
                }
                case "generate_picture":
                case "draw_picture": {
                    if (v == null || v.trim().isEmpty()) return "No picture prompt";
                    final String picPrompt = v.trim();
                    ui.post(() -> confirmFluxPicture(picPrompt, () -> startFluxPicture(picPrompt)));
                    return "Asked Kate to confirm drawing that picture (FLUX schnell, 1024×1024, no upscaling).";
                }
                case "open_library":
                    ui.post(this::showPictureLibrary);
                    return "Opened the picture library";
                case "web_search":
                    if (!NetPolicy.webTools()) return "Web tools are off, or Private mode is on";
                    ui.post(() -> { steps.add(ChatFlow.statusLabel("search", 0, null)); updateStatus(); });
                    try { return WebTools.search(v); } catch (Exception ex) { return "Search failed: " + errText(ex); }
                case "send_to_sev": return sendToSev(v);
                case "find_photos":
                case "image_search": {
                    if (v == null || v.trim().isEmpty()) return "No photo search words";
                    if (NetPolicy.privateMode()) return "Private mode is on";
                    if (!prefs.getBoolean("allowWebImages", true)) return "Web pictures are off in Privacy settings";
                    try {
                        List<ImageSearch.Hit> hits = ImageSearch.search(v.trim());
                        if (hits.isEmpty()) return "No photos found (safe search on)";
                        return "Photos found (show them by copying these markdown lines into your reply exactly):\n" + ImageSearch.markdown(v.trim(), hits);
                    } catch (Exception ex) { return "Photo search failed: " + errText(ex); }
                }
                case "read_page":
                    if (!NetPolicy.webTools()) return "Web tools are off, or Private mode is on";
                    ui.post(() -> { steps.add(ChatFlow.statusLabel("read", 1, "page")); updateStatus(); });
                    try { return WebTools.readPage(v); } catch (Exception ex) { return "Read failed: " + errText(ex); }
                case "open_app": return openNamedApp(v);
                case "draft_email": {
                    Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + (a.get("to") == null ? "" : a.get("to"))));
                    if (a.get("subject") != null) i.putExtra(Intent.EXTRA_SUBJECT, a.get("subject"));
                    if (v != null) i.putExtra(Intent.EXTRA_TEXT, v);
                    keepUnlockedOnce = true;
                    try { startActivity(Intent.createChooser(i, "Email")); return "Opened an email draft. Kate still taps Send."; }
                    catch (Exception ex) { keepUnlockedOnce = false; return "No email app"; }
                }
                case "draft_sms": {
                    String num = a.get("to") == null ? "" : a.get("to");
                    Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + num));
                    if (v != null) i.putExtra("sms_body", v);
                    keepUnlockedOnce = true;
                    try { startActivity(i); return "Opened a text draft. Kate still taps Send."; }
                    catch (Exception ex) { keepUnlockedOnce = false; return "No messages app, or this tablet has no number"; }
                }
                case "dial": {
                    Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + (v == null ? "" : v)));
                    keepUnlockedOnce = true;
                    try { startActivity(i); return "Opened the dialer. Kate still places the call."; }
                    catch (Exception ex) { keepUnlockedOnce = false; return "No phone app, or this tablet has no cellular"; }
                }
                case "share_to":
                    shareText(v == null ? "" : v);
                    return "Opened the share sheet";
                case "install_apk":
                    Intent pick = new Intent(Intent.ACTION_GET_CONTENT);
                    pick.setType("application/vnd.android.package-archive");
                    startForResult(Intent.createChooser(pick, "Choose an APK to install"), REQ_INSTALL);
                    return "Pick the APK. The system Install screen will still appear; Kate has to tap Install.";
                case "read_screen": return MuiAccessibilityService.readScreen();
                case "tap_text": return MuiAccessibilityService.tapText(v);
                case "type_text":
                    if (MuiAccessibilityService.focusedIsSecret() && !muiSecretsOn())
                        return "Kate turned off “Let MUI manage keys & passwords,” so I won't type into a password, PIN, or card field.";
                    return MuiAccessibilityService.typeText(v);
                default: return "Unknown action: " + a.name;
            }
        } catch (Exception ex) { return "Failed: " + errText(ex); }
    }

    private boolean on(AiControl.Action a) { return !AiControl.isOff(a.args) && (AiControl.isOn(a.args) || a.get("value") == null); }

    private PictureCard.Host pictureHost() {
        return new PictureCard.Host() {
            @Override public void sharePicture(Uri uri, File original) {
                ArrayList<Uri> uris = new ArrayList<>();
                uris.add(uri);
                shareUris(uris, "image/*");
            }
            @Override public void onPictureDeleted(File original) {}
            @Override public float density() { return getResources().getDisplayMetrics().density; }
            @Override public void keepUnlocked() { keepUnlockedOnce = true; }
        };
    }

    private void deleteImageMessage(ChatStore.Message m) {
        if (chat == null || m == null) return;
        if (m.media != null) {
            File f = store.mediaFile(m.media);
            if (f != null && f.exists()) f.delete();
        }
        chat.messages.remove(m);
        store.save(chat);
        renderAll();
    }

    private void onFluxPicture() {
        if (busy) return;
        String prompt = input.getText().toString().trim();
        if (prompt.isEmpty()) { toast("Type a picture prompt first"); input.requestFocus(); return; }
        confirmFluxPicture(prompt, () -> startFluxPicture(prompt));
    }

    private void confirmFluxPicture(final String prompt, final Runnable go) {
        String no = MediaSafety.refusal(prompt);   // v1.0.11: adult + minor checks (always on)
        if (no != null) { addSystem(no, null); return; }
        if (ClipMaker.adult(prompt)) { addSystem(ClipMaker.ADULT_REFUSAL, null); return; }
        if (NetPolicy.privateMode()) { addSystem("Private mode is on, so picture creation is paused.", null); return; }
        String how = FluxPictures.hasCreds(this)
                ? "FLUX.1 schnell, native 1024×1024, no upscaling. Uses your Cloudflare Workers AI free tier (resets daily at 00:00 UTC); if that fails, the free no-key picture service is used instead."
                : "Free, no key: FLUX via the free Pollinations picture service, 1024×1024, its safe filter on. (Add Cloudflare FLUX keys in Settings to use your own free tier first.)";
        showThemed(themedDialog("Draw this picture?")
                .setView(dialogText("Prompt: " + prompt + "\n\n" + how + " Saved to Pictures/GreatSourceAI."))
                .setPositiveButton("Draw picture", (d, w) -> go.run())
                .setNegativeButton("Cancel", null));
    }

    private void startFluxPicture(final String prompt) {
        if (busy) return;
        if (chat == null) return;
        input.setText("");
        final ChatStore.Chat owner = chat;
        ChatStore.Message um = new ChatStore.Message("user", "[image] " + prompt);
        owner.messages.add(um);
        addMessageView(um, true);
        final TextView pending = addStatus("Drawing a 1024×1024 picture…");
        setBusy(true);
        new Thread(() -> {
            String err = null;
            File out = null;
            Uri saved = null;
            String mediaName = null;
            try {
                Drawn r = drawPicture(prompt);
                mediaName = store.newMediaName("." + r.ext);
                out = store.mediaFile(mediaName);
                ChatStore.write(out, r.data);
                saved = FluxPictures.saveOriginal(this, r.data, out.getName(), r.mime);
            } catch (Exception ex) { err = errText(ex); }
            final String fe = err;
            final File fout = out;
            final Uri fu = saved;
            final String fname = mediaName;
            ui.post(() -> {
                setBusy(false);
                messageList.removeView(pending);
                if (fname != null && fout != null) {
                    ChatStore.Message im = new ChatStore.Message("image", prompt);
                    im.media = fname;
                    owner.messages.add(im);
                    owner.updated = System.currentTimeMillis();
                    store.save(owner);
                    if (chat == owner) addMessageView(im, true);
                    scrollDown(true);
                    actionPopup("\uD83C\uDFA8 Picture saved to Pictures/GreatSourceAI");
                    PictureCard.popup(this, pictureHost(), fout, prompt, fu, () -> deleteImageMessage(im));
                } else {
                    store.save(owner);
                    addSystem("Picture error: " + fe, null);
                }
            });
        }, "flux").start();
    }

    /** v1.0.11: one picture, Cloudflare FLUX when Kate's free-tier keys are set, otherwise (or on failure) the free no-key service. */
    static final class Drawn { byte[] data; String ext, mime, how; }

    private Drawn drawPicture(String prompt) throws Exception {
        String no = MediaSafety.refusal(prompt);
        if (no != null) throw new Exception(no);
        Drawn d = new Drawn();
        String fluxErr = null;
        try {   // v1.0.19: FLUX.1 schnell through the Source Cloud AI Bridge, no pasting
                byte[] b = SourceCloudBridge.imagineBytes(Net.text("POST", SourceCloudBridge.IMAGINE_URL, null, SourceCloudBridge.imagineBody(FluxPictures.enhance(prompt, true))));
                if (b == null || BitmapFactory.decodeByteArray(b, 0, b.length) == null) throw new Exception("could not decode picture");
                d.data = b; d.ext = (b.length > 2 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) ? "jpg" : "png"; d.mime = "jpg".equals(d.ext) ? "image/jpeg" : "image/png";
                d.how = "FLUX schnell (Source Cloud AI Bridge)";
                return d;
        } catch (Exception ex) { fluxErr = "Source Cloud pictures: " + errText(ex); }
        if (FluxPictures.hasCreds(this)) {
            try {
                FluxPictures.Result r = FluxPictures.generate(this, prompt, true);
                d.data = r.data; d.ext = r.ext; d.mime = r.mime; d.how = "FLUX schnell (Cloudflare)";
                return d;
            } catch (Exception ex) { fluxErr = errText(ex); }
        }
        File tmp = new File(getCacheDir(), "freepic-" + System.nanoTime() + ".part");
        try {
            d.data = FreePictures.generate(tmp, FluxPictures.enhance(prompt, true));
        } catch (Exception ex) {
            throw new Exception((fluxErr != null ? "Cloudflare FLUX: " + fluxErr + ". " : "") + "Free picture service: " + errText(ex));
        }
        d.ext = FreePictures.ext(d.data); d.mime = FreePictures.mime(d.data); d.how = "free FLUX (Pollinations)";
        Log.i("GSAI-Pic", "picture via " + d.how + (fluxErr != null ? " after Cloudflare error" : ""));
        return d;
    }

    /** v1.0.11: "show me photos of X" -> free photo search (Openverse, safe search on), shown as picture bubbles. */
    private void startPhotoSearch(final String said, final String subject) {
        if (chat == null) return;
        final ChatStore.Chat owner = chat;
        ChatStore.Message um = new ChatStore.Message("user", said);
        owner.messages.add(um);
        owner.updated = System.currentTimeMillis();
        store.save(owner);
        addMessageView(um, true);
        scrollDown(true);
        String no = MediaSafety.refusal(subject);
        if (no == null) no = MediaSafety.refusal(said);
        if (no != null) { addSystem(no, null); return; }
        if (NetPolicy.privateMode()) { addSystem("Private mode is on, so photo search is paused.", null); return; }
        if (!prefs.getBoolean("allowWebImages", true)) { addSystem("Pictures from the web are turned off in Privacy settings. Turn them on to see photos here.", null); return; }
        final TextView pending = addStatus("Finding photos of " + subject + "…");
        setBusy(true);
        new Thread(() -> {
            String md = null, err = null;
            try {
                List<ImageSearch.Hit> hits = ImageSearch.search(subject);
                if (hits.isEmpty()) err = "No photos found for \"" + subject + "\" (safe search is on).";
                else md = ImageSearch.markdown(subject, hits);
            } catch (Exception ex) { err = "Photo search failed: " + errText(ex); }
            final String fmd = md, fe = err;
            ui.post(() -> {
                setBusy(false);
                messageList.removeView(pending);
                if (fmd != null) {
                    actionPopup("\uD83D\uDDBC Photos found");
                    ChatStore.Message am = new ChatStore.Message("assistant", fmd);
                    am.model = "Openverse photos (safe search)";
                    owner.messages.add(am);
                    owner.updated = System.currentTimeMillis();
                    store.save(owner);
                    if (chat == owner) addMessageView(am, true);
                    scrollDown(true);
                } else addSystem(fe, null);
            });
        }, "photos").start();
    }

    // =====================================================================================
    // v1.0.5 free animated clips (same as Sev): 3 FLUX pictures -> zoom/pan + crossfades on the tablet.
    // Not true AI video. 8 s, 1024x1024, 30 fps, H.264, no audio. Saved to Movies/GreatSourceAI.
    // =====================================================================================

    private void onClipButton() {
        String prompt = input.getText().toString().trim();
        if (prompt.isEmpty()) { requestClip(new ClipMaker.Request(true, null)); return; }
        input.setText("");
        requestClip(new ClipMaker.Request(false, prompt));
    }

    /** The newest picture in this chat, else the newest in Pictures/GreatSourceAI. */
    private byte[] lastPictureBytes() {
        if (chat != null) for (int i = chat.messages.size() - 1; i >= 0; i--) {
            ChatStore.Message m = chat.messages.get(i);
            if ("image".equals(m.role) && m.media != null) {
                File f = store.mediaFile(m.media);
                if (f != null && f.exists()) try { return ChatStore.read(f); } catch (Exception ignored) {}
            }
        }
        for (FluxPictures.Pic p : FluxPictures.list(this)) {
            try { return FluxPictures.readOriginal(this, p.uri); } catch (Exception ignored) {}
        }
        return null;
    }

    private void requestClip(final ClipMaker.Request r) {
        if (busy) { toast("Still busy with the last request"); return; }
        if (r.animateLast) {
            final byte[] last = lastPictureBytes();
            if (last == null) { addSystem("There's no picture to animate yet. Ask me to draw one first, or say \"make a video of\" something.", null); return; }
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.addView(dialogText("Makes a " + ClipStoryboard.LABEL + " from that picture here on the tablet: slow zoom and pan, 1024×1024, 30 fps, 8 seconds. No FLUX calls and nothing is spent.\n\nThis is a local slideshow video, not true AI video."));
            final CheckBox narr = checkbox(box, "Add voice narration (tablet TTS)", false);
            showThemed(themedDialog("Make a local slideshow video?")
                    .setView(box)
                    .setPositiveButton("Make video", (d, w) -> startClip(null, Collections.singletonList(last), "your last picture", narr.isChecked()))
                    .setNegativeButton("Cancel", null));
            return;
        }
        final String prompt = r.prompt;
        if (ClipMaker.adult(prompt)) { addSystem(ClipMaker.ADULT_REFUSAL, null); return; }
        if (NetPolicy.privateMode()) { addSystem("Private mode is on, so picture creation is paused.", null); return; }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.addView(dialogText("Prompt: " + prompt + "\n\nStoryboard: " + ClipMaker.PICTURES + " scenes drawn with FLUX.1 schnell (1024×1024, Cloudflare Workers AI free tier), then made into a local slideshow video here on the tablet: slow zoom and pan with 1-second crossfades, 8 seconds, 30 fps. Saved to Movies/GreatSourceAI.\n\nThis is a local slideshow video made from pictures, not true AI video."));
        final CheckBox narr = checkbox(box, "Add voice narration (tablet TTS)", false);
        showThemed(themedDialog("Make a local slideshow video?")
                .setView(box)
                .setPositiveButton("Make video", (d, w) -> startClip(prompt, null, prompt, narr.isChecked()))
                .setNegativeButton("Cancel", null));
    }

    private void startClip(final String prompt, final List<byte[]> given, final String alt, final boolean narrate) {
        if (busy || chat == null) return;
        final ChatStore.Chat owner = chat;
        final TextView pending = addStatus(given == null ? "Planning the storyboard and drawing picture 1 of " + ClipMaker.PICTURES + "…" : "Making your local slideshow video…");
        setBusy(true);
        new Thread(() -> {
            String err = null;
            File out = null;
            Uri saved = null;
            int used = 0;
            boolean narratedVoice = false;
            List<String> picErrs = new ArrayList<>();
            List<Bitmap> pics = new ArrayList<>();
            try {
                if (given != null) {
                    for (byte[] b : given) { Bitmap bm = ClipMaker.square(b); if (bm != null) pics.add(bm); }
                } else {
                    List<String> scenes = ClipStoryboard.scenePrompts(prompt);
                    for (int i = 0; i < ClipMaker.PICTURES; i++) {
                        final int k = i + 1;
                        ui.post(() -> pending.setText("Drawing storyboard scene " + k + " of " + ClipMaker.PICTURES + "…"));
                        try {
                            Drawn fr = drawPicture(scenes.get(i));   // v1.0.19: Source Cloud AI Bridge FLUX first
                            Bitmap bm = ClipMaker.square(fr.data);
                            if (bm == null) throw new Exception("picture didn't decode");
                            pics.add(bm);
                            try { FluxPictures.saveOriginal(this, fr.data, store.mediaFile(store.newMediaName("." + fr.ext)).getName(), fr.mime); } catch (Exception ignored) {}
                        } catch (Exception ex) { picErrs.add(errText(ex)); }
                    }
                }
                if (pics.isEmpty()) throw new Exception(picErrs.isEmpty() ? "no picture to animate" : "I couldn't make the pictures for the clip: " + picErrs.get(0));
                used = pics.size();
                ClipNarrator.Pcm voice = null;
                if (narrate) {
                    ui.post(() -> pending.setText("Making voice narration…"));
                    List<String> lines = given != null
                            ? Collections.singletonList("A short local slideshow video made from your picture.")
                            : ClipStoryboard.narrationLines(prompt);
                    voice = ClipNarrator.narrate(this, lines, ClipMaker.totalFrames() * 1000L / ClipMaker.FPS);
                }
                narratedVoice = voice != null;
                String name = ClipMaker.clipName();
                out = store.mediaFile(name);
                ClipNarrator.Pcm voiceTrack = voice;
                ClipMaker.render(pics, out, (done, total) -> {
                    if (done % 15 == 0 || done == total) {
                        final int pct = done * 100 / total;
                        ui.post(() -> pending.setText("Rendering your local slideshow video… " + pct + "%"));
                    }
                }, voiceTrack);
                try { saved = ClipMaker.saveToMovies(this, out); } catch (Exception ex) { picErrs.add("Gallery save: " + errText(ex)); }
            } catch (Exception ex) { err = errText(ex); if (out != null) out.delete(); out = null; }
            catch (OutOfMemoryError oom) { err = "not enough memory to animate the clip"; out = null; }
            finally { for (Bitmap b : pics) try { b.recycle(); } catch (Exception ignored) {} }
            final String fe = err; final File fout = out; final Uri fu = saved; final int n = used;
            final String note = picErrs.isEmpty() ? null : picErrs.get(0);
            final boolean narrated = narratedVoice;
            ui.post(() -> {
                setBusy(false);
                messageList.removeView(pending);
                if (fout == null) { store.save(owner); addSystem("Clip error: " + fe, null); return; }
                finishClip(owner, fout, fu, alt, n, note, narrated);
            });
        }, "clip").start();
    }

    /** Adds the clip to the chat and pops up the same glowing card. */
    private void finishClip(ChatStore.Chat owner, File fout, Uri gallery, String alt, int pictures, String note, boolean narrated) {
        ChatStore.Message vm = new ChatStore.Message("video", alt);
        vm.media = fout.getName();
        try {
            vm.extra.put("clip", true);
            if (gallery != null) vm.extra.put("galleryUri", gallery.toString());
        } catch (Exception ignored) {}
        ChatStore.Message say = new ChatStore.Message("assistant",
                "Here's your " + ClipStoryboard.LABEL + " made from " + pictures + (pictures == 1 ? " picture" : " storyboard scenes")
                + " (on the tablet, not true AI video): 8 seconds, 1024×1024, 30 fps"
                + (narrated ? ", with voice narration." : ", silent.")
                + (gallery != null ? " It's saved in Movies/GreatSourceAI." : "")
                + (note != null && pictures < ClipMaker.PICTURES ? " Note: " + note : ""));
        owner.messages.add(vm);
        owner.messages.add(say);
        owner.updated = System.currentTimeMillis();
        store.save(owner);
        if (chat == owner) { addMessageView(vm, true); addMessageView(say, true); }
        scrollDown(true);
        final Dialog d = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.argb(180, 4, 6, 8));
        LinearLayout card = clipCard(fout, alt, gallery, vm, () -> d.dismiss());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        lp.setMargins(dp(16), dp(16), dp(16), dp(16));
        root.addView(card, lp);
        Button close = PictureCard.pill(this, pictureHost(), "Close", false);
        close.setOnClickListener(v -> d.dismiss());
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        clp.bottomMargin = dp(24);
        root.addView(close, clp);
        d.setContentView(root);   SourceStyle.install(d.getWindow() != null ? d.getWindow().getDecorView() : null);
        TapFx.attach(d.getWindow());
        d.show();
    }

    private View clipRow(final ChatStore.Message m) {
        File f = store.mediaFile(m.media);
        Uri g = null;
        String gs = m.extra == null ? "" : m.extra.optString("galleryUri", "");
        if (!gs.isEmpty()) try { g = Uri.parse(gs); } catch (Exception ignored) {}
        LinearLayout box = clipCard(f, m.text == null || m.text.isEmpty() ? "clip" : m.text, g, m, null);
        LinearLayout.LayoutParams lp = rowParams(false);
        lp.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        lp.gravity = Gravity.START;
        box.setLayoutParams(lp);
        return box;
    }

    /** The glowing picture card, playing the clip inline and looping, with Save / Full screen / Share / Delete. */
    private LinearLayout clipCard(final File f, final String alt, final Uri gallery, final ChatStore.Message msg, final Runnable afterDelete) {
        final PictureCard.Host h = pictureHost();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_plasma_card);
        box.setPadding(dp(8), dp(8), dp(8), dp(8));
        TextView cap = new TextView(this);
        cap.setTextColor(PictureCard.CREAM);
        cap.setTextSize(14);
        cap.setGravity(Gravity.CENTER);
        cap.setPadding(0, dp(6), 0, dp(4));
        if (f == null || !f.exists()) {
            cap.setText("(clip file missing) “" + alt + "”");
            box.addView(cap);
            return box;
        }
        final VideoView vv = new VideoView(this);
        vv.setVideoPath(f.getAbsolutePath());
        vv.setOnPreparedListener(mp -> { mp.setLooping(true); try { mp.setVolume(0f, 0f); } catch (Exception ignored) {} vv.start(); });
        vv.setOnErrorListener((mp, what, extra) -> { cap.setText("Couldn't play this clip (" + what + ")."); return true; });
        vv.setContentDescription("Local slideshow video: " + alt + ". Made from pictures, not true AI video. Double tap for full screen.");
        vv.setOnClickListener(v -> clipFullScreen(f, alt));
        box.addView(vv, new LinearLayout.LayoutParams(dp(300), dp(300)));
        cap.setText("“" + alt + "”  ·  Local slideshow video (made from pictures)");
        cap.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(cap);
        HorizontalScrollView sc = new HorizontalScrollView(this);
        sc.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        Button save = PictureCard.gold(this, h, "Save");
        save.setContentDescription("Save clip " + alt + " to Movies/GreatSourceAI");
        save.setOnClickListener(v -> new Thread(() -> {
            String r;
            try { ClipMaker.saveToMovies(this, f); r = "Saved to Movies/GreatSourceAI"; } catch (Exception e) { r = "Couldn't save: " + errText(e); }
            final String fr = r; ui.post(() -> toast(fr));
        }).start());
        row.addView(save);
        Button full = PictureCard.pill(this, h, "Full screen", false);
        full.setContentDescription("Open clip " + alt + " full screen");
        full.setOnClickListener(v -> clipFullScreen(f, alt));
        PictureCard.add(row, h, full);
        Button share = PictureCard.pill(this, h, "Share", false);
        share.setContentDescription("Share clip " + alt);
        share.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT < 29) { toast("Sharing needs Android 10 or newer"); return; }
            new Thread(() -> {
                Uri u = null; String e = null;
                try { u = ClipMaker.saveToMovies(this, f); } catch (Exception ex) { e = errText(ex); }
                final Uri fu = u; final String fe = e;
                ui.post(() -> {
                    if (fu == null) { toast("Couldn't share: " + fe); return; }
                    ArrayList<Uri> l = new ArrayList<>(); l.add(fu); shareUris(l, "video/mp4");
                });
            }).start();
        });
        PictureCard.add(row, h, share);
        Button del = PictureCard.pill(this, h, "Delete", true);
        del.setContentDescription("Delete clip " + alt);
        del.setOnClickListener(v -> PictureCard.confirmDelete(this, "clip \u201C" + alt + "\u201D", () -> {
                    vv.stopPlayback();
                    if (gallery != null) ClipMaker.delete(this, gallery);
                    for (ClipMaker.Clip k : ClipMaker.list(this)) if (k.name.equals(f.getName())) ClipMaker.delete(this, k.uri);
                    boolean ok = !f.exists() || f.delete();
                    toast(ok ? "Deleted." : "Couldn't delete it.");
                    if (msg != null && chat != null && chat.messages.remove(msg)) { store.save(chat); renderAll(); }
                    if (afterDelete != null) afterDelete.run();
                }));
        PictureCard.add(row, h, del);
        sc.addView(row);
        box.addView(sc);
        return box;
    }

    private void clipFullScreen(File f, String alt) {
        if (f == null || !f.exists()) { toast("Clip file missing"); return; }
        final Dialog d = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);
        final VideoView vv = new VideoView(this);
        vv.setVideoPath(f.getAbsolutePath());
        vv.setOnPreparedListener(mp -> { mp.setLooping(true); try { mp.setVolume(0f, 0f); } catch (Exception ignored) {} vv.start(); });
        vv.setContentDescription("Local slideshow video full screen: " + alt);
        root.addView(vv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        Button close = PictureCard.pill(this, pictureHost(), "Close", false);
        close.setOnClickListener(v -> { vv.stopPlayback(); d.dismiss(); });
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        clp.bottomMargin = dp(24);
        root.addView(close, clp);
        d.setContentView(root);   SourceStyle.install(d.getWindow() != null ? d.getWindow().getDecorView() : null);
        TapFx.attach(d.getWindow());
        d.show();
    }

    /** Library > Videos: recent clips in Movies/GreatSourceAI. */
    private void showClipLibrary() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));
        List<ClipMaker.Clip> clips = ClipMaker.list(this);
        final Page[] holder = new Page[1];
        if (clips.isEmpty()) {
            box.addView(dialogText("No clips in Movies/GreatSourceAI yet. Say \"make a video of …\" or \"animate my last picture\"."));
        } else {
            box.addView(dialogTextSmall("Recent local slideshow videos in Movies/GreatSourceAI (made from pictures, not true AI video)."));
            int shown = 0;
            for (ClipMaker.Clip k : clips) {
                if (shown++ >= 10) break;
                File local = store.mediaFile(k.name);
                File use = local != null && local.exists() ? local : new File(getCacheDir(), k.name);
                if (!use.exists()) {
                    try { ChatStore.write(use, FluxPictures.readOriginal(this, k.uri)); } catch (Exception e) { continue; }
                }
                LinearLayout card = clipCard(use, k.name, k.uri, null, () -> { if (holder[0] != null) holder[0].dismiss(); showClipLibrary(); });
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(10);
                box.addView(card, lp);
            }
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        holder[0] = showPage(page("Videos").setView(sv).setPositiveButton("Close", null)
                .setNeutralButton("Pictures", (d, w) -> showPictureLibrary()));
    }

    /** TEST_HOOKS only: renders a clip from generated pictures (no network) and shows it like a real one. */
    private void testClip(final int n) {
        new Thread(() -> {
            long t0 = SystemClock.uptimeMillis();
            List<Bitmap> pics = new ArrayList<>();
            int[] cols = {Color.rgb(200, 60, 60), Color.rgb(60, 160, 90), Color.rgb(60, 90, 200), Color.rgb(220, 180, 40)};
            for (int i = 0; i < Math.max(1, n); i++) {
                Bitmap b = Bitmap.createBitmap(ClipMaker.SIZE, ClipMaker.SIZE, Bitmap.Config.ARGB_8888);
                Canvas cv = new Canvas(b);
                cv.drawColor(cols[i % cols.length]);
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                p.setColor(Color.WHITE);
                for (int g = 0; g < 8; g++) cv.drawCircle(128 + g * 110, 512, 40, p);
                p.setTextSize(160); cv.drawText("#" + (i + 1), 380, 300, p);
                pics.add(b);
            }
            try {
                File out = store.mediaFile(ClipMaker.clipName());
                ClipMaker.render(pics, out, null, null);
                File ext = getExternalFilesDir(null);
                if (ext != null) ChatStore.write(new File(ext, "test-clip.mp4"), ChatStore.read(out));
                Uri g = null;
                try { g = ClipMaker.saveToMovies(this, out); } catch (Exception e) { Log.i("GSAI-TEST", "clip gallery save failed " + e); }
                Log.i("GSAI-TEST", "clip ok bytes=" + out.length() + " ms=" + (SystemClock.uptimeMillis() - t0) + " gallery=" + (g != null));
                final Uri fg = g;
                ui.post(() -> finishClip(chat, out, fg, "test clip", Math.max(1, n), null, false));
            } catch (Throwable e) { Log.e("GSAI-TEST", "clip failed", e); }
        }, "clip-test").start();
    }

    private void showPictureLibrary() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(8), dp(12), dp(8));
        java.util.List<FluxPictures.Pic> pics = FluxPictures.list(this);
        if (pics.isEmpty()) {
            box.addView(dialogText("No pictures in Pictures/GreatSourceAI yet. Draw one with FLUX schnell (plus button), or Save a picture from a chat card."));
        } else {
            box.addView(dialogTextSmall("Recent pictures in Pictures/GreatSourceAI (original 1024 size)."));
            for (final FluxPictures.Pic pic : pics) {
                File tmp = store.mediaFile(pic.name);
                // Prefer the on-disk chat copy if present; otherwise we still need a file for the card.
                File use = (tmp != null && tmp.exists()) ? tmp : new File(getCacheDir(), pic.name);
                if (tmp == null || !tmp.exists()) {
                    try {
                        byte[] data = FluxPictures.readOriginal(this, pic.uri);
                        ChatStore.write(use, data);
                    } catch (Exception e) { continue; }
                }
                String alt = pic.name;
                LinearLayout card = PictureCard.chatCard(this, pictureHost(), use, alt, pic.uri, this::showPictureLibrary);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = dp(10);
                box.addView(card, lp);
            }
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        showPage(page("Picture library").setView(sv).setPositiveButton("Close", null)
                .setNeutralButton("Videos", (d, w) -> showClipLibrary()));
    }

    private boolean muiSecretsOn() { return prefs.getBoolean("muiManageSecrets", true); }

    private String resolveKeyPref(String name) {
        if (name == null || name.trim().isEmpty()) return "apiKey";
        String n = name.trim().toLowerCase(Locale.US).replace("_", "").replace(" ", "");
        if (n.equals("api") || n.equals("apikey") || n.equals("openrouter") || n.equals("key")) return "apiKey";
        if (n.equals("image") || n.equals("imageapikey") || n.equals("imagekey")) return "imageApiKey";
        if (n.equals("eleven") || n.equals("elevenlabs") || n.equals("elevenkey")) return "elevenKey";
        if (n.equals("gcloud") || n.equals("googlecloud") || n.equals("gcloudkey") || n.equals("ttskey")) return "gcloudKey";
        if (n.equals("cf") || n.equals("cftoken") || n.equals("cfapitoken") || n.equals("cloudflare") || n.equals("cloudflaretoken")) return "cfApiToken";
        if (n.equals("cfaccount") || n.equals("cfaccountid") || n.equals("cloudflareaccount")) return "cfAccountId";
        for (String k : SECRET_PREFS) if (k.equalsIgnoreCase(name.trim())) return k;
        return null;
    }

    private String resolveUrlPref(String name) {
        if (name == null || name.trim().isEmpty()) return "baseUrl";
        String n = name.trim().toLowerCase(Locale.US).replace(" ", "");
        if (n.toLowerCase(Locale.US).contains("image")) return "imageBaseUrl";
        if (n.toLowerCase(Locale.US).contains("base") || n.equalsIgnoreCase("url")) return "baseUrl";
        for (String k : new String[]{"baseUrl", "imageBaseUrl"}) if (k.equalsIgnoreCase(name.trim())) return k;
        return null;
    }

    private String listKeysForMui() {
        StringBuilder sb = new StringBuilder("Key status (full values only via get_key; do not recite them in the visible reply):\n");
        for (String k : SECRET_PREFS) {
            String val = prefs.getString(k, "");
            sb.append("- ").append(k).append(": ").append(val == null || val.isEmpty() ? "not set" : ("set " + AiControl.maskSecret(val))).append('\n');
        }
        for (String k : new String[]{"baseUrl", "imageBaseUrl"}) {
            String def = "baseUrl".equals(k) ? DEFAULT_BASE_URL : "";
            sb.append("- ").append(k).append("=").append(prefs.getString(k, def)).append('\n');
        }
        return sb.toString();
    }

    private String getKeyForMui(String name) {
        String kn = resolveKeyPref(name);
        if (kn == null) return "Unknown key name";
        String val = prefs.getString(kn, "");
        if (val == null || val.isEmpty()) return kn + " is not set";
        return kn + "=" + val + "\n(Do not recite the full value in the visible reply.)";
    }

    private void shareAllOrSave(boolean share) {
        if (chat == null) return;
        java.util.List<File> files = new ArrayList<>();
        for (ChatStore.Message m : chat.messages) {
            if (("image".equals(m.role) || "video".equals(m.role)) && m.media != null) files.add(store.mediaFile(m.media));
            if (m.attach != null) files.add(store.mediaFile(m.attach));
        }
        if (files.isEmpty()) { toast("No pictures or videos in this chat"); return; }
        routeFiles(files, share);
    }

    private String openNamedApp(String name) {
        if (name == null || name.trim().isEmpty()) return "No app name";
        String q = name.trim().toLowerCase(Locale.US);
        PackageManager pm = getPackageManager();
        java.util.List<android.content.pm.ApplicationInfo> apps = pm.getInstalledApplications(0);
        android.content.pm.ApplicationInfo best = null;
        for (android.content.pm.ApplicationInfo ai : apps) {
            String label = pm.getApplicationLabel(ai).toString().toLowerCase(Locale.US);
            if (label.equals(q) || ai.packageName.equalsIgnoreCase(name) || label.contains(q)) { best = ai; if (label.equals(q) || ai.packageName.equalsIgnoreCase(name)) break; }
        }
        if (best == null) return "I couldn't find an app named " + name;
        Intent i = pm.getLaunchIntentForPackage(best.packageName);
        if (i == null) return "That app has no launch screen";
        keepUnlockedOnce = true;
        try { startActivity(i); return "Opened " + pm.getApplicationLabel(best); }
        catch (Exception e) { keepUnlockedOnce = false; return "Couldn't open it"; }
    }

    private void installFromUri(Uri src) {
        try {
            File dir = ApkProvider.dir(this);
            File out = new File(dir, "update.apk");
            try (InputStream is = getContentResolver().openInputStream(src); FileOutputStream fo = new FileOutputStream(out)) {
                if (is == null) throw new Exception("couldn't read the file");
                byte[] buf = new byte[65536]; int n;
                while ((n = is.read(buf)) > 0) fo.write(buf, 0, n);
            }
            Uri u = ApkProvider.uriFor("update.apk");
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(u, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            keepUnlockedOnce = true;
            startActivity(i);
            toast("The system Install screen should appear. You still have to tap Install.");
        } catch (Exception e) { toast("Couldn't open the installer: " + errText(e)); }
    }

    // =====================================================================================
    // v1.0.16: Tab S11 (120 Hz, S Pen, DeX/Multi-Window), PDF + OCR, TurnQueue, LTM, Audit, Ecosystem Handoff
    // =====================================================================================

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (chat != null) out.putString("v1016_chat_id", chat.id);
        if (input != null) out.putString("v1016_draft", input.getText().toString());
    }

    private void restoreWindowState(Bundle saved) {
        if (saved == null) return;
        String cid = saved.getString("v1016_chat_id", null);
        if (cid != null && (chat == null || !cid.equals(chat.id))) {
            for (ChatStore.Chat c : store.all()) {
                if (cid.equals(c.id)) { showChat(c); break; }
            }
        }
        String draft = saved.getString("v1016_draft", null);
        if (draft != null && !draft.isEmpty() && input != null) {
            input.setText(draft);
            input.setSelection(draft.length());
        }
    }

    private void applyHighRefresh() {
        try {
            android.view.Display disp = Build.VERSION.SDK_INT >= 30 ? getDisplay() : getWindowManager().getDefaultDisplay();
            if (disp == null) return;
            android.view.Display.Mode cur = disp.getMode();
            android.view.Display.Mode[] modes = disp.getSupportedModes();
            if (cur == null || modes == null || modes.length == 0) return;
            int[] w = new int[modes.length], h = new int[modes.length];
            float[] hz = new float[modes.length];
            for (int i = 0; i < modes.length; i++) {
                w[i] = modes[i].getPhysicalWidth();
                h[i] = modes[i].getPhysicalHeight();
                hz[i] = modes[i].getRefreshRate();
            }
            int best = TabletProfile.pickMode(w, h, hz, cur.getPhysicalWidth(), cur.getPhysicalHeight(), TabletProfile.MAX_HZ);
            if (best >= 0 && modes[best].getModeId() != cur.getModeId()) {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.preferredDisplayModeId = modes[best].getModeId();
                getWindow().setAttributes(lp);
            }
        } catch (Throwable ignored) {}
    }

    private void applyStylus() {
        try {
            if (input != null) {
                if (Build.VERSION.SDK_INT >= 34) input.setAutoHandwritingEnabled(true);
                input.setOnHoverListener((v, ev) -> {
                    if (ev != null && ev.getPointerCount() > 0 && TabletProfile.isStylus(ev.getToolType(0))) {
                        int act = ev.getActionMasked();
                        if (act == android.view.MotionEvent.ACTION_HOVER_ENTER) v.setAlpha(0.95f);
                        else if (act == android.view.MotionEvent.ACTION_HOVER_EXIT) v.setAlpha(1f);
                    }
                    return false;
                });
            }
        } catch (Throwable ignored) {}
    }

    private String tabletLine() {
        try {
            android.content.res.Configuration cfg = getResources().getConfiguration();
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            float hz = 60f;
            android.view.Display disp = Build.VERSION.SDK_INT >= 30 ? getDisplay() : getWindowManager().getDefaultDisplay();
            if (disp != null && disp.getMode() != null) hz = disp.getMode().getRefreshRate();
            TabletProfile.Profile p = TabletProfile.of(cfg.screenWidthDp, cfg.screenHeightDp, dm.widthPixels, dm.heightPixels);
            return TabletProfile.describe(p, hz);
        } catch (Throwable t) { return "Display ready"; }
    }

    private String readPdf(Uri uri, String name) {
        try {
            byte[] data;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) return "[PDF: could not open " + name + "]";
                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                byte[] buf = new byte[16384]; int n;
                while ((n = in.read(buf)) > 0 && bo.size() < 25 * 1024 * 1024) bo.write(buf, 0, n);
                data = bo.toByteArray();
            }
            PdfText.Result r = PdfText.extract(data);
            if (r.imageOnly && !r.encrypted) {
                String ocrText = ocrPdf(uri, 8);
                if (ocrText != null && !ocrText.trim().isEmpty()) {
                    r.text = ocrText.trim();
                    r.caveat = "Read via on-device OCR (scanned PDF).";
                }
            }
            if (bus != null) bus.attachmentParsed(name == null ? "document.pdf" : name, r.pages, !r.text.isEmpty());
            return r.forChat();
        } catch (Exception e) {
            return "[PDF " + (name == null ? "" : name) + ": " + errText(e) + "]";
        }
    }

    private String ocrPdf(Uri uri, int maxPages) {
        StringBuilder out = new StringBuilder();
        try (android.os.ParcelFileDescriptor pfd = getContentResolver().openFileDescriptor(uri, "r")) {
            if (pfd == null) return "";
            try (android.graphics.pdf.PdfRenderer renderer = new android.graphics.pdf.PdfRenderer(pfd)) {
                int count = Math.min(renderer.getPageCount(), maxPages);
                for (int i = 0; i < count; i++) {
                    try (android.graphics.pdf.PdfRenderer.Page page = renderer.openPage(i)) {
                        int w = Math.max(1, Math.min(1600, page.getWidth() * 2));
                        int h = Math.max(1, Math.min(2200, page.getHeight() * 2));
                        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                        bmp.eraseColor(Color.WHITE);
                        page.render(bmp, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        File tmp = new File(getCacheDir(), "pdf_ocr_" + i + ".png");
                        try (FileOutputStream fo = new FileOutputStream(tmp)) { bmp.compress(Bitmap.CompressFormat.PNG, 90, fo); }
                        bmp.recycle();
                        try {
                            String txt = Ocr.read(tmp.getAbsolutePath());
                            if (txt != null && !txt.trim().isEmpty()) out.append("--- Page ").append(i + 1).append(" ---\n").append(txt.trim()).append("\n");
                        } finally { tmp.delete(); }
                    }
                }
            }
        } catch (Throwable ignored) {}
        return out.toString();
    }

    private void resumeQueuedTurns() {
        if (turnQueue == null || locked || busy) return;
        if (sGaveUpTurns > 0) {
            int g = sGaveUpTurns; sGaveUpTurns = 0;
            toast(g + " queued turn" + (g == 1 ? "" : "s") + " stopped after repeated restarts");
        }
        List<TurnQueue.Turn> pending = turnQueue.pending();
        if (pending.isEmpty()) return;
        if (sRecoveredTurns > 0) {
            int n = sRecoveredTurns; sRecoveredTurns = 0;
            toast("Resuming " + n + " queued turn" + (n == 1 ? "" : "s"));
        }
        if (chat != null && turnQueue.hasQueued(chat.id)) {
            requestReply(null, null);
        }
    }

    private void onTurnFinished(ChatStore.Chat owner, long turnStarted, boolean ok, String replyText) {
        if (turnQueue != null && owner != null) turnQueue.complete(owner.id, turnStarted);
        if (ok && replyText != null && !replyText.trim().isEmpty()) {
            if (memoryOn() && ltm != null) ltm.rememberAsync("assistant", replyText);
            if (bus != null && owner != null) bus.turnUpdated(owner.id, owner.title, "assistant");
        }
    }

    private String longTermBlock(int end, boolean local) {
        if (ltm == null || chat == null) return "";
        String q = "";
        for (int i = Math.min(end, chat.messages.size()) - 1; i >= 0; i--) {
            ChatStore.Message m = chat.messages.get(i);
            if ("user".equals(m.role) && m.text != null && !m.text.trim().isEmpty()) { q = m.text; break; }
        }
        if (q.isEmpty()) return "";
        try {
            List<LtmCore.Rec> hits = ltm.recall(q, local ? 4 : 8);
            return LtmCore.promptBlock(hits, System.currentTimeMillis());
        } catch (Throwable t) { return ""; }
    }

    private boolean rememberFact(String fact) {
        if (fact == null || fact.trim().isEmpty()) return false;
        boolean added = Memory.add(this, fact);
        if (ltm != null) ltm.rememberAsync("fact", fact.trim());
        return added;
    }

    private void auditDeletion(String kind, String item, String via, boolean ok) {
        try (java.io.FileWriter w = new java.io.FileWriter(new File(getFilesDir(), DeletionAudit.FILE), true)) {
            w.write(DeletionAudit.line(kind, item, null, via, ok, new Date()));
        } catch (Exception ignored) {}
        if (ok && bus != null) bus.itemDeleted(kind, item);
    }

    private void showLongTermMemory() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), dp(12));
        final TextView status = dialogTextSmall("Local memories: " + ltm.count() + " (engine: " + ltm.engine() + ")\nSEVZ bridge: " + ltm.bridgeStatus());
        box.addView(status);
        final EditText search = field(box, "Search long-term memory", "", false);
        final LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        final Runnable[] fill = new Runnable[1];
        fill[0] = () -> {
            list.removeAllViews();
            String q = search.getText().toString().trim();
            List<LtmCore.Rec> rows = q.isEmpty() ? ltm.recent(40) : ltm.searchLocal(LtmCore.terms(q), 40);
            if (rows.isEmpty()) list.addView(dialogText("No long-term memories yet."));
            long now = System.currentTimeMillis();
            for (final LtmCore.Rec r : rows) {
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                TextView t = new TextView(this);
                t.setText("[" + LtmCore.appLabel(r.app) + " · " + LtmCore.ago(r.ts, now) + "] " + r.text);
                t.setTextColor(th.dialogText);
                t.setTextSize(13);
                t.setPadding(0, dp(6), dp(6), dp(6));
                row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                TextView del = Reply.chip(this, th, "✕");
                del.setOnClickListener(v -> {
                    boolean ok = ltm.delete(r.id);
                    auditDeletion("long_term_memory", r.text, "tap-x", ok);
                    status.setText("Local memories: " + ltm.count() + " (engine: " + ltm.engine() + ")\nSEVZ bridge: " + ltm.bridgeStatus());
                    fill[0].run();
                });
                row.addView(del);
                list.addView(row);
            }
        };
        smallButton(box, "Search", v -> fill[0].run());
        smallButton(box, "Sync from SEVZ now", v -> new Thread(() -> {
            int n = ltm.syncFromSevz(50);
            String st = ltm.sevzStatus();
            ui.post(() -> {
                status.setText("Local memories: " + ltm.count() + " (engine: " + ltm.engine() + ")\nSEVZ bridge: " + st);
                toast(n > 0 ? "Synced " + n + " memories from SEVZ" : "SEVZ sync: " + st);
                fill[0].run();
            });
        }, "ltm-sync-ui").start());
        box.addView(list);
        fill[0].run();
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        showPage(page("Long-term memory").setView(sv).setPositiveButton("Done", null));
    }

    private void showDeletionAudit() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(4), dp(20), dp(12));
        box.addView(dialogTextSmall("Every deletion recorded on this tablet (bots, chats, memories): when, what, how it was confirmed, and the outcome."));
        String raw = "";
        try {
            File f = new File(getFilesDir(), DeletionAudit.FILE);
            if (f.exists()) {
                try (java.io.FileInputStream fis = new java.io.FileInputStream(f)) {
                    ByteArrayOutputStream bo = new ByteArrayOutputStream();
                    byte[] buf = new byte[8192]; int n;
                    while ((n = fis.read(buf)) > 0) bo.write(buf, 0, n);
                    raw = new String(bo.toByteArray(), java.nio.charset.StandardCharsets.UTF_8);
                }
            }
        } catch (Exception ignored) {}
        List<DeletionAudit.Entry> entries = DeletionAudit.parse(raw);
        if (entries.isEmpty()) {
            box.addView(dialogText("No deletions recorded yet."));
        } else {
            for (DeletionAudit.Entry e : entries) {
                TextView tv = dialogText(DeletionAudit.readable(e));
                tv.setPadding(0, dp(8), 0, dp(8));
                box.addView(tv);
            }
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(box);
        showPage(page("Deletion audit log").setView(sv).setPositiveButton("Done", null));
    }

    /** Settings > GitHub issue reporting. PAT is masked, stored in Keystore, never logged or backed up. */
    private void showGitHubSettings() {
        LinearLayout box = subBox();
        box.addView(dialogTextSmall("No paste needed when Source Hub, SourceBots or another Source app already has a GitHub PAT: Great Source AI links to it automatically. To add or change it, save a fine-grained PAT for toniruffin27-wq (the five Source repos): Contents read/write, Issues read/write, Pull requests read/write, Actions read/write, and Workflows read/write if you dispatch workflows. The token is stored in Android Keystore, never shown again, never logged and never put in backups. Password auth is never used."));
        box.addView(dialogText("Status: " + GitHubPatStore.sourceLabel(this) + "\nQueued issues: " + EcoIssueReporter.pendingCount(this)));
        smallButton(box, "Check automatic token now", v -> { toast(GitHubPatStore.sourceLabel(this)); refreshSettingsSummaries(); EcoIssueReporter.flushAsync(this); });
        final EditText pat = field(box, "GitHub PAT override (masked)", "", true);
        smallButton(box, "Save PAT in Keystore", v -> {
            String value = pat.getText().toString().trim();
            if (!GitHubPatStore.set(this, value)) { toast("That does not look like a GitHub PAT, or Keystore is unavailable"); return; }
            pat.setText("");
            toast("GitHub PAT saved in Keystore");
            EcoIssueReporter.flushAsync(this);
            refreshSettingsSummaries();
        });
        smallButton(box, "Test saved PAT (GET /user)", v -> {
            if (!GitHubPatStore.has(this)) { toast("No PAT saved"); return; }
            new Thread(() -> {
                int code = 0;
                try {
                    Net.PURPOSE.set("issue");
                    java.net.HttpURLConnection c = Net.open("GET", "https://api.github.com/user", GitHubPatStore.get(this), 15000);
                    code = c.getResponseCode();
                    try { if (c.getErrorStream() != null) Net.readAll(c.getErrorStream()); } catch (Exception ignored) {}
                } catch (Exception ignored) {
                } finally {
                    Net.PURPOSE.remove();
                }
                final int fc = code;
                runOnUiThread(() -> {
                    if (fc == 200) { toast("GitHub PAT works"); EcoIssueReporter.flushAsync(this); }
                    else toast("GitHub PAT test failed (" + (fc == 0 ? "network" : String.valueOf(fc)) + ")");
                });
            }, "gh-pat-test").start();
        });
        smallButton(box, "Send queued issues now", v -> { EcoIssueReporter.flushAsync(this); toast("Checking the issue queue\u2026"); });
        smallButton(box, "Remove saved PAT override", v -> showThemed(themedDialog("Remove saved GitHub PAT?")
                .setView(dialogText("This removes only the PAT saved in Great Source AI. An automatic link from another Source app can still be used. Issue events stay in the local outbox until access is ready."))
                .setPositiveButton("Remove", (d, w) -> { GitHubPatStore.clear(this); toast("Saved GitHub PAT override removed"); refreshSettingsSummaries(); })
                .setNegativeButton("Cancel", null)));
        showSubPage("GitHub issue reporting", box);
    }

    private boolean muiAccessibilityEnabled() {
        try {
            String enabled = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (enabled == null) return MuiAccessibilityService.available();
            String full = getPackageName() + "/" + MuiAccessibilityService.class.getName();
            String shortName = getPackageName() + "/.MuiAccessibilityService";
            return enabled.contains(full) || enabled.contains(shortName);
        } catch (Throwable t) { return MuiAccessibilityService.available(); }
    }

    private void openMuiAccessibilitySettings() {
        toast("Turn on Great Source AI in Accessibility, then MUI can use other apps with your confirm.");
        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        catch (Exception e) { toast("Open Settings \u2192 Accessibility and turn on Great Source AI"); }
    }

    /** MUI in-app controls are on by default. Android needs one manual Accessibility switch; ask once. */
    private void maybePromptMuiAccessibility() {
        if (locked || isFinishing() || isDestroyed() || prefs == null) return;
        if (BuildConfig.TEST_HOOKS || prefs.getBoolean("muiAccessPrompted", false) || muiAccessibilityEnabled()) return;
        prefs.edit().putBoolean("muiAccessPrompted", true).apply();
        new AlertDialog.Builder(this)
                .setTitle("Let MUI use other apps")
                .setMessage("MUI controls are on by default. Android needs one switch from you: turn on Great Source AI in Accessibility. Then MUI can read screens, tap and type in other apps with your confirm.")
                .setPositiveButton("Open Accessibility settings", (d, w) -> openMuiAccessibilitySettings())
                .setNegativeButton("Not now", null)
                .show();
    }

    private String musicRequestText() {
        if (chat == null) return "";
        for (int i = chat.messages.size() - 1; i >= 0; i--) {
            ChatStore.Message m = chat.messages.get(i);
            if ("user".equals(m.role) && m.text != null) {
                String u = m.text.replaceAll("\\s+", " ").trim();
                if (!u.isEmpty() && u.length() <= 300) return u;
            }
        }
        for (int i = chat.messages.size() - 1; i >= 0; i--) {
            ChatStore.Message m = chat.messages.get(i);
            if ("assistant".equals(m.role) && m.text != null) {
                String yt = MusicHandoff.extractYouTubeUrl(m.text);
                if (!yt.isEmpty()) return yt;
                String r = Reply.plain(m.text).replaceAll("\\s+", " ").trim();
                if (!r.isEmpty()) return r.length() > 300 ? r.substring(0, 300) : r;
            }
        }
        return "";
    }

    private void sendToSourceMusic(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) { toast("Nothing to send to Source Music yet"); return; }
        if (locked) { toast("Unlock Great Source AI first"); return; }
        if (bus != null && bus.sendMusic(this, q, true)) toast("Sent to Source Music");
        else toast("Source Music is not installed or not signed with a trusted key");
    }

    private void handOff(String targetPkg) {
        if (bus == null || chat == null) return;
        List<String[]> rt = new ArrayList<>();
        for (ChatStore.Message m : chat.messages) {
            if ("user".equals(m.role) || "assistant".equals(m.role)) rt.add(new String[]{m.role, m.text == null ? "" : m.text});
        }
        String summary = EcosystemEvents.summarize(rt, 2400);
        EcosystemEvents.Handoff h = new EcosystemEvents.Handoff(
                EcosystemPins.GSAI, chat.id, chat.title == null ? "Chat" : chat.title,
                summary, ltm != null ? ltm.maxId() : 0L, System.currentTimeMillis());
        if (bus.handOff(this, targetPkg, h)) toast("Handed off to " + LtmCore.appLabel(targetPkg));
        else toast(LtmCore.appLabel(targetPkg) + " is not installed or not signed with a trusted key");
    }
}
