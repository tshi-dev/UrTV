package sa.urtv.home;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * «العدّ التنازلي»: what the card counts to, each turned on by itself, several at once: the salary (the 27th, or the person's own day), «حساب المواطن» (the 10th), the next school
 * break, and the person's own date (a name, one of a few or typed, a day and a month). Opened by OK on the countdown's card in «بطاقاتك» only; the card as it will be stands beside
 * the choices. Nothing is written before the last row: it keeps them (the settings app checks and writes them) and «بطاقاتك» puts the card in the place.
 */
public class CountdownActivity extends MiniPage {
    static final String THERE = "there";
    /** what «بطاقاتك» does next: RESULT_OK puts the card in the place, GONE takes it out */
    static final int GONE = RESULT_FIRST_USER;

    private static final int TOP = 220, ROWS_W = 840, ROW_H = 76, SAVE_H = 92, GAP = 8, CARD_W = 800, CARD_H = 470;
    static final String[] NAMES = {S.n("رحلتي"), S.n("إجازتي"), S.n("زواجي"), S.n("تخرّجي"), S.n("اختباراتي"), S.n("يوم ميلاد"), S.n("موعد مهم")};
    private static final String[] MONTHS = {S.n("يناير"), S.n("فبراير"), S.n("مارس"), S.n("أبريل"), S.n("مايو"), S.n("يونيو"), S.n("يوليو"), S.n("أغسطس"), S.n("سبتمبر"), S.n("أكتوبر"), S.n("نوفمبر"), S.n("ديسمبر")};

    private static final String[] DAYS = {S.n("الأحد"), S.n("الاثنين"), S.n("الثلاثاء"), S.n("الأربعاء"), S.n("الخميس"), S.n("الجمعة"), S.n("السبت")};

    private String name;
    private int day, month, salary;
    private boolean paid, citizen, school, own;
    private LocalDate today;
    private boolean levant, busy;
    private Row what, on;
    private View payRow;
    private final List<View> ownRows = new ArrayList<>();
    private View card;
    private TextView note;
    private Dialog editor;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        head(S.t("العدّ التنازلي"), S.t("شغّل اللي تبي يعدّ له، والأقرب يطلع كبير"));
        ConfigSnapshot cfg = ConfigSnapshot.known();
        if (cfg == null) cfg = ConfigSnapshot.ui(this);
        cfg = cfg.own();   // what is written back is the person's own, whatever the guests' mode hides
        String tz = cfg.cityZone() == null ? java.util.TimeZone.getDefault().getID() : cfg.cityZone()[1];
        Calendar now = ClockZone.at(System.currentTimeMillis(), tz);
        today = LocalDate.of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        levant = MonthNames.levant(cfg.fragment);
        LocalDate kept = CountdownPlan.date(cfg.fragment);
        String said = CountdownPlan.name(cfg.fragment);
        LocalDate at = kept != null ? kept : today.plusMonths(1);
        name = kept != null && !said.isEmpty() ? said : S.tv(NAMES[0]);
        day = at.getDayOfMonth();
        month = at.getMonthValue();
        salary = CountdownPlan.salary(cfg.fragment);
        paid = salary > 0;
        if (!paid) salary = CountdownPlan.SALARY;
        citizen = CountdownPlan.citizen(cfg.fragment);
        school = CountdownPlan.school(cfg.fragment);
        own = kept != null;
        if (b != null) {
            name = b.getString("name", name); day = b.getInt("day", day); month = b.getInt("month", month);
            salary = b.getInt("salary", salary); paid = b.getBoolean("paid", paid); citizen = b.getBoolean("citizen", citizen); school = b.getBoolean("school", school); own = b.getBoolean("own", own);
        }

        final int top = TOP + lower();
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setLayoutDirection(Dir.layout());
        col.setPadding(px(24), 0, px(24), px(40));
        col.setClipToPadding(false);
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        scroll.setFocusable(false);
        scroll.addView(col, new FrameLayout.LayoutParams(-1, -2));
        root.addView(scroll, at(ROWS_W + 48, -1, Dir.start(), 98 - 24, top));

        Row first = toggle(S.t("الراتب"), paid, v -> paid = v);
        col.addView(first, row(ROW_H, GAP));
        Row pay = new Row(30, ROW_H);
        choice(pay, ROWS_W, S.t("يوم الراتب في الشهر"), () -> numbers(31), () -> String.valueOf(salary), v -> { salary = Integer.parseInt(v); draw(); }, Digits::of);
        payRow = pay;
        col.addView(pay, row(ROW_H, GAP));
        col.addView(toggle(S.t("حساب المواطن"), citizen, v -> citizen = v), row(ROW_H, GAP));
        col.addView(toggle(S.t("إجازات المدارس"), school, v -> school = v), row(ROW_H, GAP));
        col.addView(toggle(S.t("تاريخ يخصّك"), own, v -> own = v), row(ROW_H, GAP));
        what = new Row(30, ROW_H);
        choice(what, ROWS_W, S.t("الاسم"), this::names, () -> name, v -> { name = v; draw(); }, v -> v);
        mine(col, what);
        Row typed = new Row(30, ROW_H);
        typed.bare(S.t("اكتب اسم ثاني"));
        typed.setOnClickListener(v -> type());
        mine(col, typed);
        on = new Row(30, ROW_H);
        choice(on, ROWS_W, S.t("اليوم في الشهر"), () -> numbers(CountdownPlan.len(month)), () -> String.valueOf(day), v -> { day = Integer.parseInt(v); draw(); }, Digits::of);
        mine(col, on);
        Row in = new Row(30, ROW_H);
        choice(in, ROWS_W, S.t("الشهر"), () -> numbers(12), () -> String.valueOf(month), v -> {
            month = Integer.parseInt(v);
            day = Math.min(day, CountdownPlan.len(month));
            on.paint.run();
            draw();
        }, v -> month(Integer.parseInt(v)));
        mine(col, in);
        View air = new View(this);
        col.addView(air, row(12, 0));
        boolean there = getIntent().getBooleanExtra(THERE, false);
        col.addView(button(there ? S.t("احفظ") : S.t("حطها على شاشتك"), 34, this::save), row(SAVE_H, GAP));
        if (there) col.addView(button(S.t("شيل البطاقة"), 28, () -> { setResult(GONE); finish(); }), row(ROW_H, GAP));

        card = new View(this) {
            @Override protected void onDraw(Canvas g) { face(g, getWidth(), getHeight()); }
        };
        root.addView(card, at(CARD_W, CARD_H, Dir.end(), TITLE_EDGE, top));
        note = text("", 26, regular, look.sub);
        note.setGravity(Gravity.CENTER_HORIZONTAL);
        note.setLineSpacing(px(6), 1f);
        root.addView(note, at(CARD_W, -2, Dir.end(), TITLE_EDGE, top + CARD_H + 24));
        draw();
        first.requestFocus();
    }

    private interface Turn { void to(boolean on); }

    /** one thing to count to: OK turns it on and off, its own rows come and go with it */
    private Row toggle(String words, boolean was, final Turn t) {
        final Row r = new Row(30, ROW_H);
        final boolean[] on = {was};
        r.label.setText(words);
        r.on(was);
        r.setOnClickListener(v -> { on[0] = !on[0]; t.to(on[0]); r.on(on[0]); draw(); });
        return r;
    }

    private void mine(LinearLayout col, View r) {
        ownRows.add(r);
        col.addView(r, row(ROW_H, GAP));
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("name", name);
        b.putInt("day", day);
        b.putInt("month", month);
        b.putInt("salary", salary);
        b.putBoolean("paid", paid);
        b.putBoolean("citizen", citizen);
        b.putBoolean("school", school);
        b.putBoolean("own", own);
    }

    /** the few names, and the person's own first when it is none of them */
    private String[] names() {
        List<String> l = new ArrayList<>();
        for (String n : NAMES) l.add(S.tv(n));
        if (!l.contains(name)) l.add(0, name);
        return l.toArray(new String[0]);
    }

    private static String[] numbers(int n) {
        String[] out = new String[n];
        for (int i = 0; i < n; i++) out[i] = String.valueOf(i + 1);
        return out;
    }

    private String month(int m) { return month(m, levant); }
    static String month(int m, boolean levant) { return S.en() ? S.tv(MONTHS[m - 1]) : MonthNames.of(MONTHS[m - 1], levant); }

    /** one day the card counts to; {@code on} null: the school break, whose day the home reads from the ministry's calendar */
    private static final class Line {
        final String name;
        final LocalDate was, on;
        Line(String name, LocalDate was, LocalDate on) { this.name = name; this.was = was; this.on = on; }
    }

    /** what is turned on, the nearest first, as the home will order it */
    private List<Line> lines() {
        List<Line> l = new ArrayList<>();
        if (own) l.add(new Line(name, null, CountdownPlan.next(today, day, month)));
        if (paid) pay(l, S.t("الراتب"), salary);
        if (citizen) pay(l, S.t("حساب المواطن"), CountdownPlan.CITIZEN);
        java.util.Collections.sort(l, (a, b) -> a.on.compareTo(b.on));
        if (school) l.add(new Line(S.t("إجازات المدارس"), null, null));
        return l;
    }

    private void pay(List<Line> l, String called, int dom) {
        LocalDate[] at = CountdownPlan.pay(today, dom);
        l.add(new Line(called, at[0], at[1]));
    }

    private String said(Line x) { return x.on == null ? S.t("أقرب إجازة") : when(CountdownPlan.days(today, x.on)); }

    private String date(LocalDate at) {
        String m = month(at.getMonthValue()), d = Digits.of(String.valueOf(at.getDayOfMonth()));
        return S.tv(DAYS[at.getDayOfWeek().getValue() % 7]) + " " + d + " " + m;
    }

    /** the cards' gold; on a light look one that reads on white */
    private int gold() { return look.light ? 0xFFB86A00 : 0xFFEBC77F; }

    /** the card as the home will draw it (html li.cdb): the nearest one big, its date, the thin line of the wait, the next ones under it */
    private void face(Canvas g, int w, int h) {
        android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        float k = h / (float) CARD_H, l = 48 * k, r = w - 48 * k, y = 66 * k;
        p.setColor(look.panel);
        g.drawRoundRect(new RectF(0, 0, w, h), 32 * k, 32 * k, p);
        List<Line> all = lines();
        Line x = all.isEmpty() ? null : all.get(0);
        CardFace.line(g, x == null ? S.t("العدّ التنازلي") : x.name, l, r, y, CardFace.ink(regular, 30, gold(), k), true, r - l);
        CardFace.line(g, x == null ? S.t("أقرب مناسبة") : said(x), l, r, y + 74 * k, CardFace.ink(medium, 80, look.text, k), true, r - l);
        CardFace.line(g, x == null ? S.t("رمضان والعيدين والحج واليوم الوطني") : x.on == null ? S.t("من تقويم وزارة التعليم") : date(x.on), l, r, y + 146 * k, CardFace.ink(regular, 32, look.sub, k), true, r - l);
        int done = x == null || x.on == null ? -1 : CountdownPlan.done(x.was, today, x.on);
        if (done >= 0) {
            float top = y + 184 * k, line = (r - l) * done / 100f;
            p.setColor(look.text & 0xFFFFFF | 0x30000000);
            g.drawRoundRect(new RectF(l, top, r, top + 8 * k), 4 * k, 4 * k, p);
            p.setColor(gold());
            if (done > 0) g.drawRoundRect(Dir.rtl() ? new RectF(r - line, top, r, top + 8 * k) : new RectF(l, top, l + line, top + 8 * k), 4 * k, 4 * k, p);
        }
        for (int i = 1; i < Math.min(4, all.size()); i++) {
            float at = y + (238 + (i - 1) * 56) * k, end = CardFace.line(g, said(all.get(i)), l, r, at, CardFace.ink(regular, 30, look.sub, k), false, 1e9f);
            CardFace.line(g, all.get(i).name, l, r, at, CardFace.ink(regular, 30, look.text, k), true, r - l - end - 24 * k);
        }
    }

    static String when(int n) {
        String s = Digits.of(String.valueOf(n));
        switch (CountdownPlan.way(n)) {
            case 0: return S.t("اليوم");
            case 1: return S.t("غداً");
            case 2: return S.t("بعد يومين");
            case 3: return S.t("بعد %s أيام", s);
            default: return S.t("بعد %s يوماً", s);
        }
    }

    private void draw() {
        payRow.setVisibility(paid ? View.VISIBLE : View.GONE);
        for (View v : ownRows) v.setVisibility(own ? View.VISIBLE : View.GONE);
        StringBuilder say = new StringBuilder();
        for (Line x : lines()) say.append(say.length() > 0 ? S.sep() : "").append(x.name).append(" ").append(said(x));
        card.setContentDescription(say.length() > 0 ? say : S.t("أقرب مناسبة"));
        card.invalidate();
        String words = paid || citizen ? S.t("لو جا يوم جمعة ينزل الخميس قبله، ولو جا سبت ينزل الأحد بعده") : "";
        if (own) words += (words.isEmpty() ? "" : "\n") + S.t("أقرب مرة يجي فيها تاريخك: %s", date(CountdownPlan.next(today, day, month)) + " " + Digits.of(String.valueOf(CountdownPlan.next(today, day, month).getYear())));
        if (words.isEmpty()) words = S.t("إذا ما شغّلت شي، البطاقة تعدّ لأقرب مناسبة");
        note.setText(words);
    }

    private Row button(String words, int size, final Runnable go) {
        Row r = new Row(size, size > 30 ? SAVE_H : ROW_H);
        r.bare(words);
        r.setOnClickListener(v -> go.run());
        return r;
    }

    /** the TV's keyboard in a wide, low box (Ask); «حفظ» only takes the name, the page writes it with the date */
    private void type() {
        Ask q = new Ask(this, R.drawable.ic_note, S.t("اسم تاريخك"), null);
        final EditText in = q.field(java.util.Arrays.asList(names()).indexOf(name) == 0 && !S.tv(NAMES[0]).equals(name) ? name : "", null);
        q.answer(S.t("حفظ"), () -> {
            String s = InputNames.clean(in.getText().toString());
            if (s == null) { Toast.makeText(this, S.t("الاسم حتى %s حرفاً في سطر واحد", Digits.of(String.valueOf(InputNames.MAX_LEN))), Toast.LENGTH_SHORT).show(); return false; }
            if (s.isEmpty()) return true;
            name = s;
            what.paint.run();
            draw();
            on.requestFocus();
            return true;
        });
        q.answer(S.t("إلغاء"), null);
        editor = q.dialog;
        editor.setOnDismissListener(d -> editor = null);
        q.show();
    }

    private void save() {
        if (busy) return;
        busy = true;
        final String date = own ? CountdownPlan.next(today, day, month).toString() : "clear", called = own ? name : null, more = CountdownPlan.more(paid ? salary : 0, citizen, school);
        final Context app = getApplicationContext();
        io.execute(() -> {
            Bundle e = new Bundle();
            e.putString("countdown", date);
            if (called != null) e.putString("cdname", called);
            e.putString("cdmore", more);
            final boolean ok = LayoutsActivity.write(app, e);
            ConfigSnapshot.expire();
            runOnUiThread(() -> {
                busy = false;
                if (isDestroyed()) return;
                if (!ok) { Toast.makeText(this, S.t("ما انحفظ. حدّث تطبيق شاشة التوقف وجرّب مرة ثانية"), Toast.LENGTH_LONG).show(); return; }
                setResult(RESULT_OK);
                finish();
            });
        });
    }

    @Override protected void onDestroy() {
        if (editor != null) editor.dismiss();
        super.onDestroy();
    }
}
