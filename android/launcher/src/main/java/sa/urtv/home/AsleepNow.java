package sa.urtv.home;

import android.content.Context;

/** «البيت نايم» for the parts of this app outside its package: the quiet's one gate and the adhan (tilawah), and the provider the screensaver app asks (read only) */
public final class AsleepNow {
    private AsleepNow() { }

    public static final int ASIS = AsleepRule.ASIS, SOFT = AsleepRule.SOFT, CARD = AsleepRule.CARD;

    /** never throws: a quiet that cannot be read is no quiet, and never a sound that is lost for good */
    public static boolean on(Context c) { try { return Asleep.on(c); } catch (RuntimeException e) { return false; } }

    public static long untilUp(Context c) { try { return Asleep.untilUp(c); } catch (RuntimeException e) { return 0; } }

    /** what the adhan due at {@code due} does now: as it is, unless the family chose another way for these hours. {@code dawn}: it is Fajr; {@code shows}: it has a card on this TV */
    public static int adhan(Context c, long due, boolean dawn, boolean shows) {
        try { return AsleepRule.adhan(Asleep.adhanMode(c), Asleep.left(c), System.currentTimeMillis(), due, Asleep.toFajr(c), dawn, shows); } catch (RuntimeException e) { return ASIS; }
    }

    public static int softStep(int ownStep, int tv, int max) { return AsleepRule.softStep(ownStep, tv, max); }

    /** the adhan's choice is the family's: no guest sees it, and no child */
    public static boolean family(Context c) { return !Guests.on(c) && !Parental.state(c).kids; }

    /** «الأذان والبيت نايم»: the choice as the adhan's settings show it, and the next one */
    public static String adhanWord(Context c) { return AsleepWords.row(c, Asleep.adhanMode(c)); }
    public static void nextAdhan(Context c) { Asleep.asked(c, (Asleep.adhanMode(c) + 1) % AsleepRule.WORDS.length); }
}
