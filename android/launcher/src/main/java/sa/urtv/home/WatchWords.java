package sa.urtv.home;

/** What «وقت المشاهدة» says about time, in one place: «ساعة و١٠ دقايق», «باقي ٥ دقايق». The digits are the person's own (Digits). */
final class WatchWords {
    private WatchWords() { }

    static final String NAME = S.n("وقت المشاهدة");

    static String minutes(int n) {
        if (n == 1) return S.t("دقيقة وحدة");
        if (n == 2) return S.t("دقيقتين");
        return n >= 3 && n <= 10 ? S.t("%s دقايق", n(n)) : S.t("%s دقيقة", n(n));
    }

    static String hours(int n) {
        if (n == 1) return S.t("ساعة وحدة");
        if (n == 2) return S.t("ساعتين");
        return n >= 3 && n <= 10 ? S.t("%s ساعات", n(n)) : S.t("%s ساعة", n(n));
    }

    /** «ساعة», as one says it before «و١٠ دقايق» and on its own button; English says the number */
    static String hour() { return S.en() ? S.t("ساعة وحدة") : S.n("ساعة"); }

    /** a length in minutes */
    static String span(int m) {
        int h = m / 60, r = m % 60;
        if (h == 0) return minutes(r);
        if (r == 0) return hours(h);
        return S.t("%1$s و%2$s", h == 1 ? hour() : hours(h), minutes(r));
    }

    static String left(int m) { return S.t("باقي %s", span(m)); }

    /** «باقي لكم ٥ دقايق»: the children's bar */
    static String leftForKids(int m) { return S.t("باقي لكم %s", span(m)); }

    /** at the end the TV turns off, only where it can: else the plain hour */
    static String endsAt(String clock, boolean turnsOff) { return turnsOff ? S.t("ينطفي التلفزيون الساعة %s", clock) : S.t("إلى الساعة %s", clock); }

    static String clock(long wall) {
        java.util.Calendar at = java.util.Calendar.getInstance(WatchTime.zone(), java.util.Locale.ROOT);
        at.setTimeInMillis(wall);
        return clock(at.get(java.util.Calendar.HOUR_OF_DAY) * 60 + at.get(java.util.Calendar.MINUTE));
    }

    /** a minute of the day as the home's clock writes it */
    static String clock(int at) { return ClockText.time(at / 60, at % 60, Digits.clock24(), Digits.latin()); }

    private static String n(int n) { return Digits.of(String.valueOf(n)); }
}
