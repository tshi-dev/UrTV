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

    private static final CopyOnWriteArrayList<AdKit.Heard> LOOKS = new CopyOnWriteArrayList<>();
    /** the player is in this app: its own state, now */
    static final AdKit.Quiet QUIET = h -> { LOOKS.add(h); h.heard(MusicService.carryOurPlaying()); return () -> LOOKS.remove(h); };

    /** the player started, stopped or loads (MusicService): whatever moves stops now, and asks again before it moves again */
    public static void playbackChanged(Context c) {
        for (AdKit.Heard h : LOOKS) h.heard(true);
        try { c.getContentResolver().notifyChange(ROW, null); } catch (RuntimeException ignored) { }
    }
}
