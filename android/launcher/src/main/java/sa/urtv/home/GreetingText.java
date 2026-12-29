package sa.urtv.home;

/**
 * The words of the home screen's greeting and its weather line. No Android in here, so
 * tests/greeting_test.py runs it on tests/greeting_cases.tsv.
 */
final class GreetingText {
    static final int MORNING = 0, DAY = 1, EVENING = 2, NIGHT = 3;

    private GreetingText() { }

    /** Fajr to Dhuhr, Dhuhr to Asr, Asr to two hours after Isha (still the evening at 19:18: «تصبح على خير» was too early, step 30), and the night from then to the next Fajr. Times in millis. */
    static final long NIGHT_AFTER_ISHA_MS = 2 * 3600_000L;

    static int part(long now, long fajr, long dhuhr, long asr, long isha) {
        if (now < fajr) return NIGHT;       // still the night before
        if (now < dhuhr) return MORNING;
        if (now < asr) return DAY;
        if (now < isha + NIGHT_AFTER_ISHA_MS) return EVENING;
        return NIGHT;
    }

    static String greeting(int part) {
        switch (part) {
            case MORNING: return S.t("صباح الخير");
            case DAY: return S.t("طاب يومك");
            case EVENING: return S.t("مساء الخير");
            default: return S.t("تصبح على خير");
        }
    }

    /** PR #45 (AlaaAlmasri): the greeting with the person's name after it, «صباح الخير، علاء»; no name (the default) is the greeting alone. The name is isolated (it may be Latin letters in an Arabic line). */
    static String withName(String greeting, String name) {
        String clean = name == null ? "" : name.trim();
        return clean.isEmpty() ? greeting : S.t("%s، %s", greeting, isolate(clean));
    }

    /** A name in a line may be in the other language's letters (a city or a person): it keeps its own direction and leaves the line's alone. R-1379: English with an Arabic city read «Clear sky in 17 ,الرياض°» */
    static String isolate(String name) {
        return name == null || name.isEmpty() ? "" : "\u2068" + name + "\u2069";
    }

    /** Open-Meteo's WMO weather code, as a short phrase that goes before «في المدينة». */
    static String sky(int code) {
        switch (code) {
            case 0: return S.t("سماء صافية");
            case 1: return S.t("سماء صافية غالبًا");
            case 2: return S.t("غائم جزئيًا");
            case 3: return S.t("سماء غائمة");
            case 45: case 48: return S.t("ضباب");
            case 51: case 53: case 55: case 56: case 57: return S.t("رذاذ");
            case 61: case 63: case 80: case 81: return S.t("أمطار");
            case 65: case 82: return S.t("أمطار غزيرة");
            case 66: case 67: return S.t("مطر متجمد");
            case 71: case 73: case 75: case 77: case 85: case 86: return S.t("ثلوج");
            case 95: return S.t("عواصف رعدية");
            case 96: case 99: return S.t("عواصف رعدية وبرد");
            default: return "";
        }
    }

    /** «tvOS»'s temperature (LAYOUT.md §11): one short word beside it, «غبار» before the sky's when there is some */
    static String brief(int code, double dust) { return dust >= DUST ? S.t("غبار") : code == 0 || code == 1 ? S.t("صافي") : code == 3 ? S.t("غائم") : sky(code); }

    /** PM10 or dust in µg/m³ from which the air is «غبار», and «غبار كثيف»: the page's thresholds (told beside its condition word) */
    static final double DUST = 150, HEAVY_DUST = 400;

    /**
     * The dust level to tell, given the visibility in metres (negative: not known). The air-quality model can put thousands of µg/m³
     * of dust over Riyadh for days under a clear sky with 20 km of visibility (issue #29): at 10 km or more no dust is told, under
     * 3 km it may be «كثيف», in between at most «غبار». Unknown visibility: the level as it is (the page does the same: dustWord).
     */
    static double seenDust(double dust, double vis) {
        if (vis < 0) return dust;
        if (vis >= 10000) return 0;
        return vis < 3000 ? dust : Math.min(dust, HEAVY_DUST - 1);
    }

    /** The sky's word, and beside it (not instead of it) «وغبار» / «وغبار كثيف» when the dust level (the larger of Open-Meteo's pm10 and dust) says so. */
    static String skyWord(int code, double dust) {
        String sky = sky(code);
        String d = dust >= HEAVY_DUST ? S.t("غبار كثيف") : dust >= DUST ? S.t("غبار") : "";
        return d.isEmpty() ? sky : sky.isEmpty() ? d : S.t("%s و%s", sky, S.en() ? d.toLowerCase(java.util.Locale.ROOT) : d);   // «Clear sky and dust»
    }

    /**
     * 4.3.3: the drawing beside the weather line, as the screensaver page's wxIcon picks it (Open-Meteo's WMO code; night: before sunrise or after sunset):
     * "sun", "moon", "part", "partnight", "cloud", "fog", "rain", "snow" or "storm" (res/drawable/wx_*.xml); null for a code we do not know.
     */
    static String icon(int code, boolean night) {
        if (code < 0) return null;
        if (code <= 1) return night ? "moon" : "sun";
        if (code == 2) return night ? "partnight" : "part";
        if (code == 3) return "cloud";
        if (code == 45 || code == 48) return "fog";
        if (code >= 95) return "storm";
        if ((code >= 71 && code <= 77) || code == 85 || code == 86) return "snow";
        return "rain";   // drizzle, rain and showers
    }

    /** «سماء صافية في الرياض، ٣١°» (no «·» beside a digit: the TV's font draws it as ٠); a code we have no word for gives just «الرياض، ٣١°»; dust (0 when unknown) is told beside the sky: «سماء صافية وغبار في الرياض، ٣٥°». */
    static String weather(int code, double dust, String city, double temp, boolean latin) {
        String sky = skyWord(code, dust);
        String place = sky.isEmpty() ? isolate(city) : S.t("%s في %s", sky, isolate(city));
        return place + S.t("، ") + digits(Math.round(temp) + "°", latin);
    }

    /** «الغروب ٥:٥٧ م» from "17:57" (on a 24-hour clock «الغروب ١٧:٥٧»). */
    static String sun(String label, String hhmm, boolean latin, boolean clock24) {
        return label + " " + ClockText.time(hhmm, clock24, latin);
    }

    /** Arabic-Indic digits (as the page's #digits=hindi), or the Latin ones left alone. */
    static String digits(String s, boolean latin) {
        return DigitsText.convert(s, latin);
    }
}
