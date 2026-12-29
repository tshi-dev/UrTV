package sa.urtv.home.tilawah;

import android.content.Context;
import android.content.Intent;

/**
 * What the home screen's «يُتلى الآن» card needs from «تلاوة», in one place the home package can reach: whether a surah or a station
 * is on (read() is false for nothing and for the adhan), the card's words, and the actions OK, ◀ ▶ and a long OK do. MusicService sends
 * CHANGED (to this app only) whenever what the card shows may have changed; the card listens, nothing polls.
 */
public final class NowPlaying {
    /** sent by MusicService, to this app, when the source, the play/pause state, the surah or station, an error or the sleep timer changes */
    public static final String CHANGED = "sa.urtv.home.tilawah.NOW_PLAYING_CHANGED";

    public static final class State {
        /** a surah or a station is on (playing or paused); false for nothing, and for the adhan */
        public final boolean show;
        public final boolean playing, radio;
        public final String title, sub, hint;
        /** who recites it («ماهر المعيقلي»), or «بث مباشر» for a station: the screensaver's card says it after the title */
        public final String who;
        /** what failed, or that it loads; "" with neither. And the minutes of the sleep timer («نوم ٢٣ د»), "" with none */
        public final String note, timer;

        /** the home card's one line: the note for as long as there is one, else the title */
        public String line() { return NowPlayingText.line(title, note); }

        State(boolean show, boolean playing, boolean radio, String title, String sub, String hint, String who, String note, String timer) {
            this.note = note;
            this.timer = timer;
            this.show = show;
            this.playing = playing;
            this.radio = radio;
            this.title = title;
            this.sub = sub;
            this.hint = hint;
            this.who = who;
        }
    }

    private NowPlaying() {}

    /** «الوضع البسيط»'s prayer card (4.3's «UrTV النظيف»): today's five as {name, time} x 5 then the index (0 to 4) of the next one, or null when it cannot be told. Off the UI thread (it asks the screensaver for the place). */
    public static String[] todayCard(Context c) {
        try {
            PrayerTimes t = PrayerTimes.today(c);
            PrayerTimes.Next n = PrayerTimes.next(c);
            String[] out = new String[11];
            int next = 0;
            for (int k = 0; k < PrayerTimes.PRAYERS.length; k++) {
                int p = PrayerTimes.PRAYERS[k];
                out[2 * k] = sa.urtv.home.S.tv(PrayerTimes.NAMES[p]);
                out[2 * k + 1] = PrayerTimes.clockText(t.clock[p]);
                if (n != null && n.index == p) next = k;
            }
            out[10] = String.valueOf(next);
            return out;
        } catch (RuntimeException e) { return null; }
    }

    /** the adhan's own switch, for «الوضع البسيط»'s page (it says that the adhan stays) */
    public static boolean adhanOn(Context c) { return new Prefs(c).adhanOn(); }

    /** «الصلاة القادمة: العصر ٣:٤١ م، بعد ساعة»: 4.3's line under the date, for a TV that keeps 4.3's «UrTV النظيف»; "" when it cannot be told. Off the UI thread, as nextPrayer. */
    public static String nextPrayerLine(Context c) {
        try {
            PrayerTimes.Next n = PrayerTimes.next(c);
            if (n == null) return "";
            return sa.urtv.home.S.t("الصلاة القادمة: %s %s، %s", sa.urtv.home.S.tv(n.shown()), PrayerTimes.clockText(n.clock), PrayerTimes.remaining(n.at - System.currentTimeMillis()));
        } catch (RuntimeException e) { return ""; }
    }

    /** «الفجر ٥:١١» for «الوضع البسيط»'s line over the clock; null when it cannot be told. Reads the place (a cross-process query): off the UI thread. */
    public static String nextPrayer(Context c) {
        try {
            PrayerTimes.Next n = PrayerTimes.next(c);
            return n == null ? null : sa.urtv.home.S.tv(n.shown()) + " " + PrayerTimes.faceText(n.clock);
        } catch (RuntimeException e) { return null; }
    }

