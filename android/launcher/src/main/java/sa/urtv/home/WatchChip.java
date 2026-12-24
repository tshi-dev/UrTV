package sa.urtv.home;

import android.content.Context;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The pieces of «وقت المشاهدة» in the approved pictures' own px of 1920 x 1080 (24 Dec 2026): a wide calm box with a word and, under it, a smaller one; soft glass, and white with
 * dark ink under the focus. The sheet (WatchTimeActivity) and the moon's page (WatchOver) are made of these.
 */
final class WatchChip extends LinearLayout {
    static final int INK = 0xFF17150F, INK_SOFT = 0xFF5B5545, WHITE = 0xFFFFFDF6, SIDE = 0xB8FFFDF6, SOFT = 0xA8FFFDF6, GOLD = 0xFFEBC77F, FILL = 0x14FFFFFF;

    final TextView title, sub;
    private final int fill, line, radius;
    private Runnable onFocus;

    /** {@code w}: the box's width in real px, so its words are never cut (a long one gets smaller) */
    WatchChip(Context c, Ui ui, int w, String name, String small, float size, float smallSize, int fill, int line) {
        super(c);
        this.fill = fill;
        this.line = line;
        radius = ui.px(28);
        setOrientation(VERTICAL);
        setLayoutDirection(Dir.layout());
        setGravity(Gravity.CENTER);
        setId(View.generateViewId());
        setFocusable(true);
        setClickable(true);
        setPadding(ui.px(14), 0, ui.px(14), 0);
        title = ui.text(name, size, ui.medium, WHITE);
        ui.fit(title, w - ui.px(34));
        addView(title, new LayoutParams(-2, -2));
        sub = small == null ? null : ui.text(small, smallSize, ui.regular, SOFT);
        if (sub != null) { ui.fit(sub, w - ui.px(34)); addView(sub, new LayoutParams(-2, -2)); }
        setContentDescription(small == null ? name : name + S.sep() + small);
        dress(false);
    }

    WatchChip whenFocused(Runnable r) { onFocus = r; return this; }

    void dress(boolean has) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(has ? WHITE : fill);
        d.setCornerRadius(radius);
        if (!has && line != 0) d.setStroke(1, line);
        setBackground(d);
        title.setTextColor(has ? INK : WHITE);
        if (sub != null) sub.setTextColor(has ? INK_SOFT : SOFT);
    }

    @Override protected void onFocusChanged(boolean has, int dir, Rect from) {
        super.onFocusChanged(has, dir, from);
        dress(has);
        if (has && onFocus != null) onFocus.run();
    }

    /** the pictures' px on this screen, the TV's large font (1 to 1.3) and the faces */
    static final class Ui {
        final Context c;
        final Typeface display, medium, regular;
        final float big;
        final int screenH, screenW;

        Ui(Context c, Typeface display, Typeface medium, Typeface regular) {
            this.c = c;
            this.display = display;
            this.medium = medium;
            this.regular = regular;
            big = Math.max(1f, Math.min(1.3f, c.getResources().getConfiguration().fontScale));
            screenH = c.getResources().getDisplayMetrics().heightPixels;
            screenW = c.getResources().getDisplayMetrics().widthPixels;
        }

        int px(float v) { return CouchPlan.px(v, screenH); }

        TextView text(CharSequence s, float size, Typeface face, int color) {
            TextView t = new TextView(c);
            t.setText(s);
            t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * (size > 100 ? 1f : big));
            t.setTextColor(color);
            t.setTypeface(face);
            t.setSingleLine(true);
            t.setIncludeFontPadding(true);
            t.setTextDirection(Dir.text());
            return t;
        }

        /** one line, at most {@code w} wide: a longer one gets smaller, down to two thirds */
        void fit(TextView t, int w) {
            float size = t.getTextSize(), now = t.getPaint().measureText(t.getText().toString());
            if (w > 0 && now > w) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(size * 0.66f, size * w / now * 0.985f));
        }
    }

    /** the focus now, or as soon as the view has its place (a view with no size yet cannot take it) */
    static void focus(final View v) {
        if (v.requestFocus()) return;
        v.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
            @Override public void onLayoutChange(View w, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (r - l <= 0) return;
                w.removeOnLayoutChangeListener(this);
                w.post(w::requestFocus);
            }
        });
    }

    /** the remote's arrows by hand, in a row from the start side: a right to left layout looks for the focus the other way round */
    static void row(View up, View down, View... row) {
        for (int i = 0; i < row.length; i++) {
            View before = row[Math.max(0, i - 1)], after = row[Math.min(row.length - 1, i + 1)];
            row[i].setNextFocusLeftId((Dir.rtl() ? after : before).getId());
            row[i].setNextFocusRightId((Dir.rtl() ? before : after).getId());
            row[i].setNextFocusUpId((up == null ? row[i] : up).getId());
            row[i].setNextFocusDownId((down == null ? row[i] : down).getId());
        }
    }
}
