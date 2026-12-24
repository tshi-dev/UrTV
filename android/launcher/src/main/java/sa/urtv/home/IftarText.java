package sa.urtv.home;

/** 4.5 «رمضان في البيت»: the words of the iftar's screen, the home's and its picture in the settings. The screensaver's page says the same (template.html iftarWords). No Android in here. */
final class IftarText {
    private IftarText() { }

    static String label(int phase) { return phase == IftarPlan.AFTER ? S.t("تقبّل الله") : phase == IftarPlan.SUHOOR ? S.t("باقي على الإمساك") : S.t("باقي على الإفطار"); }

    /** under the digits: the adhan they count to, with its time */
    static String line(int phase, String fajr, String maghrib, boolean clock24, boolean latin) {
        return phase == IftarPlan.SUHOOR ? S.t("أذان الفجر %s", ClockText.time(fajr, clock24, latin)) : S.t("أذان المغرب %s", ClockText.time(maghrib, clock24, latin));
    }

    /**
     * The three boxes: {title, words}. Times are "HH:mm" in the city. {@code taraweeh}: what the person typed, else it is said as it is known, after Isha with Isha's time.
     * The last evening of the calendar's month says «العشاء» and «الفجر» (IftarPlan.lastEvening): whether there is another night of Ramadan is not ours to say.
     * {@code khatma}: the next part nobody has read yet of the khatma this home has now, 0 with none: then it is the day's part, the same for every home.
     */
    static String[][] boxes(int phase, String fajr, String maghrib, String isha, String taraweeh, int day, boolean last, int khatma, boolean clock24, boolean latin) {
        String[] wird = {khatma > 0 ? S.t("ختمة البيت") : S.t("ورد اليوم"), S.t("الجزء %s", DigitsText.convert(String.valueOf(khatma > 0 ? khatma : IftarPlan.juz(day)), latin))};
        if (phase == IftarPlan.SUHOOR) return new String[][] {{S.t("الإفطار"), ClockText.time(maghrib, clock24, latin)}, {S.t("مدة الصيام"), S.t("%s ساعة", DigitsText.convert(length(fajr, maghrib), latin))}, wird};
        if (last) return new String[][] {{S.t("العشاء"), ClockText.time(isha, clock24, latin)}, {S.t("الفجر"), ClockText.time(fajr, clock24, latin)}, wird};
        return new String[][] {{S.t("التراويح"), taraweeh.isEmpty() ? S.t("بعد العشاء %s", ClockText.time(isha, clock24, latin)) : ClockText.time(taraweeh, clock24, latin)},
                {S.t("الإمساك"), ClockText.time(fajr, clock24, latin)}, wird};
    }

    /** «12:40», from Fajr to Maghrib */
    static String length(String fajr, String maghrib) {
        int m = minutes(maghrib) - minutes(fajr);
        return m / 60 + ":" + (m % 60 < 10 ? "0" : "") + m % 60;
    }

    private static int minutes(String hhmm) { return Integer.parseInt(hhmm.substring(0, 2)) * 60 + Integer.parseInt(hhmm.substring(3, 5)); }

    /** «١٢ رمضان ١٤٤٨» */
    static String date(int day, int year, boolean latin) { return DigitsText.convert(day + " " + S.t("رمضان") + " " + year, latin); }
}
