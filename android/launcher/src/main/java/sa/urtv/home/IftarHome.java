package sa.urtv.home;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.ViewGroup;

import java.util.concurrent.Executor;

import sa.urtv.home.tilawah.PrayerScreen;
import sa.urtv.home.tilawah.RamadanDay;

/**
 * 4.5 «رمضان في البيت» on the home: the iftar's screen comes by itself over the home and goes by itself (IftarPlan says when). It never comes under a person's fingers: only when no key
 * came for a moment and no box or edit is open. Back or Home closes it for that evening, here and on the screensaver. It is a view of the home, so over another app there is
 * nothing. Outside Ramadan it costs one look at the kept day in a minute.
 */
final class IftarHome {
    interface Host {
        /** nothing of the person's is open on the home: no edit, no box, no page over it */
        boolean free();
        /** the view is over the home now, or gone (MainActivity.settle) */
        void cover(boolean up);
        /** its place among the home's views: under the adhan's bar, the dua's card and a task's card */
        int place();
        /** «ورد اليوم»: the listening page at this surah */
        void wird(int surah);
        boolean canOpen();
        /** the family's khatma */
        void khatma();
        Typeface font(String name);
    }

    private static final long QUIET_MS = 10_000;
    private static final int FAJR = 0, MAGHRIB = 4;   // PrayerTimes' numbers

    private final Activity a;
    private final ViewGroup root;
    private final Host host;
    private final Executor io;
    private final Handler handler = new Handler(android.os.Looper.getMainLooper());
    private final Runnable look = this::look, second = this::second;
    private ConfigSnapshot cfg;
    private IftarScreen screen;   // null: it is not up
    private RamadanDay day;
    private String dayOf = "";
    private long lastKey = SystemClock.uptimeMillis();
    private boolean resumed;
    private int phase, lead, suhoor, eat;

    IftarHome(Activity a, ViewGroup root, Executor io, Host host) { this.a = a; this.root = root; this.io = io; this.host = host; }

    boolean up() { return screen != null; }
    /** it counts now: the thin bar of the same adhan is not said twice */
    boolean counts() { return screen != null && phase != IftarPlan.AFTER; }

    /** the minute, a change of the settings or of the clock, a return to the home */
    void tick(ConfigSnapshot cfg) { this.cfg = cfg; look(); }

    void resume() { resumed = true; if (screen != null) look(); }   // the clock's tick follows (updateClock)
    /** another screen is in front: no second is drawn for nobody */
    void pause() { resumed = false; handler.removeCallbacks(look); handler.removeCallbacks(second); }
    void destroy() { pause(); if (screen != null) screen.close(); screen = null; }

    /** its time is there and nobody closed it this evening: it is up, or comes at the first quiet moment (what would open by itself meanwhile waits: StartHome) */
    boolean due() {
        if (screen != null) return true;
        int p = now(System.currentTimeMillis());
        return p != IftarPlan.OFF && !IftarPlan.key(day.date, p == IftarPlan.SUHOOR).equals(IftarClosed.get(a));
    }

    /** Home was pressed: the home itself, for this evening */
    void home() { if (screen != null) close(true); }

    /** a page that goes before it came (OverHome): it steps down, the evening is not closed, and it looks again each second for as long as its time is there */
    void hush() { if (screen == null) return; close(false); handler.removeCallbacks(look); handler.postDelayed(look, 1000); }

    private int now(long ms) {
        if (cfg == null || cfg.fragment == null || LightStart.on() || cfg.partOff("prayer") || IftarPlan.clockOff(cfg.fragment)) return IftarPlan.OFF;
        int hidden = PrayerScreen.mask(a);   // 4.4 beta 4: a prayer that does not show on the screen
        lead = (hidden >> MAGHRIB & 1) != 0 ? 0 : IftarPlan.lead(cfg.fragment);
        suhoor = (hidden >> FAJR & 1) != 0 ? 0 : IftarPlan.suhoor(cfg.fragment);
        if (lead == 0 && suhoor == 0) return IftarPlan.OFF;
        String[] zone = cfg.cityZone();
        java.util.TimeZone tz = zone == null ? ZoneFix.tvZone() : ZoneFix.zone(zone[1]);
        String of = IftarPlan.kept(ms, tz.getID(), Eid.said(a), cfg.fragment);   // and the answer to «العيد بكرة؟»: it changes the day at once
        if (!of.equals(dayOf)) { day = RamadanDay.of(a, cfg.fragment, cfg.placeFragment(), cfg.placeTicket()); dayOf = day == null ? "" : of; }
        return day == null ? IftarPlan.OFF : IftarPlan.phase(ms, day.fajr, day.maghrib, day.month, lead, suhoor);
    }

