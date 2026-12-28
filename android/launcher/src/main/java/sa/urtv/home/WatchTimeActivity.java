package sa.urtv.home;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

/**
 * «وقت المشاهدة»: the one wide sheet at the bottom (the approved pictures, 24 Dec 2026). The first round button of «مركز التحكم» opens it over the home, and a taught button over the
 * app in front (see-through, a task of its own). Nothing runs: «كم نتفرّج؟», one press starts it and the sheet goes. A time runs: how long is left, more of it, or an end to it.
 * The children's time was over: a parent, after the PIN, gives more or opens the TV as always. Nobody was there for an hour in the children's day: «مين يتفرّج الحين؟», for half a minute.
 *
 * What is the children's asks the family PIN here, whoever opened the sheet; what is not asks nothing. A new children's time asks it where the TV is theirs already (WatchTime.asks).
 */
public class WatchTimeActivity extends Activity {
    private static final int EDGE = 96, BOTTOM = 54, INNER = 1920 - 2 * EDGE - 2 * 56, GAP = 22;
    private static final int PANEL = 0xF71E2127, LINE = 0x24FFFFFF, VEIL = 0x66000000, VEIL_FOOT = 0xF2000000;
    static final int[] CHOICES = {30, 60, 120, 180}, MORE = {15, 30, 60};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable tick = this::tell;
    private WatchChip.Ui ui;
    private PinPrompt.Before adhan;
    private FrameLayout root;
    private LinearLayout panel;
    private TextView title, side, whose;
    private boolean kids, over, who, pin, picking, running, done;   // who: the question is up; pin: a grown-up is typing the PIN for it
    private int at;

