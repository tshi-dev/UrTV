package sa.urtv.home;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * What the pages that show the home in small share («الوضع البسيط», «ترتيب الشاشة», «بطاقاتك»): the approved pictures' px (1920 x 1080), their type and colours, a title with one
 * line under it, and one thread for the drawing. A page is done when Home is pressed: never left behind the home to come back to the front when the settings open later (step 47).
 */
abstract class MiniPage extends Activity {
    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    static final int TITLE_EDGE = 122;

    final ExecutorService io = Executors.newSingleThreadExecutor();
    GlassStyle.Look look;
    Typeface regular, medium;
    /** the TV's large font, 1 to 1.3 */
    float big;
    FrameLayout root;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        regular = HomeMini.font(this, "Regular");
        medium = HomeMini.font(this, "Medium");
        big = Math.max(1f, Math.min(1.3f, getResources().getConfiguration().fontScale));
        root = new FrameLayout(this);
        if (onPhoto()) {
            look = GlassSource.look(this);
            root.setBackground(ground = new PageGround(this, look));
            ground.words(titled());
        } else look = GlassSource.page(this, root);
        setContentView(root);
    }

    /** 4.5: the home's photo behind the page (PageGround), clearly there; null: the page as it was. What is not under the title stands in a box then ({@link #rest}, {@link #plate}) */
    PageGround ground;

    boolean onPhoto() { return false; }

    /** the title and its line end here, a share of the height */
    float titled() { return (200 + lower()) / 1080f; }

    /** the fill of a row at rest */
    int rest() { return ground != null ? PageVeil.box(look) : look.light ? 0x1414161A : 0x16FFFFFF; }

    /** the fill of a box of words */
    int panel() { return ground != null ? PageVeil.box(look) : look.panel; }

    /** a few quiet words that stand by themselves: over a photo they have a small ground of their own */
    TextView plate(TextView t) {
        if (ground == null) return t;
        t.setBackground(GlassPaint.fill(this, panel(), 11, 0));
        t.setPadding(px(22), px(8), px(22), px(10));
        return t;
    }

    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        finish();
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        io.shutdown();   // a choice still queued is written (BACK right after OK)
    }

    TextView head(String title, String under) { return head(title, under, big, 62); }

    /** the title and the line under it at the start side, at most as large as {@code k}, from {@code top}; answers the line */
    TextView head(String title, String under, float k, int top) {
        TextView t = text(title, 46, medium, look.text), sub = text(under, 26, regular, look.sub);
        if (k < big) for (TextView v : new TextView[] {t, sub}) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, v.getTextSize() * k / big);
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setLayoutDirection(Dir.layout());
        head.addView(t);
        head.addView(sub);
        root.addView(head, at(-2, -2, Dir.start(), TITLE_EDGE, top));
        return sub;
    }

    /** large text: the title's two lines are taller, so what is under them starts this much lower (px of 1080) */
    int lower() { return Math.round(130 * (big - 1f)); }

    FrameLayout.LayoutParams at(int w, int h, int side, int edge, int top) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w > 0 ? px(w) : w, h > 0 ? px(h) : h, Gravity.TOP | side);
        p.leftMargin = p.rightMargin = px(edge);
        p.topMargin = px(top);
        return p;
    }

    TextView text(String s, float size, Typeface face, int color) {
        TextView t = new WordsText(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, px(size) * big);
        t.setTextColor(color);
        t.setTypeface(face);
        t.setGravity(Dir.start());
        t.setTextDirection(Dir.text());
        return t;
    }

    int px(float v) { return CouchPlan.px(v, getResources().getDisplayMetrics().heightPixels); }

    // ---------------------------------------------------------------- pieces

    /** a row of the page: its words at the start, a switch (or its own piece) at the end; white under the focus */
    final class Row extends LinearLayout {
        final TextView label;
        private final Switch sw;
        Runnable paint = () -> { };

        Row(int size, int h) {
            super(MiniPage.this);
            setOrientation(HORIZONTAL);
            setLayoutDirection(Dir.layout());
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(px(26), 0, px(26), 0);
            setFocusable(true);
            setClickable(true);
            setId(View.generateViewId());
            setClipChildren(false);   // R-1520: words of our face reach a little past their measured width; nothing in a row draws outside itself
            label = text("", size, size > 30 ? medium : regular, look.text);
            addView(label, new LayoutParams(0, -2, 1f));
            sw = new Switch();
            addView(sw, new LayoutParams(px(74), px(42)));
            dress(false);
        }

        private boolean within;

        /** it stands inside a box over a photo: a step lighter than that box */
        void within() { within = ground != null; dress(isFocused()); }

        /** a button: words and nothing at the end */
        void bare(String words) { sw.setVisibility(GONE); label.setText(words); setContentDescription(words); }

        void end(View v) { sw.setVisibility(GONE); addView(v); }

        void on(boolean on) {
            sw.on = on;
            sw.invalidate();
            setSelected(on);
            setContentDescription(label.getText() + ": " + (on ? S.t("شغّال") : S.t("مطفأ")));
        }

        private void dress(boolean has) {
            setBackground(GlassPaint.fill(MiniPage.this, has ? look.focus : within ? PageVeil.within(look) : rest(), 11, 0));
            label.setTextColor(has ? look.onFocus : look.text);
            sw.off = (has ? look.onFocus : look.text) & 0xFFFFFF | 0x47000000;
            sw.invalidate();
            setElevation(has ? px(16) : 0);
        }

        @Override protected void onFocusChanged(boolean has, int dir, android.graphics.Rect from) {
            super.onFocusChanged(has, dir, from);
            dress(has);
            paint.run();
        }
    }

    /** green when on, its knob at the end side of the reading; the state is in the knob's place too, not in the colour alone */
    private final class Switch extends View {
        boolean on;
        int off;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Switch() { super(MiniPage.this); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onDraw(Canvas c) {
            float h = getHeight(), w = getWidth(), in = h * 4 / 42;
            p.setColor(on ? 0xFF2FB958 : off);
            c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(0xFFFFFFFF);
            boolean right = on != Dir.rtl();
            c.drawCircle(right ? w - h / 2 : h / 2, h / 2, h / 2 - in, p);
        }
    }

    LinearLayout.LayoutParams row(int h, int under) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, px(h));
        p.bottomMargin = px(under);
        return p;
    }

    interface Now { String get(); }
    interface To { void set(String v); }
    interface Name { String of(String v); }
    interface All { String[] get(); }

    /** a row whose value goes through {@code all}: OK to the next one (and round), ◀ ▶ to the one beside it; {@code to} keeps it and draws what follows */
    void choice(final Row r, int wide, final String title, final All all, final Now now, final To to, final Name name) {
        r.label.setText(title);
        r.label.setSingleLine(true);
        final TextView v = text("", 28, medium, look.text);
        v.setSingleLine(true);
        v.setMaxWidth(px(wide - 52 - 24) - Math.round(r.label.getPaint().measureText(title)));
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.end(v);
        r.paint = () -> {
            String s = name.of(now.get()), shown = r.isFocused() ? "‹ " + s + " ›" : s;   // the arrows change it
            v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(28) * big);
            float w = v.getPaint().measureText(shown);
            if (w > v.getMaxWidth()) v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(28) * big * Math.max(0.6f, v.getMaxWidth() / w * 0.98f));   // whole words, a step smaller, before a cut
            v.setText(shown);
            v.setTextColor(r.isFocused() ? look.onFocus : look.text);
            r.setContentDescription(title + ": " + s);
        };
        r.setOnClickListener(x -> { to.set(CleanKeep.step(all.get(), now.get(), 1, true)); r.paint.run(); });
        r.setOnKeyListener((x, code, e) -> {
            if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
            String was = now.get(), next = CleanKeep.step(all.get(), was, code == Dir.forwardKey() ? 1 : -1, false);
            if (!next.equals(was)) { to.set(next); r.paint.run(); }
            return true;
        });
        r.paint.run();
    }
}
