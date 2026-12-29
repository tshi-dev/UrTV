package sa.urtv.home;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.List;

import sa.urtv.home.phone.TextTarget;

/**
 * 4.5 «صباح المدرسة» as a page: off until its switch is pressed; the time they leave, a second one, Ramadan's; one press for a day without school; and the seven days, each with school or not
 * and with a word of its own (◀ ▶ through the ready ones, OK to write one, or typed on the phone: TextTarget). Everything is kept as it is pressed (School). Opened by a row of the
 * screensaver's settings and by Ramadan's question (a signature permission); by nothing outside our apps.
 */
public class SchoolActivity extends MiniPage implements TextTarget {
    /** the row of Ramadan's time has the focus */
    static final String RAMADAN = "ramadan";
    /** px of 1920 x 1080 */
    private static final int EDGE = 98, TOP = 212, ROWS_W = 850, SIDE_W = 850, GAP = 10;
    /** the times offered for Ramadan: school begins later then */
    private static final int LATE = 7 * 60;
    private static final String OFF = "-";
    /** the ready words; «» is school and nothing more */
    private static final String[] READY = {"", S.n("رياضة"), S.n("فنية"), S.n("حاسب"), S.n("مكتبة"), S.n("اختبار"), S.n("رحلة")};

    private ConfigSnapshot cfg;
    private long day;
    private Row main, first, second, ramadan, today, tomorrow, see;
    private final Row[] days = new Row[7];
    private final String[] typed = new String[7];   // a word of their own stays among the ready ones while they look
    private TextView note;
    private SchoolScreen whole;
    private android.app.Dialog asking;
    private EditText field;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (p, k) -> runOnUiThread(this::draw);   // held here: the listeners are weak

    @Override boolean onPhoto() { return true; }   // the home's photo stands behind it

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        cfg = ConfigSnapshot.known();
        if (cfg == null) cfg = ConfigSnapshot.ui(this);
        day = now();
        head(S.t("صباح المدرسة"), S.t("كم باقي وتطلعون، كبير على شاشتك وشاشة التوقف"));
        final int top = TOP + lower(), h = big > 1.05f ? 74 : 90;
        SchoolRule.Plan p = School.plan(this);

        LinearLayout col = column(ROWS_W, Dir.start(), EDGE, top);
        main = new Row(34, h + 14);
        main.label.setText(S.t("صباح المدرسة"));
        main.setOnClickListener(v -> turn(!School.on(this)));
        col.addView(main, row(h + 14, GAP + 6));
        first = time(col, h, S.t("نطلع الساعة"), "first", () -> times(SchoolRule.EARLIEST, SchoolRule.NONE), null);
        second = time(col, h, S.t("وقت ثاني لأهل البيت"), "second", () -> { SchoolRule.Plan q = School.plan(this); return times(q.first + SchoolRule.STEP, q.second); }, S.t("بدون"));
        ramadan = time(col, h, S.t("في رمضان"), "ramadan", () -> times(LATE, School.plan(this).ramadan), S.t("نفس الوقت"));
        today = free(col, h, S.t("اليوم ما فيه مدرسة"), 0);
        tomorrow = free(col, h, S.t("غداً ما فيه مدرسة"), 1);
        see = new Row(30, h);
        see.bare(S.t("شوفها الحين"));
        see.setOnClickListener(v -> look());
        col.addView(see, row(h, 0));

        LinearLayout side = column(SIDE_W, Dir.end(), EDGE, top);
        for (int i = 0; i < 7; i++) { typed[i] = p.words[i]; days[i] = day(side, h - 6, i); }
        note = text("", 25, regular, look.sub);
        note.setMinLines(2);   // one line or two, the box stays as it is
        note.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        note.setPadding(px(26), px(14), px(26), px(16));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = px(6);
        side.addView(note, np);

