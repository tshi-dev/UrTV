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

    /** LAYOUT.md §8: what a dock tile is drawn from: "art" (its banner or icon), "monogram" (it has none), "default" (the system's robot: a rule broken) */
    static void tile(int index, String what) {
        if (!BuildConfig.DEBUG) return;
        String line = "tile " + index + " " + what;
        if (line.equals(said.put("tile" + index, line))) return;
        android.util.Log.i(TAG, line);
    }

    /**
     * LAYOUT.md §6: the big clock's contrast against what is behind it, as the screen shows it (the window's pixels, PixelCopy): the mean luminance of the
     * digits' own pixels (the big clock's digitMask) against the mean of the rest of their box, as WCAG's ratio. Logged as "clock <ratio>"; ≥ 3 is the rule.
     */
    /** the digits' mask as the clock draws them now (asked when the copy is taken, so a new minute never pairs its mask with the old digits) */
    interface Mask { android.graphics.Bitmap get(); }

    static void clockContrast(android.app.Activity a, View clock, Mask digits, int[] box) {
        if (!BuildConfig.DEBUG || clock == null || android.os.Build.VERSION.SDK_INT < 26 || !clock.isShown() || box == null) return;
        clock.postDelayed(() -> copyClock(a, clock, digits.get(), box), 800);   // after the frame that drew them has reached the screen
    }

    private static void copyClock(android.app.Activity a, View clock, android.graphics.Bitmap mask, int[] box) {
        if (mask == null || !clock.isShown()) return;
        int[] at = new int[2];
        clock.getLocationInWindow(at);
        android.graphics.Bitmap shot;
        try { shot = android.graphics.Bitmap.createBitmap(clock.getWidth(), clock.getHeight(), android.graphics.Bitmap.Config.ARGB_8888); }
        catch (OutOfMemoryError e) { return; }
        android.graphics.Rect src = new android.graphics.Rect(at[0], at[1], at[0] + clock.getWidth(), at[1] + clock.getHeight());
        try {
            android.view.PixelCopy.request(a.getWindow(), src, shot, r -> {
                if (r != android.view.PixelCopy.SUCCESS) return;
                // the digits' own pixels against the band of the picture right round them (within RING px of a digit): what the eye reads a glyph's edge
                // against, not the far corners of the box (a building there is no part of the digits' ground)
                double in = 0, out = 0;
                int ni = 0, no = 0;
                int w = shot.getWidth(), h = shot.getHeight();
                for (int y = Math.max(0, box[1]); y < Math.min(h, box[3]); y += 2) for (int x = Math.max(0, box[0]); x < Math.min(w, box[2]); x += 2) {
                    int al = android.graphics.Color.alpha(mask.getPixel(x, y));
                    if (al > 200) { in += lum(shot.getPixel(x, y)); ni++; continue; }
                    if (al != 0) continue;
                    boolean near = false;
                    for (int k = 0; k < RING_OFF.length && !near; k += 2) {
                        int xx = x + RING_OFF[k], yy = y + RING_OFF[k + 1];
                        near = xx >= 0 && yy >= 0 && xx < w && yy < h && android.graphics.Color.alpha(mask.getPixel(xx, yy)) > 200;
                    }
                    if (near) { out += lum(shot.getPixel(x, y)); no++; }
                }
                if (ni == 0 || no == 0) return;
                double li = in / ni, lo = out / no, ratio = (Math.max(li, lo) + 0.05) / (Math.min(li, lo) + 0.05);
                android.util.Log.i(TAG, "clock " + String.format(java.util.Locale.US, "%.2f %.3f %.3f", ratio, li, lo));
            }, new android.os.Handler(android.os.Looper.getMainLooper()));
        } catch (RuntimeException ignored) { }
    }

    /** the ring round the digits: points at RING (12 px) in 16 directions */
    static final int RING = 12;
    private static final int[] RING_OFF = ring();
    private static int[] ring() {
        int[] o = new int[32];
        for (int i = 0; i < 16; i++) { double a = i * Math.PI / 8; o[2 * i] = (int) Math.round(RING * Math.cos(a)); o[2 * i + 1] = (int) Math.round(RING * Math.sin(a)); }
        return o;
    }

    /** WCAG relative luminance of an sRGB colour */
    static double lum(int c) {
        double r = lin(android.graphics.Color.red(c)), g = lin(android.graphics.Color.green(c)), b = lin(android.graphics.Color.blue(c));
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double lin(int v) { double c = v / 255.0; return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4); }

    /**
     * LAYOUT.md §3 (a user on 4.4 beta: «الخط كبير يضيع جزء من النص في المستطيل»): every word on the screen is whole at the TV's large font. A shown
     * TextView whose text is cut is logged as "clip <class> l t r b": ended with «…» (getEllipsisCount), more lines than it may show, or taller than its box.
     */
    static void clipped(View root) {
        if (!BuildConfig.DEBUG || root == null) return;
        java.util.ArrayDeque<View> q = new java.util.ArrayDeque<>();
        q.add(root);
        while (!q.isEmpty()) {
            View v = q.poll();
            if (v.getVisibility() != View.VISIBLE || v.getAlpha() == 0f) continue;
            if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) q.add(g.getChildAt(i)); continue; }
            if (!(v instanceof android.widget.TextView) || !v.isShown() || v.getWidth() == 0 || v.getHeight() == 0) continue;
            String why = clipOf((android.widget.TextView) v);
            if (why == null) continue;
            Rect r = drawn(v);
            String line = "clip " + v.getClass().getSimpleName() + ":" + why + " " + r.left + " " + r.top + " " + r.right + " " + r.bottom;
            if (line.equals(said.put("clip" + r.left + "," + r.top, line))) continue;
            android.util.Log.i(TAG, line);
        }
    }

    /** why a TextView's text is cut, or null when it is whole */
    static String clipOf(android.widget.TextView t) {
        android.text.Layout l = t.getLayout();
        if (l == null || t.getText().length() == 0) return null;
        for (int i = 0; i < l.getLineCount(); i++) if (l.getEllipsisCount(i) > 0) return "ellipsis";
        if (t.getMaxLines() > 0 && t.getMaxLines() < Integer.MAX_VALUE && l.getLineCount() > t.getMaxLines()) return "lines";
        if (l.getHeight() + t.getCompoundPaddingTop() + t.getCompoundPaddingBottom() > t.getHeight() + 2) return "height";
        return null;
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
