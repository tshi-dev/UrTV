package sa.urtv.home;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.time.LocalDate;
import java.util.Calendar;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;

import sa.urtv.home.tilawah.EidTimes;

/**
 * 4.5 «العيد» on the home: when the greeting (EidScreen) comes and goes, and the one question of the 29th of Ramadan. The home gives it a place in its tree ({@link #slot}, over the home and
 * the guests' screen, under the adhan's bar, a card and a goal), tells it the minute, and rests under it while it is up. It comes once for the eve and once for each day of the Eid, when
 * the home is in front and nobody is in the middle of something; one press puts it aside, another turns it off for this Eid. Nothing here writes a setting.
 */
final class EidHome {
    interface Host {
        /** nothing else stands on the home now or is about to: no adhan, no question, no card, no arranging, no setup */
        boolean free(boolean came);
        boolean adhan();
        /** «وضع الأطفال»: the greeting is theirs too, without the button that turns it off, and nobody asks them about the moon */
        boolean kids();
        /** the home under it rests ({@code up}), or is itself again */
        void front(boolean up);
        /** the focus on what is seen */
        void focus();
        Typeface font(String family);
        ExecutorService io();
    }

    /** somebody who pressed a key this lately is doing something: the greeting waits for the next minute */
    private static final long BUSY_MS = 45_000;

    final FrameLayout slot;
    private final Activity a;
    private final Host host;
    private EidScreen screen;
    private EidRule.Now now;
    private ConfigSnapshot cfg;
    private Calendar at;
    private String tz;
    private long keyAt, shownAt, swept = -1;
    private boolean fresh = true;   // the home has just come to the front: the greeting need not wait for quiet
    private Dialog ask;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (p, k) -> { if (cfg != null) tick(cfg, at, tz); };   // held here: the listeners are weak

    EidHome(Activity a, Host host) {
        this.a = a;
        this.host = host;
        slot = new FrameLayout(a);
        slot.setVisibility(View.GONE);
        Eid.listen(a, changed, true);
    }

    boolean up() { return screen != null; }

    /** the home came to the front, by Home, Back from an app or a start */
    void resumed() { fresh = true; }

