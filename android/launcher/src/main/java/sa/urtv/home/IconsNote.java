package sa.urtv.home;

/**
 * rc8 report 847 («بعد التحديث الاخير بعض التطبيقات لا تظهر»): «أيقونات» (the «كنبة» look, and the start «كنبة» of «ابدأ بـ», which 4.4 offers once after
 * the update) shows only the favourites on the home; every other app is in «كل التطبيقات» at the row's end (MainActivity.homeGrid). Nothing is lost, but
 * nothing said so: the person saw apps gone. The home now says it once, the first time it leaves apps out that way, while it is in front.
 * No Android in here: tests/icons_note_test.py runs it.
 */
final class IconsNote {
    private IconsNote() { }

    static final String KEY = "icons_note_told";

    /** say it now: not said before, the home in front, its grid not shown («أيقونات»), and some app is out of the row */
    static boolean due(boolean told, boolean inFront, boolean gridOnHome, int leftOut) {
        return !told && inFront && !gridOnHome && leftOut > 0;
    }
}
