package sa.urtv.home;

import android.app.Activity;
import android.content.Context;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;

/**
 * R-1725, the picture that stood still (the owner's TV, 21 Nov and 30 Dec 2026, Android 14): the TV slept while an app was in front, our home's process was asleep behind it, and Android's «the screen
 * is on again» never reached the home's window. That window then believes the screen is off and draws nothing at all: the keys work, the picture is the first frame of the return, without end
 * (dumpsys: mLastPerformDrawFailedReason=screen_off). No redraw helps, for Android refuses each one. A window made new asks the display itself.
 *
 * What the window believes is told to every view of it (View.onScreenStateChanged), so this view of no size knows it. Believed off, while the TV is on, twice in a row: BlindRule says make it new.
 */
final class ScreenTold extends View {
    private boolean off;

    private ScreenTold(Context c) {
        super(c);
        setWillNotDraw(true);
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** into the window's own frame, so that a page set anew does not take it away */
    static ScreenTold in(Activity a) {
        ScreenTold v = new ScreenTold(a);
        ((ViewGroup) a.getWindow().getDecorView()).addView(v, new ViewGroup.LayoutParams(0, 0));
        return v;
    }

    /** a window made now takes the display's state of now; Android tells only what changes after that */
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        off = displayOff();
    }

    @Override public void onScreenStateChanged(int state) {
        super.onScreenStateChanged(state);
        off = state == SCREEN_STATE_OFF;
    }

    /** the window believes in a dark screen while the TV is on */
    boolean blind() { return BlindRule.blind(off, isAttachedToWindow(), displayOff(), NetGateAndroid.displayOn(getContext())); }

    private boolean displayOff() {
        Display d = getDisplay();
        return d != null && d.getState() == Display.STATE_OFF;
    }
}
