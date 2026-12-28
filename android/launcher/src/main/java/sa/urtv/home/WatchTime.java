package sa.urtv.home;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

import sa.urtv.home.tilawah.AdhanFront;
import sa.urtv.home.tilawah.NowPlaying;

/**
 * «وقت المشاهدة», the Android side of WatchRule: the one timer of this TV. It is kept as one line in its own file, one alarm looks again when the rule asked
 * for it (15, 5 and 1 minutes before the end, the end, half a minute after the moon's page, the new day), and what is due is done here: the kind word
 * (WatchNotice), the moon's page (WatchOver, on the home) and turning the TV off (SleepTimer.fire: the same way as «أطفئ الآن»).
 *
 * «مؤقت النوم» (SleepTimer) stays the door for whatever asked it before: the phone, dock.sh sleep and the button's gold line all see this one time.
 *
 * It never keeps the TV: everything is only asked and said, an alarm that never comes changes nothing but the end, and while the time is over the TV's
 * settings, its own home and a parent with the PIN stay as they were.
 */
final class WatchTime {
    private WatchTime() { }

    private static WatchRule.State kept;
    /** the children's every day (KidsDay), beside it in the same file */
    private static KidsDay.Day day;
    /** «دور مين؟» (TurnRule), in the same file too */
    private static TurnRule.State turn;
    /** the time is over, as last looked: read by the locks at every press, so never from the disk */
    private static volatile long overUntil;

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("watch", Context.MODE_PRIVATE); }

    /** under the class's lock */
    private static WatchRule.State state(Context c) {
        if (kept == null) {
            kept = WatchRule.parse(prefs(c).getString("line", ""));
            day = KidsDay.parse(prefs(c).getString("day", ""));
            turn = TurnRule.parse(prefs(c).getString("turn", ""));
            overUntil = kept.over;
            SharedPreferences old = c.getApplicationContext().getSharedPreferences("sleep", Context.MODE_PRIVATE);
            long end = old.getLong("end", 0), now = System.currentTimeMillis();
            if (end != 0) {   // a sleep timer that ran while this version was put over the last one
                if (kept.end == 0 && SleepWindow.running(end, now, old.getLong("since", 0), SystemClock.elapsedRealtime()))
                    WatchRule.start(kept, now(c), (int) Math.max(1, (end - now) / WatchRule.MIN), false);
                old.edit().remove("end").remove("since").apply();
            }
        }
        return kept;
    }

    private static void keep(Context c) {
        overUntil = kept.over;
        prefs(c).edit().putString("line", WatchRule.line(kept)).putString("day", KidsDay.line(day)).putString("turn", TurnRule.line(turn)).apply();
    }

    /** the TV as it is now. Read under the class's lock: a look must never bring a time before the last one */
    static WatchRule.Now now(Context c) {
        WatchRule.Now n = new WatchRule.Now();
        n.wall = System.currentTimeMillis();
        n.up = SystemClock.elapsedRealtime();
        try {
            n.boot = Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
            n.auto = Settings.Global.getInt(c.getContentResolver(), Settings.Global.AUTO_TIME, 0) == 1;
        } catch (RuntimeException e) {   // a TV that does not say: as one whose clock is set by hand
            n.boot = 0;
        }
        n.pin = Parental.pin(c).isSet();
        n.adhan = NowPlaying.adhanLive();
        n.zone = zone();
        n.kidsMode = n.pin && KidsNow.on(c);
        n.using = awake(c);
        n.sheet = Front.now() instanceof WatchTimeActivity;
        return n;
    }

    private static synchronized boolean counts() { return day != null && (day.on || TurnRule.ticks(turn)); }

    /** our screensaver is on, so nobody watches. While something else plays it cannot be, and it is not asked (its process would be started for nothing) */
    private static boolean saver(Context c) {
        if (Front.is()) return false;
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        try { if (am != null && am.isMusicActive() && !NowPlaying.playing()) return false; } catch (RuntimeException ignored) { }
        return AdhanFront.whereNow(c) == AdhanFront.AT_SAVER;
    }

    /** the clock the home shows: the city's, else the TV's own */
    static TimeZone zone() {
        ConfigSnapshot cfg = ConfigSnapshot.known();
        String[] z = cfg == null ? null : cfg.cityZone();
        return z == null ? ZoneFix.tvZone() : ZoneFix.zone(ClockZone.valid(z[1]));
    }

    // ---------------------------------------------------------------- what a person does

    static void start(Context c, int minutes, boolean kids) { start(c, minutes, kids, false); }

    /** {@code asked}: the PIN was typed for it. Without that, and with the children at the TV, a start is nobody's word about the clock on the wall */
    static void start(Context c, int minutes, boolean kids, boolean asked) {
        synchronized (WatchTime.class) { WatchRule.State s = state(c); WatchRule.Now n = now(c); WatchRule.start(s, n, minutes, kids, asked || !KidsDay.theirs(day, n)); }
        look(c);
    }

    /** until this minute of the day, on the home's clock */
    static void startUntil(Context c, int at, boolean kids) { startUntil(c, at, kids, false); }

    static void startUntil(Context c, int at, boolean kids, boolean asked) {
        synchronized (WatchTime.class) { WatchRule.State s = state(c); WatchRule.Now n = now(c); WatchRule.startUntil(s, n, at, kids, asked || !KidsDay.theirs(day, n)); }
        look(c);
    }

    /** a new time of {@code minutes} (0: until the minute {@code at} of the day) needs the family PIN first: a children's time where the TV is the children's, longer than what they have */
    static synchronized boolean asks(Context c, int minutes, int at, boolean kids) {
        WatchRule.State s = state(c);
        WatchRule.Now n = now(c);
        return KidsDay.asks(day, s, n, minutes > 0 ? WatchRule.length(minutes) : WatchRule.until(n, at), kids);
    }

    static void more(Context c, int minutes) {
        synchronized (WatchTime.class) {
            WatchRule.State s = state(c);
            WatchRule.Now n = now(c);
            if (!KidsDay.more(day, s, n, minutes)) WatchRule.more(s, n, minutes);
        }
        look(c);
    }

    /** nothing runs and nothing is over: the TV as it always is */
    static void stop(Context c) {
        synchronized (WatchTime.class) {
            WatchRule.State s = state(c);
            if (s.over > 0) TurnRule.rest(turn);   // after the children's time was over it is the grown-ups who have the TV
            KidsDay.stop(day, s, now(c));
        }
        look(c);
    }

    // ---- every day by itself (KidsDay)

    /** the parents' choices, as the settings page changed them (KidsTimeActivity) */
    static void choose(Context c, KidsDay.Day from) {
        synchronized (WatchTime.class) { WatchRule.State s = state(c); KidsDay.choose(day, s, now(c), from); }
        look(c);
    }

    /** a parent starts today's time (it is set to begin by a press) */
    static void startDay(Context c) {
        synchronized (WatchTime.class) { WatchRule.State s = state(c); KidsDay.begin(day, s, now(c)); }
        look(c);
    }

    /** «مين يتفرّج الحين؟»: the children's day was left for an hour or more, and nobody has said yet who is there */
    static synchronized boolean asking(Context c) { state(c); return day.asked > 0; }

    /** its answer. The grown-ups', after the PIN: today waits for a parent to start it again, and kids mode is left */
    static void answer(Context c, boolean grown) {
        final Context app = c.getApplicationContext();
        synchronized (WatchTime.class) { WatchRule.State s = state(app); KidsDay.answer(day, s, now(app), grown); }
        if (grown && KidsNow.on(app)) new Thread(() -> Parental.setKids(app, false), "watch-grown").start();   // it writes, then looks
        look(app);
    }

    /** the choices and the day so far (a copy) */
    static synchronized KidsDay.Day day(Context c) { state(c); return KidsDay.parse(KidsDay.line(day)); }

    /** what is left of the children's day, in minutes; -1: there is no daily time */
    static synchronized int dayLeft(Context c) {
        WatchRule.State s = state(c);
        WatchRule.Now n = now(c);
        if (!day.on || !n.pin) return -1;
        long now = s.clock.now(n.wall, n.up, n.boot, n.auto);
        return day.ends == 0 || now >= day.ends ? -1 : WatchRule.minutes(KidsDay.left(day, now));
    }

    // ---- «دور مين؟» (TurnRule)

    interface TurnDo { void on(TurnRule.State t, WatchRule.Now n, long now); }

    /** a press on its page: kept, and everything that shows it hears it */
    static void turn(Context c, TurnDo what) {
        synchronized (WatchTime.class) {
            WatchRule.State s = state(c);
            WatchRule.Now n = now(c);
            what.on(turn, n, s.clock.now(n.wall, n.up, n.boot, n.auto));
        }
        look(c);
    }

    /** who takes turns, and whose it is now (a copy) */
    static synchronized TurnRule.State turn(Context c) { state(c); return TurnRule.parse(TurnRule.line(turn)); }

    /** what is left of this turn, in minutes: never more than the watching time has. 0: it has no time, or it waits for a press */
    static synchronized int turnLeft(Context c) {
        WatchRule.State s = state(c);
        if (!TurnRule.ticks(turn)) return 0;
        WatchRule.Now n = now(c);
        long left = TurnRule.left(turn, n), end = s.end == 0 ? 0 : WatchRule.left(s, n);
        return Math.max(1, WatchRule.minutes(end > 0 ? Math.min(left, end) : left));
    }

    /** kids mode was turned on or off, or the PIN is gone: the day begins or rests now, not at the next minute */
    static void family(Context c) {
        synchronized (WatchTime.class) { state(c); if (!day.on && kept.end == 0 && kept.over == 0) return; }
        look(c);
    }

    /** «pin reset»: everything of it goes, as the locks do */
    static void wipe(Context c) {
        synchronized (WatchTime.class) {
            state(c);
            kept = new WatchRule.State();
            day = new KidsDay.Day();
            keep(c);
        }
        look(c);
    }

    // ---------------------------------------------------------------- what a screen asks

    /** what is kept, for the sheet's first focus and the lines (a copy) */
    static synchronized WatchRule.State copy(Context c) { return WatchRule.parse(WatchRule.line(state(c))); }

    /** how long is left, in millis; 0: nothing runs */
    static synchronized long left(Context c) {
        WatchRule.State s = state(c);
        return s.end == 0 ? 0 : WatchRule.left(s, now(c));
    }

    /** the TV is the children's now: kids mode is on, or their daily time holds, also while it stands still (the screen was off, our screensaver came) and a grown-ups' one runs under it */
    static synchronized boolean theirs(Context c) { state(c); return KidsDay.theirs(day, now(c)); }

    /** the family PIN keeps it: adding and stopping ask it */
    static synchronized boolean kids(Context c) {
        WatchRule.State s = state(c);
        return (s.kids || s.over > 0) && Parental.pin(c).isSet();
    }

    /** a children's time ended today because the TV was off for more than an hour (WatchRule.POWER) */
    static synchronized boolean lost(Context c) {
        WatchRule.State s = state(c);
        WatchRule.Now n = now(c);
        return s.lost > 0 && s.clock.now(n.wall, n.up, n.boot, n.auto) < s.lost;
    }

    /** over(), for the safe page: its process is another one and our home has fallen, so it is read as it was kept, looked at now, and nothing is written. On a thread */
    static boolean overKept(Context c) {
        try {
            SharedPreferences p = c.getApplicationContext().getSharedPreferences("watch", Context.MODE_MULTI_PROCESS);
            WatchRule.State s = WatchRule.parse(p.getString("line", ""));
            WatchRule.Now n = now(c);
            KidsDay.look(KidsDay.parse(p.getString("day", "")), s, n);
            return WatchRule.over(s, n);
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** the children's time is over: until 04:00 (eight hours at most) or the PIN */
    static boolean over(Context c) {
        if (kept != null && overUntil == 0) return false;
        synchronized (WatchTime.class) { return WatchRule.over(state(c), now(c)); }
    }

    /** the TV can really be turned off at the end: the add-on's service, on Android 9 or later. As last known, never asked here */
    static boolean turnsOff() { return Build.VERSION.SDK_INT >= 28 && Extras.enabled(); }

    // ---------------------------------------------------------------- the look

    /** the home is in front again: when something runs or is over the alarm is set anew (a force stop took it), and what is due is done */
    static void resumed(Context c) {
        synchronized (WatchTime.class) {
            WatchRule.State s = state(c);
            if (s.end == 0 && s.over == 0 && !day.on && !TurnRule.ticks(turn)) return;
        }
        look(c);
    }

    /** from a screen of ours */
    private static void look(Context c) { look(c.getApplicationContext(), null, false); }

    /** The alarm, a start of the TV, a clock that was set: on a thread of its own. {@code end} (may be null) runs when all of it is done. */
    static void look(Context c, final Runnable end) {
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            try {
                look(app, end, counts() && saver(app));
            } catch (RuntimeException e) {   // it looks every minute: whatever a TV refuses must never take the home down
                android.util.Log.w("UrTVWatch", "look: " + e.getClass().getSimpleName());
                if (end != null) end.run();
            }
        }, "watch-look").start();
    }

    /** What is due is done, and the next look is planned. {@code idle}: our screensaver is on, so nobody watches (only a thread asks it) */
    private static void look(final Context app, final Runnable end, boolean idle) {
        final WatchRule.Do d;
        final TurnRule.Do t;
        final boolean was, is, kids;
        synchronized (WatchTime.class) {
            WatchRule.State s = state(app);
            WatchRule.Now n = now(app);
            if (idle) n.using = false;
            was = overUntil > 0;
            d = KidsDay.look(day, s, n);
            t = TurnRule.look(turn, n, s.clock.at, s.over == 0 && day.asked == 0 && !d.end && !d.off && !Guests.on(app), d.warn > 0);
            if (t.next >= 0 && (d.next < 0 || t.next < d.next && (n.using || !d.wake))) d.next = t.next;   // the sooner of the two; a sleeping TV is woken for the time's end alone
            kids = s.kids;
            keep(app);
            is = s.over > 0;
            plan(app, d.next, d.wake);
        }
        if (was != is) {
            Parental.SESSION.clear();   // what the PIN opened before the end is closed; after it nothing is remembered either
            PhoneApps.invalidate();
            Dock.tellExtras(app);   // the add-on's watch holds the apps while it is over (locks)
        }
        app.sendBroadcast(new Intent(SleepTimer.CHANGED).setPackage(app.getPackageName()));
        if (d.warn == 0 && !d.page && !d.end && !d.off && !d.ask && t.now == null) {
            if (end != null) end.run();
            return;
        }
        new Thread(() -> {
            boolean handed = false;
            try {
                if (d.warn > 0 && awake(app)) WatchNotice.say(app, d.warn, kids);
                if (t.now != null && awake(app)) WatchNotice.turn(app, t.was, t.now);
                if (d.page && awake(app)) page(app);
                if (d.ask && awake(app)) ask(app);
                if ((d.end || d.off) && awake(app)) {
                    handed = true;
                    new Handler(Looper.getMainLooper()).post(() -> SleepTimer.fire(app, end));
                }
            } catch (RuntimeException e) {
                android.util.Log.w("UrTVWatch", "look: " + e.getClass().getSimpleName());
            } finally {
                if (!handed && end != null) end.run();
            }
        }, "watch-time").start();
    }

    /** the one alarm: after so many millis; -1: none. It counts the time since the start, which no clock setting moves. {@code wake}: a sleeping TV is woken for it (the day's count never does) */
    private static void plan(Context c, long after, boolean wake) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 7, new Intent(c, SleepReceiver.class).setAction(SleepTimer.ACTION), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
        if (after < 0) return;
        long at = SystemClock.elapsedRealtime() + after;
        int type = wake ? AlarmManager.ELAPSED_REALTIME_WAKEUP : AlarmManager.ELAPSED_REALTIME;
        try {
            if (wake) am.setExactAndAllowWhileIdle(type, at, pi); else am.setExact(type, at, pi);
        } catch (SecurityException e) {
            if (wake) am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pi);
            else am.set(type, at, pi);   // exact alarms refused: a minute or so late is still the same night
        }
    }

    static boolean awake(Context c) {
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    // ---------------------------------------------------------------- the end of the children's time

    /** The film is asked to pause (the remote's own pause key, no permission), and our home comes with the moon's page (MainActivity draws it: WatchOver). On a thread. */
    private static void page(Context app) {
        try {
            AudioManager am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
            if (am != null && am.isMusicActive() && !NowPlaying.adhanLive()) {
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE));
                am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE));
            }
        } catch (RuntimeException ignored) { }
        if (Front.home()) return;   // it heard CHANGED
        boolean asked = !Front.is() && Extras.goHome();
        if (asked) try { Thread.sleep(1500); } catch (InterruptedException e) { return; }
        if (!Front.home()) bring(app);   // one of our own pages is in front, there is no add-on, or this TV's Home key goes to another home
    }

    /**
     * «مين يتفرّج الحين؟»: the sheet, over whatever is in front (the add-on opens it over another app: Android 10 and later keep us from it). Where it cannot come, half a minute
     * passes and it is the children, as without an answer. On a thread
     */
    private static void ask(Context app) {
        if (!Front.is() && Build.VERSION.SDK_INT >= 29 && Extras.watchTime()) return;
        try { app.startActivity(new Intent(app, WatchTimeActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { }
    }

    /** Android 10 and later may refuse it from the background: then the page waits for the next time our home is in front */
    private static void bring(Context app) {
        try {
            app.startActivity(new Intent(app, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException ignored) { }
    }

    /** what the PIN asks for while the time is over, of the targets a press names: the inputs, the recitation, our own settings and the app they are in (the games are there; the screensaver itself still starts) and any other app; never the TV's settings, or an install screen */
    static List<String> locks(String... targets) {
        List<String> out = new ArrayList<>();
        boolean saver = java.util.Arrays.asList(targets).contains(ParentalPolicy.SAVER);   // «شاشة التوقف»: only its settings ask (MainActivity.guarded names them)
        for (String t : targets)
            if (t != null && (t.equals(ParentalPolicy.INPUTS) || t.equals(ParentalPolicy.LISTEN) || t.equals(ParentalPolicy.OWN_SETTINGS) || !saver && t.equals(AppNames.SAVER)
                    || !t.startsWith("@") && !PinWatch.exempt(t))) out.add(t);
        return out;
    }

    /** every app of this TV that can be opened, for the add-on's watch while the time is over: not a home, not the settings. Asks the package manager: on a thread */
    static List<String> apps(Context c) {
        android.content.pm.PackageManager pm = c.getPackageManager();
        Set<String> out = new HashSet<>();
        try {
            for (String cat : new String[] {Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER})
                for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(cat), 0)) out.add(r.activityInfo.packageName);
            for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) out.remove(r.activityInfo.packageName);
            for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(new Intent(Settings.ACTION_SETTINGS), 0)) out.remove(r.activityInfo.packageName);
        } catch (RuntimeException e) {   // too much for one answer: what is known is held
            android.util.Log.w("UrTVWatch", "apps: " + e.getClass().getSimpleName());
        }
        List<String> list = new ArrayList<>();
        for (String p : out) if (!PinWatch.exempt(p)) list.add(p);
        Collections.sort(list);
        return list;
    }
}
