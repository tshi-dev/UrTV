package sa.urtv.home;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * R-1562 «شكل الشاشة» in the control centre: the choices of the one look «رَحب» (RoomPlan) in one small box at the end side, over the home itself, which follows every
 * press at once. OK, or an arrow to a side, gives a row its next value; the dots say how many there are; the row in focus says in one line what it does. Each choice
 * is the screensaver app's own setting (LayoutsActivity.write), the same one its «شكل الشاشة» in the settings shows. Back closes and what was chosen stays.
 */
final class RoomBox {
    interface Host {
        /** the look's glass of now: the small blurred picture is behind the box too (null on a weak TV: a plain ground) */
        CouchGlass glass();
        /** the settings were read again after a press: the home draws them */
        void drawn(ConfigSnapshot cfg);
        Typeface font(String family);
        void closed();
    }

    /** px of 1920 x 1080 at the usual letters, the approved picture's (a.png) */
    static final int LEFT = 84, TOP = 160, WIDTH = 560, RADIUS = 40, PAD = 20, HEAD = 26, TITLE = 34, TEXT = 30, SUB = 24, SMALL = 26, ROW_RADIUS = 24, ROW_X = 24, ROW_TOP = 16, ROW_END = 18, GAP = 4,
            DOT = 9, DOT_ON = 22, DOT_GAP = 7, SAFE = 32;
    static final int GROUND = 0x9E221E32, PLAIN = 0xF0221E32, BLOCK = 0xFFECEAF2, INK = 0xFF1B1926, INK_SUB = 0xFF4B4759, SOFT = 0xC7FFFFFF;

    private final Activity a;
    private final Host host;
    private final boolean weak;
    private final float s, k;   // this screen's px in one of the picture's, and the letters' size
    private final Row[] rows = new Row[RoomPlan.ROWS.length + 1];
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private PopupWindow pw;
    private FrameLayout root;
    private int[] on;
    private boolean cards;   // the cards are on the screen: the glass is theirs too
    private boolean bare;    // no cards were chosen at all: nothing stands over the clock for them
    private int asked;       // the press whose answer is waited for

    RoomBox(Activity a, Host host, ConfigSnapshot cfg) {
        this.a = a;
        this.host = host;
        weak = Ram.low(a);
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        s = dm.heightPixels / 1080f;
        k = Math.max(0.85f, Math.min(2f, a.getResources().getConfiguration().fontScale));
        take(cfg);
    }

    private int px(float v) { return Math.round(v * s); }

    private void take(ConfigSnapshot cfg) {
        on = cfg.room().on(cfg.cardsPlace, cfg.cards().size(), GlassStyle.cardGlass());
        cards = on[0] == 0;
        bare = !cards && !cfg.room().line;
    }

    boolean showing() { return pw != null && pw.isShowing(); }
    void dismiss() { if (pw != null) try { pw.dismiss(); } catch (RuntimeException ignored) { } }

