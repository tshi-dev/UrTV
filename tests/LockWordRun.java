package sa.urtv.home;

/** For tests/addon_net_test.py: LockWord (R-731: what the add-on may keep of the family PIN for the time the home does not answer). One "PASS|FAIL name" line per check. */
public final class LockWordRun {
    private static void ok(String name, boolean got) { System.out.println((got ? "PASS " : "FAIL ") + name); }

    public static void main(String[] args) {
        LockWord l = new LockWord();
        ok("no PIN, answered at once: kept", l.answer(l.ask(), false, 40) == LockWord.OPEN);
        ok("no PIN, but the answer took long: the PIN may have been given meanwhile, nothing is kept", l.answer(l.ask(), false, LockWord.SOON_MS + 1) == LockWord.NOTHING);
        ok("a PIN always counts, however late it comes", l.answer(l.ask(), true, 60_000) == LockWord.LOCKED && l.answer(l.ask(), true, 1) == LockWord.LOCKED);
        ok("no answer: nothing is learned", l.answer(l.ask(), null, 1) == LockWord.NOTHING);
        int n = l.ask();
        l.changed();
        ok("the home changed something while the answer was on its way: it does not count", l.answer(n, false, 1) == LockWord.NOTHING);
        int old = l.ask(), now = l.ask();
        ok("only the newest question's answer counts", l.answer(old, false, 1) == LockWord.NOTHING && l.answer(now, false, 1) == LockWord.OPEN);

        // the question itself, as our home answers it (ParentalPolicy): the TV's settings with the family lock's own page
        String[] asked = ParentalPolicy.targets(ParentalPolicy.REMOTE_SETTINGS, "@parental");
        ParentalPolicy.Session none = new ParentalPolicy.Session(), given = new ParentalPolicy.Session();
        given.unlock(ParentalPolicy.targets(ParentalPolicy.REMOTE_SETTINGS, "com.tv.settings"));
        ParentalPolicy.State pin = ParentalPolicy.stateFrom(true, false, "", ""), off = ParentalPolicy.stateFrom(false, true, "com.app,@tvsettings", "com.other");
        ok("the home says yes whenever a PIN is set, with nothing locked too, and after the PIN was given for the settings", ParentalPolicy.needsPin(pin, none, asked) && ParentalPolicy.needsPin(pin, given, asked));
        ok("without a PIN it says no, and then no app asks and none is hidden, whatever the old lists say", !ParentalPolicy.needsPin(off, none, asked) && !ParentalPolicy.needsPin(off, none, ParentalPolicy.targets(ParentalPolicy.REMOTE_APP, "com.app"))
            && ParentalPolicy.visible(off, "com.app"));
    }
}
