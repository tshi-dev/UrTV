package sa.urtv.home.setup;

/** For tests/home_trust_test.py (4.4, the remote's safety): HomeTrust, PassRule and ShortStarts on a plain JVM; one "PASS|FAIL name" line per check. */
public final class HomeTrustRun {
    private static void ok(String name, boolean got) { System.out.println((got ? "PASS " : "FAIL ") + name); }

    private static HomeTrust of(HomeTrust.State s) { return HomeTrust.of(s); }

    static void report() {
        HomeTrust f = HomeTrust.of(HomeTrust.State.FAILED).with("step", "KEYS_AFTER").with("why", "person").with("watch", 1).with("fw", "maker/model:14/X.1");
        ok("R-595: the report's line: fixed words and numbers, nothing of the firmware or a free text", HomeTrust.reportLine(f, "7 2\n", "person\n").equals("- Home trial: FAILED, last step KEYS_AFTER, ended by person, add-on for Home yes, short starts 2, give-back owed")
            && HomeTrust.reportLine(HomeTrust.of(HomeTrust.State.NONE).with("why", "a b/c"), null, "").equals("- Home trial: NONE, last step none, ended by none, add-on for Home no, short starts 0, give-back nothing owed"));
    }

    public static void main(String[] args) {
        report();
        HomeTrust trial = of(HomeTrust.State.TRIAL).with("boot", 7).with("until", 100_000).with("watch", 1);
        // the file
        HomeTrust back = HomeTrust.parse(trial.text());
        ok("a record reads back whole", back.state == HomeTrust.State.TRIAL && back.number("boot") == 7 && back.get("watch").equals("1"));
        String t = trial.text();
        boolean cut = true;
        for (int i = 0; i < t.length(); i++) cut &= HomeTrust.parse(t.substring(0, i)).state == HomeTrust.State.SAFE;
        ok("a record cut anywhere is SAFE, never a yes", cut);
        ok("no file, an empty one, a word we do not know: SAFE", HomeTrust.parse(null).state == HomeTrust.State.SAFE && HomeTrust.parse("").state == HomeTrust.State.SAFE && HomeTrust.parse("state=YES\nend=1\n").state == HomeTrust.State.SAFE);
        ok("a value cannot add a line", HomeTrust.parse(of(HomeTrust.State.FAILED).with("why", "x\nstate=PASSED\nend=1").text()).state == HomeTrust.State.FAILED);
        // who may what
        String take = "", answer = "", watch = "", filter = "";
        for (HomeTrust.State s : HomeTrust.State.values()) { HomeTrust h = of(s); take += h.mayTake() ? s + " " : ""; answer += h.mayAnswer() ? s + " " : ""; watch += h.mayWatch() ? s + " " : ""; filter += h.mayFilter() ? s + " " : ""; }
        ok("only EXISTING and PASSED take Home, watch and filter; a trial answers it", take.equals("EXISTING PASSED ") && watch.equals(take) && filter.equals(take) && answer.equals("EXISTING TRIAL PASSED "));
        ok("a trial that needs the add-on's watch has it", trial.mayWatch() && trial.mayFilter() && !trial.mayTake());
        ok("an app-only TV of before 4.4 keeps its taught buttons, not the watch", of(HomeTrust.State.NONE).with("old", 1).mayFilter() && !of(HomeTrust.State.NONE).with("old", 1).mayWatch() && !of(HomeTrust.State.FAILED).with("old", 1).mayFilter());
        // a trial nobody finished
        ok("a trial in its time lives", trial.at(7, 50_000).state == HomeTrust.State.TRIAL);
        ok("past its time it is a failed one for every reader", trial.at(7, 100_001).state == HomeTrust.State.FAILED && trial.at(7, 100_001).get("why").equals("time"));
        ok("after another start of the TV too, whatever the clock", trial.at(8, 10).state == HomeTrust.State.FAILED && trial.at(8, 10).get("why").equals("restart"));
        ok("a time too far ahead is not ours", of(HomeTrust.State.TRIAL).with("boot", 7).with("until", HomeTrust.MAX_LIFE_MS + 10).at(7, 1).state == HomeTrust.State.FAILED && of(HomeTrust.State.TRIAL).at(7, 1).state == HomeTrust.State.FAILED);
        ok("the other states do not end by time", of(HomeTrust.State.PASSED).at(9, 1L << 40).state == HomeTrust.State.PASSED);
        // the first look
        ok("4.3.8 / rc9 with ours as Home: EXISTING", HomeTrust.first(true, true, "done", true).state == HomeTrust.State.EXISTING);
        ok("a TV set up from the PC (no journal on it) with ours as Home: EXISTING", HomeTrust.first(true, true, "", false).state == HomeTrust.State.EXISTING);
        ok("the switch was done and the TV took the role back by itself: EXISTING", HomeTrust.first(true, false, "done", true).state == HomeTrust.State.EXISTING);
        ok("an update where ours was never Home: NONE, as an old one", HomeTrust.first(true, false, "", false).state == HomeTrust.State.NONE && HomeTrust.first(true, false, "restored", false).get("old").equals("1"));
        ok("a new install that holds Home (chosen by hand, or half a PC setup): NONE", HomeTrust.first(false, true, "", false).state == HomeTrust.State.NONE);
        ok("an old switch cut in the middle: the rescue's, also when ours holds Home", HomeTrust.first(true, true, "switching", true).state == HomeTrust.State.FAILED);
        ok("no file on a TV that had one: SAFE, never EXISTING again", HomeTrust.read(null, true, of(HomeTrust.State.EXISTING)).state == HomeTrust.State.SAFE && HomeTrust.read(null, false, of(HomeTrust.State.EXISTING)).state == HomeTrust.State.EXISTING);
        // who may write what
        boolean rules = true;
        for (HomeTrust.State now : HomeTrust.State.values()) {
            rules &= HomeTrust.refused(of(now), HomeTrust.State.FAILED, false, false) != null && HomeTrust.refused(of(now), HomeTrust.State.FAILED, true, false) == null;
            rules &= (HomeTrust.refused(of(now), HomeTrust.State.PASSED, false, false) == null) == (now == HomeTrust.State.TRIAL);
            rules &= HomeTrust.refused(of(now), HomeTrust.State.TRIAL, false, false) == null && HomeTrust.refused(of(now), HomeTrust.State.EXISTING, false, false) != null;
            rules &= HomeTrust.refused(of(now), HomeTrust.State.SAFE, true, true) != null;
        }
        ok("only the rescue writes FAILED, only a trial becomes PASSED, EXISTING is only a first word", rules);
        ok("a failed trial stays failed until a new one", HomeTrust.refused(of(HomeTrust.State.FAILED), HomeTrust.State.NONE, false, false) != null && HomeTrust.refused(of(HomeTrust.State.PASSED), HomeTrust.State.NONE, false, false) == null);
        ok("a trial past its time cannot pass any more", HomeTrust.refused(trial.at(7, 200_000), HomeTrust.State.PASSED, false, false) != null);
        // the press of Home
        boolean show = true, pass = true;
        for (HomeTrust.State s : HomeTrust.State.values()) {
            show &= PassRule.decide(false, of(s), true, true, 9) == PassRule.SHOW;
            int d = PassRule.decide(true, of(s), false, true, 0);
            pass &= d == (of(s).mayAnswer() ? PassRule.SHOW : PassRule.PASS);
        }
        ok("from our tile our home always opens", show);
        ok("a Home press: ours where it may be, else passed on", pass);
        ok("the TV's home did not stay twice: the page", PassRule.decide(true, of(HomeTrust.State.FAILED), false, true, 2) == PassRule.PAGE && PassRule.decide(true, of(HomeTrust.State.FAILED), false, true, 1) == PassRule.PASS);
        ok("ours is the only home: it stays usable; after a failed trial the page says the ways", PassRule.decide(true, of(HomeTrust.State.NONE), false, false, 0) == PassRule.SHOW && PassRule.decide(true, of(HomeTrust.State.SAFE), false, false, 0) == PassRule.SHOW
            && PassRule.decide(true, of(HomeTrust.State.FAILED), false, false, 0) == PassRule.PAGE);
        ok("three short starts: the page, only where ours is the home", PassRule.decide(true, of(HomeTrust.State.PASSED), true, true, 0) == PassRule.HELD && PassRule.decide(true, of(HomeTrust.State.EXISTING), true, true, 0) == PassRule.HELD && PassRule.decide(true, of(HomeTrust.State.NONE), true, true, 0) == PassRule.PASS);
        int n = 0; String f = null; long at = 5_000;
        for (int i = 0; i < 2; i++) { n = PassRule.tries(f, at); f = PassRule.after(n, at); at += 1_000; }
        ok("the count is on disk: two passes in a row, then the page", PassRule.tries(f, at) == 2);
        ok("a person's presses are not a loop; a new start of the TV begins again", PassRule.tries(f, at + 10_000) == 0 && PassRule.tries(f, 10) == 0 && PassRule.tries("x", 10) == 0 && PassRule.tries(null, 10) == 0);
        // short starts
        ShortStarts s = ShortStarts.parse(null);
        boolean held = false;
        for (int b = 10; b < 14; b++) { s = ShortStarts.at(s, -1, b); s = ShortStarts.at(s, -1, b); if (b < 13) held |= s.held(-1); }
        ok("held at the fourth start, after three short ones; asked twice counts once", !held && s.shorts == 3 && s.held(-1));
        ok("a key now lets our home go on, and the next start is not held", !s.held(13) && ShortStarts.at(s, 13, 14).shorts == 0);
        ok("one good start in between begins again", ShortStarts.at(new ShortStarts(20, 2), 20, 21).shorts == 0 && ShortStarts.at(new ShortStarts(20, 2), 19, 21).shorts == 3);
        ok("a factory reset, a start we did not see, a TV that does not number its starts: nothing counted", ShortStarts.at(new ShortStarts(20, 2), -1, 1).shorts == 0 && ShortStarts.at(new ShortStarts(20, 2), -1, 25).shorts == 0 && ShortStarts.at(new ShortStarts(-1, 0), -1, -1).shorts == 0);
        ok("the line reads back", ShortStarts.parse(s.text()).shorts == 3 && ShortStarts.parse(s.text()).boot == 13 && ShortStarts.parse("a b").shorts == 0);
    }
}