    /** every minute, and when the home comes to the front. {@code c} is the city's time */
    void tick(ConfigSnapshot cfg, Calendar c, String tz) {
        this.cfg = cfg;
        at = c;
        this.tz = tz;
        if (cfg == null || a.isFinishing() || a.isDestroyed()) return;
        long day = LocalDate.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH)).toEpochDay();
        int minute = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE), shift = HijriShift.fromFragment(cfg.fragment);
        int[] sun = {-1, -1, -1};
        if (near(day, shift)) try { sun = EidTimes.today(a, cfg.placeFragment(), cfg.placeTicket()); } catch (RuntimeException ignored) { }   // the rest of the year nothing is worked out
        now = Eid.now(a, day, minute, sun[1], sun[2], shift);
        if (day != swept && !host.io().isShutdown()) { swept = day; host.io().execute(() -> EidGiftsActivity.forget(a, day)); }   // «العيدية» is its day's only
        if (now.what == EidRule.NONE && Takbeer.on(a) && !IftarPlan.clockOff(cfg.fragment) && EidRule.now(true, "", day, minute, sun[1], sun[2], shift, Eid.said(a)).what == EidRule.ASK) question(day);   // «تكبير العيد» goes by the answer too, with no greeting here
        if (now.what == EidRule.NONE || IftarPlan.clockOff(cfg.fragment)) { down(); return; }   // a wrong clock: no greeting and no question, as on the screensaver
        if (now.what == EidRule.ASK) { down(); question(day); return; }
        boolean quiet = fresh || SystemClock.uptimeMillis() - keyAt > BUSY_MS;
        if (screen == null && !(Eid.greets(a, now) && quiet && host.free(fresh))) { fresh = false; return; }
        fresh = false;
        if (host.adhan()) { down(); return; }
        EidScreen.Words w = words(a, now, cfg, tz, EidRule.dark(minute, sun[0], sun[1]), now.n == 1 && minute < sun[0]);
        if (screen == null || !screen.key.equals(w.key())) show(w);
        if (!slot.hasFocus() && a.hasWindowFocus()) host.focus();   // it is over everything of this window that takes a key
        screen.clock(ClockText.time(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), cfg.clock24(), Digits.latin()), Digits.of(date(c, tz, EidRule.house(day, shift, Eid.said(a)), cfg)));
    }

    /** is it one of the days around an Eid at all */
    private boolean near(long day, int shift) {
        int[] h = EidRule.hijri(day + shift);
        return h[1] == 9 && h[2] >= 28 || h[1] == 10 && h[2] <= 4 || h[1] == 12 && h[2] >= 9 && h[2] <= 13;
    }

    // ---------------------------------------------------------------- the greeting

    /** «أول أيام عيد الفطر»; the Adha's other days have their own name: the days of Tashreeq, the 11th to the 13th */
    static String dayName(int eid, int n) {
        if (eid == EidRule.FITR) return n == 1 ? S.t("أول أيام عيد الفطر") : n == 2 ? S.t("ثاني أيام عيد الفطر") : S.t("ثالث أيام عيد الفطر");
        return n == 1 ? S.t("أول أيام عيد الأضحى") : n == 2 ? S.t("أول أيام التشريق") : n == 3 ? S.t("ثاني أيام التشريق") : S.t("ثالث أيام التشريق");
    }

    static EidScreen.Words words(android.content.Context c, EidRule.Now n, ConfigSnapshot cfg, String tz, boolean dark, boolean beforeSun) {
        EidScreen.Words w = new EidScreen.Words();
        w.eid = n.eid;
        w.n = n.n;
        w.dark = dark;
        String[] times = null;
        if (n.what == EidRule.EVE || beforeSun) try { times = EidTimes.of(c, cfg.placeFragment(), cfg.placeTicket(), n.what == EidRule.EVE ? 1 : 0); } catch (RuntimeException ignored) { }
        w.under = GreetingText.withName(S.t("كل عام وأنتم بخير"), Guests.on(c) ? "" : cfg.greetingName);
        if (n.what == EidRule.EVE) {
            w.dark = true;
            w.title = S.t("بكرة العيد");
            w.over = Digits.of((n.eid == EidRule.FITR ? S.t("عيد الفطر") : S.t("عيد الأضحى")) + S.sep() + date(noon(n.first, tz), tz, n.eid == EidRule.FITR ? new int[] {n.year, 10, 1} : new int[] {n.year, 12, 10}, cfg));
            if (times != null) { w.dawn = times[0]; w.sunrise = times[1]; }
        } else {
            w.title = S.t("عيدكم مبارك");
            w.over = dayName(n.eid, n.n) + (times == null ? "" : S.sep() + S.t("الشروق %s", times[1]));   // the morning of the first day, until the sun is up
        }
        return w;
    }

    /** «الثلاثاء ٩ مارس، ١ شوال»: the Hijri day is this house's own (EidRule.house) */
    static String date(Calendar c, String tz, int[] h, ConfigSnapshot cfg) {
        String month = S.en() ? MonthNames.HIJRI_EN[h[1] - 1] : h[1] == 9 ? S.t("رمضان") : h[1] == 10 ? S.t("شوال") : S.t("ذو الحجة");
        return CouchDate.line(c, tz, 0, MonthNames.levant(cfg.fragment), true, S.en()) + S.sep() + h[2] + " " + month;
    }

    static Calendar noon(long day, String tz) {
        Calendar c = Calendar.getInstance(ZoneFix.zone(tz));
        c.clear();
        LocalDate d = LocalDate.ofEpochDay(day);
        c.set(d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth(), 12, 0);
        return c;
    }

    private EidScreen.Host doors() {
        return new EidScreen.Host() {
            @Override public void apps() { aside(); }
            @Override public void stop() {
                if (now != null && now.what != EidRule.NONE) Eid.stop(a, now);   // the change itself takes the greeting away (changed)
                down();
                Say.make(a, S.t("انطفت تهنئة العيد، وترجع العيد الجاي"), Toast.LENGTH_LONG).show();
            }
            @Override public void gifts() { if (now != null && screen != null) EidGiftsActivity.open(a, now, screen.dark, host.kids()); }
        };
    }

    private void show(EidScreen.Words w) {
        final boolean first = screen == null, had = first || slot.hasFocus();
        if (screen != null) { screen.close(); slot.removeAllViews(); }
        final EidScreen s = screen = new EidScreen(a, w, doors(), !host.kids(), w.n > 0 && !Guests.on(a) && (!host.kids() || EidGiftsActivity.hidden(a)), host.font("display"), host.font("medium"), host.font("regular"));
        slot.addView(s.view, new FrameLayout.LayoutParams(-1, -1));
        slot.setVisibility(View.VISIBLE);
        if (first) {
            shownAt = SystemClock.uptimeMillis();
            host.front(true);
            slot.setAlpha(0f);
            slot.animate().alpha(1f).setDuration(350).start();
        }
        if (had) s.focus();
        load(a, host.io(), s, w);
        if (first && w.n > 0 && !Ram.tight(a)) s.fall();
    }

    private static int turn;   // the next of their photos every time

    static void load(final Activity a, ExecutorService io, final EidScreen s, final EidScreen.Words w) { load(a, io, s, w, turn++, 1f); }

    /** @param part  how large it is shown, of the whole screen */
    static void load(final Activity a, ExecutorService io, final EidScreen s, final EidScreen.Words w, final int t, float part) {
        final int wide = Math.round(s.bandW() * part), high = Math.round(s.bandH() * part);
        if (io.isShutdown()) return;
        io.execute(() -> { final EidPhotos.Band b = EidPhotos.read(a.getApplicationContext(), w.eid, w.n, w.dark, t, wide, high); a.runOnUiThread(() -> s.band(b)); });
    }

    /** the home as it is; the greeting comes by itself again with the next part of the Eid (EidRule.greets) */
    void aside() {
        if (now != null && now.what != EidRule.NONE) Eid.aside(a, now);
        down();
    }

    private void down() {
        if (screen == null) return;
        EidScreen s = screen;
        screen = null;
        slot.animate().cancel();
        slot.setVisibility(View.GONE);
        slot.setAlpha(1f);
        host.front(false);
        s.close();
        slot.removeAllViews();
    }

    /** the adhan is playing, or a page that goes before it came (OverHome): it steps down, and comes again at a quiet minute after it */
    void hush() { down(); }

    /** the home is itself again: look now, not at the next minute */
    void again() { if (cfg != null && screen == null) tick(cfg, at, tz); }

    /** any key of the remote, whoever takes it */
    void pressed() { keyAt = SystemClock.uptimeMillis(); }

    /** nobody has pressed anything for a moment (a small card may come: «تكبير العيد») */
    boolean still() { return SystemClock.uptimeMillis() - keyAt > 10_000; }

    void focus() { if (screen != null) screen.focus(); }

    // ---------------------------------------------------------------- «العيد بكرة؟»

    /** the 29th of Ramadan after Isha, for the family only: what was announced tonight. A stray OK does not answer it: the focus is on the answer that leaves everything to the calendar */
    private void question(final long day) {
        if (ask != null && ask.isShowing() || Guests.on(a) || host.kids() || !OneAsk.may() || !host.free(fresh) || !Eid.asks(a, day) || !(fresh || SystemClock.uptimeMillis() - keyAt > BUSY_MS)) { fresh = false; return; }
        fresh = false;
        Eid.asked(a, day);
        OneAsk.asked();
        ask = new Ask(a, R.drawable.ic_eid, S.t("العيد بكرة؟"), S.t("مثل ما أعلنوا الليلة")).byItself()
                .answer(S.t("نعم"), () -> { Eid.say(a, EidRule.said(day, true)); offer(); return true; })
                .answer(S.t("لا، نكمل الثلاثين"), () -> { Eid.say(a, EidRule.said(day, false)); return true; })
                .answer(S.t("ما أدري"), null).safe().show();
    }

    /** «تكبير العيد» once, small, after their yes: the greeting's yes does not turn it on by itself. The focus is on لا */
    private void offer() {
        if (a.isFinishing() || !Takbeer.offer(a)) return;
        ask = new Ask(a, R.drawable.ic_eid, S.t("نذكّركم بتكبير العيد؟"), S.t("بطاقة هادية بعد الصلاة، بدون صوت")).byItself()
                .answer(S.t("نعم"), () -> { Takbeer.set(a, true); return true; })
                .answer(S.t("لا"), null).safe().show();
    }

    // ---------------------------------------------------------------- the home's hands

    /** true: the greeting is up and took the key */
    boolean key(KeyEvent e, View above) {
        return screen != null && (keyAt - shownAt < 400 || screen.key(e, doors(), above));   // a key pressed for the home as the greeting came is nobody's
    }

    void close() {
        Eid.listen(a, changed, false);
        if (ask != null) { try { ask.dismiss(); } catch (RuntimeException ignored) { } ask = null; }
        if (screen != null) { screen.close(); screen = null; }
    }
}
