package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

/**
 * The page of what is new in 4.4, with pictures (27 Dec 2026): its seven tiles, which of them this TV shows, and when the home opens it by itself. No Android in here
 * (tests/WhatsNewRun.java). A later version has its own tiles; one with none keeps the page of lines (WhatsNewActivity) and the bar's question, as they were.
 */
final class WhatsNewTiles {
    private WhatsNewTiles() { }

    /** the version these tiles are about (the page's own, assets/whatsnew/4.4.json) */
    static final String VERSION = "4.4";
    static final String LOOKS = "looks", GAMES = "games", SPORT = "sport", STOCKS = "stocks", CENTER = "center", SIMPLE = "simple", ALL = "all";

    /** the home's top-bar preferences: the version whose page the home opened by itself, or that the person saw; and when it opened it. On disk before the page is there */
    static final String OPENED = "whatsnew_page", OPENED_AT = "whatsnew_page_at";

    /** key (its pictures are assets/whatsnew/KEY-ar.webp and KEY-en.webp), name, big line, words; the numbers in them are held to the code by tests/whatsnew_test.py */
    static final String[][] TILES = {
        {LOOKS, S.n("شكل شاشتك"), S.n("سبعة أشكال جاهزة"), S.n("اختر واحد وتشوف شاشتك فيه قبل ما تثبّته. بطاقاتك وتطبيقاتك تبقى مثل ما هي.")},
        {GAMES, S.n("الألعاب"), S.n("١٣ لعبة جديدة للعائلة"), S.n("العبوها بالريموت، أو كل واحد من جواله.")},
        {SPORT, S.n("الملعب"), S.n("مباراة فريقك قدامك"), S.n("النتيجة مباشرة، والترتيب جنبها.")},
        {STOCKS, S.n("الأسهم"), S.n("صفحة كاملة لأسهمك"), S.n("الشركات والعملات ومحفظتك، والرسم يتغير على اليوم والشهر والسنة.")},
        {CENTER, S.n("مركز التحكم"), S.n("كل شي قريب منك"), S.n("الألعاب والمباريات والصوت والشبكة في صفحة وحدة، ورتّبها على كيفك.")},
        {SIMPLE, S.n("الوضع البسيط"), S.n("ساعة وتطبيقاتك وبس"), S.n("ضغطة وحدة وتصير شاشتك هادية، وضغطة ترجّعها.")},
        {ALL, S.n("كل التغييرات"), S.n("كل التغييرات"), S.n("كل اللي تغيّر في هذا التحديث، مكتوب باختصار.")},
    };

    /** what this TV says about one part: {@code off} a part switched off or a button hidden in the settings, {@code locked} a way in the parents locked (ParentalPolicy's paths) */
    static List<String[]> shown(boolean kids, boolean pinSet, boolean saver, Predicate<String> off, IntPredicate locked) {
        List<String[]> out = new ArrayList<>();
        for (String[] t : TILES) if (ALL.equals(t[0]) || !kids && !away(t[0], pinSet, saver, off, locked)) out.add(t);
        return out;
    }

    private static boolean away(String key, boolean pinSet, boolean saver, Predicate<String> off, IntPredicate locked) {
        switch (key) {
            case LOOKS: return !saver || locked.test(ParentalPolicy.OUR_SETTINGS);
            case GAMES: return !saver || off.test("games") || locked.test(ParentalPolicy.HOME_GAMES);
            case SPORT: return !saver || off.test("matches") || off.test("cards") || locked.test(ParentalPolicy.OUR_SETTINGS);
            case STOCKS: return off.test("markets") || locked.test(ParentalPolicy.WIDGET_MATCHES);
            case CENTER: return off.test("center") || locked.test(ParentalPolicy.PILL_CENTER);
            case SIMPLE: return pinSet;   // its switch asks for the family's number (CleanActivity)
            default: return false;
        }
    }

    /** may the home open the page of {@code version} by itself: once for a version, whatever was pressed on it */
    static boolean opens(String opened, String version) { return VERSION.equals(version) && !version.equals(opened); }

    /** the page was opened a moment ago by a home that the TV ended behind it: this visit is still the way back from it */
    static boolean justNow(long at, long now) { return at > 0 && Math.abs(now - at) < 15 * 60_000L; }
}
