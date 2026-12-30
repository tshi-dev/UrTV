package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;

/**
 * R-1725, the picture that stood still (the owner's TV, 21 Nov and 30 Dec 2026, Android 14): the TV slept while an app was in front, our home's process was asleep behind it, and Android's «the screen
 * is on again» never reached the home's window. That window then believes the screen is off and draws nothing at all: the keys work, the picture is the first frame of the return, without end
 * (dumpsys: mLastPerformDrawFailedReason=screen_off). No redraw helps, for Android refuses each one, and recreate() alone does not either: on Android 8 and 10 to 14 the window of a screen in
 * front is kept for the new one (ActivityThread, preserveWindow), and its belief with it. So anew() takes the window out and puts it in again first: a window put in asks the display itself.
 *
 * What the window believes is told to every view of it (View.onScreenStateChanged), so this view of no size knows it. Believed off, while the TV is on, twice in a row: BlindRule says make it new.
 */
final class ScreenTold extends View {
    private boolean off;
    /** what the home's last window was told: a home built again in a window that Android kept (recreate()) is told nothing anew */
    private static boolean last;
    private boolean kept;

    private ScreenTold(Context c) {
        super(c);
        setWillNotDraw(true);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** into the window's own frame, so that a page set anew does not take it away */
    static ScreenTold in(Activity a) {
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        for (int i = 0; i < decor.getChildCount(); i++) if (decor.getChildAt(i) instanceof ScreenTold) return (ScreenTold) decor.getChildAt(i);   // one that Android left in a window it kept: what it was told still holds
        ScreenTold v = new ScreenTold(a.getApplicationContext());   // it outlives the home it was made for
        v.kept = decor.isAttachedToWindow();   // before the home's first frame only a window that was kept is there already
        decor.addView(v, new ViewGroup.LayoutParams(0, 0));
        return v;
    }

    /** a window made now takes the display's state of now, a kept one still believes what it was told; Android tells only what changes after that */
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        tell(kept ? last : displayOff());
        kept = false;
    }

    private void tell(boolean dark) { off = last = dark; }

    @Override public void onScreenStateChanged(int state) {
        super.onScreenStateChanged(state);
        tell(state == SCREEN_STATE_OFF);
    }

    /** the window believes in a dark screen while the TV is on */
    boolean blind() { return BlindRule.blind(off, isAttachedToWindow(), displayOff(), NetGateAndroid.displayOn(getContext())); }

    /** the window out and in again, then the screen built again in it (the old views have been taken out once, so none of them is trusted) */
    static void anew(Activity a) {
        WindowManager wm = a.getWindowManager();
        View decor = a.getWindow().getDecorView();
        boolean out = false;
        try {
            wm.removeViewImmediate(decor);
            out = true;
            wm.addView(decor, a.getWindow().getAttributes());
        } catch (RuntimeException e) {
            android.util.Log.w("UrTVHome", "the window was not put in again", e);
            if (out) { android.os.Process.killProcess(android.os.Process.myPid()); return; }   // out and not in: Android still counts on it, so finish() would crash; a home that ends in front is started again by Android, in a new window
        }
        a.recreate();
    }

    private boolean displayOff() {
        Display d = getDisplay();
        return d != null && d.getState() == Display.STATE_OFF;
    }
}