        for (Row r : new Row[] {main, see}) if (r.getId() == View.NO_ID) r.setId(View.generateViewId());
        days[0].setNextFocusUpId(main.getId());   // ◀ ▶ change a day's word, so the way back to the other column is over the first day and under the last
        days[6].setNextFocusDownId(see.getId());
        root.getViewTreeObserver().addOnGlobalFocusChangeListener((was, is) -> tell());
        draw();
        (getIntent().getBooleanExtra(RAMADAN, false) ? ramadan : main).requestFocus();
        School.listen(this, changed, true);
        if (School.on(this)) load();
    }

    @Override protected void onDestroy() {
        School.listen(this, changed, false);
        if (asking != null) { try { asking.dismiss(); } catch (RuntimeException ignored) { } asking = null; }
        if (whole != null) whole.close();
        super.onDestroy();
    }

    /** the breaks, read here and asked for once it is on; the note says what came */
    private void load() {
        io.execute(() -> {
            School.load(this);
            runOnUiThread(this::draw);
        });
    }

    private void turn(boolean yes) {
        School.set(this, yes);
        if (yes) load();
    }

    private LinearLayout column(int w, int side, int edge, int top) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(Dir.layout());
        root.addView(col, at(w, -2, side, edge, top));
        return col;
    }

    // ---------------------------------------------------------------- the times

    /** a row whose value is a time; {@code none} is what its first value says when there may be no time */
    private Row time(LinearLayout col, int h, String title, final String key, final All all, final String none) {
        Row r = new Row(30, h);
        choice(r, ROWS_W, title, () -> {
            if (none == null) return all.get();
            List<String> l = new ArrayList<>(Arrays.asList(all.get()));
            l.add(0, String.valueOf(SchoolRule.NONE));
            return l.toArray(new String[0]);
        }, () -> { SchoolRule.Plan p = School.plan(this); return String.valueOf("first".equals(key) ? p.first : "second".equals(key) ? p.second : p.ramadan); },
                v -> School.keep(this, key, Integer.parseInt(v)), v -> v.equals("-1") ? none : clock(Integer.parseInt(v)));
        col.addView(r, row(h, GAP));
        return r;
    }

    /** in steps of five minutes from {@code from}, with the one that is kept among them */
    private static String[] times(int from, int kept) {
        List<String> l = new ArrayList<>();
        if (kept != SchoolRule.NONE && kept < from) l.add(String.valueOf(kept));
        for (int m = from; m <= SchoolRule.LATEST; m += SchoolRule.STEP) l.add(String.valueOf(m));
        return l.toArray(new String[0]);
    }

    private String clock(int minute) { return ClockText.time(minute / 60, minute % 60, cfg.clock24(), Digits.latin()); }

    // ---------------------------------------------------------------- the days

    private int why(long of) { return SchoolRule.day(School.plan(this), of, Eid.house(this, cfg.fragment, of), School.breaks()); }

    /** the city's day: asked at each press and drawing, a page left open goes past midnight */
    private long now() {
        String[] zone = cfg.cityZone();
        return Eid.dayOf(ClockZone.at(System.currentTimeMillis(), zone == null ? java.util.TimeZone.getDefault().getID() : zone[1]));
    }

    /** one press: no school on that day; a day that has none anyway says so */
    private Row free(LinearLayout col, int h, String words, final int ahead) {
        final Row r = new Row(30, h);
        r.label.setText(words);
        r.setOnClickListener(v -> {
            if (day != now()) { draw(); return; }   // midnight went by: the rows say the new day first
            int w = why(day + ahead);
            if (w == SchoolRule.SCHOOL || w == SchoolRule.PRESSED) School.free(this, day, day + ahead, w == SchoolRule.SCHOOL);
            else Say.make(this, S.t("إجازة من قبل"), Toast.LENGTH_SHORT).show();
        });
        col.addView(r, row(h, GAP));
        return r;
    }

    private Row day(LinearLayout side, int h, final int d) {
        Row r = new Row(30, h);
        choice(r, SIDE_W, S.tv(CountdownActivity.DAYS[d]), () -> {
            List<String> l = new ArrayList<>();
            l.add(OFF);
            l.addAll(Arrays.asList(READY));
            if (!l.contains(typed[d])) l.add(typed[d]);
            return l.toArray(new String[0]);
        }, () -> { SchoolRule.Plan p = School.plan(this); return (p.days >> d & 1) == 0 ? OFF : p.words[d]; },
                v -> put(d, v), v -> v.equals(OFF) ? S.t("ما فيه مدرسة") : v.isEmpty() ? S.t("مدرسة") : S.tv(v));
        r.setOnClickListener(v -> write(d));   // OK writes: the arrows go through the ready ones
        side.addView(r, row(h, GAP - 2));
        return r;
    }

    private void put(int d, String v) {
        int was = School.plan(this).days;
        School.keep(this, "days", v.equals(OFF) ? was & ~(1 << d) : was | 1 << d);
        if (!v.equals(OFF)) School.word(this, d, v);
    }

    /** the word of a day by hand: «رياضة، سارة» */
    private void write(final int d) {
        if (asking != null && asking.isShowing()) return;
        SchoolRule.Plan p = School.plan(this);
        final Ask q = new Ask(this, R.drawable.ic_school, S.t("كلمة %s", S.tv(CountdownActivity.DAYS[d])), S.t("مثل رياضة، سارة. اكتبها هنا أو من جوالك"));
        final EditText f = field = q.field(S.tv(p.words[d]), S.t("رياضة، سارة"));
        f.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(SchoolRule.LONG)});
        final int of = d;
        q.answer(S.t("احفظ"), () -> { wrote(of, f.getText().toString()); return true; }).answer(S.t("إلغاء"), null);
        asking = q.show();
        writing = d;
        asking.setOnDismissListener(x -> { asking = null; field = null; });
    }
    private int writing;

    private void wrote(int d, String s) {
        String w = SchoolRule.clean(s);
        for (String r : READY) if (!r.isEmpty() && w.equals(S.tv(r))) w = r;   // a ready word is kept as itself, whatever the language it was left in
        typed[d] = w;
        put(d, w);
    }

    /** from the phone: into the question that is open, or straight to the day that is chosen; nowhere else on this page */
    @Override public boolean acceptText(String text) {
        String w = SchoolRule.clean(text);
        if (w.isEmpty()) return false;
        if (field != null && asking != null) { wrote(writing, w); asking.dismiss(); return true; }
        for (int d = 0; d < 7; d++) if (days[d].isFocused()) { wrote(d, w); return true; }
        return false;
    }

    @Override public String took() { return "typed"; }

    // ---------------------------------------------------------------- what stands there

    private void draw() {
        if (isDestroyed()) return;
        day = now();
        main.on(School.on(this));
        for (Row r : new Row[] {first, second, ramadan}) r.paint.run();
        for (Row r : days) r.paint.run();
        today.on(why(day) != SchoolRule.SCHOOL);
        tomorrow.on(why(day + 1) != SchoolRule.SCHOOL);
        tell();
    }

    /** one plain line about the row that is chosen, in one place under the days, so that nothing moves */
    private void tell() {
        if (note == null || first == null || tomorrow == null) return;
        String before = Digits.of(String.valueOf(SchoolRule.BEFORE)), s;
        if (first.isFocused()) s = S.t("وقت ما تطلعون من البيت. العدّ يبدأ قبله بـ%s دقيقة.", before);
        else if (second.isFocused()) s = S.t("إذا أحد يطلع بعدكم أو قبلكم، العدّ يطلع له بعد.");
        else if (ramadan.isFocused()) s = S.t("لرمضان بس، وبعده يرجع وقتكم وحده.");
        else if (today.isFocused()) s = S.t("اليوم بس، وتطلع في يوم المدرسة الجاي.") + " " + holidays();
        else if (tomorrow.isFocused()) s = S.t("بكرة بس، وتطلع في يوم المدرسة اللي بعده.") + " " + holidays();
        else if (see.isFocused()) s = S.t("تشوفون الصفحة مثل ما تطلع الصبح. زر الرجوع يرجّعكم هنا.");
        else if (onDay()) s = S.t("الأسهم على الكلمات الجاهزة، واختيار تكتب كلمتكم، من الريموت أو الجوال.");
        else s = S.t("تطلع قبل الوقت بـ%s دقيقة، إذا التلفزيون شغّال.", before) + " " + holidays();
        note.setText(s);
    }

    private boolean onDay() { for (Row r : days) if (r != null && r.isFocused()) return true; return false; }

    /** the next break we know, and what is known when none came */
    private String holidays() {
        long[][] all = School.breaks();
        long[] next = null;
        if (all != null) for (long[] b : all) if (b[1] >= day && (next == null || b[0] < next[0])) next = b;
        if (next == null) return School.on(this) ? S.t("تقويم الإجازات ما وصل للحين، والأعياد نعرفها.") : S.t("وما تطلع في الإجازات والأعياد.");
        return next[0] <= day ? S.t("الحين إجازة إلى %s.", named(next[1])) : S.t("أقرب إجازة %s.", named(next[0]));
    }

    private String named(long d) {
        String[] zone = cfg.cityZone();
        String tz = zone == null ? java.util.TimeZone.getDefault().getID() : zone[1];
        Calendar c = EidHome.noon(d, tz);
        return Digits.of(CouchDate.line(c, tz, 0, MonthNames.levant(cfg.fragment), true, S.en()));
    }

    // ---------------------------------------------------------------- the page itself, as it will be

    private void look() {
        if (whole != null) return;
        long of = day = now();
        for (int i = 0; i < 7 && why(of) != SchoolRule.SCHOOL; i++) of++;   // the next morning of school, with its word
        SchoolScreen.Words w = SchoolHome.words(School.plan(this), of, Greeting.air(this, cfg));
        w.left = 12;
        w.off = WatchTime.turnsOff();
        w.saver = !w.off;
        whole = new SchoolScreen(this, new SchoolScreen.Host() {
            @Override public void gone() { shut(); }
            @Override public void today() { shut(); }
            @Override public void never() { shut(); }
        }, false, Wide.font(this, "ThmanyahDisplay-Bold"), medium, regular);
        whole.show(w);
        whole.load(io);
        root.addView(whole.view, new FrameLayout.LayoutParams(-1, -1));
        whole.focus();
    }

    private void shut() {
        if (whole == null) return;
        SchoolScreen s = whole;
        whole = null;
        s.close();
        root.removeView(s.view);
        see.requestFocus();   // where they pressed
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) { return whole != null && whole.key(e, null) || super.dispatchKeyEvent(e); }
}
