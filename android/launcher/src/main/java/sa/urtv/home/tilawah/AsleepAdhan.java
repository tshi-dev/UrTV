package sa.urtv.home.tilawah;

import android.content.Context;

/** What «البيت نايم» needs of the adhan and the player, which stay private to this package: the coming Fajr, whether there is an adhan to ask about, and our own playback let go. */
public final class AsleepAdhan {
    private AsleepAdhan() { }

    /** the coming Fajr of the city; on a thread or from what is kept (Place.get may ask the screensaver) */
    public static long nextFajr(Context c) {
        Place p = Place.get(c);
        long at = PrayerTimes.today(c, p).at[PrayerTimes.FAJR];
        return at > System.currentTimeMillis() ? at : PrayerTimes.tomorrow(c, p).at[PrayerTimes.FAJR];
    }

    /** an adhan is heard on this TV at all: else there is nothing to ask */
    public static boolean heard(Context c) { return new Prefs(c).adhanOn() && !sa.urtv.home.PartsHome.off(c, "prayer"); }

    /** a surah or a station of ours stops; an adhan that is on is never touched (what it paused stays quiet after it) */
    public static void hush(Context c) { if (MusicService.adhanLive() && MusicService.duaName() == null) MusicService.stayQuiet(); else MusicService.stopIfPlaying(c); }
}
