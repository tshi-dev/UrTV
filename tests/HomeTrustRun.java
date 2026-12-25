package sa.urtv.home.setup;

/** For tests/home_trust_test.py (4.4, the remote's safety): HomeTrust, PassRule and ShortStarts on a plain JVM; one "PASS|FAIL name" line per check. */
public final class HomeTrustRun {
    private static void ok(String name, boolean got) { System.out.println((got ? "PASS " : "FAIL ") + name); }

    private static HomeTrust of(HomeTrust.State s) { return HomeTrust.of(s); }

    static void report() {
        HomeTrust f = HomeTrust.of(HomeTrust.State.FAILED).with("step", "KEYS_AFTER").with("why", "person").with("watch", 1).with("owed", 1).with("id", "abc-1").with("fw", "maker/model:14/X.1");
        ok("R-595: the report's line: fixed words and numbers, nothing of the firmware, the trial's number or a free text", HomeTrust.reportLine(f, "7 2\n").equals("- Home trial: FAILED, last step KEYS_AFTER, ended by person, add-on for Home yes, short starts 2, give-back owed")
            && HomeTrust.reportLine(HomeTrust.of(HomeTrust.State.NONE).with("why", "a b/c"), null).equals("- Home trial: NONE, last step none, ended by none, add-on for Home no, short starts 0, give-back nothing owed"));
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
        HomeTrust.Holder us = HomeTrust.Holder.OURS, them = HomeTrust.Holder.OTHER, nobody = HomeTrust.Holder.UNKNOWN;
        ok("4.3.8 / rc9 with ours as Home: EXISTING", HomeTrust.first(true, us, "done").state == HomeTrust.State.EXISTING);
        ok("a TV set up from the PC (no journal on it) with ours as Home: EXISTING", HomeTrust.first(true, us, "").state == HomeTrust.State.EXISTING);
        HomeTrust gone = HomeTrust.first(true, them, "done");
        ok("a finished switch, but another home holds Home now (the TV took it, or the person chose it): never EXISTING; left there, said once", gone.state == HomeTrust.State.NONE && gone.get("lost").equals("1") && gone.get("old").equals("1") && !gone.mayTake());
        ok("an update of any kind, and Android does not say who Home is yet: nothing is decided, taught buttons go on, nothing taken, nothing passed on", HomeTrust.first(true, nobody, "done") == null && HomeTrust.first(true, nobody, "") == null && HomeTrust.first(true, nobody, "restored") == null && HomeTrust.read(null, null, null).mayFilter() && !HomeTrust.read(null, null, null).mayTake()
            && PassRule.decide(true, HomeTrust.read(null, null, null), false, true, false) == PassRule.SHOW);
        ok("an update where ours was never Home: NONE, as an old one", HomeTrust.first(true, them, "").state == HomeTrust.State.NONE && HomeTrust.first(true, them, "restored").get("old").equals("1") && HomeTrust.first(true, them, "").get("lost").isEmpty());
        ok("a new install that holds Home (chosen by hand, or half a PC setup): NONE", HomeTrust.first(false, us, "").state == HomeTrust.State.NONE);
        ok("an old switch cut in the middle: the rescue's, also when ours holds Home", HomeTrust.first(true, us, "switching").state == HomeTrust.State.FAILED);
        ok("nothing written yet: the first look counts; a file that is there and cannot be read: SAFE, never EXISTING again", HomeTrust.read(null, "?", of(HomeTrust.State.EXISTING)).state == HomeTrust.State.SAFE && HomeTrust.read(null, null, of(HomeTrust.State.EXISTING)).state == HomeTrust.State.EXISTING);
        HomeTrust debt = HomeTrust.read(of(HomeTrust.State.FAILED).with("why", "keys").text(), of(HomeTrust.State.PASSED).text(), null), torn = HomeTrust.read("?", of(HomeTrust.State.PASSED).text(), null);
        ok("an open debt is the state, whatever the other file says, also one that cannot be read; paid (empty): the file counts", debt.owed() && debt.get("why").equals("keys") && !debt.mayAnswer() && torn.owed() && !torn.mayAnswer()
            && HomeTrust.read("", of(HomeTrust.State.PASSED).text(), null).mayTake());
        // who may write what
        boolean rules = true;
        for (HomeTrust.State now : HomeTrust.State.values()) {
            rules &= (HomeTrust.refused(of(now), HomeTrust.State.PASSED, false, false) == null) == (now == HomeTrust.State.TRIAL);
            rules &= HomeTrust.refused(of(now), HomeTrust.State.EXISTING, false, false) != null && HomeTrust.refused(of(now), HomeTrust.State.SAFE, true, true) != null;
        }
        ok("only a trial becomes PASSED, EXISTING is only a first word", rules);
        ok("a failed trial stays failed until a new one", HomeTrust.refused(of(HomeTrust.State.FAILED), HomeTrust.State.NONE, false, false) != null && HomeTrust.refused(of(HomeTrust.State.PASSED), HomeTrust.State.NONE, false, false) == null);
        ok("a trial past its time cannot pass any more", HomeTrust.refused(trial.at(7, 200_000), HomeTrust.State.PASSED, false, false) != null);
        // the press of Home
        boolean show = true, pass = true;
        for (HomeTrust.State s : HomeTrust.State.values()) {
            show &= PassRule.decide(false, of(s), true, true, true) == PassRule.SHOW;
            boolean never = s == HomeTrust.State.NONE || s == HomeTrust.State.SAFE;
            pass &= PassRule.decide(true, of(s), false, true, false) == (of(s).mayAnswer() ? PassRule.SHOW : never ? PassRule.ASK : PassRule.PASS);
            if (never) pass &= PassRule.decide(true, of(s).with("asked", 1), false, true, false) == PassRule.PASS;
        }
        ok("from our tile our home always opens", show);
        ok("a Home press: ours where it may be; picked by hand and never tried: the trial's page, once; else passed on", pass);
        ok("the TV's home falls down again and again: the page", PassRule.decide(true, of(HomeTrust.State.FAILED), false, true, true) == PassRule.PAGE && PassRule.decide(true, of(HomeTrust.State.FAILED), false, true, false) == PassRule.PASS);
        ok("ours is the only home: it stays usable; after a failed trial the page says the ways", PassRule.decide(true, of(HomeTrust.State.NONE), false, false, false) == PassRule.SHOW && PassRule.decide(true, of(HomeTrust.State.SAFE), false, false, false) == PassRule.SHOW
            && PassRule.decide(true, of(HomeTrust.State.FAILED), false, false, false) == PassRule.PAGE);
        ok("three short starts: the page, only where ours is the home", PassRule.decide(true, of(HomeTrust.State.PASSED), true, true, false) == PassRule.HELD && PassRule.decide(true, of(HomeTrust.State.EXISTING), true, true, false) == PassRule.HELD && PassRule.decide(true, of(HomeTrust.State.FAILED), true, true, false) == PassRule.PASS);
        String f = null, g = null; boolean presses = false;
        for (int i = 0; i < 30; i++) { f = PassRule.passed(f, false, 5_000 + i * 300); g = PassRule.passed(g, true, 5_000 + i * 300); presses |= PassRule.broken(f) || PassRule.broken(g); }
        ok("a person who presses Home thirty times, on a TV that marks the button's press or on one that does not: never a loop", !presses);
        f = PassRule.passed(null, true, 5_000);
        for (int i = 1; i <= PassRule.BACKS; i++) f = PassRule.passed(f, false, 5_000 + i * 1_000);
        ok("Home that comes back by itself at once, on a TV that marks the presses: a home that does not stay", PassRule.broken(f) && !PassRule.broken(PassRule.passed(f, true, 9_000)) && !PassRule.broken(PassRule.passed(f, false, 60_000)) && !PassRule.broken("x") && !PassRule.broken(null));
        // R-738: a TV that was never seen to mark the remote's press. at: the last time Home was passed on; the TV's own home covers our page a while later (came)
        f = null; presses = false;
        long at = 5_000;
        for (int i = 0; i < 60; i++) { f = PassRule.passed(f, false, at, at - 150); presses |= PassRule.broken(f); at += 300; }
        ok("R-738: sixty presses one after another, the TV's own home in front between each two: a person, never a loop", !presses);
        f = null; presses = false;
        for (int i = 0; i < 40; i++) { f = PassRule.passed(f, false, at, i == 0 ? -1 : 6_000); presses |= PassRule.broken(f); at += 1_500; }
        ok("R-738: presses that come before the TV's own home does (a slow TV) are no returns", !presses);
        f = null; presses = false;
        for (int i = 0; i < 30; i++) { f = PassRule.passed(f, false, at, at - 800); presses |= PassRule.broken(f); at += i % 5 == 4 ? 4_000 : i % 3 == 2 ? 400 : 1_600; f = i % 5 == 4 ? PassRule.passed(f, false, at, at - 3_500) : f; }
        ok("R-738: presses as people make them, quick and slow ones mixed: never a loop", !presses);
        f = PassRule.passed(null, false, at, -1);
        int rounds = 0;
        while (!PassRule.broken(f) && rounds < 20) { rounds++; at += 2_500; f = PassRule.passed(f, false, at, at - 700); }
        ok("R-738: the TV's own home falls down again and again on such a TV: the page at the sixth return", rounds == PassRule.BACKS_BLIND && rounds == 6);
        boolean slow = true;
        for (int m = 0; m < 2; m++) {
            f = PassRule.passed(null, m == 1, at, -1);
            rounds = 0;
            while (!PassRule.broken(f) && rounds < 20) { rounds++; at += 6_000; f = PassRule.passed(f, false, at, at - 1_200); }   // five seconds to start, one to fall
            slow &= rounds == (m == 1 ? PassRule.BACKS : PassRule.BACKS_BLIND);
        }
        ok("R-738: a TV whose home takes long to start: the time counts from when it came, on both kinds of TV", slow);
        ok("R-738: the page is no trap: it ends after ten minutes, and at the next start of the TV", PassRule.broken(f, at + 1_000) && !PassRule.broken(f, at + PassRule.BROKEN_MS) && !PassRule.broken(f, 2_000) && !PassRule.broken(null, at));
        // short starts
        ShortStarts s = ShortStarts.parse(null);
        boolean held = false;
        for (int b = 10; b < 14; b++) { s = ShortStarts.at(s, -1, b); s = ShortStarts.at(s, -1, b); if (b < 13) held |= s.held(-1); }
        ok("held at the fourth start, after three short ones; asked twice counts once", !held && s.shorts == 3 && s.held(-1));
        ok("a key now lets our home go on, and the next start is not held", !s.held(13) && ShortStarts.at(s, 13, 14).shorts == 0);
        ok("one good start in between begins again", ShortStarts.at(new ShortStarts(20, 2), 20, 21).shorts == 0 && ShortStarts.at(new ShortStarts(20, 2), 19, 21).shorts == 3);
        ok("a factory reset, a start we did not see, a TV that does not number its starts: nothing counted", ShortStarts.at(new ShortStarts(20, 2), -1, 1).shorts == 0 && ShortStarts.at(new ShortStarts(20, 2), -1, 25).shorts == 0 && ShortStarts.at(new ShortStarts(-1, 0), -1, -1).shorts == 0);
        ok("R-747: the hold ends after ten minutes; with nobody at the page it lasts for the whole start", ShortStarts.holds(599_000, false) && !ShortStarts.holds(600_000, false) && ShortStarts.holds(9 * 3_600_000L, true));
        ok("R-1022: after one short start two more cuts are missing, after two one; none after a good start and none when the page is here",
            new ShortStarts(10, 0).left() == 0 && new ShortStarts(11, 1).left() == 2 && new ShortStarts(12, 2).left() == 1 && new ShortStarts(13, 3).left() == 0 && new ShortStarts(14, 4).left() == 0);
        ShortStarts told = ShortStarts.at(ShortStarts.at(new ShortStarts(20, 0), -1, 21), -1, 22);
        for (int more = 1, n = told.left(); more <= n; more++) told = ShortStarts.at(told, -1, 22 + more);
        ok("R-1022: ... and after as many as it says the page is there", told.held(-1));
        ok("the line reads back", ShortStarts.parse(s.text()).shorts == 3 && ShortStarts.parse(s.text()).boot == 13 && ShortStarts.parse("a b").shorts == 0);
    }
}
