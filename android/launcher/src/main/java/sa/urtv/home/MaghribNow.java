package sa.urtv.home;

import android.content.Context;

/** What «قبل المغرب» (tilawah.MaghribSettings, MaghribQuiet) asks of the home: whether a city was chosen, whether the TV's clock is known to be wrong, whether a page of ours is in front. */
public final class MaghribNow {
    private MaghribNow() { }

    /** a question to the screensaver: off the UI thread, or in a receiver */
    public static boolean city(Context c) { return ConfigSnapshot.read(c).cityChosen; }

    public static boolean clockOff(Context c) { return System.currentTimeMillis() < IftarPlan.CLOCK_FLOOR || IftarPlan.clockOff(ConfigSnapshot.read(c).fragment); }

    public static boolean front() { return Front.is(); }
}
