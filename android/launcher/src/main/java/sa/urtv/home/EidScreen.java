package sa.urtv.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 4.5 «العيد»: the greeting over the home (the drawings of 24 Dec 2026, test44/eid45/design: the photos wide and clear, the house's own parapet or a Sadu weave under them, the words on paper
 * by day and on the night's colour after Maghrib). On the eve «بكرة العيد» with the dawn and the sunrise; on the days «عيدكم مبارك» and which day it is. A view of the home, not a screen of
 * its own: the adhan's bar, a card or a goal come over it as over the home. EidHome says when; the settings' page (EidActivity) shows the same one as a look.
 */
final class EidScreen {
    interface Host {
        /** the home as it is, whatever way was taken: the button, or Back */
        void apps();
        /** nothing more of this Eid */
        void stop();
        /** «العيدية» (EidGiftsActivity) */
        void gifts();
    }

    /** what it says; nothing here is asked of anybody while it is drawn */
    static final class Words {
        int eid = EidRule.FITR, n;
        boolean dark;
        /** the small line over the large one, the large one, and the line under it */
        String over = "", title = "", under = "";
        /** the eve's two times; null: not known, then no box for it */
        String dawn, sunrise;
        String key() { return eid + "|" + n + "|" + dark + "|" + over + "|" + title + "|" + under + "|" + dawn + "|" + sunrise; }
    }

    static final int EDGE = 110, GROUND = 632, SIDE = 700;
    private static final int WHITE = 0xFFFFFDF6, SOFT = 0xB8FFFDF6, INK = 0xFF17150F, INK_SOFT = 0xFF5B5545;
    /** {ground, words, the small line, soft words, a box, its line, the focus, words on it, soft words on it} */
    private static final int[] FITR_DAY = {0xFFFBF7EC, INK, 0xFF8A5A12, INK_SOFT, 0xFFF1EAD7, 0x1217150F, INK, WHITE, SOFT}, FITR_NIGHT = {0xFF0E1220, WHITE, 0xFFEBC77F, SOFT, 0x14FFFFFF, 0x1FFFFFFF, WHITE, INK, INK_SOFT},
            ADHA_DAY = {0xFFF6EBDD, 0xFF1B120D, 0xFF9B3A22, 0xFF5F4B3E, 0xFFECDCC8, 0x121B120D, 0xFF1B120D, WHITE, SOFT}, ADHA_NIGHT = {0xFF17100D, WHITE, 0xFFE9A566, SOFT, 0x14FFFFFF, 0x1FFFFFFF, WHITE, INK, INK_SOFT};

    /** the colours above, for the Eid's other page too */
    static int[] look(int eid, boolean dark) { return eid == EidRule.FITR ? dark ? FITR_NIGHT : FITR_DAY : dark ? ADHA_NIGHT : ADHA_DAY; }

    final FrameLayout view;
    private final Context c;
    private final Typeface display, medium, regular;
    private final float big, k;   // the TV's large font, 1 to 1.3; and as much of it as two rows beside the words have room for
    private final int gap, foot;
    private final int screenH, screenW;
    private final int[] look;
    private final TextView time, day;
    private final LinearLayout photos;
    private final List<EidEdge.Dot> dots = new ArrayList<>();
    private final List<List<View>> rows = new ArrayList<>();   // the buttons, as they stand
    private Button first;
    final String key;
    final boolean dark;
    private boolean closed;

    /** @param stop  the button that turns the greeting off; a look from the settings has none
     *  @param gifts the button of «العيدية», on the days */
    EidScreen(Context c, Words w, final Host host, boolean stop, boolean gifts, Typeface display, Typeface medium, Typeface regular) {
        this.c = c;
        this.display = display;
        this.medium = medium;
        this.regular = regular;
        key = w.key();
        dark = w.dark;
        big = Math.max(1f, Math.min(1.3f, c.getResources().getConfiguration().fontScale));
        final boolean large = big > 1.05f;
        k = Math.min(big, 1.19f);
        gap = large ? 14 : 20;
        foot = large ? 64 : 78;
        screenH = c.getResources().getDisplayMetrics().heightPixels;
        screenW = c.getResources().getDisplayMetrics().widthPixels;
        final boolean fitr = w.eid == EidRule.FITR;
        look = look(w.eid, w.dark);
        view = new FrameLayout(c);
        view.setLayoutDirection(Dir.layout());
        view.setBackgroundColor(look[0]);   // never see-through: the home is under it
        view.setClickable(true);
        view.setFocusable(false);

        photos = new LinearLayout(c);
        photos.setLayoutDirection(Dir.layout());
        photos.setBackgroundColor(fitr ? 0xFF2B3550 : 0xFF3A241B);   // until they are read, and when none can be
        view.addView(photos, at(1920, GROUND + 4, Gravity.TOP | Dir.start(), 0, 0));
        View veil = new View(c);   // the time and the date are read over any photo
        veil.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {0xC008090C, 0x9008090C, 0x0008090C}));
        view.addView(veil, at(1920, 260, Gravity.TOP | Dir.start(), 0, 0));
        View ground = new View(c);
        ground.setBackgroundColor(look[0]);
        view.addView(ground, at(1920, 1080 - GROUND, Gravity.BOTTOM | Dir.start(), 0, 0));
        int high = fitr ? EidEdge.PARAPET : EidEdge.BAND;
        EidEdge edge = fitr ? new EidEdge(c, false, look[0]) : w.dark ? new EidEdge(c, true, 0xFF5E1F17, 0xFF17100D, 0xFFF6EBDD, 0xFFC8642F) : new EidEdge(c, true, 0xFF8E2F23, 0xFF1B120D, 0xFFF6EBDD, 0xFFD9822B);
        view.addView(edge, at(1920, high, Gravity.TOP | Dir.start(), 0, GROUND - high + 2));
        if (fitr) for (int i = 0; i <= 1920 / EidEdge.POINT; i++) {
            EidEdge.Dot dot = new EidEdge.Dot(c, w.dark ? 0xFFEBC77F : 0xFFC98A2B);
            FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(px(18), px(18), Gravity.TOP | Dir.start());
            p.leftMargin = p.rightMargin = Math.round(i * EidEdge.POINT * screenW / 1920f) - px(9);
            p.topMargin = px(GROUND - 30);
            view.addView(dot, p);
            dots.add(dot);
        }

        time = text("", 40, medium, WHITE);
        day = text("", 40, regular, WHITE);
        view.addView(time, at(-2, -2, Dir.start() | Gravity.TOP, EDGE, 72));
        view.addView(day, at(-2, -2, Dir.end() | Gravity.TOP, EDGE, 72));

        // the words, at the side the reading starts
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setLayoutDirection(Dir.layout());
        words.setGravity(Dir.start() | Gravity.CENTER_VERTICAL);
        int room = px(1920 - 2 * EDGE - SIDE - 60);
        TextView over = text(w.over, 42, medium, look[2]), title = text(w.title, 188, display, look[1]), under = text(w.under, 36, regular, look[3]);
        for (TextView t : new TextView[] {over, under}) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit(t, t.getText(), room, t.getTextSize()));
        title.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit(title, w.title, room, px(big > 1.05f ? 168 : 188)));   // the large font leaves it: it is the largest thing there already
        title.setIncludeFontPadding(false);
        title.setPadding(0, 0, 0, px(40));   // the letters that go under the line (م, ي) are whole
        words.addView(over, new LinearLayout.LayoutParams(-2, -2));   // each as wide as its own words: the column is as wide as the widest
        words.addView(title, new LinearLayout.LayoutParams(-2, -2));
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-2, -2);
        up.topMargin = -px(40);
        words.addView(under, up);
        FrameLayout.LayoutParams wp = at(-2, 1080 - GROUND - 40, Dir.start() | Gravity.BOTTOM, EDGE, 32);   // in the middle of the ground, whatever their language's height
        view.addView(words, wp);

        // and beside them what there is to press, with the eve's two times over it
        LinearLayout side = new LinearLayout(c);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setLayoutDirection(Dir.layout());
        final boolean times = w.dawn != null || w.sunrise != null;
        final int half = (SIDE - gap) / 2 - 72, all = SIDE - 72, pad = times ? large ? 8 : 15 : large ? 12 : 20;
        if (times) {
            LinearLayout r = row(side);
            if (w.dawn != null) box(r, card(S.t("الفجر"), w.dawn, half, pad));
            if (w.sunrise != null) box(r, card(S.t("الشروق"), w.sunrise, half, pad));
        }
        final int room1 = times && stop ? half : all;
        first = new Button(S.t("التطبيقات"), S.t("شاشتك مثل ما هي"), gifts && !times ? half : room1, pad, v -> host.apps());
        List<View> main = new ArrayList<>();
        main.add(first);
        if (stop) main.add(new Button(S.t("أوقف تهنئة العيد"), S.t("وترجع العيد الجاي"), room1, pad, v -> host.stop()));
        if (gifts && !times) {
            buttons(side, java.util.Arrays.asList(first, new Button(S.t("العيدية"), S.t("للصغار، بس للوناسة"), half, pad, v -> host.gifts())));
            main.remove(first);
        }
        if (times || main.size() == 1) buttons(side, main);
        else for (View b : main) buttons(side, java.util.Collections.singletonList(b));   // two calm rows on the days
        view.addView(side, at(SIDE, -2, Dir.end() | Gravity.BOTTOM, EDGE, foot));
        wire();
    }

    private LinearLayout row(LinearLayout side) {
        LinearLayout r = new LinearLayout(c);
        r.setLayoutDirection(Dir.layout());
        r.setBaselineAligned(false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        if (side.getChildCount() > 0) p.topMargin = px(gap);
        side.addView(r, p);
        return r;
    }

    private void box(LinearLayout r, View v) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
        if (r.getChildCount() > 0) p.setMarginStart(px(gap));
        r.addView(v, p);
    }

    private void buttons(LinearLayout side, List<View> all) {
        LinearLayout r = row(side);
        for (View v : all) { v.setId(View.generateViewId()); box(r, v); }
        rows.add(all);
    }

    /** ◀ ▶ ▲ ▼ by hand: a right to left layout looks for the focus the other way round */
    private void wire() {
        int forward = Dir.rtl() ? View.FOCUS_LEFT : View.FOCUS_RIGHT, back = Dir.rtl() ? View.FOCUS_RIGHT : View.FOCUS_LEFT;
        for (int i = 0; i < rows.size(); i++) for (int k = 0; k < rows.get(i).size(); k++) {
            List<View> r = rows.get(i), up = rows.get(Math.max(0, i - 1)), down = rows.get(Math.min(rows.size() - 1, i + 1));
            View v = r.get(k);
            way(v, forward, r.get(Math.min(r.size() - 1, k + 1)));
            way(v, back, r.get(Math.max(0, k - 1)));
            way(v, View.FOCUS_UP, i == 0 ? v : up.get(Math.min(k, up.size() - 1)));
            way(v, View.FOCUS_DOWN, i == rows.size() - 1 ? v : down.get(Math.min(k, down.size() - 1)));
        }
    }

    private static void way(View from, int dir, View to) {
        if (dir == View.FOCUS_LEFT) from.setNextFocusLeftId(to.getId());
        else if (dir == View.FOCUS_RIGHT) from.setNextFocusRightId(to.getId());
        else if (dir == View.FOCUS_UP) from.setNextFocusUpId(to.getId());
        else from.setNextFocusDownId(to.getId());
    }

    void clock(CharSequence time, CharSequence day) {
        if (!TextUtils.equals(this.time.getText(), time)) this.time.setText(time);
        if (!TextUtils.equals(this.day.getText(), day)) this.day.setText(day);
    }

    /** the band of photos, read elsewhere (EidPhotos), faded in over the one before */
    void band(EidPhotos.Band b) {
        if (closed || b == null) return;
        photos.removeAllViews();
        for (int i = 0; i < b.widths.length; i++) {
            ImageView v = new ImageView(c);
            v.setScaleType(ImageView.ScaleType.MATRIX);
            v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            v.setImageBitmap(b.photos.get(i));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, (float) b.widths[i]);
            if (i > 0) p.setMarginStart(px(6));
            photos.addView(v, p);
            final Bitmap photo = b.photos.get(i);
            final float low = b.low[i];
            if (photo != null) v.addOnLayoutChangeListener((x, l, t, r, m, ol, ot, or, om) -> {   // whole across or up and down, never stretched; which part of its height is the photo's own (EidPhotos.low)
                float w = r - l, h = m - t, k = Math.max(w / photo.getWidth(), h / photo.getHeight());
                android.graphics.Matrix at = new android.graphics.Matrix();
                at.setScale(k, k);
                at.postTranslate((w - photo.getWidth() * k) / 2, (h - photo.getHeight() * k) * low);
                v.setImageMatrix(at);
            });
        }
        if (b.widths.length > 1) photos.setBackgroundColor(look[0]);   // the thin lines between them are the ground's
        photos.setAlpha(0f);
        photos.animate().alpha(1f).setDuration(500).start();
    }

    int bandW() { return screenW; }
    int bandH() { return px(GROUND + 4); }

    /** the parapet's dots fall into their places, once, in under two seconds; then nothing moves */
    void fall() {
        for (int i = 0; i < dots.size(); i++) {
            View d = dots.get(i);
            d.setTranslationY(-px(GROUND));
            d.animate().translationY(0).setStartDelay(300 + (i * 7 % dots.size()) * 45L).setDuration(700).setInterpolator(new DecelerateInterpolator(1.6f)).start();
        }
    }

    void close() {
        closed = true;
        for (View d : dots) d.animate().cancel();
        photos.animate().cancel();
        photos.removeAllViews();
    }

    void focus() { if (!view.hasFocus()) first.requestFocus(); }

    /** true: the key was this screen's. Back is the home as it is; Menu opens nothing here. {@code above}: a dua's card over it, null else: ▲ from the top reaches it, so OK stops it */
    boolean key(KeyEvent e, Host host, View above) {
        if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) host.apps(); return true; }
        if (e.getKeyCode() == KeyEvent.KEYCODE_MENU) return true;
        int dir;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dir = View.FOCUS_LEFT; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dir = View.FOCUS_RIGHT; break;
            case KeyEvent.KEYCODE_DPAD_UP: dir = View.FOCUS_UP; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dir = View.FOCUS_DOWN; break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (view.findFocus() != null || above != null && above.isFocused()) return false;   // its own button's press
                focus();   // never a press of something under it
                return true;
            default: return false;
        }
        if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
        View now = view.findFocus();
        if (now == null) { focus(); return true; }
        int id = dir == View.FOCUS_LEFT ? now.getNextFocusLeftId() : dir == View.FOCUS_RIGHT ? now.getNextFocusRightId() : dir == View.FOCUS_UP ? now.getNextFocusUpId() : now.getNextFocusDownId();
        View to = id == View.NO_ID ? null : view.findViewById(id);
        if (to != null && to != now) to.requestFocus();
        else if (dir == View.FOCUS_UP && above != null) above.requestFocus();
        return true;
    }

    // ---------------------------------------------------------------- pieces

    private View card(String name, String value, int room, int pad) {
        LinearLayout b = new LinearLayout(c);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setLayoutDirection(Dir.layout());
        b.setPadding(px(34), px(pad), px(34), px(pad));
        b.setBackground(round(look[4], look[5]));
        TextView n = text(name, 30, medium, look[2]), v = text(value, 50, medium, look[1]);
        n.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(30) * k);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit(v, value, px(room), px(50) * k));
        b.addView(n);
        b.addView(v);
        b.setContentDescription(name + ": " + value);
        return b;
    }

    /** a wide calm button: a box of the page, and the opposite of the page under the focus */
    private final class Button extends LinearLayout {
        private final TextView title, line;

        Button(String name, String words, int room, int pad, OnClickListener go) {
            super(c);
            setOrientation(VERTICAL);
            setLayoutDirection(Dir.layout());
            setGravity(Gravity.CENTER_VERTICAL);
            setFocusable(true);
            setClickable(true);
            setOnClickListener(go);
            setPadding(px(34), px(pad), px(34), px(pad));
            title = text(name, 40, medium, look[1]);
            line = text(words, 28, regular, look[3]);
            title.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit(title, name, px(room), px(40) * k));   // one line each, whatever the font and the language
            line.setTextSize(TypedValue.COMPLEX_UNIT_PX, fit(line, words, px(room), px(28) * k));
            addView(title);
            addView(line);
            setContentDescription(name + S.sep() + words);
            dress(false);
        }

        private void dress(boolean has) {
            setBackground(round(has ? look[6] : look[4], has ? 0 : look[5]));
            title.setTextColor(has ? look[7] : look[1]);
            line.setTextColor(has ? look[8] : look[3]);
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            dress(has);
        }
    }

    private GradientDrawable round(int color, int line) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(GlassStyle.lit(color, line));   // no line round it: its light goes into the fill
        d.setCornerRadius(px(26));
        return d;
    }

    private TextView text(CharSequence s, float size, Typeface face, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setSingleLine(true);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * (size > 100 ? 1f : big));
        t.setTextColor(color);
        t.setTypeface(face);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        return t;
    }

    /** the size, at most {@code size}, at which these words are {@code w} wide or less */
    private static float fit(TextView t, CharSequence s, int w, float size) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
        float now = t.getPaint().measureText(s, 0, s.length());
        return now <= w ? size : size * w / now * 0.985f;
    }

    private FrameLayout.LayoutParams at(int w, int h, int gravity, int edge, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w == 1920 ? -1 : w > 0 ? px(w) : w, h > 0 ? px(h) : h, gravity);
        p.leftMargin = p.rightMargin = px(edge);
        if ((gravity & Gravity.VERTICAL_GRAVITY_MASK) == Gravity.BOTTOM) p.bottomMargin = px(top); else p.topMargin = px(top);
        return p;
    }

    private int px(float v) { return CouchPlan.px(v, screenH); }
}
