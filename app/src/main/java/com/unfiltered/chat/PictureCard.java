package com.unfiltered.chat;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * In-chat / popup picture card matching Sevz 0.1.6's look (plasma glow, cyan borders, dark fill,
 * gold Save button, outlined pills) re-implemented in Great Source AI. Options: Full screen, Share,
 * Save/download at the original 1024 size (original bytes, no upscale), Delete with confirm.
 */
public final class PictureCard {
    private PictureCard() {}
    static final ExecutorService IO = Executors.newFixedThreadPool(2);
    static final int CREAM = 0xFFF4E4C1;
    static final int DANGER = 0xFFFF8A80;

    public interface Host {
        void sharePicture(Uri uri, File original);
        void onPictureDeleted(File original);
        float density();
        void keepUnlocked();
    }

    static int dp(Host h, float d) { return Math.max(1, Math.round(d * h.density())); }

    /** Decode for display only. Never used as the saved/shared bytes. */
    static Bitmap decode(byte[] b, int maxPx) {
        if (b == null) return null;
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(b, 0, b.length, o);
        int s = 1; while (Math.max(o.outWidth, o.outHeight) / (s * 2) >= maxPx) s *= 2;
        BitmapFactory.Options d = new BitmapFactory.Options(); d.inSampleSize = s;
        return BitmapFactory.decodeByteArray(b, 0, b.length, d);
    }

    static Bitmap decodeFile(File f, int maxPx) {
        if (f == null || !f.exists()) return null;
        try { return decode(ChatStore.read(f), maxPx); } catch (Exception e) { return null; }
    }

    static Button gold(Activity a, Host h, String label) {
        Button b = new Button(a);
        b.setText(label);
        b.setTextColor(Color.BLACK);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        b.setAllCaps(false);
        b.setMinWidth(dp(h, 64)); b.setMinimumWidth(dp(h, 64));
        b.setMinHeight(dp(h, 48)); b.setMinimumHeight(dp(h, 48));
        b.setPadding(dp(h, 10), 0, dp(h, 10), 0);
        b.setBackgroundResource(R.drawable.bg_plasma_button_gold);
        return b;
    }

    static Button pill(Activity a, Host h, String label, boolean danger) {
        Button b = gold(a, h, label);
        b.setBackgroundResource(R.drawable.bg_plasma_button);
        b.setTextColor(danger ? DANGER : Color.parseColor("#F5EBD0"));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(14);
        return b;
    }