    @Override protected void attachBaseContext(android.content.Context b) { super.attachBaseContext(S.wrap(b)); }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Digits.init(this);
        adhan = Parental.adhanFirst(this);
        ui = new WatchChip.Ui(this, WatchOver.display(this), HomeMini.font(this, "Medium"), HomeMini.font(this, "Regular"));
        root = new FrameLayout(this);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {VEIL, VEIL, VEIL_FOOT}));   // darkest under the sheet, where the home's last line would show
        root.setOnClickListener(v -> finish());
        root.setFocusable(false);   // a press beside it is a finger's or a mouse's
        setContentView(root);
        WatchRule.State s = WatchTime.copy(this);
        kids = s.lastKids && Parental.pin(this).isSet();
        InternalReceivers.register(this, changed, new IntentFilter(SleepTimer.CHANGED));
        over = WatchTime.over(this);
        if (over) Parental.confirm(this, adhan, WatchWords.NAME, this::draw, this::finish);
        else draw();
    }

    private final BroadcastReceiver changed = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {   // the phone changed it, or it ended under the sheet
            if (done || panel == null || picking || pin) return;
            if (who || WatchTime.asking(WatchTimeActivity.this)) { if (WatchTime.asking(WatchTimeActivity.this) != who) { if (who) finish(); else draw(); } return; }   // half a minute without an answer: the children
            if (WatchTime.over(WatchTimeActivity.this) != over || running != WatchTime.left(WatchTimeActivity.this) > 0) finish();
            else if (running) tell();
            if (whose != null && WatchTime.turn(WatchTimeActivity.this).on) whose.setText(turnWords(WatchTime.turn(WatchTimeActivity.this)));   // somebody else's turn began
        }
    };

    @Override protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        try { unregisterReceiver(changed); } catch (RuntimeException ignored) { }
    }

    /** Home: the sheet is done, never left to come back over something else */
    @Override protected void onUserLeaveHint() { super.onUserLeaveHint(); finish(); }

    /** what the PIN opened, or a TV that is turned off: the sheet is not there for whoever turns it on */
    @Override protected void onStop() {
        super.onStop();
        if (!isChangingConfigurations() && (over || !WatchTime.awake(this))) finish();
    }

    @Override protected void onResume() {
        super.onResume();
        Extras.refresh();   // the add-on may have been turned on meanwhile
        if (panel != null && !picking && !done && !pin) draw();
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) { return adhan.take(e) || super.dispatchKeyEvent(e); }

    @Override public void onBackPressed() {
        if (picking) { picking = false; draw(); return; }
        if (who) { answer(false); return; }
        super.onBackPressed();
    }

    // ---------------------------------------------------------------- the four faces

    private void draw() {
        if (isFinishing() || isDestroyed()) return;
        long left = WatchTime.left(this);
        running = !over && left > 0;
        who = !over && WatchTime.asking(this);
        handler.removeCallbacks(tick);
        if (who) who(); else if (running || over) more(); else choose();
    }

    /** the children's day waits: is it still theirs? The first box is, and so is no answer */
    private void who() {
        sheet(true, S.t("مين يتفرّج الحين؟"));
        side(S.t("إذا ما رد أحد نحسبه من وقت الأطفال"));
        WatchChip[] row = {
                chip(2, S.t("الأطفال"), S.t("باقي لهم اليوم %s", WatchWords.span(Math.max(1, WatchTime.dayLeft(this)))), () -> answer(false)),
                chip(2, S.t("الكبار"), KidsNow.on(this) ? S.t("برقمكم السري، ونطلع من وضع الأطفال") : S.t("برقمكم السري"), () -> {
                    pin = true;
                    Parental.confirm(this, adhan, WatchWords.NAME, () -> answer(true), () -> { pin = false; if (!WatchTime.asking(this)) finish(); });
                })};
        chips(row);
        WatchChip.row(null, null, row);
        WatchChip.focus(row[0]);
        handler.postDelayed(() -> WatchTime.resumed(this), KidsDay.ANSWER + 1000);   // where the TV keeps our alarm back
    }

    private void answer(boolean grown) { done = true; WatchTime.answer(this, grown); finish(); }

    private void sheet(boolean moon, String words) {
        root.removeAllViews();
        whose = null;
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(Dir.layout());
        panel.setClickable(true);   // a finger beside the buttons does not close it
        panel.setFocusable(false);
        GradientDrawable d = new GradientDrawable();
        d.setColor(GlassStyle.lit(PANEL, LINE));
        d.setCornerRadius(ui.px(40));
        panel.setBackground(d);
        panel.setPadding(ui.px(56), ui.px(46), ui.px(56), ui.px(44));
        panel.setClipToPadding(false);   // the white field of a line under the boxes is whole, its round corners too
        LinearLayout head = new LinearLayout(this);
        head.setLayoutDirection(Dir.layout());
        head.setGravity(Gravity.CENTER_VERTICAL);
        if (moon) {
            LinearLayout.LayoutParams m = new LinearLayout.LayoutParams(ui.px(70), ui.px(70));
            m.setMarginEnd(ui.px(26));
            head.addView(new MoonArt.Dot(this), m);
        }
        title = ui.text(words, 58, ui.medium, WatchChip.WHITE);
        head.addView(title);
        side = ui.text("", 36, ui.regular, WatchChip.SIDE);
        side.setGravity(Dir.end());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.setMarginStart(ui.px(40));
        head.addView(side, p);
        panel.addView(head);
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        at.leftMargin = at.rightMargin = ui.px(EDGE);
        at.bottomMargin = ui.px(BOTTOM);
        root.addView(panel, at);
    }

    /** the words at the side of the title: one line in the room beside it */
    private void side(String words) {
        side.setText(words);
        side.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, ui.px(36) * ui.big);
        ui.fit(side, ui.px(INNER - 40 - (running || over || who ? 96 : 0)) - (int) title.getPaint().measureText(title.getText().toString()));
    }

    private LinearLayout chips(WatchChip... row) {
        LinearLayout l = new LinearLayout(this);
        l.setLayoutDirection(Dir.layout());
        for (int i = 0; i < row.length; i++) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, ui.px(150 + 60 * (ui.big - 1)), 1);
            if (i > 0) p.setMarginStart(ui.px(GAP));
            l.addView(row[i], p);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ui.px(38);
        panel.addView(l, p);
        return l;
    }

    private WatchChip chip(int of, String name, String small, Runnable press) {
        WatchChip w = new WatchChip(this, ui, ui.px((INNER - GAP * (of - 1)) / (float) of), name, small, 42, 27, WatchChip.FILL, 0);
        w.setOnClickListener(v -> press.run());
        return w;
    }

    /** nothing runs: how long? */
    private void choose() {
        sheet(false, S.t("كم نتفرّج؟"));
        WatchRule.State s = WatchTime.copy(this);
        final int minute = minuteNow();
        at = WatchRule.firstAt(minute, s.lastMinutes == 0 ? s.lastAt : -1);
        String[] names = {S.t("نص ساعة"), WatchWords.hour(), S.t("ساعتين"), S.t("٣ ساعات")};
        WatchChip[] row = new WatchChip[5];
        int focus = 1;
        for (int i = 0; i < 4; i++) {
            final int m = CHOICES[i];
            row[i] = chip(5, Digits.of(names[i]), null, () -> start(m)).whenFocused(() -> side(ends(System.currentTimeMillis() + m * 60_000L)));
            if (s.lastMinutes == m) focus = i;
        }
        row[4] = chip(5, S.t("إلى ساعة معيّنة"), S.t("مثل %s", WatchWords.clock(at)), this::pick).whenFocused(() -> side(ends(WatchRule.nextAt(System.currentTimeMillis(), WatchTime.zone(), at))));
        if (s.lastMinutes == 0) focus = 4;
        chips(row);
        LinearLayout foot = new LinearLayout(this);
        foot.setLayoutDirection(Dir.layout());
        foot.setGravity(Gravity.CENTER_VERTICAL);
        Turn turn = new Turn();
        foot.addView(turn, new LinearLayout.LayoutParams(-2, ui.px(84)));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, -2);
        fp.topMargin = ui.px(20);
        fp.setMarginStart(ui.px(-14));   // the switch stands under the first box; its white field reaches a little past it
        fp.setMarginEnd(ui.px(-24));   // and so what is left of their day, under the last one
        panel.addView(foot, fp);
        if (WatchTime.lost(this)) soft(S.t("خلص وقت الأطفال لأن التلفزيون انطفى أكثر من ساعة"));
        View off = cannot(), last = turns(off != null ? off : turn);
        if (off != null && last != null) off.setNextFocusDownId(last.getId());
        WatchChip.row(null, turn, row);
        turn.setNextFocusUpId(row[focus].getId());
        turn.setNextFocusLeftId(turn.getId());
        turn.setNextFocusRightId(turn.getId());
        turn.setNextFocusDownId((off != null ? off : last != null ? last : turn).getId());
        if (off != null) off.setNextFocusUpId(turn.getId());
        today(foot, turn, row[focus]);
        for (WatchChip w : row) w.setOnFocusChangeListener((v, has) -> { if (has) turn.setNextFocusUpId(v.getId()); });
        WatchChip.focus(row[focus]);
    }

    /** the children's every day (KidsDay), at the other end of the switch's line: what is left of it, and when it waits for a parent the press that starts it */
    private void today(LinearLayout foot, final Turn turn, View up) {
        final int left = WatchTime.dayLeft(this);
        if (left < 0) return;
        KidsDay.Day d = WatchTime.day(this);
        boolean start = d.press && !d.started && left > 0;
        TextView t = ui.text(left == 0 ? S.t("خلص وقتهم اليوم") : start ? S.t("ابدأ وقتهم اليوم: %s", WatchWords.span(left)) : S.t("باقي لهم اليوم %s", WatchWords.span(left)), 32, ui.regular, start ? WatchChip.GOLD : WatchChip.SOFT);
        foot.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        t.setPadding(ui.px(24), 0, ui.px(24), 0);
        t.setGravity(Gravity.CENTER_VERTICAL);
        ui.fit(t, ui.px(INNER - 24) - turn.wide() - ui.px(48));
        foot.addView(t, new LinearLayout.LayoutParams(-2, ui.px(72)));
        if (!start) return;
        t.setId(View.generateViewId());
        t.setFocusable(true);
        t.setClickable(true);
        t.setNextFocusUpId(up.getId());
        t.setNextFocusDownId(turn.getNextFocusDownId());
        t.setNextFocusLeftId(Dir.rtl() ? t.getId() : turn.getId());
        t.setNextFocusRightId(Dir.rtl() ? turn.getId() : t.getId());
        if (Dir.rtl()) turn.setNextFocusLeftId(t.getId()); else turn.setNextFocusRightId(t.getId());
        t.setOnFocusChangeListener((v, has) -> { v.setBackground(has ? round(WatchChip.WHITE, 24) : null); t.setTextColor(has ? WatchChip.INK : WatchChip.GOLD); });
        t.setOnClickListener(v -> { done = true; WatchTime.startDay(this); finish(); });
    }

    /** where the TV cannot be turned off from here, said plainly; with the add-on it can, and a press opens the way */
    private View cannot() {
        if (WatchTime.turnsOff()) return null;
        boolean can = Build.VERSION.SDK_INT >= 28;
        TextView t = soft(can ? S.t("عشان ينطفي التلفزيون وحده، شغّل إضافات تلفزيونك") : S.t("تلفزيونك ما يخلّينا نطفيه، إذا خلص الوقت نوقف الصوت وتطلع شاشة التوقف"));
        t.setId(View.generateViewId());
        if (!can) return null;
        t.setFocusable(true);
        t.setClickable(true);
        t.setTextColor(WatchChip.GOLD);
        t.setNextFocusLeftId(t.getId());
        t.setNextFocusRightId(t.getId());
        t.setNextFocusDownId(t.getId());
        t.setOnFocusChangeListener((v, has) -> { v.setBackground(has ? round(WatchChip.WHITE, 24) : null); t.setTextColor(has ? WatchChip.INK : WatchChip.GOLD); });
        t.setOnClickListener(v -> Parental.guard(this, adhan, "إعدادات التلفزيون", ParentalPolicy.targets(ParentalPolicy.SLEEP_ACCESSIBILITY, null),
                () -> { try { startActivity(Extras.intent(this, "sleep")); } catch (RuntimeException ignored) { } }, () -> { }));
        return t;
    }

    /** «دور مين؟» (TurnActivity), a face of this time: the last and the smallest thing here, under all that was here before it. {@code up}: what stands over it. Null for guests, and for the children while nobody takes turns */
    private View turns(View up) {
        TurnRule.State t = WatchTime.turn(this);
        if (over || Guests.on(this) || !t.on && WatchTime.theirs(this)) return null;
        final TextView w = whose = soft(turnWords(t));
        w.setBackground(round(WatchChip.FILL, 24));
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) w.getLayoutParams();
        p.setMarginStart(0);   // a box, so it stands in line with those above it
        p.topMargin = ui.px(20);
        w.setId(View.generateViewId());
        w.setFocusable(true);
        w.setClickable(true);
        w.setNextFocusLeftId(w.getId());
        w.setNextFocusRightId(w.getId());
        w.setNextFocusUpId(up.getId());
        w.setNextFocusDownId(w.getId());
        w.setOnFocusChangeListener((v, has) -> { v.setBackground(round(has ? WatchChip.WHITE : WatchChip.FILL, 24)); w.setTextColor(has ? WatchChip.INK : WatchChip.SOFT); });
        w.setOnClickListener(v -> { startActivity(new Intent(this, TurnActivity.class)); finish(); });
        return w;
    }

    private static String turnWords(TurnRule.State t) { return t.on && (t.runs || t.minutes == 0) ? S.t("الحين دور %s", TurnRule.on(t).name) : S.t("دور مين؟"); }

    /** one soft line under the rest */
    private TextView soft(String words) {
        TextView t = ui.text(words, 30, ui.regular, WatchChip.SOFT);
        ui.fit(t, ui.px(INNER - 60));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, ui.px(72));
        p.topMargin = ui.px(6);
        p.setMarginStart(ui.px(-24));
        t.setPadding(ui.px(24), 0, ui.px(24), 0);
        t.setGravity(Gravity.CENTER_VERTICAL);
        panel.addView(t, p);
        return t;
    }

    private GradientDrawable round(int color, int r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(ui.px(r));
        return d;
    }

    /** «إلى ساعة معيّنة»: a quarter of an hour by a press of the arrows, OK starts it, Back returns to the lengths */
    private void pick() {
        picking = true;
        sheet(false, S.t("إلى أي ساعة؟"));
        final TextView hour = ui.text("", 84, ui.medium, WatchChip.INK);
        final TextView less = ui.text("−", 64, ui.regular, WatchChip.INK_SOFT), plus = ui.text("+", 64, ui.regular, WatchChip.INK_SOFT);
        final Runnable show = () -> {
            hour.setText(WatchWords.clock(at));
            long until = WatchRule.nextAt(System.currentTimeMillis(), WatchTime.zone(), at);
            side(S.t("يعني %s", WatchWords.span(WatchRule.minutes(until - System.currentTimeMillis()))));
        };
        FrameLayout box = new FrameLayout(this) {
            @Override public boolean onKeyDown(int code, KeyEvent e) {
                int later = Dir.rtl() ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT, sooner = Dir.rtl() ? KeyEvent.KEYCODE_DPAD_RIGHT : KeyEvent.KEYCODE_DPAD_LEFT;
                int by = code == later || code == KeyEvent.KEYCODE_DPAD_UP ? 1 : code == sooner || code == KeyEvent.KEYCODE_DPAD_DOWN ? -1 : 0;
                if (by != 0) {
                    at = WatchRule.step(at, by, minuteNow());
                    show.run();
                    return true;
                }
                return super.onKeyDown(code, e);
            }
        };
        box.setLayoutDirection(Dir.layout());
        box.setFocusable(true);
        box.setClickable(true);
        box.setBackground(round(WatchChip.WHITE, 28));
        box.setOnClickListener(v -> start(0));
        less.setPadding(ui.px(60), 0, ui.px(60), 0);
        plus.setPadding(ui.px(60), 0, ui.px(60), 0);
        less.setOnClickListener(v -> { at = WatchRule.step(at, -1, minuteNow()); show.run(); });   // a mouse or a finger
        plus.setOnClickListener(v -> { at = WatchRule.step(at, 1, minuteNow()); show.run(); });
        less.setFocusable(false);
        plus.setFocusable(false);
        box.addView(less, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Dir.start()));
        box.addView(hour, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
        box.addView(plus, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Dir.end()));
        box.setMinimumHeight(ui.px(150));   // the TV's large font makes the hour taller than that
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = ui.px(38);
        panel.addView(box, p);
        TextView how = ui.text(S.t("الأسهم تزيد وتنقص ربع ساعة، وزر الاختيار يبدأ"), 30, ui.regular, WatchChip.SOFT);
        ui.fit(how, ui.px(INNER));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = ui.px(30);
        panel.addView(how, hp);
        show.run();
        WatchChip.focus(box);
    }

    /** a time runs, or a parent opened the sheet after its end: more, or no time at all */
    private void more() {
        sheet(true, over ? S.t("كم نزيدهم؟") : "");
        String[] names = over ? new String[] {S.t("ربع ساعة"), S.t("نص ساعة"), WatchWords.hour()} : new String[] {S.t("زيادة ربع ساعة"), S.t("زيادة نص ساعة"), S.t("زيادة ساعة")};
        WatchChip[] row = new WatchChip[4];
        for (int i = 0; i < 3; i++) {
            final int m = MORE[i];
            row[i] = chip(4, names[i], null, () -> parent(() -> { WatchTime.more(this, m); shown(); }));
        }
        row[3] = over ? chip(4, S.t("بدون وقت"), S.t("التلفزيون يفتح عادي"), () -> { WatchTime.stop(this); finish(); })
                : chip(4, S.t("أوقف الوقت"), S.t("التلفزيون ما ينطفي"), () -> parent(() -> { WatchTime.stop(this); finish(); }));
        chips(row);
        WatchChip.row(null, turns(row[1]), row);
        tell();
        WatchChip.focus(row[1]);
    }

    /** the running time's words, each second a look (they change once a minute) */
    private void tell() {
        if (panel == null || isDestroyed()) return;
        if (over) { side(S.t("خلص وقتهم اليوم")); return; }
        long left = WatchTime.left(this);
        if (left <= 0) { if (!done) finish(); return; }
        String now = WatchWords.left(WatchRule.minutes(left));
        if (!now.contentEquals(title.getText())) {
            title.setText(now);
            title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, ui.px(58) * ui.big);
            side(ends(System.currentTimeMillis() + left));
        }
        handler.removeCallbacks(tick);
        handler.postDelayed(tick, 1000);
    }

    private String ends(long wall) { return WatchWords.endsAt(WatchWords.clock(wall), WatchTime.turnsOff()); }

    private static int minuteNow() {
        Calendar c = Calendar.getInstance(WatchTime.zone(), java.util.Locale.ROOT);
        c.setTimeInMillis(System.currentTimeMillis());
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    // ---------------------------------------------------------------- what a press does

    /** a new time, {@code minutes} 0: until the hour that was picked. The family PIN first for more of the children's time than they have */
    private void start(int minutes) {
        if (WatchTime.asks(this, minutes, at, kids)) Parental.confirm(this, adhan, WatchWords.NAME, () -> begin(minutes, true), () -> { });
        else begin(minutes, false);
    }

    private void begin(int minutes, boolean asked) {
        done = true;
        if (minutes > 0) WatchTime.start(this, minutes, kids, asked); else WatchTime.startUntil(this, at, kids, asked);
        finish();
    }

    /** the children's time: the family PIN first (it was asked already when the time was over); a grown-ups' time asks nothing, where the TV is theirs */
    private void parent(Runnable go) {
        if (over || !WatchTime.kids(this) && !WatchTime.theirs(this)) go.run();   // in kids mode, or under their day, a bedtime of the grown-ups' is not the children's to move either: stopping it would end their day too
        else Parental.confirm(this, adhan, WatchWords.NAME, go, () -> { });
    }

    /** more was given: the new time is read for a moment, then the sheet goes */
    private void shown() {
        over = false;
        done = true;
        if (title == null) { finish(); return; }
        running = true;
        tell();
        handler.postDelayed(this::finish, 1400);
    }

    // ---------------------------------------------------------------- «للأطفال»

    /** the one switch: the words beside it, white under the focus */
    private final class Turn extends LinearLayout {
        private final View knob = new View(WatchTimeActivity.this) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas g) {
                float w = getWidth(), h = getHeight(), r = h / 2f, k = h * 22f / 58f;
                p.setColor(kids ? WatchChip.GOLD : Turn.this.isFocused() ? 0x3317150F : 0x33FFFFFF);
                g.drawRoundRect(0, 0, w, h, r, r, p);
                p.setColor(kids || Turn.this.isFocused() ? WatchChip.INK : WatchChip.WHITE);
                boolean end = kids == Dir.rtl();   // on: the knob at the end side
                g.drawCircle(end ? r : w - r, r, k, p);
            }
        };
        private final TextView words;

        Turn() {
            super(WatchTimeActivity.this);
            setLayoutDirection(Dir.layout());
            setGravity(Gravity.CENTER_VERTICAL);
            setId(View.generateViewId());
            setFocusable(true);
            setClickable(true);
            setPaddingRelative(ui.px(14), 0, ui.px(28), 0);   // the switch's side is where the reading starts
            LayoutParams p = new LayoutParams(ui.px(104), ui.px(58));
            p.setMarginEnd(ui.px(28));
            addView(knob, p);
            words = ui.text(S.t("للأطفال: ما يفتح بعدها إلا برقمكم السري"), 36, ui.regular, WatchChip.WHITE);
            ui.fit(words, ui.px(INNER - 190));
            addView(words);
            setOnClickListener(v -> turn());
            say();
        }

        /** its width, before it is laid out */
        int wide() { return ui.px(14 + 104 + 28 + 28) + (int) words.getPaint().measureText(words.getText().toString()); }

        private void turn() {
            if (kids) { kids = false; say(); return; }
            if (Parental.pin(WatchTimeActivity.this).isSet()) { kids = true; say(); return; }
            Parental.choose(WatchTimeActivity.this, adhan, () -> { kids = true; say(); requestFocus(); }, () -> { });   // no family PIN yet: it is made here, then the switch is on
        }

        private void say() {
            setContentDescription(words.getText() + S.sep() + (kids ? S.t("شغّال") : S.t("طافي")));
            knob.invalidate();
        }

        @Override protected void onFocusChanged(boolean has, int dir, Rect from) {
            super.onFocusChanged(has, dir, from);
            setBackground(has ? round(WatchChip.WHITE, 26) : null);
            words.setTextColor(has ? WatchChip.INK : WatchChip.WHITE);
            knob.invalidate();
        }
    }
}
