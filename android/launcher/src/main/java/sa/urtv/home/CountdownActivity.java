package sa.urtv.home;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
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
 * «العدّ التنازلي»: the person's own date, set on the TV: a name (one of a few, or typed), a day and a month. Opened by OK on the countdown's card in «بطاقاتك» only; the card as it
 * will be stands beside the choices. Nothing is written before the last row: it keeps the date (the settings app checks and writes it) and «بطاقاتك» puts the card in the place.
 */
public class CountdownActivity extends MiniPage {
    static final String THERE = "there";
    /** what «بطاقاتك» does next: RESULT_OK puts the card in the place, GONE takes it out */
    static final int GONE = RESULT_FIRST_USER;

    private static final int TOP = 230, ROWS_W = 680, ROW_H = 84, SAVE_H = 100, GAP = 10, CARD_W = 760, CARD_H = 160;
    static final String[] NAMES = {S.n("رحلتي"), S.n("إجازتي"), S.n("زواجي"), S.n("تخرّجي"), S.n("اختباراتي"), S.n("يوم ميلاد"), S.n("موعد مهم")};
    private static final String[] MONTHS = {S.n("يناير"), S.n("فبراير"), S.n("مارس"), S.n("أبريل"), S.n("مايو"), S.n("يونيو"), S.n("يوليو"), S.n("أغسطس"), S.n("سبتمبر"), S.n("أكتوبر"), S.n("نوفمبر"), S.n("ديسمبر")};

    private String name;
    private int day, month;
    private LocalDate today;
    private boolean levant, busy;
    private Row what, on;
    private View card;
    private TextView note;
    private AlertDialog editor;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        head(S.t("العدّ التنازلي"), S.t("كم باقي على تاريخك أنت"));
        ConfigSnapshot cfg = ConfigSnapshot.known();
        if (cfg == null) cfg = ConfigSnapshot.ui(this);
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
        if (b != null) { name = b.getString("name", name); day = b.getInt("day", day); month = b.getInt("month", month); }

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

        what = new Row(30, ROW_H);
        choice(what, ROWS_W, S.t("الاسم"), this::names, () -> name, v -> { name = v; draw(); }, v -> v);
        col.addView(what, row(ROW_H, GAP));
        Row typed = new Row(30, ROW_H);
        typed.bare(S.t("اكتب اسم ثاني"));
        typed.setOnClickListener(v -> type());
        col.addView(typed, row(ROW_H, GAP));
        on = new Row(30, ROW_H);
        choice(on, ROWS_W, S.t("اليوم في الشهر"), () -> numbers(CountdownPlan.len(month)), () -> String.valueOf(day), v -> { day = Integer.parseInt(v); draw(); }, Digits::of);
        col.addView(on, row(ROW_H, GAP));
        Row in = new Row(30, ROW_H);
        choice(in, ROWS_W, S.t("الشهر"), () -> numbers(12), () -> String.valueOf(month), v -> {
            month = Integer.parseInt(v);
            day = Math.min(day, CountdownPlan.len(month));
            on.paint.run();
            draw();
        }, v -> month(Integer.parseInt(v)));
        col.addView(in, row(ROW_H, GAP + 16));
        boolean there = getIntent().getBooleanExtra(THERE, false);
        col.addView(button(there ? S.t("احفظ") : S.t("حطها على شاشتك"), 34, () -> save(CountdownPlan.next(today, day, month).toString(), name)), row(SAVE_H, GAP));
        col.addView(button(S.t("المناسبات بس، بدون تاريخي"), 28, () -> save("clear", null)), row(ROW_H, GAP));
        if (there) col.addView(button(S.t("شيل البطاقة"), 28, () -> { setResult(GONE); finish(); }), row(ROW_H, GAP));

        card = new View(this) {
            @Override protected void onDraw(Canvas g) {
                android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                p.setColor(look.panel);
                float k = getHeight() / (float) CARD_H;
                g.drawRoundRect(new RectF(0, 0, getWidth(), getHeight()), 28 * k, 28 * k, p);
                CardFace.draw(g, 36 * k, getWidth() - 36 * k, getHeight() / 2f, words(), regular, medium, look.text, look.sub, k * 1.2f);
            }
        };
        root.addView(card, at(CARD_W, CARD_H, Dir.end(), TITLE_EDGE, top));
        note = text("", 26, regular, look.sub);
        note.setGravity(Gravity.CENTER_HORIZONTAL);
        note.setLineSpacing(px(6), 1f);
        root.addView(note, at(CARD_W, -2, Dir.end(), TITLE_EDGE, top + CARD_H + 24));
        draw();
        what.requestFocus();
    }

    @Override protected void onSaveInstanceState(Bundle b) {
        super.onSaveInstanceState(b);
        b.putString("name", name);
        b.putInt("day", day);
        b.putInt("month", month);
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

    private String month(int m) { return S.en() ? S.tv(MONTHS[m - 1]) : MonthNames.of(MONTHS[m - 1], levant); }

    /** the card as the home will say it: the name, how long, the date */
    private CardWords words() {
        LocalDate at = CountdownPlan.next(today, day, month);
        return new CardWords(name, when(CountdownPlan.days(today, at)), Digits.of(String.valueOf(at.getDayOfMonth())) + " " + month(at.getMonthValue()));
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
        LocalDate at = CountdownPlan.next(today, day, month);
        CardWords w = words();
        card.setContentDescription(w.label + S.sep() + w.main + S.sep() + String.join(" ", w.side));
        card.invalidate();
        note.setText(S.t("أقرب مرة يجي فيها: %s", Digits.of(String.valueOf(at.getDayOfMonth())) + " " + month(at.getMonthValue()) + " " + Digits.of(String.valueOf(at.getYear()))) + "\n"
                + S.t("وبعد ما يعدّي، ترجع البطاقة لأقرب مناسبة"));
    }

    private Row button(String words, int size, final Runnable go) {
        Row r = new Row(size, size > 30 ? SAVE_H : ROW_H);
        r.bare(words);
        r.setOnClickListener(v -> go.run());
        return r;
    }

    /** the TV's keyboard in a small box; «حفظ» only takes the name, the page writes it with the date */
    private void type() {
        final EditText in = new EditText(this);
        in.setSingleLine(true);
        in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);   // the person's own words are not for the keyboard's dictionary
        in.setText(java.util.Arrays.asList(names()).indexOf(name) == 0 && !S.tv(NAMES[0]).equals(name) ? name : "");
        in.setSelection(in.getText().length());
        in.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        editor = new AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert).setTitle(S.t("اسم تاريخك")).setView(in)
                .setPositiveButton(S.t("حفظ"), null).setNegativeButton(S.t("إلغاء"), null).create();
        editor.setOnDismissListener(d -> editor = null);
        editor.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        FocusGuard.dialog(editor).show();
        editor.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = InputNames.clean(in.getText().toString());
            if (s == null) { Toast.makeText(this, S.t("الاسم حتى %s حرفاً في سطر واحد", Digits.of(String.valueOf(InputNames.MAX_LEN))), Toast.LENGTH_SHORT).show(); return; }
            editor.dismiss();
            if (s.isEmpty()) return;
            name = s;
            what.paint.run();
            draw();
            on.requestFocus();
        });
        in.requestFocus();
    }

    private void save(final String date, final String called) {
        if (busy) return;
        busy = true;
        final Context app = getApplicationContext();
        io.execute(() -> {
            Bundle e = new Bundle();
            e.putString("countdown", date);
            if (called != null) e.putString("cdname", called);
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
