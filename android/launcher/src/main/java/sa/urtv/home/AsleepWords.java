package sa.urtv.home;

/** what «البيت نايم» says, in one place. The digits are the person's own */
final class AsleepWords {
    private AsleepWords() { }

    static final String NAME = S.n("البيت نايم");

    /** a TV whose volume no app can move is not promised a quiet adhan, only a short one */
    static boolean fixed(android.content.Context c) {
        android.media.AudioManager am = (android.media.AudioManager) c.getSystemService(android.content.Context.AUDIO_SERVICE);
        try { return am != null && am.isVolumeFixed(); } catch (RuntimeException e) { return false; }
    }

    static String adhan(android.content.Context c, int mode) { return mode == AsleepRule.SOFT ? fixed(c) ? S.t("قصير") : S.t("هادي وقصير") : mode == AsleepRule.CARD ? S.t("بطاقة بدون صوت") : S.t("مثل ما هو"); }

    /** …and in the adhan's settings, with what it does */
    static String row(android.content.Context c, int mode) {
        return mode == AsleepRule.SOFT ? fixed(c) ? S.t("قصير، أول التكبير بس") : S.t("هادي وقصير، أول التكبير بصوت واطي") : mode == AsleepRule.CARD ? S.t("بطاقة بدون صوت، تكتب وقت الصلاة") : S.t("مثل ما هو كل يوم");
    }

    /** the page's line while it is on */
    static String until(String clock, boolean fajr) { return fajr ? S.t("ما يطلع منا أي صوت إلى الفجر") : S.t("ما يطلع منا أي صوت إلى الساعة %s", clock); }

    /** the control centre's line */
    static String brief(String clock) { return S.t("إلى الساعة %s", clock); }
}
