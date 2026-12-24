package sa.urtv.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * «وقت الأطفال كل يوم» (KidsDay), a page of «الرقابة الأبوية» and opened by it alone, so behind its PIN: how long in a day, on school days and at the weekend, or until an hour of the
 * evening; with kids mode by itself, or when a parent starts it. Beside the rows the moon's arc as it stands today, and in plain words what happens at the end, on this TV as it is:
 * without the add-on an open app cannot be stopped, and the page says so, with one press to turn it on.
 */
public class KidsTimeActivity extends MiniPage {
    /** px of 1920 x 1080 */
    private static final int EDGE = 98, TOP = 220, ROWS_W = 840, SWITCH_H = 112, ROW_H = 78, GAP = 9, SIDE_W = 800, SKY_H = 250, SKY_LARGE = 190;

    private Row main, begin;
    private LinearLayout rows;
    private Row when, how, school, weekend;
    private TextView today, end, helper;
    private Row extras;
    private View sky;
    private PinPrompt.Before adhan;

    @Override boolean onPhoto() { return true; }   // 4.5: the home's photo stands behind it

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        adhan = Parental.adhanFirst(this);
        head(S.t("وقت الأطفال كل يوم"), S.t("يختار الأهل كم، والقمر يقول لهم متى يوقفون"));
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
        root.addView(scroll, at(ROWS_W + 48, -1, Dir.start(), EDGE - 24, top));

        main = new Row(36, SWITCH_H);
        main.label.setText(S.t("وقت معيّن كل يوم"));
        main.setOnClickListener(v -> flip());
        col.addView(main, row(SWITCH_H, 24));
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setLayoutDirection(Dir.layout());
        col.addView(rows, new LinearLayout.LayoutParams(-1, -2));
        when = new Row(30, ROW_H);
        choice(when, ROWS_W, S.t("متى يبدأ"), () -> two(), () -> bit(day().press), v -> keep(d -> d.press = v.equals("1")), v -> v.equals("1") ? S.t("إذا بدأناه إحنا") : S.t("مع وضع الأطفال"));
        rows.addView(when, row(ROW_H, GAP));
        how = new Row(30, ROW_H);
        choice(how, ROWS_W, S.t("كيف نحسبه"), () -> two(), () -> bit(day().hour), v -> { keep(d -> d.hour = v.equals("1")); school.paint.run(); weekend.paint.run(); }, v -> v.equals("1") ? S.t("إلى ساعة معيّنة") : S.t("مدة في اليوم"));
        rows.addView(how, row(ROW_H, GAP));
        school = of(S.t("أيام المدرسة"), false);
        weekend = of(S.t("الجمعة والسبت"), true);
        begin = new Row(30, ROW_H);
        begin.bare(S.t("ابدأ وقتهم الحين"));
        begin.setOnClickListener(v -> { WatchTime.startDay(this); toast(S.t("بدأ وقتهم")); draw(); });
        rows.addView(begin, row(ROW_H, GAP));

