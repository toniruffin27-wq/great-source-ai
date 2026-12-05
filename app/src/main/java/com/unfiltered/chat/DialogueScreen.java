package com.unfiltered.chat;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Locale;

/**
 * v4.7 unified live chat: Open Dialogue is no longer a separate full-screen screen. This is a thin live-mode bar
 * shown above the SAME chat list and input bar used for typing. It only adds the always-open mic state (orb),
 * the timer, mute and STOP. Every spoken and typed message and every reply appears in the normal chat list;
 * MainActivity.submitUserMessage is the one send path for both. Pause length lives in Settings.
 */
public class DialogueScreen extends LinearLayout {
    public interface Controls {
        void onStopDialogue();
        void onMuteChanged(boolean muted);
        void onPauseLengthChanged(float seconds);
        void onOrbTapped();
    }

    public static final float MIN_PAUSE = 1.5f, MAX_PAUSE = 6f;

    private final float dens;
    private final Handler ui;
    private final OrbView orb;
    private final HudRings rings;
    private final TextView stateLabel, timer, live, muteBtn, hint;
    private long startedAt;
    private boolean muted;
    private String lastNote = "";
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long s = (SystemClock.elapsedRealtime() - startedAt) / 1000;
            timer.setText(s >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)
                    : String.format(Locale.US, "%02d:%02d", s / 60, s % 60));
            if (getVisibility() == VISIBLE) ui.postDelayed(this, 1000);
        }
    };

    private int dp(float v) { return (int) (v * dens + 0.5f); }
    private static int c(String h) { return Color.parseColor(h); }

    public DialogueScreen(Context ctx, Theme th, float dens, Handler ui, View logoUnused, Typeface serifSC, float pauseSec, Controls ctl) {
        super(ctx);
        this.dens = dens; this.ui = ui;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{c("#F0050A18"), c("#F00B1230")});
        bg.setStroke(dp(1), Color.argb(170, 212, 175, 55));
        setBackground(bg);
        setPadding(dp(8), dp(4), dp(8), dp(4));

        FrameLayout orbBox = new FrameLayout(ctx);
        orb = new OrbView(ctx, dens, true);
        orb.setContentDescription("Live orb. Tap to interrupt the spoken reply.");
        orb.setOnClickListener(v -> ctl.onOrbTapped());
        orbBox.addView(orb, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        rings = new HudRings(ctx, dens);
        orbBox.addView(rings, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        addView(orbBox, new LayoutParams(dp(58), dp(58)));

        LinearLayout mid = new LinearLayout(ctx);
        mid.setOrientation(VERTICAL);
        mid.setPadding(dp(8), 0, dp(6), 0);
        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        live = new TextView(ctx);
        live.setText("\u25CF LIVE");
        live.setTextSize(11);
        live.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        live.setTextColor(c("#FF6B5B"));
        top.addView(live);
        timer = new TextView(ctx);
        timer.setText("00:00");
        timer.setTextSize(11);
        timer.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        timer.setTextColor(c("#F3D27A"));
        timer.setPadding(dp(8), 0, dp(8), 0);
        top.addView(timer);
        stateLabel = new TextView(ctx);
        stateLabel.setTextSize(12);
        stateLabel.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        stateLabel.setLetterSpacing(0.15f);
        stateLabel.setAllCaps(true);
        stateLabel.setTextColor(c("#F3D27A"));
        stateLabel.setSingleLine(true);
        top.addView(stateLabel);
        mid.addView(top);
        hint = new TextView(ctx);
        hint.setTextSize(12);
        hint.setTextColor(c("#D9C48A"));
        hint.setMaxLines(2);
        hint.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(hint);
        addView(mid, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));

        muteBtn = roundButton("\uD83C\uDF99", false);
        muteBtn.setTextSize(18);
        muteBtn.setContentDescription("Mute microphone");
        muteBtn.setOnClickListener(v -> { setMuted(!muted); ctl.onMuteChanged(muted); });
        addView(muteBtn, new LayoutParams(dp(44), dp(44)));
        TextView stop = roundButton("STOP", true);
        stop.setContentDescription("Stop live chat");
        stop.setOnClickListener(v -> ctl.onStopDialogue());
        LayoutParams sp = new LayoutParams(dp(54), dp(54));
        sp.leftMargin = dp(8);
        addView(stop, sp);
        setVisibility(GONE);
    }

    private TextView roundButton(String label, boolean stop) {
        TextView b = new TextView(getContext());
        b.setText(label);
        b.setGravity(Gravity.CENTER);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(stop ? 13 : 14);
        GradientDrawable g = stop
                ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{c("#E35D4F"), c("#C0392B"), c("#922B21")})
                : new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{c("#F3D27A"), c("#D4AF37"), c("#B8902E")});
        g.setStroke(dp(stop ? 2 : 1), c("#D4AF37"));
        g.setShape(GradientDrawable.OVAL);
        b.setTextColor(stop ? Color.WHITE : Color.BLACK);
        b.setBackground(g);
        b.setClickable(true);
        b.setFocusable(true);
        return b;
    }

    // ---- driven by MainActivity (same API as the old full-screen version) ----

    public void open() {
        setMuted(false);
        startedAt = SystemClock.elapsedRealtime();
        setVisibility(VISIBLE);
        ui.removeCallbacks(tick);
        tick.run();
        orb.invalidate();
        hint.setText("Talk naturally; I answer after you pause. You can also type. Everything stays in this chat.");
    }

    public void close() { ui.removeCallbacks(tick); setVisibility(GONE); }

    public boolean isOpen() { return getVisibility() == VISIBLE; }
    public boolean isMuted() { return muted; }

    public void setMuted(boolean m) {
        muted = m;
        muteBtn.setText(m ? "\uD83D\uDD07" : "\uD83C\uDF99");
        muteBtn.setAlpha(m ? 0.75f : 1f);
        muteBtn.setContentDescription(m ? "Unmute microphone" : "Mute microphone");
    }

    public void setState(int state, String label, String hintText) {
        orb.setState(state);
        rings.setActivity(state);
        stateLabel.setText(label);
        if (hintText != null) hint.setText(hintText);
        live.setAlpha(state == OrbView.IDLE ? 0.55f : 1f);
    }

    public int state() { return orb.getState(); }
    public void setLevel(float rmsDb) { orb.setLevel(rmsDb); }

    /** Live words while the user talks (the finished utterance goes into the chat list). */
    public void userHeard(String soFar) { hint.setText("\u201C" + soFar + "\u201D"); }
    public void userSaid(String text) { hint.setText("\u201C" + text + "\u201D"); }
    public void userCancelLive() { hint.setText(""); }
    /** Replies stream into the chat list itself; the bar only shows the state. */
    public void aiPartial(String text) {}
    public void aiDone(String text) {}
    public void aiFailed() {}
    /** Short status line; MainActivity also puts notes into the chat list (reportNote). */
    public void addNote(String s) { lastNote = s == null ? "" : s; hint.setText(lastNote); }
    public String lastNote() { return lastNote; }
}
