package sa.urtv.home.tilawah;

/**
 * What the home screen's «يُتلى الآن» card says, with no Android in it (tests/NowPlayingTextRun.java runs it): one line, the
 * surah or station (or what failed) and the minutes of a sleep timer; a screen reader hears who recites it too, and what the keys do.
 */
final class NowPlayingText {
    private NowPlayingText() {}

    /** «سورة الفاتحة», or the station's name */
    static String title(boolean radio, String surahName, String stationName) {
        return radio ? stationName : sa.urtv.home.S.t("سورة %s", surahName);
    }

    /** who recites: the reciter, or «بث مباشر» for a station */
    static String who(boolean radio, String reciter) { return radio ? sa.urtv.home.S.t("بث مباشر") : reciter; }

    /** what the second line says instead of «يُتلى الآن» while the sound is loading */
    static final String BUFFERING = sa.urtv.home.S.n("جاري التحميل…");

    /**
     * The same with a note in front when something is wrong or slow: «جاري التحميل…  ·  عبدالرحمن السديس» while it loads, or what failed
     * («ما تحمّلت السورة، تأكد من الإنترنت  ·  …»). An empty note is the plain line.
     */
    static String sub(boolean radio, String reciter, int sleepMinutes, String note) {
        String plain = sub(radio, reciter, sleepMinutes);
        return note == null || note.isEmpty() ? plain : note + sa.urtv.home.S.sep() + plain;
    }

    /** the note: what failed first, else that it is loading, else none */
    static String note(String error, boolean buffering) {
        return error != null && !error.isEmpty() ? error : buffering ? sa.urtv.home.S.tv(BUFFERING) : "";
    }

    /** The card's second line: «عبدالرحمن السديس», «بث مباشر»; with a sleep timer set: «… · نوم ٢٣ د» (minutes left, 0 = none). The words
     *  «يُتلى الآن» are the card's spoken name (NowCard's content description), not a line: the line is for who recites. */
    static String sub(boolean radio, String reciter, int sleepMinutes) {
        String s = radio ? sa.urtv.home.S.t("بث مباشر") : reciter;
        return sleepMinutes > 0 ? sa.urtv.home.S.t("%s، نوم %s د", s, digits(String.valueOf(sleepMinutes))) : s;
    }

    /** the minutes left of a sleep timer, on the card's one line after the title: «نوم ٢٣ د»; "" with none */
    static String timer(int sleepMinutes) { return sleepMinutes > 0 ? sa.urtv.home.S.t("نوم %s د", digits(String.valueOf(sleepMinutes))) : ""; }

    /** the card's one line (R-1515): what failed or that it loads for as long as that lasts, else the surah or the station */
    static String line(String title, String note) { return note == null || note.isEmpty() ? title : note; }

    /** What the keys do, a screen reader's hint on the card (no help text on the screen, R-1515): OK pauses or plays, a long OK opens the player, ◀ ▶ the previous and next surah (not for a station) */
    static String hint(boolean radio) {
        return radio ? sa.urtv.home.S.t("اختيار: إيقاف/تشغيل، مطولًا: فتح")
                : sa.urtv.home.S.t("اختيار: إيقاف/تشغيل، يمين/يسار: السورة، مطولًا: فتح");
    }

    /** 4.4 beta 4: the hint of a paused card, which can be closed (Back on it stops what it holds; it also hides by itself after NowCardRule.HIDE_PAUSED_MS) */
    static String hintPaused() {
        return sa.urtv.home.S.t("اختيار: تشغيل، رجوع: إغلاق، مطولًا: فتح");
    }

    /** 0-9 as ٠-٩ */
    static String digits(String s) {
        return sa.urtv.home.DigitsText.convert(s, false);
    }
}