        side(top);
        draw();
        main.requestFocus();
        InternalReceivers.register(this, changed, new IntentFilter(SleepTimer.CHANGED));
    }

    private final BroadcastReceiver changed = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { draw(); }   // a minute has passed, or the phone gave more
    };

    @Override protected void onResume() {
        super.onResume();
        Extras.refresh();
        draw();
    }

    /** the PIN opened this page once: it is not there for whoever turns the TV on, or comes back from the screensaver or another app; nor is «الرقابة الأبوية» under it */
    @Override protected void onStop() {
        super.onStop();
        if (isChangingConfigurations() || isFinishing()) return;
        Parental.SESSION.clear();
        finish();
    }

    @Override protected void onDestroy() {
        try { unregisterReceiver(changed); } catch (RuntimeException ignored) { }
        super.onDestroy();
    }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) { return adhan.take(e) || super.dispatchKeyEvent(e); }

    // ---------------------------------------------------------------- the rows

    private interface Change { void to(KidsDay.Day d); }

    private KidsDay.Day day() { return WatchTime.day(this); }

    private void keep(Change c) {
        KidsDay.Day d = day();
        c.to(d);
        WatchTime.choose(this, d);
        draw();
    }

    private static String[] two() { return new String[] {"0", "1"}; }
    private static String bit(boolean b) { return b ? "1" : "0"; }

    /** how long, or until when, on these days */
    private Row of(String title, final boolean rest) {
        Row r = new Row(30, ROW_H);
        choice(r, ROWS_W, title, this::values, () -> {
            KidsDay.Day d = day();
            return String.valueOf(d.hour ? rest ? d.weekendAt : d.schoolAt : rest ? d.weekend : d.school);
        }, v -> keep(d -> {
            int n = Integer.parseInt(v);
            if (d.hour) { if (rest) d.weekendAt = n; else d.schoolAt = n; }
            else if (rest) d.weekend = n; else d.school = n;
        }), v -> say(Integer.parseInt(v)));
        rows.addView(r, row(ROW_H, GAP));
        return r;
    }

    private String say(int n) { return day().hour ? WatchWords.clock(n % 1440) : WatchWords.span(n); }

    private String[] values() {
        boolean hour = day().hour;
        String[] all = new String[hour ? (KidsDay.LAST_HOUR - KidsDay.FIRST_HOUR) / KidsDay.HOUR_STEP + 1 : KidsDay.LENGTHS.length];
        for (int i = 0; i < all.length; i++) all[i] = String.valueOf(hour ? KidsDay.FIRST_HOUR + i * KidsDay.HOUR_STEP : KidsDay.LENGTHS[i]);
        return all;
    }

    /** on needs the family PIN: without one nobody could give more time or open the TV. It is made here, then it is on */
    private void flip() {
        if (day().on) { keep(d -> d.on = false); return; }
        if (Parental.pin(this).isSet()) { keep(d -> d.on = true); return; }
        new Ask(this, R.drawable.ic_sleep, S.t("نحتاج رقم سري للعائلة"), S.t("عشان ما يزيد الوقت ولا يوقفه إلا أنتم. أربعة أرقام تختارونها مرة وحدة"))
                .answer(S.t("نختار الرقم"), () -> { root.post(() -> Parental.choose(this, adhan, () -> keep(d -> d.on = true), () -> { })); return true; })
                .answer(S.t("مو الحين"), null).safe().show();
    }

    // ---------------------------------------------------------------- beside them

    private void side(int top) {
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setLayoutDirection(Dir.layout());
        sky = new View(this) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas g) { MoonArt.arc(g, p, getWidth(), getHeight(), share(), Dir.rtl()); }
        };
        sky.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        sky.setBackground(GlassPaint.fill(this, 0xFF10131C, 14, 0));
        FrameLayout top2 = new FrameLayout(this);
        top2.addView(sky, new FrameLayout.LayoutParams(-1, -1));
        today = text("", 32 / calm(), medium, 0xFFFFFDF6);
        today.setGravity(Gravity.CENTER);
        top2.addView(today, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM));
        ((FrameLayout.LayoutParams) today.getLayoutParams()).bottomMargin = px(large() ? 16 : 26);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, px(large() ? SKY_LARGE : SKY_H));
        sp.bottomMargin = px(24);
        side.addView(top2, sp);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(Dir.layout());
        box.setPadding(px(32), px(28), px(32), px(30));
        box.setBackground(GlassPaint.fill(this, panel(), 14, 0));
        part(box, S.t("وش نحسب"), S.t("بس وقت ما يتفرّجون. إذا انطفت الشاشة أو طلعت شاشة التوقف يوقف العدّ"), 0);
        end = part(box, S.t("إذا خلص وقتهم"), "", 22);
        side.addView(box, new LinearLayout.LayoutParams(-1, -2));
        helper = text("", 26 / calm(), regular, look.sub);
        helper.setLineSpacing(px(6), 1f);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = px(22);
        box.addView(helper, hp);
        root.addView(side, at(SIDE_W, -2, Dir.end(), TITLE_EDGE, top));

        extras = new Row(30, ROW_H);   // under the rows, where the remote can reach it
        extras.bare(S.t("شغّل إضافات تلفزيونك"));
        extras.setOnClickListener(v -> Parental.guard(this, adhan, "إعدادات التلفزيون", ParentalPolicy.targets(ParentalPolicy.SLEEP_ACCESSIBILITY, null),
                () -> { try { startActivity(Extras.intent(this, "pin")); } catch (RuntimeException ignored) { } }, () -> { }));
        rows.addView(extras, row(ROW_H, GAP));
    }

    private boolean large() { return big > 1.05f; }

    /** the TV's large font: the words beside the rows grow a little only, so all of them stay on the screen */
    private float calm() { return large() ? big / 1.05f : 1f; }

    private TextView part(LinearLayout box, String title, String words, int above) {
        TextView t = text(title, 30 / calm(), medium, look.text), w = text(words, 26 / calm(), regular, look.sub);
        w.setLineSpacing(px(6), 1f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2), p = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = px(above);
        p.topMargin = px(4);
        box.addView(t, tp);
        box.addView(w, p);
        return w;
    }

    /** the share of today that is left, 1 when it has not begun */
    private float share() {
        WatchRule.State s = WatchTime.copy(this);
        KidsDay.Day d = day();
        int left = WatchTime.dayLeft(this);
        if (!d.on || left < 0 || WatchTime.over(this)) return WatchTime.over(this) ? 0f : 1f;
        if (s.day && s.total > 0) return WatchRule.share(WatchTime.left(this), s.total);
        long whole = d.hour ? left : (d.rest ? d.weekend : d.school) + d.extra / WatchRule.MIN;
        return d.first == 0 || whole <= 0 ? 1f : Math.min(1f, left / (float) whole);
    }

    private void draw() {
        if (isDestroyed() || extras == null) return;
        KidsDay.Day d = day();
        main.on(d.on);
        int left = WatchTime.dayLeft(this);
        boolean start = d.on && d.press && !d.started && left > 0;
        if (!start && begin.isFocused()) when.requestFocus();
        begin.setVisibility(start ? View.VISIBLE : View.GONE);
        today.setText(!d.on ? S.t("القمر ينزل مع وقتهم") : d.free ? S.t("اليوم مفتوح لهم") : left <= 0 ? S.t("خلص وقتهم اليوم") : S.t("باقي لهم اليوم %s", WatchWords.span(left)));
        sky.invalidate();
        boolean off = WatchTime.turnsOff(), on = Extras.enabled();
        end.setText(off ? S.t("ينام القمر ونص دقيقة وينطفي التلفزيون. وقت زيادة برقمكم السري، وبكرة يبدأ من جديد") : S.t("ينام القمر ويوقف الفيلم. وقت زيادة برقمكم السري، وبكرة يبدأ من جديد"));
        helper.setText(on ? S.t("التنبيه الهادي يطلع فوق أي تطبيق، وبعد النهاية ما يفتح تطبيق إلا برقمكم")
                : S.t("بدون إضافات تلفزيونك ما نقدر نوقف تطبيق مفتوح: يطلع لهم سطر صغير، والقمر يشوفونه إذا رجعوا للشاشة الرئيسية"));
        extras.setVisibility(on || android.os.Build.VERSION.SDK_INT < 28 && Extras.installed(this) ? View.GONE : View.VISIBLE);
    }

    private void toast(String s) { android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show(); }
}
