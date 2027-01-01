package sa.urtv.home.tilawah;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.view.KeyEvent;

import java.util.Calendar;

import sa.urtv.home.MuteKeep;
import sa.urtv.home.NetGateAndroid;

/**
 * «قبل المغرب», the quiet at the minute (MaghribRule says what and when; this is its hand on the TV). One rule stands over all: A MUTE OF OURS MAY NEVER STAY. It is written to the disk before it
 * is made, an exact alarm stands for its end before it is made, and whoever finds the mark first takes the mute away: the quiet itself, that alarm, the start of this process, a boot, the screen
 * off or on, and the start of any adhan or dua of ours. MusicService and MuteKeep ask the mark, so it is never kept as the family's own mute.
 */
public final class MaghribQuiet {
    private MaghribQuiet() { }

    private static final String TAG = "UrTVAdhan", MINE = "mine", LEVEL = "level", DAY = "day";
    /** how long after its end Android may still speak of our mute, and how soon a TV that would not unmute is asked again */
    private static final long ECHO = 3_000, AGAIN = 60_000;

    private static volatile boolean mine;
    private static volatile long backAt = -ECHO;
    private static volatile MaghribRule.Quiet quiet;
    private static long began;
    private static Handler hand;
    private static volatile boolean going;
    /** the number of what may still be sent: a «go on» of an older one is not */
    private static volatile int turn;

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("maghrib", Context.MODE_PRIVATE); }
    private static AudioManager audio(Context c) { return (AudioManager) c.getSystemService(Context.AUDIO_SERVICE); }

    /** the TV is muted by us (or was a moment ago): nobody's own mute, never remembered as the family's */
    public static boolean ours() { return mine || SystemClock.elapsedRealtime() - backAt < ECHO; }

    /** a quiet runs, its mute stands, or its «go on» is still on its way. No lock: for the main thread */
    public static boolean runs() { return mine || quiet != null || going; }

    /** this process begins: a mute the last one left is taken away before anybody asks how the TV stands. Nothing goes on by itself */
    public static synchronized void start(Context c) { if (sp(c).getBoolean(MINE, false)) { mine = true; giveBack(c); } }

    /** the screen goes off or comes on */
    public static synchronized void screen(Context c) { turn++; if (mine || quiet != null) end(c, false); }

    /** an adhan or a dua of ours begins: none of it under our mute, and the TV stands as the person left it when the adhan reads it */
    static synchronized void adhan(Context c) { if (mine) giveBack(c); }

    /** turned off, here or by a phone */
    static synchronized void stop(Context c) { turn++; if (mine || quiet != null) end(c, false); }

    /** the alarm of the latest end */
    static synchronized void over(Context c) {
        if (quiet == null) { giveBack(c); return; }
        if (SystemClock.elapsedRealtime() - began < MaghribRule.CAP) MaghribReceiver.end(c, MaghribRule.CAP - (SystemClock.elapsedRealtime() - began));   // our adhan still sounds
        look(c);
    }

    /** the minute of Maghrib, from our alarm or just before the adhan of this prayer starts, whichever comes first; once a day. True: a quiet runs. Never throws: the adhan comes after it */
    static synchronized boolean minute(Context c, long due) {
        try {
            if (!MaghribSettings.on(c) || !MaghribSettings.hush(c)) return false;
            if (quiet != null) return true;
            if (!MaghribRule.due(System.currentTimeMillis(), due) || !NetGateAndroid.displayOn(c) || sa.urtv.home.PartsHome.off(c, "prayer")) return false;
            Calendar d = Calendar.getInstance();
            d.setTimeInMillis(due);
            String day = d.get(Calendar.YEAR) + "-" + d.get(Calendar.DAY_OF_YEAR);
            if (day.equals(sp(c).getString(DAY, "")) || !sp(c).edit().putString(DAY, day).commit()) return false;
            AudioManager a = audio(c);
            boolean own = MusicService.carryOurPlaying() && !MusicService.carryAdhanActive();
            int others = a == null ? 0 : others(a);
            if (!own && others == 0) return false;   // nothing plays: nothing is paused, nothing goes on afterwards
            if (!own) key(a, KeyEvent.KEYCODE_MEDIA_PAUSE);
            quiet = new MaghribRule.Quiet(!own, own);
            turn++;
            began = SystemClock.elapsedRealtime();
            MaghribReceiver.end(c, MaghribRule.NO_ADHAN + 2_000);
            HandlerThread t = new HandlerThread("maghrib");
            t.start();
            hand = new Handler(t.getLooper());
            next(c, turn);
            Log.i(TAG, "maghrib quiet: begins");
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "maghrib quiet: not begun " + e.getClass().getSimpleName());
            if (quiet != null) end(c, false);
            return false;
        }
    }

    private static void next(final Context c, final int mineTurn) {
        final Handler h = hand;
        if (h != null) h.postDelayed(() -> { synchronized (MaghribQuiet.class) { if (quiet != null && turn == mineTurn) { look(c); next(c, mineTurn); } } }, 1000);
    }

    /** one second of it */
    private static void look(Context c) {
        try {
            AudioManager a = audio(c);
            MaghribRule.Now n = new MaghribRule.Now();
            n.since = SystemClock.elapsedRealtime() - began;
            n.on = MaghribSettings.on(c) && MaghribSettings.hush(c);
            n.back = MaghribSettings.back(c);
            n.screen = NetGateAndroid.displayOn(c);
            n.marked = mine;
            n.muted = a.isStreamMute(AudioManager.STREAM_MUSIC);
            n.adhan = MusicService.carryAdhanActive();
            n.adhanSounds = n.adhan && MusicService.isPlaying();
            n.ownPlaying = MusicService.carryOurPlaying() && !n.adhan;
            n.others = others(a);
            n.ourPage = sa.urtv.home.MaghribNow.front();
            switch (quiet.step(n)) {
                case MaghribRule.MUTE: mute(c, a); break;
                case MaghribRule.PAUSE_OWN: MusicService.pause(c); break;
                case MaghribRule.HUSH_OWN: MusicService.hush(c); break;   // what the adhan paused of ours stays paused after it
                case MaghribRule.END: end(c, false); break;
                case MaghribRule.GO_ON: end(c, true); break;
                default: break;
            }
        } catch (RuntimeException e) {   // the TV does not answer: nothing of ours stays
            Log.w(TAG, "maghrib quiet: ended by " + e.getClass().getSimpleName());
            end(c, false);
        }
    }

    /** the sounds of other apps that play now. Android names nobody, so ours is taken off the count; a click of a key is no sound */
    private static int others(AudioManager a) {
        int n = 0;
        for (AudioPlaybackConfiguration p : a.getActivePlaybackConfigurations()) {
            int u = p.getAudioAttributes().getUsage();
            if (u == AudioAttributes.USAGE_MEDIA || u == AudioAttributes.USAGE_GAME || u == AudioAttributes.USAGE_UNKNOWN) n++;
        }
        boolean ours = MusicService.carryOurPlaying();
        return ours ? Math.max(0, n - 1) : n == 0 && a.isMusicActive() ? 1 : n;
    }

    /** the alarm, the mark, then the mute; where one of the first two fails there is no mute */
    private static void mute(Context c, AudioManager a) {
        if (a.isVolumeFixed() || a.isStreamMute(AudioManager.STREAM_MUSIC) || MusicService.carryAdhanActive()) return;
        int level = a.getStreamVolume(AudioManager.STREAM_MUSIC);
        if (!MaghribReceiver.end(c, Math.max(1_000, MaghribRule.NO_ADHAN - (SystemClock.elapsedRealtime() - began)))) return;
        if (!sp(c).edit().putBoolean(MINE, true).putInt(LEVEL, level).commit()) return;
        mine = true;
        try {
            MuteKeep.ourMute();
            a.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0);
        } catch (RuntimeException e) { Log.i(TAG, "maghrib quiet: the TV refused the mute"); }
        if (!a.isStreamMute(AudioManager.STREAM_MUSIC)) giveBack(c);   // it did not take: no mark stays
        else MuteKeep.ours(c, "maghrib_mute");
    }

    /** our mute goes and the level is as before. False: the TV would not, and is asked again in a minute, and at every start, boot, screen off and on */
    private static boolean giveBack(Context c) {
        if (!mine && !sp(c).getBoolean(MINE, false)) return true;
        boolean gone = false;
        try {
            AudioManager a = audio(c);
            if (a.isStreamMute(AudioManager.STREAM_MUSIC)) {
                a.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0);
                gone = !a.isStreamMute(AudioManager.STREAM_MUSIC);
                int was = sp(c).getInt(LEVEL, -1);
                if (gone && was > 0 && a.getStreamVolume(AudioManager.STREAM_MUSIC) == 0) a.setStreamVolume(AudioManager.STREAM_MUSIC, was, 0);
            } else gone = true;   // somebody unmuted: it is over, and the level is theirs
        } catch (RuntimeException e) { Log.i(TAG, "maghrib quiet: the TV refused the unmute"); }
        if (!gone) { MaghribReceiver.end(c, AGAIN); return false; }
        backAt = SystemClock.elapsedRealtime();
        mine = false;
        sp(c).edit().remove(MINE).remove(LEVEL).commit();
        MuteKeep.ours(c, "maghrib_over");
        return true;
    }

    private static void end(final Context c, boolean goOn) {
        final MaghribRule.Quiet q = quiet;
        final Handler h = hand;
        quiet = null;
        hand = null;
        final int my = ++turn;
        if (giveBack(c)) MaghribReceiver.noEnd(c);
        Log.i(TAG, "maghrib quiet: over");
        if (q != null && goOn && q.own()) MusicService.resume(c);
        if (h == null) return;
        if (q != null && goOn && q.film()) going = h.postDelayed(() -> goOn(c, h, my, 5), 1000);
        else h.getLooper().quitSafely();
    }

    /** the play key goes to whoever Android thinks was last: our own player must be gone first, or it would be us (B7). Nothing is sent over a sound that plays, or where the quiet was not the last word */
    private static void goOn(Context c, Handler h, int my, int tries) {
        synchronized (MaghribQuiet.class) {
            boolean wanted = my == turn && NetGateAndroid.displayOn(c);
            if (wanted && MusicService.currentSource() != Prefs.SOURCE_NONE && tries > 0) { h.postDelayed(() -> goOn(c, h, my, tries - 1), 1000); return; }
            going = false;
            try { AudioManager a = audio(c); if (wanted && MusicService.currentSource() == Prefs.SOURCE_NONE && others(a) == 0) key(a, KeyEvent.KEYCODE_MEDIA_PLAY); } catch (RuntimeException ignored) { }
            h.getLooper().quitSafely();
        }
    }

    private static void key(AudioManager a, int code) {
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }
}
