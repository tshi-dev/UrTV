package sa.urtv.home;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

/**
 * Keeps a muted TV muted across its own sleep and a restart (MuteKeepRule has the rules). Remembers the mute when the screen goes off and at shutdown;
 * after the screen comes on (or the boot) checks a few times inside 30 s and mutes once if the TV's audio service unmuted it. Log tag UrTVMute: fixed words only.
 */
public final class MuteKeep {
    private MuteKeep() { }

    static final String TAG = "UrTVMute", PREFS = "mute_keep";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static boolean registered;
    private static volatile int wake;   // the number of this wake: a check of an older wake does nothing
    /**
     * a check and a «remember» one after the other, never at once: the TV going to sleep in the middle of a check must not remember the mute the check is about to put back.
     * R-1780: only the mute-keep thread takes it. A word of Android's takes its number and its time on the main thread and leaves the rest to that thread, in the order the words came.
     */
    private static final Object STATE = new Object();

    /** From Application.onCreate: the screen and shutdown broadcasts (they cannot be declared in the manifest), and the boot's own wake. */
    static synchronized void start(final Context app) {
        if (!registered) {
            registered = true;
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SHUTDOWN);
            app.registerReceiver(new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    String a = i.getAction();
                    if (sa.urtv.home.tilawah.MaghribQuiet.runs()) off(() -> sa.urtv.home.tilawah.MaghribQuiet.screen(app));   // 4.5 «قبل المغرب»: its mute goes before the sleep is remembered, and not on the main thread (R-1780)
                    if (Intent.ACTION_SCREEN_ON.equals(a)) StartApp.on(app); else StartApp.off(app);   // 4.4 «يفتح على طول» hears the same sleep and wake
                    if (Intent.ACTION_SCREEN_ON.equals(a)) woke(app, "screen_on");
                    else {
                        PendingResult word = goAsync();   // the TV sleeps, or its power ends, only when the mute is on the disk
                        remember(app, Intent.ACTION_SHUTDOWN.equals(a) ? "shutdown" : "screen_off");
                        if (word != null) off(word::finish);
                    }
                }
            }, f);
            StartApp.started(app);
        }
        try {   // the music stream's mute flips are logged, with who did it (ours() within 3 s: us)
            app.registerReceiver(new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    if (i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1) != AudioManager.STREAM_MUSIC) return;
                    boolean m = i.getBooleanExtra("android.media.EXTRA_STREAM_VOLUME_MUTED", false);
                    toldMuted = m;
                    long now = SystemClock.elapsedRealtime();
                    if (!m) off(() -> { realLevel(app, muted(app)); unmuted(app, now); });
                    if (!m) mutedAt = 0; else if (now - ourMuteAt >= 3000) mutedAt = now; else if (stands > 0) mutedAt = stands;   // not a level of ours: the TV may mute itself right after one
                    if (m) remember(app, "sleep_mute");   // R-1728: the word came after «the screen is off»: the record is put right
                    Log.i(TAG, "mute changed: muted=" + m + " uptime_ms=" + SystemClock.elapsedRealtime() + " by=" + (SystemClock.elapsedRealtime() - oursAt < 3000 ? "us" : "not us (the system, the TV or another app)"));
                }
            }, new IntentFilter("android.media.STREAM_MUTE_CHANGED_ACTION"));
            app.registerReceiver(new BroadcastReceiver() {   // the level as it changes, so it is known when the TV is muted later
                @Override public void onReceive(Context c, Intent i) {
                    if (i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1) != AudioManager.STREAM_MUSIC) return;
                    int v = i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_VALUE", 0);
                    if (v > 0) level = v;   // 0: silent, or only muted
                }
            }, new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
            off(() -> realLevel(app, muted(app)));
        } catch (RuntimeException ignored) { }
        if (!app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("has", false)) remember(app, "first_start");   // a fresh install has no record yet (the mute was set before it): the first start writes one, or a restart soon after would find none (step 28)
        if (SystemClock.elapsedRealtime() < 120_000) woke(app, "boot");   // this process started with the TV: the wake is the boot
        else { final int then = wake; final long at = SystemClock.elapsedRealtime(); off(() -> {   // R-1727
            boolean asleep = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("asleep", false);
            AudioManager a = audio(app);
            if (!asleep || !NetGateAndroid.displayOn(app)) return;   // it sleeps on: its wake will be heard
            if (MuteKeepRule.missedWake(true, true, a != null && a.isMusicActive())) synchronized (MuteKeep.class) {
                if (then != wake) { wokeAt = at; return; }   // R-1780: the TV was turned off again while it was asked: that sleep's record is on its way, and this wake is over
                woke(app, "missed");
            }
            else synchronized (STATE) { app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("asleep", false).apply(); }   // somebody hears it: this wake is over, also for a later start of ours
        }); }
    }

    private static volatile long oursAt;
    /** Android's last word about the music stream's mute (false: none since this process started) */
    private static volatile boolean toldMuted;
    /** R-1728: when somebody else muted the stream (0: not, or unmuted since), and when this sleep began (0: awake) */
    private static volatile long mutedAt, offAt;
    /** when WE muted it last (said before the mute, for its word may come first), and when the last wake began */
    private static volatile long ourMuteAt = -3000, wokeAt;
    /** this sleep began before the mute of the sleep before was put back (MuteKeepRule.owed). Under STATE */
    private static boolean stillOwed;

    /** before every mute of ours, the family's by our remote too */
    public static void ourMute() { stands = 0; ourMuteAt = SystemClock.elapsedRealtime(); }

    /** R-1899: our last mute only keeps one that was there already, made by somebody else at this moment (0: it is our own) */
    private static volatile long stands;

    /** R-1899: an adhan ends and finds the TV muted: since when, by somebody else. 0: by a mute of ours (the family's by our remote). Android's word may still be on its way: then it is now */
    public static long mutedSince() { return mutedAt > 0 ? mutedAt : toldMuted ? 0 : SystemClock.elapsedRealtime(); }

    /** R-1899: said right after the mute that keeps theirs: the TV muting itself to sleep as an adhan ends stays the TV's own mute */
    public static void muteStays(long since) { stands = since; mutedAt = since; }

    /**
     * Every change of the volume or the mute that WE make says so in the log (step 29: the TV was found unmuted and nothing said by whom): what we did and the state after it.
     * The system's own change broadcast is logged below with «by=us» when one of these came within 3 s of it, «by=not us» otherwise.
     */
    public static void ours(Context c, String why) {
        oursAt = SystemClock.elapsedRealtime();
        try {
            boolean m = muted(c);
            int v = volume(c);
            if (!m && v > 0) level = v;   // R-1857: Android's own word of it comes later, and a mute of ours right after this would have kept the adhan's level
            if (!m && ("adhan_volume_back".equals(why) || "adhan_zero_over".equals(why))) ourMuteAt = -3000;   // R-1892: our 0% is over: a mute from here on is somebody else's, the TV's on its way to sleep
            if (m && "adhan_zero_over".equals(why)) { ourMuteAt = -3000; mutedAt = SystemClock.elapsedRealtime(); }   // R-1899: we ended our 0% and it is muted all the same: the TV mutes itself to sleep at this very moment
            Log.i(TAG, "mute keep stage=ours why=" + why + " muted_now=" + m + " vol=" + v);
        } catch (RuntimeException ignored) { }
    }

    /** R-1899: the end of an adhan has set the TV's own level again: kept as ours(), which cannot read it while the TV is muted, would */
    public static void levelBack(int to) { if (to > 0) level = to; }

    private static AudioManager audio(Context c) { return (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); }

    private static boolean muted(Context c) { AudioManager a = audio(c); return a != null && a.isStreamMute(AudioManager.STREAM_MUSIC); }

    private static int volume(Context c) { AudioManager a = audio(c); return a == null ? -1 : a.getStreamVolume(AudioManager.STREAM_MUSIC); }

    /** the music stream's last level while it was not muted; -1: not seen since this process started */
    private static volatile int level = -1;

    /**
     * The level behind a mute (#79). Android says 0 for a muted stream, so a 0 was remembered, the real level after the TV's own unmute never matched it, and the
     * mute was never put back. -1: not known; the rules then leave the level out.
     */
    static int realLevel(Context c, boolean muted) {
        if (muted) return level;
        int v = volume(c);
        if (v >= 0) level = v;
        return v;
    }

    /** the screen went off, or the TV shuts down: the mute and the volume as the owner left them */
    static void remember(Context c, String why) {
        final long now = SystemClock.elapsedRealtime();
        final boolean first = "first_start".equals(why), late = "sleep_mute".equals(why);
        final boolean before = sa.urtv.home.tilawah.MusicService.carryMutedBefore(c);   // as the word comes: the end of that adhan mutes the TV and forgets this, on the thread we are on now
        final boolean zero = sa.urtv.home.tilawah.MusicService.carryOurZero() || sa.urtv.home.tilawah.MaghribQuiet.ours();   // R-1739: an adhan at 0% mutes the TV by itself: that is not the family's mute
        final int after = sa.urtv.home.tilawah.MusicService.carryLevelAfter(c);   // R-1856: the level the adhan that is on gives back at its end: what the TV wakes at. As the word comes: its end forgets it
        final int mine;
        synchronized (MuteKeep.class) { mine = first || late ? wake : ++wake; }   // nothing of the wake before may run into this sleep
        final boolean told = toldMuted;   // R-1789: what Android has said of the mute until now, and when it came: a slow TV answers us only after its next wake, and has unmuted itself by then
        final long then = mutedAt;
        off(() -> {
            synchronized (STATE) {
                if (late && !MuteKeepRule.sleepMute(then, offAt)) return;   // any other mute: nothing to put right
                SharedPreferences sp = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
                if ("shutdown".equals(why) && sp.getBoolean("asleep", false) && !NetGateAndroid.displayOn(c)) { Log.i(TAG, "mute keep stage=remember why=shutdown: asleep already, the record stays"); return; }
                if (offAt == 0 && !first) {   // the first word of this sleep
                    offAt = now;
                    stillOwed = MuteKeepRule.owed(wokeAt, now, sp.getBoolean("muted", false), sp.getBoolean("done", false));
                }
                boolean owed = stillOwed && !first;   // for every word of this sleep, the TV's own late mute too
                boolean live = !zero && muted(c), mutedNow = live || !zero && !first && told && (mine != wake || !"shutdown".equals(why) && NetGateAndroid.displayOn(c));   // asked first, then: is that sleep over already?
                boolean tv = mutedNow && (MuteKeepRule.sleepMute(then, offAt) || live && MuteKeepRule.sleepMute(mutedAt, offAt)), m = mutedNow && !tv || owed || before;   // tv: it muted itself to sleep (R-1728); the last: the adhan unmuted a muted TV for its own time
                sp.edit().putBoolean("muted", m).putInt("vol", owed ? sp.getInt("vol", -1) : zero || m && !mutedNow ? -1 : mutedNow && after > 0 ? after : realLevel(c, mutedNow)).putBoolean("has", true).putBoolean("done", false).putBoolean("asleep", !"first_start".equals(why)).commit();
                Log.i(TAG, "mute keep stage=remember why=" + why + " muted=" + m + (tv ? " (the TV muted itself to sleep)" : "") + (owed ? " (still owed)" : ""));
            }
        });
    }

    /**
     * R-1920: they unmuted a TV that is on: the mute of its last sleep is over on the disk too, for a pulled plug says no word of a sleep or a shutdown. Not the TV's own unmute at a wake
     * (while its checks run and the mute is not given back yet), not in a sleep, not an adhan that unmutes a muted TV for its own time.
     */
    private static void unmuted(Context app, long at) {
        synchronized (STATE) {
            SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (!sp.getBoolean("muted", false) || sp.getBoolean("asleep", false) || offAt != 0 || !sp.getBoolean("done", false) && at <= wakeEnds) return;
            if (sa.urtv.home.tilawah.MusicService.carryMutedBefore(app) || muted(app)) return;
            sp.edit().putBoolean("muted", false).apply();
            Log.i(TAG, "mute keep stage=remember why=unmuted muted=false");
        }
    }

    /** until when the checks of the last wake run. Under STATE */
    private static long wakeEnds;

    private static void woke(final Context app, final String why) {
        final int mine;
        synchronized (MuteKeep.class) { mine = ++wake; }
        final long at = SystemClock.elapsedRealtime();
        final boolean boot = "boot".equals(why);
        final long window = MuteKeepRule.windowFor(boot, at);
        // uptime in the log: the boot's guard started this long after the TV did, and the checks run this long (step 39: was the unmute before the guard or after its window?)
        off(() -> {
            synchronized (STATE) {   // after a check of the older wake that still runs: its «done» must not stand for this one
                offAt = 0;
                wokeAt = at;
                wakeEnds = at + window;
                if (mine != wake) return;
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("done", false).putBoolean("asleep", false).apply();   // a new wake: at most once for it
                Log.i(TAG, "mute keep stage=wake why=" + why + " uptime_ms=" + at + " window_ms=" + window + " muted_now=" + muted(app));
            }
        });
        for (final long delay : boot ? MuteKeepRule.BOOT_CHECKS_MS : MuteKeepRule.CHECKS_MS) {
            if (delay > window) continue;
            MAIN.postDelayed(() -> off(() -> check(app, why, mine, at, window)), delay);
        }
    }

    /**
     * Off the UI thread: right after the wake the TV's audio service is busy and answers late, and a check on the UI thread held the home and the remote for as long
     * (a TCL G08, Android 14: «Slow dispatch took 780ms main … MuteKeep»). The main thread only keeps the time.
     */
    private static void off(Runnable r) {
        ONE.execute(() -> {
            try { r.run(); }
            catch (RuntimeException e) { Log.w(TAG, "mute keep stage=check result=error " + e.getClass().getSimpleName()); }
        });
    }

    /** one after the other, in the order they came: a slow TV must not begin a wake after its first check (a second mute after the owner's own unmute). It ends when idle */
    private static final java.util.concurrent.ThreadPoolExecutor ONE = new java.util.concurrent.ThreadPoolExecutor(1, 1, 30, java.util.concurrent.TimeUnit.SECONDS,
        new java.util.concurrent.LinkedBlockingQueue<>(), r -> new Thread(r, "mute-keep"));
    static { ONE.allowCoreThreadTimeOut(true); }

    private static void check(Context app, String why, int mine, long wakeAt, long window) {
        synchronized (STATE) {
            if (mine != wake) return;   // a newer wake took over
            SharedPreferences sp = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            long now = SystemClock.elapsedRealtime();
            if ("missed".equals(why) && !muted(app) && audio(app).isMusicActive()) sp.edit().putBoolean("done", true).apply();   // R-1727: somebody plays something with sound by now
            String d = MuteKeepRule.decide(sp.getBoolean("has", false), sp.getBoolean("muted", false), sp.getInt("vol", -1), sp.getBoolean("done", false), wakeAt, now,
                muted(app), volume(app), sa.urtv.home.tilawah.MusicService.carryAdhanActive(), window);
            if (MuteKeepRule.STILL_MUTED.equals(d)) return;   // nothing to do yet: the next check looks again
            if (MuteKeepRule.MUTE.equals(d)) {
                boolean ok;
                try {
                    ourMute();
                    audio(app).adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0);
                    ok = muted(app);
                    ours(app, "restore_mute");
                } catch (RuntimeException e) {
                    ok = false;
                }
                sp.edit().putBoolean("done", true).apply();
                Log.i(TAG, "mute keep stage=restore why=" + why + " result=" + (ok ? "muted_again" : "failed") + " after_ms=" + (now - wakeAt) + " uptime_ms=" + now);
                return;
            }
            Log.i(TAG, "mute keep stage=check why=" + why + " result=" + d + " uptime_ms=" + now);
        }
    }
}
