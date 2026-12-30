package sa.urtv.home;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.Calendar;

/**
 * 4.5 «صباح المدرسة» on the home: when its page (SchoolScreen) comes and goes, as EidHome does it for the greeting, in a place of its own over it. It comes only when the family turned it on
 * in the settings, in the minutes SchoolRule gives, with the home in front and nobody in the middle of something. Asked once a minute with the home's own clock; nothing runs in between.
 * One press puts it away for the day, «ما نبيها» turns it off. The one question it ever asks is Ramadan's time, once a year.
 */
final class SchoolHome {
    /** somebody who pressed a key this lately is doing something: the page waits for the next minute */
    private static final long BUSY_MS = 45_000;
    /** a key this soon after the page came was meant for the home: its button turns the TV off */
    private static final long BLIND_MS = 1000;

    final FrameLayout slot;
    private final Activity a;
    private final EidHome.Host host;
    private SchoolScreen screen;
    private SchoolRule.Now now;
    private ConfigSnapshot cfg;
    private Calendar at;
    private long day, read = -1, keyAt, shownAt;
    private boolean fresh = true;   // the home has just come to the front: the page need not wait for quiet
    private Dialog ask;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (p, k) -> again();   // held here: the listeners are weak

    SchoolHome(Activity a, EidHome.Host host) {
        this.a = a;
        this.host = host;
        slot = new FrameLayout(a);
        slot.setVisibility(View.GONE);
        School.listen(a, changed, true);
    }

    boolean up() { return screen != null; }

    /** the home came to the front, by Home, Back from an app or a start */
    void resumed() { fresh = true; }

    /** any key of the remote, whoever takes it */
    void pressed() { keyAt = SystemClock.uptimeMillis(); }

