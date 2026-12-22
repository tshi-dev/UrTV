package sa.urtv.home;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * «الوضع البسيط» (the approved picture, Dec 2026): one big switch with the focus on it, under it what stays beside the clock and the apps, and beside them the home as it will be,
 * drawn from this TV's own picture and apps (HomeMini) and drawn again at every press. The family PIN is asked for the switch when one is set. Opened by the first row of the settings,
 * by the first setup's «بسيط» and by nothing outside our two apps (a signature permission). It writes CleanMode only: none of the person's settings is touched.
 */
public class CleanActivity extends MiniPage {
    /** px of the approved 1920 x 1080 picture */
    private static final int EDGE = 98, TOP = 230, ROWS_W = 680, SWITCH_H = 112, ROW_H = 84, GAP = 10, SHOT_W = 920, SHOT_H = 518;

    private Row main;
    private TextView note;
    private ImageView shot;
    private volatile HomeMini mini;
    private volatile List<Bitmap> icons;
    private volatile int asked;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        head(S.t("الوضع البسيط"), S.t("ساعة وتطبيقاتك، وبس"));

        final int top = TOP + lower();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(Dir.layout());
        col.setPadding(px(24), 0, px(24), px(40));   // the focused row's shadow is inside the list
        col.setClipToPadding(false);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setFocusable(false);
        scroll.addView(col, new FrameLayout.LayoutParams(-1, -2));
        FrameLayout.LayoutParams sp = at(ROWS_W + 48, -1, Dir.start(), EDGE - 24, top);
        root.addView(scroll, sp);

        main = new Row(36, SWITCH_H);
        main.setOnClickListener(v -> pin(() -> { CleanMode.setOn(this, !CleanMode.on(this)); say(); }));
        col.addView(main, row(SWITCH_H, 26));
        TextView keep = text(S.t("وش تبي يبقى معها"), 24, regular, look.sub);
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(-1, -2);
        kp.setMarginStart(px(26));
        kp.bottomMargin = px(12);
        col.addView(keep, kp);
        prayers(col);
        for (final String o : CleanKeep.OPTIONS) {
            if (CleanKeep.SCENES.equals(o)) col.addView(apps(), row(ROW_H, GAP));   // the approved order: «عدد التطبيقات» before «تبديل المنظر»
            final Row r = new Row(30, ROW_H);
            r.label.setText(name(o));
            r.on(CleanMode.keep(this).contains(o));
            r.setOnClickListener(v -> {
                Set<String> now = new LinkedHashSet<>(CleanMode.keep(this));
                if (!now.remove(o)) now.add(o);
                CleanMode.setKeep(this, now);
                r.on(now.contains(o));
                draw();
            });
            col.addView(r, row(ROW_H, GAP));
        }