    public static LinearLayout chatCard(final Activity a, final Host host, final File original, final String alt, final Uri galleryUri, final Runnable afterDelete) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_plasma_card);
        box.setPadding(dp(host, 8), dp(host, 8), dp(host, 8), dp(host, 8));
        final ImageView iv = new ImageView(a);
        iv.setAdjustViewBounds(true);
        iv.setMaxHeight(dp(host, 320));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setContentDescription("Picture: " + alt + ". Double tap for full screen.");
        iv.setOnClickListener(v -> fullScreen(a, host, original, alt, galleryUri, afterDelete));
        box.addView(iv, new LinearLayout.LayoutParams(dp(host, 300), ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView cap = new TextView(a);
        cap.setTextColor(CREAM);
        cap.setTextSize(14);
        cap.setGravity(Gravity.CENTER);
        cap.setPadding(0, dp(host, 6), 0, dp(host, 4));
        cap.setText("Loading “" + alt + "”…");
        cap.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(cap);
        box.addView(actionRow(a, host, original, alt, galleryUri, afterDelete, false));
        IO.execute(() -> {
            final Bitmap bm = decodeFile(original, 1600);
            a.runOnUiThread(() -> {
                if (bm != null) {
                    iv.setImageBitmap(bm);
                    cap.setText("“" + alt + "”  ·  tap the picture for full screen");
                } else cap.setText("(picture file missing)");
            });
        });
        return box;
    }

    static View actionRow(final Activity a, final Host host, final File original, final String alt, final Uri galleryUri, final Runnable afterDelete, boolean inViewer) {
        HorizontalScrollView sc = new HorizontalScrollView(a);
        sc.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        Button save = gold(a, host, "Save");
        save.setContentDescription("Save " + alt + " to Gallery at original 1024 size");
        save.setOnClickListener(v -> saveOriginal(a, host, original, alt, galleryUri, v));
        row.addView(save);
        Button full = pill(a, host, "Full screen", false);
        full.setContentDescription("Open " + alt + " full screen");
        full.setOnClickListener(v -> fullScreen(a, host, original, alt, galleryUri, afterDelete));
        if (!inViewer) add(row, host, full);
        Button share = pill(a, host, "Share", false);
        share.setContentDescription("Share " + alt);
        share.setOnClickListener(v -> shareOriginal(a, host, original, galleryUri));
        add(row, host, share);
        Button del = pill(a, host, "Delete", true);
        del.setContentDescription("Delete " + alt);
        del.setOnClickListener(v -> confirmDelete(a, alt, () -> {
            boolean ok = true;
            if (galleryUri != null) ok = FluxPictures.delete(a, galleryUri);
            if (original != null && original.exists() && !original.delete()) ok = false;
            Toast.makeText(a, ok ? "Deleted." : "Couldn't delete it.", Toast.LENGTH_SHORT).show();
            if (afterDelete != null) afterDelete.run();
        }));
        add(row, host, del);
        sc.addView(row);
        return sc;
    }

    static void add(LinearLayout row, Host h, Button b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(h, 6);
        row.addView(b, lp);
    }

    /** Pops the same card up as soon as a picture is made. */
    public static void popup(final Activity a, final Host host, final File original, final String alt, final Uri galleryUri, final Runnable afterDelete) {
        final Dialog d = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar);
        FrameLayout root = new FrameLayout(a);
        root.setBackgroundColor(Color.argb(180, 4, 6, 8));
        LinearLayout card = chatCard(a, host, original, alt, galleryUri, () -> { d.dismiss(); if (afterDelete != null) afterDelete.run(); });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        int m = dp(host, 16);
        lp.setMargins(m, m, m, m);
        root.addView(card, lp);
        Button close = pill(a, host, "Close", false);
        close.setOnClickListener(v -> d.dismiss());
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        clp.bottomMargin = dp(host, 24);
        root.addView(close, clp);
        root.setOnClickListener(v -> d.dismiss());
        card.setOnClickListener(v -> { /* swallow */ });
        d.setContentView(root);
        d.show();
    }

    public static void fullScreen(final Activity a, final Host host, final File original, final String alt, final Uri galleryUri, final Runnable afterDelete) {
        final Dialog d = new Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout root = new FrameLayout(a);
        root.setBackgroundColor(Color.BLACK);
        final ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setContentDescription("Picture: " + alt + ". Pinch to zoom, double tap to reset.");
        root.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        final TextView msg = new TextView(a);
        msg.setText("Loading the picture…"); msg.setTextColor(Color.WHITE); msg.setTextSize(18); msg.setGravity(Gravity.CENTER);
        root.addView(msg, new FrameLayout.LayoutParams(-1, -1));
        final float[] st = {1f};
        final ScaleGestureDetector sg = new ScaleGestureDetector(a, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector g) { st[0] = Math.max(1f, Math.min(6f, st[0] * g.getScaleFactor())); iv.setScaleX(st[0]); iv.setScaleY(st[0]); return true; }
        });
        final android.view.GestureDetector gd = new android.view.GestureDetector(a, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDoubleTap(MotionEvent e) { st[0] = 1f; iv.setScaleX(1f); iv.setScaleY(1f); iv.setTranslationX(0); iv.setTranslationY(0); return true; }
            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (st[0] > 1f) { iv.setTranslationX(iv.getTranslationX() - dx); iv.setTranslationY(iv.getTranslationY() - dy); }
                return true;
            }
        });
        iv.setOnTouchListener((v, e) -> { sg.onTouchEvent(e); gd.onTouchEvent(e); return true; });
        LinearLayout top = new LinearLayout(a);
        top.setBackgroundColor(Color.argb(150, 0, 0, 0));
        top.setPadding(dp(host, 24), dp(host, 16), dp(host, 24), dp(host, 16));
        TextView title = new TextView(a);
        title.setText(alt); title.setTextColor(Color.parseColor("#F3D27A")); title.setTextSize(18);
        top.addView(title);
        root.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(Color.argb(170, 0, 0, 0));
        bar.setPadding(dp(host, 16), dp(host, 12), dp(host, 16), dp(host, 20));
        bar.addView(actionRow(a, host, original, alt, galleryUri, () -> { d.dismiss(); if (afterDelete != null) afterDelete.run(); }, true));
        Button close = pill(a, host, "Close", false);
        close.setOnClickListener(v -> d.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(host, 8);
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        bar.addView(close, clp);
        root.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        d.setContentView(root);
        d.show();
        IO.execute(() -> {
            Bitmap b = null; String err = null;
            try { b = decodeFile(original, 2400); }
            catch (OutOfMemoryError e) { err = "The picture is too big to show."; }
            final Bitmap fb = b; final String fe = err;
            a.runOnUiThread(() -> {
                if (fb != null) { iv.setImageBitmap(fb); msg.setVisibility(View.GONE); }
                else { msg.setText(fe != null ? fe : "Couldn't open this picture."); }
            });
        });
    }

    static void saveOriginal(Activity a, Host host, File original, String alt, Uri galleryUri, View btn) {
        if (btn != null) btn.setEnabled(false);
        IO.execute(() -> {
            String done;
            try {
                if (original == null || !original.exists()) throw new Exception("The picture file is missing.");
                byte[] data = ChatStore.read(original);
                String mime = (data.length >= 3 && (data[0] & 0xFF) == 0xFF) ? "image/jpeg" : "image/png";
                String name = original.getName();
                boolean had = FluxPictures.find(a, name) != null || galleryUri != null;
                if (had && FluxPictures.find(a, name) != null) done = "Already in your Gallery, in Pictures/GreatSourceAI, at the original 1024 size.";
                else {
                    FluxPictures.saveOriginal(a, data, name, mime);   // original bytes, no upscaling
                    done = "Saved to your Gallery, in Pictures/GreatSourceAI, at the original 1024 size.";
                }
            } catch (Exception e) { done = "Couldn't save it: " + (e.getMessage() == null ? e.toString() : e.getMessage()); }
            final String m = done;
            a.runOnUiThread(() -> { if (btn != null) btn.setEnabled(true); Toast.makeText(a, m, Toast.LENGTH_SHORT).show(); });
        });
    }

    static void shareOriginal(Activity a, Host host, File original, Uri galleryUri) {
        IO.execute(() -> {
            try {
                Uri u = galleryUri != null ? galleryUri : FluxPictures.find(a, original != null ? original.getName() : "");
                if (u == null && original != null && original.exists()) {
                    byte[] data = ChatStore.read(original);
                    String mime = (data.length >= 3 && (data[0] & 0xFF) == 0xFF) ? "image/jpeg" : "image/png";
                    u = FluxPictures.saveOriginal(a, data, original.getName(), mime);
                }
                if (u == null) throw new Exception("Nothing to share");
                final Uri fu = u;
                a.runOnUiThread(() -> host.sharePicture(fu, original));
            } catch (Exception e) {
                a.runOnUiThread(() -> Toast.makeText(a, "Couldn't share: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }

    static void confirmDelete(Activity a, String what, Runnable yes) {
        new AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Delete this?")
                .setMessage("“" + what + "” will be deleted from Pictures/GreatSourceAI and from this chat. This can't be undone.")
                .setPositiveButton("Delete", (d, w) -> yes.run())
                .setNegativeButton("Cancel", null)
                .show();
    }
}
