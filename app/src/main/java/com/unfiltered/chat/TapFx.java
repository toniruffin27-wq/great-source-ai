package com.unfiltered.chat;

import android.graphics.Rect;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * v1.0.8: one place for tap feedback. Any clickable view in a window it is attached to gets a visible pressed state
 * (shrinks a little and darkens) and a light haptic tick on release (performHapticFeedback respects the system haptics
 * setting). Text fields and scrolling gestures are left alone. No view needs its own code.
 */
final class TapFx {
    private TapFx() {}

    /** Wraps the window's callback so touches are seen first; everything is passed on unchanged. */
    static void attach(final Window w) {
        if (w == null) return;
        final Window.Callback orig = w.getCallback();
        if (orig == null || Proxy.isProxyClass(orig.getClass())) return;
        final State st = new State(ViewConfiguration.get(w.getContext()).getScaledTouchSlop());
        Window.Callback proxy = (Window.Callback) Proxy.newProxyInstance(Window.Callback.class.getClassLoader(), new Class<?>[]{Window.Callback.class},
                new InvocationHandler() {
                    @Override public Object invoke(Object p, Method m, Object[] a) throws Throwable {
                        if ("dispatchTouchEvent".equals(m.getName()) && a != null && a.length == 1 && a[0] instanceof MotionEvent) {
                            try { st.see(w.getDecorView(), (MotionEvent) a[0]); } catch (Throwable ignored) {}
                        }
                        try { return m.invoke(orig, a); } catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause() != null ? e.getCause() : e; }
                    }
                });
        w.setCallback(proxy);
    }

    private static final class State {
        final int slop;
        View pressed; float downX, downY;
        State(int slop) { this.slop = slop; }

        void see(View decor, MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    release(false);
                    View v = find(decor, ev.getRawX(), ev.getRawY());
                    if (v != null) { pressed = v; downX = ev.getRawX(); downY = ev.getRawY(); down(v); }
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (pressed != null && (Math.abs(ev.getRawX() - downX) > slop || Math.abs(ev.getRawY() - downY) > slop)) release(false);
                    break;
                case MotionEvent.ACTION_UP:
                    release(true);
                    break;
                case MotionEvent.ACTION_CANCEL:
                    release(false);
                    break;
                default: break;
            }
        }

        void release(boolean tick) {
            View v = pressed;
            pressed = null;
            if (v == null) return;
            up(v);
            if (tick) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }

    private static void down(View v) {
        v.animate().cancel();
        v.animate().scaleX(0.94f).scaleY(0.94f).alpha(0.72f).setDuration(70).start();
    }

    private static void up(View v) {
        v.animate().cancel();
        v.animate().scaleX(1f).scaleY(1f).alpha(v.isEnabled() ? 1f : 0.5f).setDuration(110).start();
    }

    /** Deepest visible, enabled, clickable view under the point (not a text field, not a whole scroll area). */
    static View find(View root, float rawX, float rawY) {
        if (root == null || root.getVisibility() != View.VISIBLE) return null;
        int[] loc = new int[2];
        root.getLocationOnScreen(loc);
        Rect r = new Rect(loc[0], loc[1], loc[0] + root.getWidth(), loc[1] + root.getHeight());
        if (!r.contains((int) rawX, (int) rawY)) return null;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View hit = find(g.getChildAt(i), rawX, rawY);
                if (hit != null) return hit;
            }
        }
        if (root instanceof EditText) return null;
        if (root.isClickable() && root.isEnabled() && root.getWidth() < root.getRootView().getWidth() * 0.9f) return root;
        return null;
    }
}
