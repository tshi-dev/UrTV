package sa.urtv.home;

import android.graphics.Rect;
import android.view.View;

/**
 * docs/design/LAYOUT.md's check on a real screen (.github/layout/measure.py, the Layout shots workflow): a debug build logs where the home's blocks are
 * and where the focused view is drawn, tag UrTVLayout, so the emulator's run measures them (one left and one right edge, nothing outside its container).
 * A release build logs nothing (BuildConfig.DEBUG). Positions only: never a name, a city or anything of the person's.
 */
final class LayoutProbe {
    private LayoutProbe() { }

    static final String TAG = "UrTVLayout";

    private static final java.util.Map<String, String> said = new java.util.HashMap<>();

    /** a new home screen (its activity made again): every block is said again once */
    static void reset() { said.clear(); }

    /** a block's rect in the window, logged when it changed */
    static void block(String name, int l, int t, int r, int b) {
        if (!BuildConfig.DEBUG || r <= l || b <= t) return;
        String line = "block " + name + " " + l + " " + t + " " + r + " " + b;
        if (line.equals(said.put(name, line))) return;
        android.util.Log.i(TAG, line);
    }

    /** a view's drawn rect (its scale about its pivot and its translation counted) in the window */
    static Rect drawn(View v) {
        int[] at = new int[2];
        v.getLocationInWindow(at);   // the location already counts the view's own translation, not its scale
        float sx = v.getScaleX(), sy = v.getScaleY(), px = v.getPivotX(), py = v.getPivotY(), w = v.getWidth(), h = v.getHeight();
        return new Rect(Math.round(at[0] + px - px * sx), Math.round(at[1] + py - py * sy), Math.round(at[0] + px + (w - px) * sx), Math.round(at[1] + py + (h - py) * sy));
    }

    static void block(String name, View v) {
        if (!BuildConfig.DEBUG || v == null || !v.isShown() || v.getWidth() == 0) return;
        Rect r = drawn(v);
        block(name, r.left, r.top, r.right, r.bottom);
    }

    /** the cards a frosted page shows (CardFrost), as one block */
    static void frost(CardFrost f) {
        if (!BuildConfig.DEBUG || f == null) return;
        int[][] cs = f.cardsInWindow();
        if (cs.length == 0) return;
        int l = Integer.MAX_VALUE, t = Integer.MAX_VALUE, r = Integer.MIN_VALUE, b = Integer.MIN_VALUE;
        for (int[] c : cs) { l = Math.min(l, c[0]); t = Math.min(t, c[1]); r = Math.max(r, c[2]); b = Math.max(b, c[3]); }
        block("cards:" + f.id, l, t, r, b);
    }

    /** the focused view as drawn, and the container it must stay inside; logged after its focus move has settled */
    static void focus(String name, View v, View container) {
        if (!BuildConfig.DEBUG || v == null || container == null) return;
        v.postDelayed(() -> {
            if (!v.hasFocus() || !v.isShown()) return;
            Rect r = drawn(v), p = drawn(container);
            android.util.Log.i(TAG, "focus " + name + " " + r.left + " " + r.top + " " + r.right + " " + r.bottom + " in " + p.left + " " + p.top + " " + p.right + " " + p.bottom);
        }, 700);
    }
}
