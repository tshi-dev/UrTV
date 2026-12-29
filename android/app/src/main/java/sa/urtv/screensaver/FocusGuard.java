package sa.urtv.screensaver;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;

/**
 * 4.4 the net under every screen of this app on Android 8.0, the one version whose focus search can go round for ever (FocusLoop): before a key goes to a
 * window, a circle in the focused view's chain is cut, so the framework finds the next place by where things are, as Android 8.1 and later do. Every activity
 * by itself (start), a dialog through dialog(), a popup (it has no window of its own to listen to) through box() or frame(). On any other Android nothing is wrapped.
 * The same file in both apps.
 */
public final class FocusGuard {
    private FocusGuard() { }

    static final boolean ON = Build.VERSION.SDK_INT == Build.VERSION_CODES.O;

    /** from the Application: every activity's window, before its own onCreate builds anything */
    static void start(Application app) {
        if (!ON) return;
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) { window(a.getWindow()); }
            @Override public void onActivityStarted(Activity a) { }
            @Override public void onActivityResumed(Activity a) { }
            @Override public void onActivityPaused(Activity a) { }
            @Override public void onActivityStopped(Activity a) { }
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            @Override public void onActivityDestroyed(Activity a) { }
        });
    }

    /** a dialog as it is made or shown */
    public static <D extends Dialog> D dialog(D d) {
        if (ON && d != null) window(d.getWindow());
        StrayNet.dialog(d);   // R-1482
        return d;
    }

    /** a popup's own outer frame, its keys looked at first */
    static FrameLayout frame(Context c) {
        FrameLayout f = !ON ? new FrameLayout(c) : new FrameLayout(c) {
            @Override public boolean dispatchKeyEvent(KeyEvent e) { key(getRootView(), e); return super.dispatchKeyEvent(e); }
        };
        StrayNet.view(f);
        return f;
    }

    /** what a PopupWindow is given to show */
    static View box(View v) {
        if (!ON) { StrayNet.view(v); return v; }
        FrameLayout f = frame(v.getContext());
        f.setBackground(v.getBackground());   // the popup's shadow takes its shape from the view it was given
        v.setBackground(null);
        f.addView(v);
        return f;
    }

    /** the window's own answers stay as they are; its keys are looked at first */
    private static void window(Window w) {
        final Window.Callback cb = w == null ? null : w.getCallback();
        if (cb == null || Proxy.isProxyClass(cb.getClass())) return;
        w.setCallback((Window.Callback) Proxy.newProxyInstance(FocusGuard.class.getClassLoader(), new Class<?>[] {Window.Callback.class}, (p, m, args) -> {
            if ("dispatchKeyEvent".equals(m.getName())) key(w.peekDecorView(), (KeyEvent) args[0]);
            try { return m.invoke(cb, args); } catch (InvocationTargetException e) { throw e.getCause(); }
        }));
    }

    /** before a key: a circle is cut at the focused view for this key only (its id is put back once the key is done) */
    public static void key(View root, KeyEvent e) {
        if (!ON || root == null || e == null) return;
        final int dir = FocusLoop.direction(e.getKeyCode(), e.getAction());
        final View f = dir == 0 ? null : root.findFocus();
        if (f == null || !FocusLoop.circles(root, f, dir)) return;
        final int was = FocusLoop.id(f, dir);
        FocusLoop.id(f, dir, View.NO_ID);
        f.post(() -> { if (FocusLoop.id(f, dir) == View.NO_ID) FocusLoop.id(f, dir, was); });   // the window's whole answer to a key is one message: this one comes after it
        Log.w("UrTVFocus", "a circle was cut, direction " + dir);
    }
}