        shot = new ImageView(this);
        shot.setScaleType(ImageView.ScaleType.CENTER_CROP);
        shot.setBackground(GlassPaint.fill(this, look.panel, 0, 0));
        shot.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), px(28)); } });
        shot.setClipToOutline(true);
        shot.setContentDescription(S.t("شكل شاشتك في الوضع البسيط"));
        root.addView(shot, at(SHOT_W, SHOT_H, Dir.end(), TITLE_EDGE, top));
        note = text("", 26, regular, look.sub);
        note.setGravity(Gravity.CENTER_HORIZONTAL);
        note.setLineSpacing(px(6), 1f);
        root.addView(note, at(SHOT_W, -2, Dir.end(), TITLE_EDGE, top + SHOT_H + 22));
        say();
        main.requestFocus();
        draw();
    }

    /** the switch's own words and the lines under the picture */
    private void say() {
        boolean on = CleanMode.on(this);
        main.label.setText(on ? S.t("الوضع البسيط شغّال") : S.t("شغّل الوضع البسيط"));
        main.on(on);
        StringBuilder b = new StringBuilder(S.t("أطفئه في أي وقت، وترجع شاشتك مثل ما كانت"));
        if (sa.urtv.home.tilawah.NowPlaying.adhanOn(this)) b.append('\n').append(S.t("الأذان يبقى شغّال مثل ما ضبطته"));
        b.append('\n').append(S.t("باقي تطبيقاتك: اضغط مطوّل على أي تطبيق، ثم «كل التطبيقات»"));
        String wait = missing;
        if (wait != null) b.append('\n').append(wait);
        note.setText(b);
    }

    private volatile String missing;   // a line that was asked for and has nothing to say now: said here, never drawn with words that are not the person's

    /** the picture again, for what is chosen now; an answer that comes after a newer press is dropped */
    private void draw() {
        final int g = ++asked;
        final Set<String> keep = CleanMode.keep(this);
        final int n = CleanMode.apps(this);
        final android.content.Context app = getApplicationContext();
        io.execute(() -> {
            try {
                ConfigSnapshot cfg = ConfigSnapshot.read(app);
                if (mini == null) mini = new HomeMini(app, cfg);
                if (icons == null) icons = HomeMini.icons(app, CleanKeep.APPS[CleanKeep.APPS.length - 1], px(CouchPlan.ICON), GlassSource.light(app));
                String mode = CleanMode.prayer(app), prayer = CleanKeep.LINE.equals(mode) ? sa.urtv.home.tilawah.NowPlaying.nextPrayer(app) : null;
                String[] five = CleanKeep.CARD.equals(mode) ? sa.urtv.home.tilawah.NowPlaying.todayCard(app) : null;
                String weather = keep.contains(CleanKeep.WEATHER) ? SimpleLines.weather(Greeting.now(app, cfg.simple(true, true))) : null;
                String match = keep.contains(CleanKeep.MATCH) ? SimpleLines.match(app) : null;
                final String wait = match == null && keep.contains(CleanKeep.MATCH) ? S.t("سطر المباراة يظهر لما تقرب مباراة لفريق تتابعه")
                        : weather == null && keep.contains(CleanKeep.WEATHER) ? S.t("سطر الطقس يظهر أول ما يوصل") : null;
                final Bitmap b = g != asked ? null : mini.simple(SimpleLines.after(prayer == null ? null : Digits.of(prayer), weather), match, icons.subList(0, Math.min(n, icons.size())), five, CleanMode.place(app));
                runOnUiThread(() -> {
                    if (g != asked || b == null || isDestroyed()) return;
                    missing = wait;
                    shot.setImageBitmap(b);
                    say();
                });
            } catch (RuntimeException | OutOfMemoryError e) { android.util.Log.w("UrTVHome", "simple preview", e); }   // no picture on this TV: the switches work without it
        });
    }

    /** «الصلاة القادمة» (none, one line, today's five) and, with the five, «مكان البطاقة» (4.3's choices): OK goes to the next one, ◀ ▶ to the one beside it */
    private void prayers(LinearLayout col) {
        final Row what = new Row(30, ROW_H), where = new Row(30, ROW_H);
        final Runnable seen = () -> where.setVisibility(CleanKeep.CARD.equals(CleanMode.prayer(this)) ? View.VISIBLE : View.GONE);
        choice(what, S.t("الصلاة القادمة"), CleanKeep.PRAYER_MODES, () -> CleanMode.prayer(this), v -> { CleanMode.setPrayer(this, v); seen.run(); }, CleanActivity::modeName);
        choice(where, S.t("مكان البطاقة"), CleanKeep.PRAYER_PLACES, () -> CleanMode.place(this), v -> CleanMode.setPlace(this, v), CleanActivity::placeName);
        seen.run();
        col.addView(what, row(ROW_H, GAP));
        col.addView(where, row(ROW_H, GAP));
    }

    private interface Now { String get(); }
    private interface To { void set(String v); }
    private interface Name { String of(String v); }

    private void choice(final Row r, final String title, final String[] all, final Now now, final To to, final Name name) {
        r.label.setText(title);
        r.label.setSingleLine(true);
        final TextView v = text("", 28, medium, look.text);
        v.setSingleLine(true);
        v.setMaxWidth(px(ROWS_W - 52 - 24) - Math.round(r.label.getPaint().measureText(title)));
        v.setEllipsize(android.text.TextUtils.TruncateAt.END);
        r.end(v);
        r.paint = () -> {
            String s = name.of(now.get());
            v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(28) * big);
            float w = v.getPaint().measureText(s);
            if (w > v.getMaxWidth()) v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px(28) * big * Math.max(0.6f, v.getMaxWidth() / w * 0.98f));   // whole words, a step smaller, before a cut
            v.setText(s);
            v.setTextColor(r.isFocused() ? look.onFocus : look.text);
            r.setContentDescription(title + ": " + s);
        };
        r.setOnClickListener(x -> { to.set(CleanKeep.step(all, now.get(), 1, true)); r.paint.run(); draw(); });
        r.setOnKeyListener((x, code, e) -> {
            if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (e.getAction() != KeyEvent.ACTION_DOWN) return true;
            String was = now.get(), next = CleanKeep.step(all, was, code == Dir.forwardKey() ? 1 : -1, false);
            if (!next.equals(was)) { to.set(next); r.paint.run(); draw(); }
            return true;
        });
        r.paint.run();
    }

    private static String modeName(String m) { return CleanKeep.CARD.equals(m) ? S.t("صلوات اليوم") : CleanKeep.NONE.equals(m) ? S.t("بدون") : S.t("سطر"); }

    private static String placeName(String p) { return PrayerCardBox.BELOW.equals(p) ? S.t("تحت الساعة") : PrayerCardBox.OPPOSITE.equals(p) ? S.t("الجهة المقابلة للساعة") : S.t("وسط الشاشة"); }

    /** «عدد التطبيقات»: three numbers in one row; OK goes to the next, ◀ ▶ to the one beside it */
    private Row apps() {
        final Row r = new Row(30, ROW_H);
        r.label.setText(S.t("عدد التطبيقات"));
        final TextView[] cells = new TextView[CleanKeep.APPS.length];
        LinearLayout seg = new LinearLayout(this);
        seg.setLayoutDirection(Dir.layout());
        for (int i = 0; i < cells.length; i++) {
            cells[i] = text(Digits.of(String.valueOf(CleanKeep.APPS[i])), 28, medium, look.text);
            cells[i].setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.round(px(58) * big), Math.round(px(52) * big));
            if (i > 0) p.setMarginStart(px(8));
            seg.addView(cells[i], p);
        }
        r.end(seg);
        r.paint = () -> {
            int now = CleanMode.apps(this);
            boolean f = r.isFocused();
            for (int i = 0; i < cells.length; i++) {
                boolean on = CleanKeep.APPS[i] == now;
                int ink = f ? look.onFocus : look.text, paper = f ? look.focus : look.base;
                cells[i].setBackground(GlassPaint.fill(this, on ? 0xFF000000 | ink : ink & 0xFFFFFF | 0x16000000, 7, 0));
                cells[i].setTextColor(on ? 0xFF000000 | paper : ink);
                cells[i].setSelected(on);
            }
            r.setContentDescription(S.t("عدد التطبيقات") + ": " + Digits.of(String.valueOf(now)));
        };
        r.setOnClickListener(v -> step(r, 1, true));
        r.setOnKeyListener((v, code, e) -> {
            if (code != KeyEvent.KEYCODE_DPAD_LEFT && code != KeyEvent.KEYCODE_DPAD_RIGHT) return false;
            if (e.getAction() == KeyEvent.ACTION_DOWN) step(r, code == Dir.forwardKey() ? 1 : -1, false);
            return true;
        });
        r.paint.run();
        return r;
    }

    private void step(Row r, int d, boolean round) {
        int i = 0, n = CleanKeep.APPS.length;
        while (i < n - 1 && CleanKeep.APPS[i] != CleanMode.apps(this)) i++;
        int to = round ? (i + d) % n : Math.max(0, Math.min(n - 1, i + d));
        if (to == i) return;
        CleanMode.setApps(this, CleanKeep.APPS[to]);
        r.paint.run();
        draw();
    }

    private String name(String o) {
        switch (o) {
            case CleanKeep.WEATHER: return S.t("الطقس");
            case CleanKeep.MATCH: return S.t("مباراة فريقك");
            default: return S.t("تبديل المنظر");
        }
    }

    /** the family PIN first when one is set; then {@code go} (a wrong or cancelled PIN leaves everything as it was) */
    private void pin(final Runnable go) {
        if (!Parental.state(this).pinSet) { go.run(); return; }
        Parental.confirm(this, Parental.adhanFirst(this), S.tv("الوضع البسيط"), go, () -> { });
    }

    // ---------------------------------------------------------------- pieces

    /** a row of the page: its words at the start, a switch (or its own piece) at the end; white under the focus */
    private final class Row extends LinearLayout {
        final TextView label;
        private final Switch sw;
        Runnable paint = () -> { };

        Row(int size, int h) {
            super(CleanActivity.this);
            setOrientation(HORIZONTAL);
            setLayoutDirection(Dir.layout());
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(px(26), 0, px(26), 0);
            setFocusable(true);
            setClickable(true);
            setId(View.generateViewId());
            label = text("", size, size > 30 ? medium : regular, look.text);
            addView(label, new LayoutParams(0, -2, 1f));
            sw = new Switch();
            addView(sw, new LayoutParams(px(74), px(42)));
            dress(false);
        }

        void end(View v) { sw.setVisibility(GONE); addView(v); }

        void on(boolean on) {
            sw.on = on;
            sw.invalidate();
            setSelected(on);
            setContentDescription(label.getText() + ": " + (on ? S.t("شغّال") : S.t("مطفأ")));
        }

        private void dress(boolean has) {
            setBackground(GlassPaint.fill(CleanActivity.this, has ? look.focus : look.light ? 0x1414161A : 0x16FFFFFF, 11, 0));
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
        Switch() { super(CleanActivity.this); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        @Override protected void onDraw(Canvas c) {
            float h = getHeight(), w = getWidth(), in = h * 4 / 42;
            p.setColor(on ? 0xFF2FB958 : off);
            c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p);
            p.setColor(0xFFFFFFFF);
            boolean right = on != Dir.rtl();
            c.drawCircle(right ? w - h / 2 : h / 2, h / 2, h / 2 - in, p);
        }
    }

    private LinearLayout.LayoutParams row(int h, int under) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, px(h));
        p.bottomMargin = px(under);
        return p;
    }
}
