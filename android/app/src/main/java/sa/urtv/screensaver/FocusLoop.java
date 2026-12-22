package sa.urtv.screensaver;

import android.view.KeyEvent;
import android.view.View;
import android.view.ViewParent;

/**
 * 4.4 (Android 8.0, the remote dead): FocusFinder.findNextUserSpecifiedFocus of Android 8.0 goes from the focused view to its nextFocusUpId (Down, Left,
 * Right), on to that view's own one, and so on until one is shown and focusable. It never asks whether it goes round: a chain that ends in a circle of
 * hidden or closed views (one that points to itself is enough) holds the main thread for ever. Android 8.1 and later see the circle and give up the
 * chain. This walks the same chain the same way (nearest view with the id first, shown, focusable, touch mode) and says so before the framework does.
 *
 * One walk from the window's root is enough: ScrollView and ListView search from themselves, and their chain is the beginning of this one.
 * No allocation. The same file in both apps (tests/focus_loop_test.py runs it against Android 8.0's own FocusFinder).
 */
final class FocusLoop {
    private FocusLoop() { }

    /** the way the framework searches for this key, 0: it does not. OK on a text field's keyboard goes down on the key's release (TextView.onKeyUp) */
    static int direction(int keyCode, int action) {
        if (keyCode == KeyEvent.KEYCODE_ENTER) return View.FOCUS_DOWN;
        if (action != KeyEvent.ACTION_DOWN) return 0;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP: return View.FOCUS_UP;
            case KeyEvent.KEYCODE_DPAD_DOWN: return View.FOCUS_DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT: return View.FOCUS_LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return View.FOCUS_RIGHT;
            case KeyEvent.KEYCODE_TAB: return View.FOCUS_FORWARD;
            default: return 0;
        }
    }

    static int id(View v, int dir) {
        switch (dir) {
            case View.FOCUS_UP: return v.getNextFocusUpId();
            case View.FOCUS_DOWN: return v.getNextFocusDownId();
            case View.FOCUS_LEFT: return v.getNextFocusLeftId();
            case View.FOCUS_RIGHT: return v.getNextFocusRightId();
            case View.FOCUS_FORWARD: return v.getNextFocusForwardId();
            default: return View.NO_ID;
        }
    }

    static void id(View v, int dir, int id) {
        switch (dir) {
            case View.FOCUS_UP: v.setNextFocusUpId(id); break;
            case View.FOCUS_DOWN: v.setNextFocusDownId(id); break;
            case View.FOCUS_LEFT: v.setNextFocusLeftId(id); break;
            case View.FOCUS_RIGHT: v.setNextFocusRightId(id); break;
            case View.FOCUS_FORWARD: v.setNextFocusForwardId(id); break;
            default: break;
        }
    }

    /** whether Android 8.0 would go round for ever from this view this way (the check of Android 8.1: a second walker at half the speed) */
    static boolean circles(View root, View focused, int dir) {
        View v = next(root, focused, dir), slow = v;
        boolean step = false;
        while (v != null) {
            if (v.isFocusable() && v.getVisibility() == View.VISIBLE && (!v.isInTouchMode() || v.isFocusableInTouchMode())) return false;
            v = next(root, v, dir);
            if (step) slow = next(root, slow, dir);
            step = !step;
            if (v == slow && v != null) return true;
        }
        return false;
    }

    /** View.findUserSetNextFocus: the view with the id that is nearest, looked for in the view itself, then in each parent up to the root */
    private static View next(View root, View v, int dir) {
        int id = id(v, dir);
        if (id == View.NO_ID) return null;
        for (View at = v; ; ) {
            View hit = at.findViewById(id);
            if (hit != null || at == root) return hit;
            ViewParent p = at.getParent();
            if (!(p instanceof View)) return null;
            at = (View) p;
        }
    }
}
