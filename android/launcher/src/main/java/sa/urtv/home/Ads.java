package sa.urtv.home;

import android.content.Context;
import android.net.Uri;

import java.util.concurrent.CopyOnWriteArrayList;

import sa.urtv.home.tilawah.MusicService;

/**
 * AdRule asked of this TV as it is now: for «تلاوة» and, through NowPlayingProvider, for the screensaver app. No state it cannot read shows an ad. It also tells
 * the moving ads, here and there, the moment the playback changes.
 */
public final class Ads {
    private Ads() { }

    private static final Uri ROW = Uri.parse("content://sa.urtv.home.nowplaying/ads");

    public static boolean games(Context c) {
        try { return AdRule.games(Parental.state(c)); } catch (RuntimeException e) { return false; }
    }
    public static boolean zadhm(Context c) {
        try { return AdRule.zadhm(Parental.state(c), c.getResources().getBoolean(R.bool.show_listening)); } catch (RuntimeException e) { return false; }
    }
    /** Zadhm's line in the settings */
    public static boolean line(Context c) {
        try { return AdRule.line(Parental.state(c), c.getResources().getBoolean(R.bool.show_listening), CleanMode.on(c)); } catch (RuntimeException e) { return false; }
    }

    /** two sums that only grow, on this TV: the banner shown, the page opened. The screensaver app reads them for the day's sums (docs/COUNTS.md) */
    static final String SHOWN = "shown", OPEN = "open";
    private static android.content.SharedPreferences sums(Context c) { return c.getApplicationContext().getSharedPreferences("ad_sums", Context.MODE_PRIVATE); }
    private static final Object SUMS = new Object();
    /** on a thread: the switch is in the screensaver app. Off (or no answer): nothing is added, and what was here goes */
    static void count(Context c, String what) {
        final Context app = c.getApplicationContext();
        Thread t = new Thread(() -> {
            synchronized (SUMS) {
                if (link(app, "").isEmpty()) sums(app).edit().clear().apply();
                else sums(app).edit().putInt(what, sum(app, what) + 1).apply();
            }
        }, "ad-sums");
        t.setDaemon(true); t.start();
    }
    public static void forget(Context c) { synchronized (SUMS) { sums(c).edit().clear().apply(); } }
    private static int sum(Context c, String what) { return sums(c).getInt(what, 0); }
    public static int shown(Context c) { return sum(c, SHOWN); }
    public static int opened(Context c) { return sum(c, OPEN); }

    /** where Zadhm's QR code leads: our counting address when «إحصائية الاستخدام» is on, else the website itself; asked on a thread */
    static String link(Context c, String site) {
        if (!saverIsOurs(c)) return site;
        try {
            android.os.Bundle b = c.getContentResolver().call(Uri.parse("content://sa.urtv.screensaver.config"), "counts_on", null, null);
            String s = b == null ? null : b.getString("link");
            return s == null || s.isEmpty() ? site : s;
        } catch (RuntimeException e) { return site; }   // no screensaver app, or an older one
    }

    /** another app may take the name of a provider that is not on this TV: only our own screensaver, with our key, says where a code leads */
    private static boolean saverIsOurs(Context c) {
        try {
            android.content.pm.PackageManager pm = c.getPackageManager();
            android.content.pm.ProviderInfo p = pm.resolveContentProvider("sa.urtv.screensaver.config", 0);
            return p != null && "sa.urtv.screensaver".equals(p.packageName) && pm.checkSignatures(c.getPackageName(), p.packageName) == android.content.pm.PackageManager.SIGNATURE_MATCH;
        } catch (RuntimeException gone) { return false; }
    }

    private static final CopyOnWriteArrayList<AdKit.Heard> LOOKS = new CopyOnWriteArrayList<>();
    /** the player is in this app: its own state, now */
    static final AdKit.Quiet QUIET = h -> { LOOKS.add(h); h.heard(MusicService.carryOurPlaying()); return () -> LOOKS.remove(h); };

    /** the player started, stopped or loads (MusicService): whatever moves stops now, and asks again before it moves again */
    public static void playbackChanged(Context c) {
        for (AdKit.Heard h : LOOKS) h.heard(true);
        try { c.getContentResolver().notifyChange(ROW, null); } catch (RuntimeException ignored) { }
    }
}
