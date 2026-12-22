package sa.urtv.home;

import android.content.Context;

/** AdRule asked of this TV as it is now: for «تلاوة» and, through NowPlayingProvider, for the screensaver app. No state it cannot read shows an ad. */
public final class Ads {
    private Ads() { }

    public static boolean games(Context c) {
        try { return AdRule.games(Parental.state(c)); } catch (RuntimeException e) { return false; }
    }
    public static boolean zadhm(Context c) {
        try { return AdRule.zadhm(Parental.state(c), c.getResources().getBoolean(R.bool.show_listening)); } catch (RuntimeException e) { return false; }
    }
}
