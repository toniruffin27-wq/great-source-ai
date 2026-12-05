package com.unfiltered.chat;

import android.content.DialogInterface;
import android.view.View;

/**
 * v1.0.9: a full-screen page inside the app (Settings, Brain, Manual, About, All chats, ...), replacing the big dialogs.
 * It slides in from the right, Back slides it out, and it hides under the app lock. Small yes/no prompts stay dialogs.
 * Implements DialogInterface so the old (dialog, which) button listeners keep working unchanged.
 */
public final class Page implements DialogInterface {
    /** Same shape as AlertDialog.Builder for the parts the app uses. */
    public static final class Builder {
        final String title;
        View view;
        boolean fill;                       // the view manages its own scrolling and should fill the page
        CharSequence[] items;
        DialogInterface.OnClickListener itemsListener;
        String pos, neg, neu;
        DialogInterface.OnClickListener posL, negL, neuL;
        DialogInterface.OnDismissListener onDismiss;

        public Builder(String title) { this.title = title; }
        public Builder setView(View v) { view = v; return this; }
        public Builder fill() { fill = true; return this; }
        public Builder setItems(CharSequence[] it, DialogInterface.OnClickListener l) { items = it; itemsListener = l; return this; }
        public Builder setPositiveButton(CharSequence t, DialogInterface.OnClickListener l) { pos = String.valueOf(t); posL = l; return this; }
        public Builder setNegativeButton(CharSequence t, DialogInterface.OnClickListener l) { neg = String.valueOf(t); negL = l; return this; }
        public Builder setNeutralButton(CharSequence t, DialogInterface.OnClickListener l) { neu = String.valueOf(t); neuL = l; return this; }
        public Builder setOnDismissListener(DialogInterface.OnDismissListener l) { onDismiss = l; return this; }
    }

    interface Closer { void close(Page p, boolean animate); }

    final String title;
    View root;
    private final Closer closer;
    DialogInterface.OnDismissListener onDismiss;
    boolean closed;

    Page(String title, Closer closer) { this.title = title; this.closer = closer; }

    @Override public void dismiss() { if (!closed) closer.close(this, true); }
    @Override public void cancel() { dismiss(); }
    public boolean isShowing() { return !closed; }
}
