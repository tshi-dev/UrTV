package sa.urtv.home;

import android.app.Activity;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * R-1560: the one builder of the home's small menus: the app's (AppOptions), the card's and the hidden apps' list (MainActivity). A sign and one line in
 * every row; the box is as wide as its longest line and its pads and grows with the letters (OptionsFit). The focus is one solid block of the look. More rows
 * than the screen holds: they scroll, the focused one always seen. Under the rows there may be small buttons with a sign only (the app's ★ and ⓘ).
 */
final class MenuBox {
    private MenuBox() { }

    /** dp at the usual letters: the approved menu (Team-Runs menus.png, 29 Dec 2026), halved */
    static final int PAD = 10, GAP = 4, SIGN_PAD = 18, END_PAD = 30, SIGN = 18, SIGN_GAP = 11, RADIUS = 6, BOX_RADIUS = 16, OFF = 12, MARGIN = 16, TEXT_SP = 15;

    /** one row, or one small button: its sign, its words (a small button's are for the screen reader), what it does; {@code lit}: the sign in the accent */
    static final class Line {
        final int icon;
        final String label;
        final Runnable action;
        final boolean lit;
        Line(int icon, String label, Runnable action) { this(icon, label, action, false); }
        Line(int icon, String label, Runnable action, boolean lit) { this.icon = icon; this.label = label; this.action = action; this.lit = lit; }
    }

    /**
     * Shows the menu for {@code on} (as it is seen: {@code scale} times its size) and gives the window, which the caller closes when the page goes; the row
     * {@code at} has the focus. {@code inside}: at the reading start inside a card too large to have a box over it (the football look's).
     */
    static PopupWindow show(Activity a, View on, float scale, GlassStyle.Look l, Typeface face, List<Line> lines, List<Line> small, int at, boolean inside) {
        final float d = a.getResources().getDisplayMetrics().density, k = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, TEXT_SP, a.getResources().getDisplayMetrics()) / (TEXT_SP * d);
        final int dialog = GlassStyle.over(l.dialog, l.base), pad = px(PAD, d), gap = px(GAP, d);   // opaque: the box lies over the photo and the apps
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setLayoutDirection(Dir.layout());
        list.setPadding(pad, pad, pad, pad);

        final PopupWindow[] pw = new PopupWindow[1];
        final long opened = SystemClock.uptimeMillis();
        final boolean[] fresh = {false};   // the press that opened it is still held: its release and its repeats are not a choice
        final View.OnKeyListener held = (v, code, e) -> {
            if (code != KeyEvent.KEYCODE_DPAD_CENTER && code != KeyEvent.KEYCODE_ENTER && code != KeyEvent.KEYCODE_NUMPAD_ENTER) return false;
            if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && (e.getDownTime() == 0 || e.getDownTime() >= opened)) fresh[0] = true;
            return !fresh[0] || e.getRepeatCount() > 0;
        };

        List<View> rows = new ArrayList<>(), buttons = new ArrayList<>();
        int widest = 0, line = 0;
        for (Line one : lines) {
            LinearLayout r = row(a, d, k, l, dialog, face, one);
            TextView t = (TextView) r.getChildAt(1);
            Paint.FontMetricsInt fm = t.getPaint().getFontMetricsInt();
            line = Math.max(line, fm.descent - fm.ascent);
            widest = Math.max(widest, (int) Math.ceil(t.getPaint().measureText(t.getText().toString())) + px(SIGN_PAD + END_PAD + SIGN_GAP, d) + px(SIGN * k, d) + 2);
            rows.add(r);
        }
        final int rowH = OptionsFit.rowHeight(k, d, line, px(8, d));
        for (int i = 0; i < rows.size(); i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, rowH);
            if (i > 0) lp.topMargin = gap;
            list.addView(rows.get(i), lp);
        }
        if (!small.isEmpty()) {
            LinearLayout pair = new LinearLayout(a);
            pair.setLayoutDirection(Dir.layout());
            for (Line one : small) {
                View b = button(a, d, k, l, dialog, one);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, rowH, 1f);
                if (!buttons.isEmpty()) lp.setMarginStart(gap);
                buttons.add(b);
                pair.addView(b, lp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, rowH);
            if (!rows.isEmpty()) lp.topMargin = gap;
            list.addView(pair, lp);
        }
        for (int i = 0; i < rows.size() + buttons.size(); i++) {
            View v = i < rows.size() ? rows.get(i) : buttons.get(i - rows.size());
            Line one = i < rows.size() ? lines.get(i) : small.get(i - rows.size());
            v.setContentDescription(S.tv(one.label));
            v.setOnKeyListener(held);
            v.setOnClickListener(x -> { if (pw[0] != null) pw[0].dismiss(); if (one.action != null) one.action.run(); });
        }
        walk(rows, buttons);

        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.setSmoothScrollingEnabled(false);
        scroll.setFadingEdgeLength(0);
        GradientDrawable ground = new GradientDrawable();
        ground.setCornerRadius(px(BOX_RADIUS, d));
        ground.setColor(dialog);
        scroll.setBackground(ground);
        scroll.setClipToOutline(true);
        scroll.addView(list, new FrameLayout.LayoutParams(-1, -2));

        View root = a.getWindow().getDecorView();
        int screenW = root.getWidth() > 0 ? root.getWidth() : a.getResources().getDisplayMetrics().widthPixels, screenH = root.getHeight() > 0 ? root.getHeight() : a.getResources().getDisplayMetrics().heightPixels;
        int count = rows.size() + (buttons.isEmpty() ? 0 : 1), h = 2 * pad + count * rowH + Math.max(0, count - 1) * gap, margin = px(MARGIN, d);
        int w = OptionsFit.width(Math.max(widest, buttons.size() * rowH + Math.max(0, buttons.size() - 1) * gap) + 2 * pad, screenW, margin);
        int[] p = new int[2];
        ((View) on.getParent()).getLocationInWindow(p);
        float cx = p[0] + on.getX() + on.getWidth() / 2f, cy = p[1] + on.getY() + on.getHeight() / 2f, hw = on.getWidth() * scale / 2f, hh = on.getHeight() * scale / 2f;
        int left = Math.round(cx - hw), top = Math.round(cy - hh), right = Math.round(cx + hw), foot = Math.round(cy + hh);
        int[] at3 = OptionsFit.place(left, top, right, foot, w, h, screenW, screenH, px(OFF, d), margin, Dir.rtl());
        if (inside) {
            at3[0] = Math.max(margin, Dir.rtl() ? right - w - margin : left + margin);
            at3[2] = Math.min(h, screenH - 2 * margin);
            at3[1] = Math.max(margin, Math.min(top + margin, screenH - margin - at3[2]));
        }
        PopupWindow box = new PopupWindow(FocusGuard.box(scroll), w, at3[2], true);
        pw[0] = box;
        box.setOutsideTouchable(true);
        box.setElevation(px(12, d));
        box.showAtLocation(on, Gravity.NO_GRAVITY, at3[0], at3[1]);   // from the window's top left corner, in either language
        View first = rows.isEmpty() ? buttons.get(0) : rows.get(Math.max(0, Math.min(at, rows.size() - 1)));
        first.requestFocus();
        return box;
    }

    /** up and down through the rows to the small buttons; left and right only between those, the first at the start */
    private static void walk(List<View> rows, List<View> buttons) {
        List<View> column = new ArrayList<>(rows);
        if (!buttons.isEmpty()) column.add(buttons.get(0));
        for (int i = 0; i < column.size(); i++) {
            View v = column.get(i);
            v.setNextFocusUpId(column.get(Math.max(0, i - 1)).getId());
            v.setNextFocusDownId(column.get(Math.min(column.size() - 1, i + 1)).getId());
            v.setNextFocusLeftId(v.getId());
            v.setNextFocusRightId(v.getId());
        }
        for (int i = 0; i < buttons.size(); i++) {
            View v = buttons.get(i);
            int before = buttons.get(Math.max(0, i - 1)).getId(), after = buttons.get(Math.min(buttons.size() - 1, i + 1)).getId();
            v.setNextFocusUpId(rows.isEmpty() ? v.getId() : rows.get(rows.size() - 1).getId());
            v.setNextFocusDownId(v.getId());
            v.setNextFocusRightId(Dir.rtl() ? before : after);
            v.setNextFocusLeftId(Dir.rtl() ? after : before);
        }
    }

    private static LinearLayout row(Activity a, float d, float k, GlassStyle.Look l, int dialog, Typeface face, Line one) {
        LinearLayout r = new LinearLayout(a);
        r.setLayoutDirection(Dir.layout());
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPaddingRelative(px(SIGN_PAD, d), 0, px(END_PAD, d), 0);
        Drawable sign = a.getDrawable(one.icon).mutate();
        ImageView g = new ImageView(a);
        g.setImageDrawable(sign);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(px(SIGN * k, d), px(SIGN * k, d));
        gp.setMarginEnd(px(SIGN_GAP, d));
        r.addView(g, gp);
        TextView t = new WordsText(a);
        t.setText(S.tv(one.label));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SP);
        t.setTypeface(face);
        t.setSingleLine(true);   // the box fits it; only a name longer than the screen is cut
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        t.setGravity(Gravity.CENTER_VERTICAL | Dir.start());
        r.addView(t, new LinearLayout.LayoutParams(0, -1, 1f));
        dress(a, d, l, dialog, r, false, () -> { t.setTextColor(r.isFocused() ? l.onFocus : l.text); sign.setTint(tint(l, r.isFocused(), one.lit)); });
        return r;
    }

    private static View button(Activity a, float d, float k, GlassStyle.Look l, int dialog, Line one) {
        LinearLayout b = new LinearLayout(a);
        b.setGravity(Gravity.CENTER);
        Drawable sign = a.getDrawable(one.icon).mutate();
        ImageView g = new ImageView(a);
        g.setImageDrawable(sign);
        b.addView(g, new LinearLayout.LayoutParams(px(SIGN * k, d), px(SIGN * k, d)));
        dress(a, d, l, dialog, b, true, () -> sign.setTint(tint(l, b.isFocused(), one.lit)));
        return b;
    }

    /** a sign's colour: the focus ink while focused, a lit one (a filled ★) the accent, else the second ink */
    static int tint(GlassStyle.Look l, boolean focused, boolean lit) {
        if (focused) return l.onFocus;
        return lit ? l.accent : l.sub;
    }

    /** quiet at rest (a row: nothing; a small button: a faint fill, so the pair reads as buttons), the look's focus while focused */
    private static void dress(Activity a, float d, GlassStyle.Look l, int dialog, LinearLayout v, boolean faint, Runnable paint) {
        v.setId(View.generateViewId());
        v.setFocusable(true);
        v.setClickable(true);
        GradientDrawable rest = new GradientDrawable();
        rest.setCornerRadius(px(RADIUS, d));
        rest.setColor(faint ? GlassStyle.over(l.line, dialog) : 0);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[] {android.R.attr.state_focused}, GlassPaint.focused(a, l, GlassStyle.over(l.focus, dialog), RADIUS));
        s.addState(new int[] {}, rest);
        v.setBackground(s);
        v.setOnFocusChangeListener((x, has) -> paint.run());
        paint.run();
    }

    private static int px(float dp, float density) { return Math.round(dp * density); }
}