    private void look() {
        handler.removeCallbacks(look);
        if (!resumed) return;
        long ms = System.currentTimeMillis();
        int p = now(ms);
        if (p == IftarPlan.OFF || IftarPlan.key(day.date, p == IftarPlan.SUHOOR).equals(IftarClosed.get(a))) { if (screen != null) close(false); return; }
        if (screen == null) {
            long quiet = SystemClock.uptimeMillis() - lastKey;
            if (quiet < QUIET_MS || !host.free()) { handler.postDelayed(look, Math.max(1000, QUIET_MS - quiet)); return; }
            phase = p;
            open();
        }
        dress(p);
        second();
    }

    private void open() {
        screen = new IftarScreen(a, root.getWidth() > 0 ? root.getWidth() : a.getResources().getDisplayMetrics().widthPixels, a.getResources().getDisplayMetrics().heightPixels, host.font("display"), host.font("medium"), host.font("regular"));
        screen.wird.setOnClickListener(v -> open(true));   // a mouse; the remote's OK comes through key()
        screen.load(io);
        root.addView(screen.view, host.place(), new android.widget.FrameLayout.LayoutParams(-1, -1));
        host.cover(true);
    }

    private void dress(int p) {
        phase = p;
        boolean h24 = cfg.clock24(), latin = Digits.latin();
        String[] air = Greeting.now(a, cfg), zone = cfg.cityZone();
        String city = zone == null ? "" : S.tv(zone[0]);
        screen.top(IftarText.date(day.day, day.year, latin), air == null ? city : GreetingText.isolate(city) + S.sep() + air[0]);
        screen.show(p, IftarText.label(p), IftarText.line(p, day.fajrClock, day.maghribClock, h24, latin),
                IftarText.boxes(p, p == IftarPlan.SUHOOR ? day.fajrClock : day.nextFajrClock, day.maghribClock, day.ishaClock, IftarPlan.taraweeh(cfg.fragment), day.day, IftarPlan.lastEvening(day.tomorrowsMonth), khatma(), h24, latin));
    }

    /** the digits, and the next change of them; the clock is read again each time, so a late tick or a clock that was set shows the true second */
    private void second() {
        handler.removeCallbacks(second);
        if (screen == null || !resumed) return;
        long ms = System.currentTimeMillis();
        int p = IftarPlan.phase(ms, day.fajr, day.maghrib, day.month, lead, suhoor);
        if (p == IftarPlan.OFF) { close(false); return; }
        if (p != phase) { dress(p); host.cover(true); }
        if (p == IftarPlan.AFTER) { handler.postDelayed(second, day.maghrib + IftarPlan.AFTER_MS - ms); return; }
        long to = p == IftarPlan.SUHOOR ? day.fajr : day.maghrib;
        screen.left(IftarPlan.left(ms, to));
        handler.postDelayed(second, IftarPlan.nextSecond(ms, to));
    }

    private void close(boolean forTheEvening) {
        handler.removeCallbacks(second);
        if (screen == null) return;
        if (forTheEvening && day != null) IftarClosed.set(a, IftarPlan.key(day.date, phase == IftarPlan.SUHOOR));
        root.removeView(screen.view);
        screen.close();
        screen = null;
        host.cover(false);
    }

    /** the next part of the family's khatma that nobody has read yet; 0: none runs, and the box is the day's own part */
    private int khatma() { return cfg == null ? 0 : KhatmaCall.next(cfg.fragment); }
    private boolean canOpen() { return khatma() > 0 || host.canOpen(); }
    private void open(boolean pressed) {
        if (!pressed || day == null || !canOpen()) return;
        if (khatma() > 0) host.khatma(); else host.wird(IftarPlan.surahOf(IftarPlan.juz(day.day)));
    }

    /** True: the press is this screen's. The arrows, OK, Menu and Back are; the volume, the shortcut keys and the voice go on as over the home. */
    boolean key(KeyEvent e) {
        int k = e.getKeyCode();
        boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
        if (eat != 0 && eat == k) { if (!down) eat = 0; return true; }   // the rest of a press that was taken (its repeats, its release)
        if (down) { eat = 0; lastKey = SystemClock.uptimeMillis(); }
        if (screen == null || !down) return false;
        switch (k) {
            case KeyEvent.KEYCODE_BACK: case KeyEvent.KEYCODE_ESCAPE: close(true); break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER:
                if (phase == IftarPlan.AFTER) close(true); else if (screen.chosen()) open(true); else screen.choose(canOpen());
                break;
            case KeyEvent.KEYCODE_DPAD_UP: case KeyEvent.KEYCODE_DPAD_DOWN: case KeyEvent.KEYCODE_DPAD_LEFT: case KeyEvent.KEYCODE_DPAD_RIGHT: case KeyEvent.KEYCODE_MENU:
                if (phase == IftarPlan.AFTER) close(true); else screen.choose(canOpen());   // after the adhan nothing is counted: any key is the home's again
                break;
            default: return false;
        }
        eat = k;
        return true;
    }
}