    /** the same from the place this app kept, no other app is asked: the page after a failed home; null when no place was ever read. Off the UI thread. */
    public static String keptPrayer(Context c) {
        try {
            Place p = Place.kept(c);
            PrayerTimes.Next n = p == null ? null : PrayerTimes.next(c, p);
            return n == null ? null : sa.urtv.home.S.tv(n.shown()) + " " + PrayerTimes.faceText(n.clock);
        } catch (RuntimeException e) { return null; }
    }

    private static String ownLine() { return sa.urtv.home.S.t("من صوتياتي"); }

    public static State read(Context c) {
        int source = MusicService.currentSource();
        boolean radio = source == Prefs.SOURCE_RADIO;
        if (source != Prefs.SOURCE_SURAH && !radio) return new State(false, false, false, "", "", "", "", "", "");
        Catalog cat = Catalog.get(c);
        int reciter = MusicService.reciterIndex(), station = MusicService.currentStation();
        String stationName = station >= 0 && station < cat.stations.size() ? cat.stations.get(station).name : "";
        String reciterName = reciter >= 0 && reciter < cat.reciters.size() ? cat.reciters.get(reciter).name : "";
        String own = MusicService.ownTitle(c);   // a recording of the person's own: its name, and nobody else's beside it
        long until = MusicService.sleepAt();
        int minutes = until > 0 ? (int) Math.max(1, (until - System.currentTimeMillis() + 59_999) / 60_000) : 0;
        String note = NowPlayingText.note(MusicService.currentError(), MusicService.isBuffering()), timer = NowPlayingText.timer(minutes);
        if (!radio && !own.isEmpty()) return new State(true, MusicService.isPlaying(), false, own, NowPlayingText.sub(false, ownLine(), minutes, note), MusicService.isPlaying() ? NowPlayingText.hint(false) : NowPlayingText.hintPaused(), "", note, timer);
        return new State(true, MusicService.isPlaying(), radio,
                NowPlayingText.title(radio, cat.surahName(MusicService.currentSurah()), stationName),
                NowPlayingText.sub(radio, reciterName, minutes, note),
                MusicService.isPlaying() || MusicService.isBuffering() ? NowPlayingText.hint(radio) : NowPlayingText.hintPaused(),   // 4.4 beta 4: paused, Back closes it
                NowPlayingText.who(radio, reciterName), note, timer);
    }

    /** the prayers neither shown nor heard on this TV, as PrayerScreen's mask */
    public static int unsaid(android.content.Context c) { return new Prefs(c).unsaidMask(); }
    /** an adhan for a prayer is playing (not a preview, not a surah): the home's bar says so and how to stop it */
    public static boolean adhanLive() { return MusicService.adhanLive(); }

    /** something of ours is heard: the recitation, a station, a dua or an adhan */
    public static boolean playing() { return MusicService.isPlaying(); }

    /** 4.4: the dua or reminder playing now (the home's card names it), null when none */
    public static String duaName() { return MusicService.duaName(); }

    /** PrayerTimes' number of the prayer that adhan is for, -1 when none is named */
    public static int adhanPrayer() { return MusicService.adhanPrayer(); }

    /** «إيقاف الأذان بأي زر» */
    public static boolean adhanStopKey(Context c) { return new Prefs(c).adhanStopKey(); }

    /** Ends the adhan that is playing, and only that adhan: the next prayer's alarm is untouched. */
    public static void stopAdhan(Context c) { MusicService.stopAdhan(c); }

    public static void toggle(Context c) { MusicService.toggle(c); }

    /** 4.4 beta 4: Back on the «يُتلى الآن» card: what it holds stops (a paused surah or station too), and the card goes with it */
    public static void close(Context c) { MusicService.stopAction(c); }

    public static void next(Context c) { MusicService.nextAction(c); }

    public static void prev(Context c) { MusicService.prevAction(c); }

    /** the full player: the long OK on the card */
    public static Intent player(Context c) { return new Intent(c, PlayerActivity.class); }
}