    /** every minute, and when the home comes to the front. {@code c} is the city's time */
    void tick(ConfigSnapshot cfg, Calendar c) {
        this.cfg = cfg;
        at = c;
        if (cfg == null || a.isFinishing() || a.isDestroyed()) return;
        final boolean came = fresh;
        fresh = false;
        if (!School.on(a) || Guests.on(a) || IftarPlan.clockOff(cfg.fragment) || c.getTimeInMillis() < IftarPlan.CLOCK_FLOOR) { down(); return; }   // a wrong clock: no page and no question, as on the screensaver
        day = Eid.dayOf(c);
        if (read != day) { breaks(came); return; }
        SchoolRule.Plan p = School.plan(a);
        int[] h = Eid.house(a, cfg.fragment, day);
        now = SchoolRule.day(p, day, h, School.breaks()) != SchoolRule.SCHOOL ? null : SchoolRule.now(p, day, c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE), h[1] == IftarPlan.RAMADAN);
        boolean may = screen != null || (came || SystemClock.uptimeMillis() - keyAt > BUSY_MS) && host.free(came);
        if (now == null) { down(); if (may) question(p); return; }
        if (!may) return;
        if (host.adhan()) { down(); return; }
        if (screen == null) show(words(p)); else screen.show(words(p));
        if (!slot.hasFocus() && a.hasWindowFocus()) host.focus();   // it is over everything of this window that takes a key
    }

    /** the first time of a day the breaks are read from the disk, on a thread, and then the page is asked for again: it never comes on a day of a break because the file was not read yet */
    private void breaks(final boolean came) {
        if (host.io().isShutdown()) return;
        final long of = day;
        host.io().execute(() -> {
            School.load(a);
            a.runOnUiThread(() -> { if (read == of) return; read = of; fresh |= came; again(); });
        });
    }

    /** look now, not at the next minute: something was changed, or the home is itself again */
    void again() {
        if (cfg == null) return;
        Calendar c = (Calendar) at.clone();   // the city's clock now, not at the last minute it was looked at: the home may have been away since
        c.setTimeInMillis(System.currentTimeMillis());
        tick(cfg, c);
    }

    private SchoolScreen.Words words(SchoolRule.Plan p) {
        SchoolScreen.Words w = words(p, day, Greeting.air(a, cfg));
        w.left = now.left;
        w.off = WatchTime.turnsOff();
        w.saver = !w.off && cfg.fragment != null;   // no settings: no screensaver of ours to start
        return w;
    }

    /** the two calm boxes: {@code air} is Greeting's (null: not known, then no box) */
    static SchoolScreen.Words words(SchoolRule.Plan p, long day, double[] air) {
        SchoolScreen.Words w = new SchoolScreen.Words();
        if (air != null) {
            int take = SchoolRule.take(air[0], (int) air[1]);
            w.temp = Digits.of(Math.round(air[0]) + "°");
            w.take = take == SchoolRule.UMBRELLA ? S.t("خذوا المظلة") : take == SchoolRule.JACKET ? S.t("خذوا الجاكيت") : take == SchoolRule.WATER ? S.t("حر، خذوا موية") : GreetingText.brief((int) air[1], air[2]);
        }
        String[] s = word(p, day);
        w.what = s[0];
        w.whose = s[1];
        return w;
    }

    /** the word of the day and the line under it, for both screens: what the family wrote, else the last day before a school break says so by itself; {"", ""}: no box */
    static String[] word(SchoolRule.Plan p, long day) {
        int d = SchoolRule.weekday(day);
        String[] s = SchoolRule.word(p.words[d]);
        if (s[0].isEmpty()) return SchoolRule.last(p, day, School.breaks()) ? new String[] {S.t("آخر يوم"), S.t("وبعده إجازة")} : new String[] {"", ""};
        return new String[] {S.tv(s[0]), s[1].isEmpty() ? S.tv(CountdownActivity.DAYS[d]) : s[1]};
    }

    private void show(SchoolScreen.Words w) {
        final SchoolScreen s = screen = new SchoolScreen(a, new SchoolScreen.Host() {
            @Override public void gone() {
                SchoolRule.Now n = now;
                if (n != null) School.shut(a, day, n.leave);   // the change itself takes the page away (changed)
                down();
                SleepTimer.turnOff(a);
            }
            @Override public void today() { aside(); }
            @Override public void never() {
                School.never(a);
                down();
            }
        }, !host.kids(), host.font("display"), host.font("medium"), host.font("regular"));
        s.show(w);
        slot.addView(s.view, new FrameLayout.LayoutParams(-1, -1));
        slot.setVisibility(View.VISIBLE);
        shownAt = SystemClock.uptimeMillis();
        host.front(true);
        slot.setAlpha(0f);
        slot.animate().alpha(1f).setDuration(350).start();
        if (!host.io().isShutdown()) s.load(host.io());
    }

    /** not again today: Back, or Home pressed on it */
    void aside() {
        School.shut(a, day, SchoolRule.ALL_DAY);
        down();
    }

    /** the adhan is playing, or a page that goes before it came (OverHome): it steps down, and comes again at a quiet minute after it */
    void hush() { down(); }

    private void down() {
        if (screen == null) return;
        SchoolScreen s = screen;
        screen = null;
        slot.animate().cancel();
        slot.setVisibility(View.GONE);
        slot.setAlpha(1f);
        host.front(false);
        s.close();
        slot.removeAllViews();
    }

    void focus() { if (screen != null) screen.focus(); }

    /** true: the page is up and took the key */
    boolean key(KeyEvent e, View above) { return screen != null && (keyAt - shownAt < BLIND_MS || screen.key(e, above)); }

    /** the last day before Ramadan or in it, once a year: the same time, or another one. Both are kept, and the settings' row has it at any time */
    private void question(SchoolRule.Plan p) {
        int[] tomorrow = Eid.house(a, cfg.fragment, day + 1);
        if (!SchoolRule.asks(p, tomorrow, School.asked(a)) || ask != null && ask.isShowing() || host.kids() || !OneAsk.may() || !a.hasWindowFocus()) return;
        OneAsk.asked();
        School.keep(a, "asked", tomorrow[0]);
        ask = new Ask(a, R.drawable.ic_school, S.t("في رمضان تطلعون في وقت ثاني؟"), S.t("الحين تطلعون للمدرسة الساعة %s", ClockText.time(p.first / 60, p.first % 60, cfg.clock24(), Digits.latin()))).byItself()
                .answer(S.t("إيه، وقت ثاني"), () -> {   // a page of our settings: behind the family's lock when they locked them
                    Parental.guard(a, Parental.adhanFirst(a), S.t("صباح المدرسة"), ParentalPolicy.targets(ParentalPolicy.OUR_SETTINGS, null),
                            () -> a.startActivity(new Intent(a, SchoolActivity.class).putExtra(SchoolActivity.RAMADAN, true)), () -> { });
                    return true;
                })
                .answer(S.t("نفس الوقت"), null).safe().show();
    }

    void close() {
        School.listen(a, changed, false);
        if (ask != null) { try { ask.dismiss(); } catch (RuntimeException ignored) { } ask = null; }
        if (screen != null) { screen.close(); screen = null; }
    }
}
