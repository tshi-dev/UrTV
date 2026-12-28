package sa.urtv.home;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.LocalDate;
import java.util.Calendar;

/**
 * 4.5 «تهنئة العيد» as a page: the switch, «تكبير العيد»'s under it (Takbeer), the day of the Fitr while it can still be asked (EidRule.choices), and the greeting itself, small beside the rows
 * and whole with OK. Opened by two rows of the screensaver's settings (a signature permission); by nothing outside our apps.
 */
public class EidActivity extends MiniPage {
    /** px of 1920 x 1080 */
    private static final int EDGE = 98, TOP = 220, ROWS_W = 840, SWITCH_H = 112, SOURCE_H = 112, ROW_H = 86, GAP = 12, SIDE_W = 800, CARD = 4;
    static final String TAKBEER = "takbeer";   // opened at its row

    private ConfigSnapshot cfg;
    private String tz;
    private long day;
    private int shift;
    private Row main, date, takbeer;
    private FrameLayout mini;
    private TextView when, words;
    private String next = "";
    private EidScreen small, whole;
    private int smallOf = -1;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (p, k) -> runOnUiThread(this::draw);   // held here: the listeners are weak

    @Override boolean onPhoto() { return true; }   // 4.5: the home's photo stands behind it

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        cfg = ConfigSnapshot.known();
        if (cfg == null) cfg = ConfigSnapshot.ui(this);
        String[] zone = cfg.cityZone();
        tz = zone == null ? java.util.TimeZone.getDefault().getID() : zone[1];
        Calendar c = ClockZone.at(System.currentTimeMillis(), tz);
        day = LocalDate.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)).toEpochDay();
        shift = HijriShift.fromFragment(cfg.fragment);
        head(S.t("تهنئة العيد"), S.t("ليلة العيد وأيامه، على الشاشة الرئيسية وشاشة التوقف"));
        final int top = TOP + lower();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(Dir.layout());
        root.addView(col, at(ROWS_W, -2, Dir.start(), EDGE, top));
        main = new Row(36, SWITCH_H);
        main.label.setText(S.t("تهنئة العيد"));
        main.setOnClickListener(v -> Eid.set(this, !shown()));
        col.addView(main, row(SWITCH_H, GAP));
        takbeer = new Row(36, SOURCE_H);
        String name = S.t("تكبير العيد"), from = Digits.of(S.t("الصيغة من فتوى الشيخ ابن باز، رقم %s", "8774"));
        android.text.SpannableString both = new android.text.SpannableString(name + "\n" + from);
        both.setSpan(new android.text.style.RelativeSizeSpan(24 / 36f), name.length(), both.length(), 0);
        takbeer.label.setText(both);
        takbeer.setOnClickListener(v -> Takbeer.set(this, !Takbeer.on(this)));
        takbeer.paint = () -> side(takbeer.isFocused());
        col.addView(takbeer, row(Math.round(SOURCE_H * big), 24));
        final long[] can = EidRule.choices(day, shift);
        if (can != null) {
            date = new Row(30, ROW_H);
            choice(date, ROWS_W, S.t("أول يوم في العيد"), () -> new String[] {"", String.valueOf(can[0]), String.valueOf(can[1])},
                    () -> Eid.said(this) == can[0] || Eid.said(this) == can[1] ? String.valueOf(Eid.said(this)) : "", v -> Eid.say(this, v.isEmpty() ? 0 : Long.parseLong(v)),
                    v -> v.isEmpty() ? S.t("حسب التقويم") : named(Long.parseLong(v)));
            col.addView(date, row(ROW_H, 24));
        }
        final boolean gifts = !Guests.on(this) && (!Parental.state(this).kids || EidGiftsActivity.hidden(this));   // what the greeting asks for its own button (EidHome)
        TextView see = plate(text(S.t("شوفها من الحين"), 26, medium, look.sub));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-2, -2);
        sp.bottomMargin = px(12);
        col.addView(see, sp);
        String[] names = {S.t("ليلة العيد"), S.t("عيد الفطر"), S.t("عيد الأضحى"), S.t("أيام التشريق")};
        LinearLayout two = null;   // side by side: the page is whole with the large font and the day's row too
        for (int i = 0; i < names.length; i++) {
            final int k = i;
            if (i % 2 == 0) {
                two = new LinearLayout(this);
                two.setLayoutDirection(Dir.layout());
                col.addView(two, row(ROW_H, GAP));
            }
            Row r = new Row(30, ROW_H);
            r.bare(names[i]);
            r.setOnClickListener(v -> open(k));
            r.paint = () -> { if (r.isFocused()) small(k); };
            LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -1, 1f);
            half.setMarginStart(i % 2 == 0 ? 0 : px(GAP));
            two.addView(r, half);
        }
        if (gifts) {   // «العيدية» itself, not a look at it: what is written is there until the day is over
            Row r = new Row(30, ROW_H);
            r.label.setText(S.t("العيدية"));
            r.setContentDescription(S.t("العيدية") + S.sep() + S.t("للصغار، بس للوناسة"));
            r.end(text(S.t("للصغار، بس للوناسة"), 26, regular, look.sub));
            r.paint = () -> ((TextView) r.getChildAt(r.getChildCount() - 1)).setTextColor(r.isFocused() ? look.onFocus : look.sub);
            r.setOnClickListener(v -> gifts());
            col.addView(r, row(ROW_H, GAP));
        }

        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setLayoutDirection(Dir.layout());
        mini = new FrameLayout(this);
        mini.setClipToOutline(true);
        mini.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        mini.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        mini.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        side.addView(mini, new LinearLayout.LayoutParams(-1, px(SIDE_W * 9f / 16)));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(Dir.layout());
        box.setPadding(px(32), px(24), px(32), px(26));
        box.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        when = text("", 30, medium, look.text);
        words = text("", 26, regular, look.sub);
        words.setLineSpacing(px(6), 1f);
        box.addView(when);
        box.addView(words);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = px(24);
        side.addView(box, bp);
        root.addView(side, at(SIDE_W, -2, Dir.end(), TITLE_EDGE, top));
        draw();
        small(first());
        main.requestFocus();
        if (b == null && getIntent().getBooleanExtra(TAKBEER, false)) root.post(() -> takbeer.requestFocus());   // once the window is there: before it, Android 13 and later answer as a touch screen and a row takes no focus
        Eid.listen(this, changed, true);
    }

    @Override protected void onDestroy() {
        Eid.listen(this, changed, false);
        if (small != null) small.close();
        if (whole != null) whole.close();
        super.onDestroy();
    }

    /** on, and not turned off for the Eid that is here */
    private boolean shown() { return Eid.on(this) && !EidRule.offNow(Eid.off(this), day, shift, Eid.said(this)); }

    private EidRule.Now nearest() {
        EidRule.Now f = EidRule.next(EidRule.FITR, day, shift, Eid.said(this)), a = EidRule.next(EidRule.ADHA, day, shift, Eid.said(this));
        return f.first < a.first ? f : a;
    }

    private int first() { return nearest().eid == EidRule.FITR ? 1 : 2; }

    private void draw() {
        if (isDestroyed()) return;
        main.on(shown());
        takbeer.on(Takbeer.on(this));
        if (date != null) date.paint.run();
        EidRule.Now n = nearest();
        String name = n.eid == EidRule.FITR ? S.t("عيد الفطر") : S.t("عيد الأضحى");
        next = name + S.sep() + named(n.first);
        side(takbeer.isFocused());
    }

    /** the box beside the rows says what the row under the focus is */
    private void side(boolean ofTakbeer) {
        when.setText(ofTakbeer ? S.t("بعد الصلاة أيام العيد") : next);
        words.setText(ofTakbeer ? S.t("بطاقة هادية على الشاشة الرئيسية وصفحة على شاشة التوقف، بدون صوت. من مغرب ليلة الفطر إلى صلاة العيد، ومن فجر عرفة إلى عصر ثالث أيام التشريق")
                : S.t("تجي من مغرب ليلة العيد، وصورك فوقها إذا عندك ألبوم. زر واحد يطفيها لهذا العيد"));
        if (ofTakbeer) small(CARD); else if (smallOf == CARD) root.post(() -> { if (smallOf == CARD && !takbeer.isFocused()) small(first()); });   // unless the next row has its own picture
    }

    /** the Eid that is here and its day, else the next one's first; by day or by night as the greeting is */
    private void gifts() {
        EidRule.Now n = nearest();
        int k = (int) Math.max(1, day - n.first + 1);
        Calendar c = ClockZone.at(System.currentTimeMillis(), tz);
        int minute = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        int[] sun = {-1, -1, -1};
        try { sun = sa.urtv.home.tilawah.EidTimes.today(this, cfg.placeFragment(), cfg.placeTicket()); } catch (RuntimeException ignored) { }
        EidGiftsActivity.open(this, new EidRule.Now(EidRule.DAY, n.eid, n.year, k, n.first), EidRule.dark(minute, sun[0], sun[1]), Parental.state(this).kids);
    }

    /** «الأربعاء ١٠ مارس» */
    private String named(long d) { return Digits.of(CouchDate.line(EidHome.noon(d, tz), tz, 0, MonthNames.levant(cfg.fragment), true, S.en())); }

    // ---------------------------------------------------------------- the greeting as it will be

    private EidRule.Now sample(int k) {
        if (k == 0) { EidRule.Now n = nearest(); return new EidRule.Now(EidRule.EVE, n.eid, n.year, 0, n.first); }
        EidRule.Now n = EidRule.next(k == 1 ? EidRule.FITR : EidRule.ADHA, day, shift, Eid.said(this));
        return k == 3 ? new EidRule.Now(EidRule.DAY, n.eid, n.year, 2, n.first) : n;
    }

    private EidScreen make(int k, float part) {
        EidRule.Now n = sample(k);
        boolean eve = n.what == EidRule.EVE;
        EidScreen.Words w = EidHome.words(this, n, cfg, tz, eve, false);
        EidScreen s = new EidScreen(this, w, new EidScreen.Host() {
            @Override public void apps() { shut(); }
            @Override public void stop() { }
            @Override public void gifts() { }
        }, false, false, Wide.font(this, "ThmanyahDisplay-Bold"), medium, regular);
        long on = n.first + (eve ? -1 : n.n - 1);
        int[] h = EidRule.house(on, shift, Eid.said(this));
        s.clock(ClockText.time(eve ? 20 : 9, eve ? 15 : 30, cfg.clock24(), Digits.latin()), Digits.of(EidHome.date(EidHome.noon(on, tz), tz, h, cfg)));
        EidHome.load(this, io, s, w, 0, part);
        return s;
    }

    private void small(int k) {
        if (smallOf == k) return;
        smallOf = k;
        if (small != null) small.close();
        small = null;
        mini.removeAllViews();
        int w = getResources().getDisplayMetrics().widthPixels, h = getResources().getDisplayMetrics().heightPixels;
        float part = px(SIDE_W) / (float) w;
        View v = k == CARD ? card() : (small = make(k, part)).view;
        v.setPivotX(Dir.rtl() ? w : 0);
        v.setPivotY(0);
        v.setScaleX(part);
        v.setScaleY(part);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h, android.view.Gravity.TOP | Dir.start());
        mini.addView(v, p);
    }

    /** the card over this TV's own home, drawn in small as the other pages do (HomeMini) */
    private View card() {
        final FrameLayout screen = new FrameLayout(this);
        final android.widget.ImageView home = new android.widget.ImageView(this);
        home.setScaleType(android.widget.ImageView.ScaleType.FIT_XY);
        screen.addView(home, new FrameLayout.LayoutParams(-1, -1));
        final TakbeerCard c = new TakbeerCard(this, screen, 1, Wide.font(this, "ThmanyahDisplay-Bold"), medium);
        String now = Takbeer.text(this, io, () -> runOnUiThread(() -> c.show("", Takbeer.text(this, io, () -> { }))));
        if (now != null) c.show("", now);
        final android.content.Context app = getApplicationContext();
        io.execute(() -> {
            try {
                final android.graphics.Bitmap b = new HomeMini(app, cfg).simple("", null, HomeMini.icons(app, 9, px(CouchPlan.ICON), GlassSource.light(app)), null, "", java.util.Collections.<String>emptySet());
                runOnUiThread(() -> home.setImageBitmap(b));
            } catch (RuntimeException | OutOfMemoryError ignored) { }   // no picture on this TV: the card over the page's own ground
        });
        return screen;
    }

    private void open(int k) {
        if (whole != null) return;
        whole = make(k, 1f);
        root.addView(whole.view, new FrameLayout.LayoutParams(-1, -1));
        whole.focus();
        if (k == 1 && !Ram.tight(this)) whole.fall();
    }

    private void shut() {
        if (whole == null) return;
        EidScreen s = whole;
        whole = null;
        s.close();
        root.removeView(s.view);
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        if (whole == null) return super.dispatchKeyEvent(e);
        return whole.key(e, new EidScreen.Host() {
            @Override public void apps() { shut(); }
            @Override public void stop() { }
            @Override public void gifts() { }
        }, null) || super.dispatchKeyEvent(e);
    }
}
