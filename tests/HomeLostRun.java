package sa.urtv.home.setup;

/** For tests/home_stays_test.py (R-1440): HomeLost on a plain JVM; one "PASS|FAIL name" line per check. */
public final class HomeLostRun {
    private static void ok(String name, boolean got) { System.out.println((got ? "PASS " : "FAIL ") + name); }

    private static HomeLost.Look look(HomeTrust.State s, boolean ours, String wanted, int who) {
        HomeLost.Look l = new HomeLost.Look();
        l.trust = HomeTrust.of(s); l.ours = ours; l.wanted = wanted; l.who = who;
        return l;
    }
    private static String failed(String why) { HomeLost.Look l = look(HomeTrust.State.FAILED, false, "", 0); l.trust = l.trust.with("why", why).with("id", "t-1"); return HomeLost.of(l); }

    public static void main(String[] a) {
        final int tv = sa.urtv.home.RoleBootRule.TV, person = sa.urtv.home.RoleBootRule.PERSON, nobody = sa.urtv.home.RoleBootRule.NOBODY, doubt = sa.urtv.home.RoleBootRule.DOUBT;
        HomeTrust.State ex = HomeTrust.State.EXISTING, pa = HomeTrust.State.PASSED, no = HomeTrust.State.NONE;
        String d = "2026-12-29", e = "2027-01-05";
        // what is a loss
        ok("ours is still the home: nothing", HomeLost.of(look(pa, true, "1", nobody)).equals(HomeLost.FINE) && HomeLost.of(look(ex, true, null, nobody)).equals(HomeLost.FINE));
        ok("the TV took it, nobody holds it, or it is not known who: each its own word", HomeLost.of(look(pa, false, "1", tv)).equals("tv") && HomeLost.of(look(pa, false, "1", nobody)).equals("nobody") && HomeLost.of(look(pa, false, "before", doubt)).equals("not_known"));
        ok("a TV of 4.3.8 (no word about our wish on the disk) is a loss too", HomeLost.of(look(ex, false, null, tv)).equals("tv"));
        ok("our wish was ended (the undo, their own home taken): never a loss", HomeLost.of(look(pa, false, "", tv)).equals("?") && HomeLost.of(look(ex, false, "\n", tv)).equals("?"));
        HomeLost.Look n = look(pa, false, "1", tv); n.neverOurs = true; n.addon = true;
        boolean on = HomeLost.of(n).equals(HomeLost.FINE); n.addon = false;
        ok("where the add-on brings ours: a loss only when it is off", on && HomeLost.of(n).equals("addon_off"));
        ok("a trial the power cut, or that time or adb ended: half way", failed("restart").equals("cut") && failed("old_switch").equals("cut") && failed("time").equals("unfinished") && failed("adb").equals("unfinished"));
        ok("a person's word that the remote is dead, a trial that ended at the keys, a word we do not know: not offered again", failed("person").equals("?") && failed("keys_before").equals("?") && failed("home").equals("?") && failed("").equals("?"));
        HomeLost.Look o = look(HomeTrust.State.FAILED, false, "", 0); o.trust = o.trust.with("why", "restart").with("owed", 1);
        ok("while the TV's own home is still being put back: nothing yet", HomeLost.of(o).equals("?"));
        ok("never tried, or the trial by hand still open: this is not the place", HomeLost.of(look(no, false, null, tv)).equals("?") && HomeLost.of(look(HomeTrust.State.TRIAL, false, "1", tv)).equals("?"));
        HomeLost.Look u = look(no, false, null, tv); u.trust = u.trust.with("lost", 1);
        ok("an update that found it lost", HomeLost.of(u).equals("update"));
        ok("a state that can not be read, while Android opens ours: nothing was lost", HomeLost.of(look(HomeTrust.State.SAFE, true, "1", nobody)).equals("?") && HomeLost.of(look(HomeTrust.State.SAFE, false, "1", tv)).equals("unreadable"));

        // once per loss
        HomeLost none = HomeLost.parse(null), one = none.seen("tv", "home", d);
        ok("a new loss is due, and written with its day", !none.due() && one.due() && one.reason.equals("tv") && one.day.equals(d));
        ok("the same one is not new at the next look, and keeps its day", one.seen("nobody", "home", e) == one);
        HomeLost told = one.told(false);
        ok("said: not again, however often it is looked at", !told.due() && told.seen("tv", "home", e) == told && told.told(false) == told);
        HomeLost back = told.seen(HomeLost.FINE, "home", e);
        ok("ours again, lost again: that is another loss", !back.due() && back.reason.equals("tv") && back.seen("tv", "home", e).due() && back.seen("tv", "home", e).day.equals(e));
        ok("nothing can be said: nothing changes", told.seen("?", "home", e) == told && one.seen("?", "x", e) == one);
        HomeLost later = one.told(true), second = later.seen("", "home", e).seen("tv", "home", e);
        ok("one later: not for this loss; the next is asked", !later.due() && later.noes == 1 && second.due());
        ok("two laters: never asked again, still written", !second.told(true).seen("", "home", e).seen("tv", "home", e).due() && second.told(true).seen("", "home", e).seen("tv", "home", e).reason.equals("tv"));
        HomeLost t1 = none.seen("cut", "t-1", d).told(false);
        ok("a trial cut again is another one", t1.seen("cut", "t-1", e) == t1 && t1.seen("cut", "t-2", e).due() && t1.seen("cut", "t-2", e).halfWay() && !one.halfWay());
        ok("a home the person installed and chose: written, never asked", !none.seen("chosen", "home", d).due() && none.seen("chosen", "home", d).reason.equals("chosen"));
        HomeLost p = one.person("t-9", e);
        ok("the undo, or the TV's own home taken on our bar: their answer to this too, also for the trial that failed before it", !p.due() && !p.seen("cut", "t-9", e).due() && !p.seen("tv", "t-9", e).due());
        ok("a note for the reports asks nothing and changes no question", one.noted("short_starts", e) == one && !told.noted("short_starts", e).due() && told.noted("short_starts", e).reason.equals("short_starts") && told.noted("home_failed", e).seen("tv", "home", e).due() == false);

        // the file and the line
        boolean same = true;
        for (HomeLost h : new HomeLost[] {one, told, back, later, p, none.seen("cut", "t-1", d)}) same &= HomeLost.parse(h.text()).text().equals(h.text());
        ok("the record reads back whole", same);
        ok("a broken one is none: nothing is asked for it", !HomeLost.parse("tv 2026").due() && !HomeLost.parse("x y z new 1").due() && !HomeLost.parse("").due() && HomeLost.parse("../a 2026-12-29 home new 0").reason.isEmpty());
        ok("the report's line: a fixed word and a day", none.reportLine().equals("- Home lost: never") && one.reportLine().equals("- Home lost: tv, 2026-12-29") && back.reportLine().equals("- Home lost: tv, 2026-12-29, ours again"));
    }
}
