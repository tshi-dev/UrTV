package sa.urtv.screensaver;

import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 4.4 «مكان جلوسك» in the games: a game's page is drawn on 1920 x 1080 with a box for every word, so nothing is moved; a word grows inside its own box as
 * far as the box allows with the same number of lines, up to the person's step. The words of one row and one size (the choices, the keys) grow by one number,
 * the smallest of theirs. Only for who sits far: at the usual place and nearer nothing here runs, the page is what it was.
 */
final class GameLetters {
    private GameLetters() { }

    private static final float STEP = 0.05f, ROOM = 0.94f, BLOCK = 0.88f;   // a word may change under us by a digit or two: a little of the box stays free

    static void grow(ViewGroup root, String sit) {
        float most = SitSize.words(sit);
        if (most <= 1f) return;
        Map<String, List<TextView>> rows = new HashMap<>();
        collect(root, rows);
        grow(rows, most);
    }

    /** R-1762: … of the views that came anew on a page whose other words have grown already (they would grow twice) */
    static void grow(List<View> fresh, String sit) {
        float most = SitSize.words(sit);
        if (most <= 1f) return;
        Map<String, List<TextView>> rows = new HashMap<>();
        for (View v : fresh) one(v, rows);
        grow(rows, most);
    }

    private static void grow(Map<String, List<TextView>> rows, float most) {
        for (List<TextView> row : rows.values()) {
            float f = most;
            for (TextView v : row) f = Math.min(f, room(v, f));
            if (f > 1f) for (TextView v : row) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, v.getTextSize() * f);
        }
    }

    private static void collect(ViewGroup g, Map<String, List<TextView>> rows) {
        for (int i = 0; i < g.getChildCount(); i++) one(g.getChildAt(i), rows);
    }

    private static void one(View v, Map<String, List<TextView>> rows) {
        if (v instanceof ViewGroup) { collect((ViewGroup) v, rows); return; }
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (!(v instanceof TextView) || p == null || p.width <= 0 || p.height <= 0 || ((TextView) v).length() == 0) return;   // a word with a box of its own only
        String key = Math.round(((TextView) v).getTextSize()) + "|" + p.height;
        List<TextView> row = rows.get(key);
        if (row == null) rows.put(key, row = new ArrayList<TextView>());
        row.add((TextView) v);
    }

    /** the largest step up to {@code most} at which the word stands in its box with the lines it had; its size is as it was after */
    private static float room(TextView v, float most) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        float size = v.getTextSize(), f = most;
        int w = p.width - v.getPaddingLeft() - v.getPaddingRight(), h = p.height - v.getPaddingTop() - v.getPaddingBottom(), lines = lay(v, p);
        for (; f > 1f; f -= STEP) {
            v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * f);
            if (lay(v, p) > lines || v.getLayout() == null || v.getLayout().getHeight() > h) continue;
            float wide = 0;
            for (int i = 0; i < v.getLineCount(); i++) wide = Math.max(wide, v.getLayout().getLineWidth(i));
            if (wide <= w * (v.getBackground() != null ? BLOCK : ROOM) && whole(v, p.height)) break;
        }
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        return Math.max(1f, f);
    }

    /** the ink itself inside the box: the tail of «ع» goes under its line, and the box cuts there */
    private static boolean whole(TextView v, int height) {
        android.text.Layout l = v.getLayout();
        int stand = v.getGravity() & android.view.Gravity.VERTICAL_GRAVITY_MASK, free = height - v.getPaddingTop() - v.getPaddingBottom() - l.getHeight();
        int top = v.getPaddingTop() + (stand == android.view.Gravity.CENTER_VERTICAL ? free / 2 : stand == android.view.Gravity.BOTTOM ? free : 0), last = l.getLineCount() - 1;
        String s = l.getText().toString();
        android.graphics.Rect ink = new android.graphics.Rect();
        v.getPaint().getTextBounds(s, l.getLineStart(last), l.getLineEnd(last), ink);
        return top + l.getLineBaseline(last) + ink.bottom <= height;
    }

    private static int lay(TextView v, ViewGroup.LayoutParams p) {
        v.measure(View.MeasureSpec.makeMeasureSpec(p.width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(p.height, View.MeasureSpec.EXACTLY));
        return v.getLineCount();
    }
}
