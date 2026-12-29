package com.unfiltered.chat;

import android.content.Context;
import android.content.Intent;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * v1.0.15 Part 5 live voice transcript screen. AudioRecord 16 kHz mono PCM (VOICE_COMMUNICATION source) with the
 * hardware AcousticEchoCanceler and NoiseSuppressor when the tablet offers them, EnergyVad frames into VoiceTurn
 * (700 ms pause tolerance, 1200 ms end of turn, 200 ms barge-in that stops speech and cancels the active reply),
 * word-by-word transcript from the offline (non-Google) ASR hook, and an honest engine/model status card.
 */
final class TranscriptScreen extends FrameLayout {
    interface Host {
        void submitTurn(String text);
        void bargeIn();
        void deleteConfirmationHeard();
        void closed();
    }

    private final Theme th;
    private final Host host;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final VoiceTurn turn = new VoiceTurn();
    private final TextView transcript, state, aecChip, asrLabel;
    private final View meter;
    private final Button micBtn;
    private volatile boolean running;
    private Thread worker;
    private boolean aecOn;

    TranscriptScreen(Context c, Theme th, float dens, Host host) {
        super(c);
        this.th = th; this.host = host;
        setBackground(new Backdrop(th, Backdrop.Kind.PLAIN, dens, null).setMotion(c.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE).getBoolean("bgAnim", true)));
        setClickable(true);
        setFocusable(true);
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        int pad = LuxeUi.dp(c, 16);
        col.setPadding(pad, pad, pad, pad);
        addView(col, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = LuxeUi.goldTitle(c, th, "Live transcript");
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView close = LuxeUi.chip(c, th, "\u2715");
        close.setContentDescription("Close live transcript");
        close.setOnClickListener(v -> close());
        bar.addView(close, new LinearLayout.LayoutParams(LuxeUi.dp(c, 48), LuxeUi.dp(c, 48)));
        col.addView(bar);

        LinearLayout chips = new LinearLayout(c);
        chips.setPadding(0, LuxeUi.dp(c, 8), 0, LuxeUi.dp(c, 8));
        aecChip = LuxeUi.chip(c, th, "Echo cancel: checking");
        chips.addView(aecChip);
        TextView vad = LuxeUi.chip(c, th, "Pause " + VoiceTurn.MID_PAUSE_MS + " ms \u00B7 turn " + VoiceTurn.END_OF_TURN_MS + " ms");
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cl.leftMargin = LuxeUi.dp(c, 8);
        chips.addView(vad, cl);
        TextView barge = LuxeUi.chip(c, th, "Barge-in " + VoiceTurn.BARGE_IN_MS + " ms");
        chips.addView(barge, new LinearLayout.LayoutParams(cl));
        col.addView(chips);

        ScrollView sv = new ScrollView(c);
        LinearLayout card = new LinearLayout(c);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(LuxeUi.card(c, th));
        card.setPadding(LuxeUi.dp(c, 22), LuxeUi.dp(c, 18), LuxeUi.dp(c, 22), LuxeUi.dp(c, 18));
        transcript = LuxeUi.text(c, th, "Tap Start and talk. Your words appear here as you speak.", LuxeTokens.T_TITLE, false);
        transcript.setLineSpacing(0, 1.2f);
        transcript.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        card.addView(transcript);
        sv.addView(card);
        col.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        meter = new View(c);
        meter.setBackground(LuxeUi.goldFill(c, th.night));
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(LuxeUi.dp(c, 8), LuxeUi.dp(c, 6));
        ml.topMargin = LuxeUi.dp(c, 12);
        col.addView(meter, ml);

        state = LuxeUi.text(c, th, "Ready", LuxeTokens.T_CALLOUT, true);
        state.setPadding(0, LuxeUi.dp(c, 8), 0, LuxeUi.dp(c, 8));
        state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        col.addView(state);

        LinearLayout asr = new LinearLayout(c);
        asr.setOrientation(LinearLayout.HORIZONTAL);
        asr.setGravity(Gravity.CENTER_VERTICAL);
        asr.setBackground(LuxeUi.outline(c, th, th.pillBg, StyleTokens.R_PANEL));
        asr.setPadding(LuxeUi.dp(c, 14), LuxeUi.dp(c, 10), LuxeUi.dp(c, 10), LuxeUi.dp(c, 10));
        asrLabel = LuxeUi.text(c, th, "", LuxeTokens.T_CAPTION + 1, false);
        asr.addView(asrLabel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView setup = LuxeUi.chip(c, th, "Set up");
        setup.setContentDescription("Set up the offline speech engine");
        setup.setOnClickListener(v -> {
            try { getContext().startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(OfflineAsr.MODEL_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception ignored) {}
            setState("Opened the sherpa-onnx model page. Put encoder.onnx, decoder.onnx, joiner.onnx and tokens.txt in the app's " + OfflineAsr.MODEL_DIR + " folder.");
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sl.leftMargin = LuxeUi.dp(c, 8);
        asr.addView(setup, sl);
        col.addView(asr);

        micBtn = LuxeUi.goldButton(c, th, "Start listening");
        micBtn.setOnClickListener(v -> { if (running) stopMic(); else startMic(); });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, LuxeUi.dp(c, 56));
        bl.topMargin = LuxeUi.dp(c, 12);
        col.addView(micBtn, bl);
        refreshAsr();
        setVisibility(GONE);
    }

    void refreshAsr() {
        OfflineAsr.Status s = OfflineAsr.status(OfflineAsr.engineBundled(), OfflineAsr.weightsPresent(getContext().getFilesDir()));
        asrLabel.setText(OfflineAsr.label(s));
    }

    void open() { refreshAsr(); LuxeUi.reveal(this); bringToFront(); announceForAccessibility("Live transcript open"); }
    boolean showing() { return getVisibility() == VISIBLE; }

    void close() { stopMic(); setVisibility(GONE); host.closed(); }

    /** The app tells the screen when its voice starts/stops, so speech over it counts as barge-in. */
    void botSpeaking(boolean talking) { synchronized (turn) { turn.setBotTalking(talking); } if (talking) setState("Speaking \u2014 talk over me to interrupt"); }

    /** Partial / final words from an offline ASR adapter (sherpa-onnx), shown word by word. */
    void asrPartial(String text) { synchronized (turn) { turn.onPartial(text); } paint(); }
    void asrFinal(String text) { synchronized (turn) { turn.onFinal(text); } paint(); }

    private void paint() {
        String t; synchronized (turn) { t = turn.liveText(); }
        transcript.setText(t.isEmpty() ? "Listening\u2026" : t);
    }

    private void setState(String s) { state.setText(s); }

    private void startMic() {
        if (running) return;
        running = true;
        micBtn.setText("Stop listening");
        setState("Listening\u2026");
        transcript.setText("Listening\u2026");
        worker = new Thread(this::loop, "live-transcript-mic");
        worker.start();
    }

    void stopMic() {
        running = false;
        if (worker != null) { worker.interrupt(); worker = null; }
        micBtn.setText("Start listening");
        setState("Stopped");
    }

    private void loop() {
        AudioRecord rec = null; AcousticEchoCanceler aec = null; NoiseSuppressor ns = null;
        try {
            if (getContext().checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED)
                throw new IllegalStateException("Microphone permission is needed");
            int min = AudioRecord.getMinBufferSize(EnergyVad.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, EnergyVad.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, EnergyVad.FRAME_SAMPLES * 2 * 8));
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("Microphone is busy or not allowed");
            boolean aecAvail = AcousticEchoCanceler.isAvailable();
            if (aecAvail) { aec = AcousticEchoCanceler.create(rec.getAudioSessionId()); if (aec != null) aec.setEnabled(true); }
            if (NoiseSuppressor.isAvailable()) { ns = NoiseSuppressor.create(rec.getAudioSessionId()); if (ns != null) ns.setEnabled(true); }
            aecOn = aec != null && aec.getEnabled();
            final String aecText = aecOn ? "Echo cancel: on (hardware)" : "Echo cancel: not offered by this device";
            ui.post(() -> aecChip.setText(aecText));
            rec.startRecording();
            EnergyVad vad = new EnergyVad();
            short[] buf = new short[EnergyVad.FRAME_SAMPLES];
            int frame = 0;
            while (running) {
                int n = rec.read(buf, 0, buf.length);
                if (n <= 0) continue;
                boolean voiced = vad.voiced(buf, n);
                final VoiceTurn.Event ev;
                synchronized (turn) { ev = turn.frame(voiced, SystemClock.elapsedRealtime()); }
                if ((frame++ & 3) == 0) { final float lvl = EnergyVad.level(EnergyVad.rms(buf, n)); ui.post(() -> setLevel(lvl)); }
                if (ev != VoiceTurn.Event.NONE) ui.post(() -> onEvent(ev));
            }
        } catch (final Exception e) {
            ui.post(() -> { setState("Microphone problem: " + (e.getMessage() == null ? e.toString() : e.getMessage())); running = false; micBtn.setText("Start listening"); });
        } finally {
            try { if (rec != null) { rec.stop(); rec.release(); } } catch (Exception ignored) {}
            try { if (aec != null) aec.release(); } catch (Exception ignored) {}
            try { if (ns != null) ns.release(); } catch (Exception ignored) {}
        }
    }

    private void setLevel(float lvl) {
        ViewGroup.LayoutParams lp = meter.getLayoutParams();
        int max = Math.max(LuxeUi.dp(getContext(), 8), getWidth() - LuxeUi.dp(getContext(), 32));
        lp.width = Math.max(LuxeUi.dp(getContext(), 8), (int) (max * lvl));
        meter.setLayoutParams(lp);
    }

    private void onEvent(VoiceTurn.Event ev) {
        switch (ev) {
            case BARGE_IN:
                setState("Interrupted \u2014 stopped speaking and cancelled the reply. Go ahead.");
                host.bargeIn();
                break;
            case PAUSE:
                setState("Pause \u2014 still listening\u2026");
                break;
            case END_OF_TURN:
                String said; synchronized (turn) { said = turn.takeTurn(); }
                if (said.trim().isEmpty()) {
                    setState("Turn ended. No words yet: " + (OfflineAsr.engineBundled() ? "speech model not installed." : "offline speech engine not in this build."));
                } else if (EcosystemClient.isDeleteConfirmation(said)) {
                    transcript.setText(said);
                    setState("Heard \u201Cyes, delete it\u201D");
                    host.deleteConfirmationHeard();
                } else {
                    transcript.setText(said);
                    setState("Sent to MUI");
                    host.submitTurn(said);
                }
                break;
            default: break;
        }
    }
}