    /** false: the window could not come (the home is going) */
    boolean show(View over) {
        android.util.DisplayMetrics dm = a.getResources().getDisplayMetrics();
        final FrameLayout root = FocusGuard.frame(a);
        this.root = root;
        root.setLayoutDirection(Dir.layout());
        root.setOnClickListener(v -> dismiss());
        root.setFocusable(false);   // it takes a mouse's press only: the focus is the rows'
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(Dir.layout());
        box.setPadding(px(PAD), px(HEAD), px(PAD), px(PAD));
        box.setBackground(new Ground(box));
        box.setClickable(true);   // a press on the box itself is not one beside it
        box.setFocusable(false);
        TextView title = words(TITLE, 0xFFFFFFFF, true);
        title.setText(S.tv(RoomPlan.TITLE));
        title.setPadding(px(ROW_X), 0, px(ROW_X), px(10));
        box.addView(title);
        LinearLayout list = new LinearLayout(a);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < rows.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) p.topMargin = px(GAP);
            list.addView(rows[i] = new Row(i), p);
        }
        for (int i = 0; i < rows.length; i++) {   // the arrows stay in the box: up and down from row to row, a side is the next value
            Row r = rows[i];
            r.setNextFocusUpId(rows[Math.max(0, i - 1)].getId());
            r.setNextFocusDownId(rows[Math.min(rows.length - 1, i + 1)].getId());
            r.setNextFocusLeftId(r.getId());
            r.setNextFocusRightId(r.getId());
        }
        ScrollView scroll = new ScrollView(a);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFocusable(false);
        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(-1, -2, 1f));   // large letters: the rows scroll in what the screen has
        int w = Math.min(px(WIDTH * Math.max(1f, k)), dm.widthPixels - 2 * px(LEFT));
        final int most = dm.heightPixels - px(TOP + SAFE);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, -2, Gravity.TOP | Dir.end());
        p.topMargin = px(TOP);
        p.leftMargin = p.rightMargin = px(LEFT);
        box.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
        if (box.getMeasuredHeight() + px(SUB * k * 1.5f) > most) p.height = most;
        root.addView(box, p);
        if (android.os.Build.VERSION.SDK_INT >= 28) box.setAccessibilityPaneTitle(S.tv(RoomPlan.TITLE));
        say();
        AsleepVeil.window(root, true);
        pw = new PopupWindow(root, dm.widthPixels, dm.heightPixels, true);
        pw.setOnDismissListener(() -> { AsleepVeil.window(root, false); io.shutdown(); pw = null; host.closed(); });
        try { pw.showAtLocation(over.getRootView(), Gravity.NO_GRAVITY, 0, 0); }
        catch (RuntimeException e) { AsleepVeil.window(root, false); io.shutdown(); pw = null; return false; }   // the home's window is gone
        rows[0].requestFocus();
        rows[0].post(() -> { if (root.findFocus() == null) rows[0].requestFocus(); });   // the window had no size yet
        return true;
    }

    private TextView words(int size, int color, boolean strong) {
        TextView t = new WordsText(a);
        t.setTypeface(host.font(strong ? "sans-serif-medium" : "sans-serif"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s * k);
        t.setTextColor(color);
        t.setSingleLine(true);
        t.setMinHeight(Math.round(size * s * k * 1.5f));   // the picture's line: room over and under every mark of the letters
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private void say() { for (Row r : rows) r.say(); }

    /** the next value of a row (or the one before): said at once, written by the settings app, and the home drawn from its answer */
    private void step(final int i, int by) {
        if (io.isShutdown()) return;
        final String key, value;
        if (i == RoomPlan.ROWS.length) { key = RoomPlan.RESET; value = "1"; }
        else {
            int n = RoomPlan.VALUES[i].length, at = on[i] < 0 ? (by > 0 ? 0 : n - 1) : (on[i] + by + n) % n;
            on[i] = at;
            if (i == 0) { cards = at == 0; bare = false; }   // hidden here: the weather and the prayer go over the clock
            key = RoomPlan.ROWS[i];
            value = RoomPlan.VALUES[i][at];
            say();
            rows[i].announceForAccessibility(S.tv(RoomPlan.SAID[i][at]));
        }
        final int mine = ++asked;
        final android.content.Context app = a.getApplicationContext();
        io.execute(() -> {
            final boolean ok = LayoutsActivity.write(app, "room_" + key, value);
            ConfigSnapshot.expire();
            final ConfigSnapshot cfg = ConfigSnapshot.read(app);
            a.runOnUiThread(() -> {
                if (mine != asked || pw == null || a.isDestroyed()) return;   // another press came after it: its answer has both
                if (!ok) Say.make(a, S.t("ما انحفظ. حدّث تطبيق شاشة التوقف وجرّب مرة ثانية"), android.widget.Toast.LENGTH_LONG).show();
                host.drawn(cfg);
                take(cfg);
                say();
                for (int ms : new int[] {60, 700, 1600}) root.postDelayed(root::invalidate, ms);   // the look made again has its new glass a moment later
            });
        });
    }

    private final class Row extends LinearLayout {
        private final int i;
        private final boolean back;   // «رجّع الأصل»: a quiet row with no value
        private final TextView name, value, line;
        private final Dots dots;

        Row(int i) {
            super(a);
            this.i = i;
            back = i == RoomPlan.ROWS.length;
            setId(View.generateViewId());
            setOrientation(VERTICAL);
            setLayoutDirection(Dir.layout());
            setFocusable(true);
            setClickable(true);
            setPadding(px(ROW_X), px(back ? 10 : ROW_TOP), px(ROW_X), px(back ? 12 : ROW_END));
            StateListDrawable g = new StateListDrawable();
            GradientDrawable block = new GradientDrawable();
            block.setCornerRadius(px(ROW_RADIUS));
            block.setColor(BLOCK);
            g.addState(new int[] {android.R.attr.state_focused}, block);
            setBackground(g);
            LinearLayout top = new LinearLayout(a);
            top.setGravity(Gravity.CENTER_VERTICAL);
            name = words(back ? SMALL : TEXT, 0xFFFFFFFF, !back);
            name.setGravity(Dir.start() | Gravity.CENTER_VERTICAL);
            top.addView(name, new LayoutParams(0, -2, 1f));
            value = words(TEXT, 0xFFFFFFFF, false);
            dots = new Dots(back ? 0 : RoomPlan.VALUES[i].length);
            line = words(SUB, INK_SUB, false);
            line.setGravity(Dir.start() | Gravity.CENTER_VERTICAL);
            if (!back) {
                top.addView(value, new LayoutParams(-2, -2));
                LayoutParams p = new LayoutParams(-2, -2);
                p.setMarginStart(px(18));
                top.addView(dots, p);
            }
            addView(top, new LayoutParams(-1, -2));
            if (!back) addView(line, new LayoutParams(-1, -2));
            line.setVisibility(GONE);
            setOnClickListener(v -> step(i, 1));
            setOnKeyListener((v, code, e) -> {
                if (back || e.getAction() != KeyEvent.ACTION_DOWN || code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
                step(i, (code == KeyEvent.KEYCODE_DPAD_LEFT) == Dir.rtl() ? 1 : -1);
                return true;
            });
            setOnFocusChangeListener((v, has) -> {
                name.setTextColor(has ? INK : back ? SOFT : 0xFFFFFFFF);
                value.setTextColor(has ? INK : 0xFFFFFFFF);
                dots.ink(has ? INK : 0xFFFFFFFF);
                if (!back) line.setVisibility(has ? VISIBLE : GONE);
            });
            name.setTextColor(back ? SOFT : 0xFFFFFFFF);
        }

        void say() {
            if (back) { name.setText(S.tv(RoomPlan.RESET_NAME)); return; }
            int at = on[i];
            name.setText(S.tv(RoomPlan.NAMES[i]));
            value.setText(S.tv(at < 0 ? RoomPlan.GLASS_NONE : RoomPlan.SAID[i][at]));
            String what = i == 0 && at == 1 && bare ? S.t("بدون بطاقات") : S.tv(RoomPlan.line(i, at, weak));
            line.setText(i == 3 && at >= 0 && cards ? S.t("%s، والبطاقات مثله", what) : what);
            dots.at(at);
            setContentDescription(name.getText() + S.sep() + value.getText() + S.sep() + line.getText());
        }
    }

    /** as many small dots as the row has values, the one of now the long one */
    private final class Dots extends View {
        private final int n;
        private int at = -1, ink = 0xFFFFFFFF;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Dots(int n) { super(a); this.n = n; setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void at(int i) { at = i; invalidate(); }
        void ink(int c) { ink = c; invalidate(); }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(px((n - 1) * (DOT + DOT_GAP) + DOT_ON), px(DOT + 2)); }
        @Override protected void onDraw(Canvas c) {
            float x = Dir.rtl() ? getWidth() : 0, y = getHeight() / 2f, r = px(DOT) / 2f;
            for (int i = 0; i < n; i++) {
                float w = px(i == at ? DOT_ON : DOT), l = Dir.rtl() ? x - w : x;
                p.setColor(i == at ? ink : ink & 0xFFFFFF | 0x6B000000);
                c.drawRoundRect(l, y - r, l + w, y + r, r, r, p);
                x = Dir.rtl() ? l - px(DOT_GAP) : l + w + px(DOT_GAP);
            }
        }
    }

    /** the look's one small blurred picture under a dark ground; a weak TV: the ground alone, nearly whole */
    private final class Ground extends Drawable {
        private final View of;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private CouchGlass from;
        private CouchGlass.Pane pane;
        Ground(View of) { this.of = of; }
        @Override public void draw(Canvas c) {
            CouchGlass g = host.glass();
            if (g != from) { from = g; pane = g == null ? null : g.loose(of); }
            r.set(getBounds());
            boolean seen = pane != null && pane.behind(c, r, px(RADIUS));
            fill.setColor(seen ? GROUND : PLAIN);
            c.drawRoundRect(r, px(RADIUS), px(RADIUS), fill);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
