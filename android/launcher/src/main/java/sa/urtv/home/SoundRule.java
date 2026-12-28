package sa.urtv.home;

import java.util.Locale;

/**
 * #81: when «الصوت» in the control centre is read as «this TV's sound screen crashes» (TCL Smart TV G07, Android 11: its SoundActivity is missing in that build), and for how
 * long that is believed. A quick return is all the home can see, and a person who opened the page by mistake comes back as quickly, so:
 *  - on the TV known to crash one return within FAIL_MS is enough, or the second within SLOW_FAIL_MS (the «keeps stopping» window up for a moment), as since 4.3.3;
 *  - on any other TV it takes two returns within FAIL_MS, one right after the other (AGAIN_MS): a crash does that to whoever tries again, a glance at the page does not;
 *  - the mark carries the build of the app and of the TV it was made on, and is forgotten with either: an update may have fixed the page, or the guess was wrong.
 * No Android in here (tests/sound_rule_test.py).
 */
final class SoundRule {
    private SoundRule() { }

    static final long FAIL_MS = 3500, SLOW_FAIL_MS = 10_000, AGAIN_MS = 120_000;

    /** the TV whose sound screen is known to crash: a TCL on Android 11 */
    static boolean crashes(String maker, int sdk) { return maker != null && maker.trim().equalsIgnoreCase("TCL") && sdk == 30; }

    /**
     * TCL's own sound settings: a panel at the side over what is playing, where the public action opens Google's full page «Display & Sound».
     * Seen on a TCL Smart TV Pro (G08, Android 14), open to any app; used from that Android on, and only where the TV has it.
     */
    static final String TCL_PANEL = "com.android.tv.action.VIEW_SOUND_SETTINGS";
    static boolean tclPanel(String maker, int sdk) { return maker != null && maker.trim().equalsIgnoreCase("TCL") && sdk >= 34; }

    /** the quick returns in a row, this one counted: {@code away} how long the page was open, {@code before} the ones just before it, {@code since} how long ago the last of them was */
    static int quick(boolean crashes, long away, int before, long since) {
        if (away < 0 || away >= (crashes ? SLOW_FAIL_MS : FAIL_MS)) return 0;   // (< 0: the clock moved back)
        return crashes || since >= 0 && since < AGAIN_MS ? before + 1 : 1;
    }

    /** the sound screen is taken as crashed; {@code quick}: the answer above */
    static boolean broken(boolean crashes, long away, int quick) { return quick >= 2 || crashes && quick == 1 && away < FAIL_MS; }

    /** the app's build and the TV's, as kept with the mark (the TV's name is never written) */
    static String stamp(int app, String tv) { return app + "." + String.format(Locale.ROOT, "%08x", String.valueOf(tv).hashCode()); }

    /** whether the mark is still believed: made on this build of the app and of the TV. One with no stamp (before 4.4) is tried again once */
    static boolean stands(boolean bad, String by, String now) { return bad && now.equals(by); }
}
