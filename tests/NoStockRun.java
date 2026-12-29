package sa.urtv.home.setup;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** For tests/no_stock_home_test.py (R-1444 to R-1446): a TV whose own home was removed for the user, on SetupEngineRun's fake TV; one "PASS|FAIL name" line per check. */
public final class NoStockRun {
    private static final String LX = SetupEngine.LAUNCHERX, US = SetupEngine.SELF, BACK = "cmd package install-existing --user 0 ";
    private static final String[] KNOWN = sa.urtv.home.StockHome.known();

    private static void ok(String name, boolean b) { System.out.println((b ? "PASS " : "FAIL ") + name); }

    /** the tester's TV: Google's home removed with a computer, ours the only home */
    private static SetupEngineRun.FakeTv gone(boolean stays) {
        SetupEngineRun.FakeTv t = SetupEngineRun.tv();
        t.installed.remove(LX); t.gone.add(LX); t.keepsGone = stays; t.roleHolder = US;
        return t;
    }
    private static final String JOURNAL = "{\n  \"state\": \"done\",\n  \"stock\": \"" + SetupEngine.LAUNCHERX_HOME + "\",\n  \"role_holder_before\": \"" + LX + "\",\n  \"wizard_before\": \"enabled\",\n  \"stock_before\": \"enabled\",\n  \"safety\": \"armed\"\n}\n";
    private static SetupEngineRun.Mem mem(HomeTrust.State s, boolean journal) { SetupEngineRun.Mem m = new SetupEngineRun.Mem(s); if (journal) m.files.put("home-switch.json", JOURNAL); return m; }
    private static SetupEngine engine(SetupEngineRun.FakeTv t, SetupEngineRun.Mem m) { return SetupEngineRun.engine(t, m, new SetupEngineRun.Dead(), new ArrayList<>()); }
    private static int first(SetupEngineRun.FakeTv t, String start) { for (int i = 0; i < t.log.size(); i++) if (t.log.get(i).startsWith(start)) return i; return -1; }
    private static Set<String> set(String... a) { return new HashSet<>(Arrays.asList(a)); }

    public static void main(String[] a) throws Exception {
        SetupEngineRun.testedTvs();

        // «تراجع»: what a person presses before they remove our app
        for (boolean journal : new boolean[] {true, false}) {
            SetupEngineRun.FakeTv t = gone(false); SetupEngineRun.Mem m = mem(HomeTrust.State.PASSED, journal);
            m.files.put(SetupInstall.INSTALLED, SetupEngine.SAVER + "\n");
            SetupEngine.Result r = engine(t, m).undo();
            int back = first(t, BACK + LX), role = first(t, "cmd role add-role-holder --user 0 android.app.role.HOME " + LX), rm = first(t, "pm uninstall ");
            ok("the undo brings the TV's own home back before anything is removed, then gives it Home" + (journal ? "" : " (nothing written down about it)"),
                r.status == SetupEngine.Status.DONE && t.installed.contains(LX) && t.roleHolder.equals(LX) && back >= 0 && back < role && role < rm);
        }
        {
            SetupEngineRun.FakeTv t = gone(true); SetupEngineRun.Mem m = mem(HomeTrust.State.PASSED, true);
            SetupEngine.Result r = engine(t, m).undo();
            ok("a TV that will not bring it back: ours keeps Home, the undo is not called done, and it says not to remove our app", r.status == SetupEngine.Status.FAILED && t.roleHolder.equals(US)
                && t.count("cmd role add-role-holder --user 0 android.app.role.HOME " + LX) == 0 && r.message.contains(SetupEngine.NO_HOME) && t.installed.contains(US));
            SetupEngineRun.FakeTv n = gone(true); n.gone.clear();
            SetupEngine.Result x = engine(n, mem(HomeTrust.State.PASSED, false)).undo();
            ok("... the same where the TV never had one we know", x.status == SetupEngine.Status.FAILED && n.roleHolder.equals(US) && x.message.contains(SetupEngine.NO_HOME) && n.count(BACK) == 0);
        }
        {
            SetupEngineRun.FakeTv t = gone(false); SetupEngine.Result r = engine(t, mem(HomeTrust.State.FAILED, true)).rescueBack();
            SetupEngineRun.FakeTv k = gone(true); SetupEngine.Result q = engine(k, mem(HomeTrust.State.FAILED, true)).rescueBack();
            ok("the rescue brings it back and gives it Home; where that fails ours stays Home", r.status == SetupEngine.Status.DONE && t.roleHolder.equals(LX) && q.status == SetupEngine.Status.FAILED && k.roleHolder.equals(US));
            SetupEngineRun.FakeTv f = gone(false); f.off.clear(); SetupEngine.Result s = engine(f, mem(HomeTrust.State.PASSED, false)).restoreFactory();
            ok("the button that gives the factory home back does so too", s.status == SetupEngine.Status.DONE && f.roleHolder.equals(LX));
        }
        {
            SetupEngineRun.FakeTv t = gone(false); t.forgetsHome = true; t.sdk = "28";
            boolean on = engine(t, mem(HomeTrust.State.PASSED, true)).stockOnHomeStays(LX, KNOWN);
            ok("brought back only to be there: Home stays ours, also where Android forgets the choice", on && t.installed.contains(LX) && t.home().startsWith(US + "/"));
            SetupEngineRun.FakeTv o = gone(false); o.gone.remove(LX); o.gone.add("com.tcl.bi.home"); o.gone.add(StockEnable.WRAITH);
            ok("only a known home that is in the system image: never the setup wizard, never another app", StockEnable.removed(o, KNOWN, "com.tcl.bi.home") == null && !StockEnable.run(o, "com.tcl.bi.home", KNOWN) && !StockEnable.run(o, LX, KNOWN) && !StockEnable.run(o, StockEnable.WRAITH, KNOWN) && o.count(BACK + "com.tcl.bi.home") == 0 && o.count(BACK + StockEnable.WRAITH) == 0);
            SetupEngineRun.FakeTv two = gone(false); two.gone.add(SetupEngine.TVLAUNCHER);
            ok("the one the TV had is the one that comes back, else Google's first", SetupEngine.TVLAUNCHER.equals(StockEnable.removed(two, KNOWN, SetupEngine.TVLAUNCHER)) && LX.equals(StockEnable.removed(two, KNOWN, "")));
            SetupEngineRun.FakeTv there = SetupEngineRun.tv();
            ok("a TV that has its own home is asked for nothing more than before", StockEnable.run(there, LX, KNOWN) && there.count(BACK) == 0);
        }
        {   // the list of what our setup installed can never name the TV's own home
            SetupEngineRun.FakeTv t = SetupEngineRun.tv(); t.roleHolder = US; SetupEngineRun.Mem m = mem(HomeTrust.State.PASSED, true); m.files.put(SetupInstall.INSTALLED, LX + "\n" + SetupEngine.SAVER + "\n");
            engine(t, m).undo();
            ok("our undo never removes the TV's own home, whatever a list says", t.count("pm uninstall " + LX) == 0 && t.installed.contains(LX) && t.count("pm uninstall " + SetupEngine.SAVER) == 1);
        }

        // a press of Home while ours is the only home there is
        HomeTrust failed = HomeTrust.of(HomeTrust.State.FAILED), passed = HomeTrust.of(HomeTrust.State.PASSED);
        ok("ours is the only home: Home always shows it, after a failed trial and after short starts", PassRule.decide(true, false, failed, false, false, false, true) == PassRule.SHOW && PassRule.decide(true, false, passed, true, false, false, true) == PassRule.SHOW);
        ok("... while there is one that is off, or on, everything is as it was", PassRule.decide(true, false, failed, false, false, false, false) == PassRule.PAGE && PassRule.decide(true, false, failed, false, true, false, false) == PassRule.PASS
            && PassRule.decide(true, false, passed, true, true, false, false) == PassRule.HELD);
        ok("... and a home of ours that keeps failing still gives way to the page with the apps", PassRule.decide(true, true, passed, false, false, false, true) == PassRule.APPS);

        // the reports' line
        String l1 = StockState.of(LX, set(LX, "com.x"), set("com.x"), KNOWN), l2 = StockState.of(LX, set(LX), set(LX), KNOWN), l3 = StockState.of(LX, set("com.x"), set(), KNOWN), l4 = StockState.of("", set("com.x"), set(), KNOWN);
        ok("there, off, removed, none known", l1.equals(LX + " there") && l2.equals(LX + " off") && l3.equals(LX + " removed") && l4.equals(""));
        ok("another one of the TV that is on counts as its home, and the removed one is named beside it", StockState.of(LX, set(SetupEngine.TVLAUNCHER), set(), KNOWN).equals(SetupEngine.TVLAUNCHER + " there " + LX + " removed"));
        ok("what was removed is not forgotten at the next look", StockState.of(StockState.was(l3), set("com.x"), set(), KNOWN).equals(l3));
        List<String> lines = Arrays.asList(StockState.reportLine(l1), StockState.reportLine(l3), StockState.reportLine(l4), StockState.reportLine(null), StockState.reportLine("com.some.maker there"), StockState.reportLine("x\ny z"));
        ok("the line: known homes by their names, a maker's own by two words, nothing else", lines.get(0).equals("- Stock home: " + LX + ", there") && lines.get(1).equals("- Stock home: " + LX + ", removed") && lines.get(2).equals("- Stock home: none known") && lines.get(3).equals("- Stock home: not looked yet")
            && lines.get(4).equals("- Stock home: the maker's own, there") && lines.get(5).equals("- Stock home: none known"));
        boolean pass = true; for (String l : lines) pass &= SetupReport.restrict(l).trim().equals(l);
        ok("... and the report's own sieve lets it through", pass);

        // «إنقاذ تلفزيونك»: the same from the other app
        ok("the rescue app finds the removed one too, only where no home of the TV answers", LX.equals(RescuePlan.missing(set("sa.urtv.home"), set(LX, "android"), "    sa.urtv.home/.MainActivity\n")) && RescuePlan.missing(set(LX), set(LX), "") == null
            && RescuePlan.missing(set("com.maker"), set(LX), "    com.maker/.Home\n") == null && RescuePlan.missing(set("sa.urtv.home"), set("android"), "") == null && RescuePlan.missing(null, set(LX), "") == null);

        // R-1445: the TV that takes Home back at its start
        ok("Android 12 and later with Google TV's home: only the add-on's watch holds there", sa.urtv.home.RoleBootRule.needsWatch(34, LX) && sa.urtv.home.RoleBootRule.needsWatch(31, LX) && !sa.urtv.home.RoleBootRule.needsWatch(30, LX) && !sa.urtv.home.RoleBootRule.needsWatch(34, SetupEngine.TVLAUNCHER) && !sa.urtv.home.RoleBootRule.needsWatch(34, US) && !sa.urtv.home.RoleBootRule.needsWatch(34, null));
        ok("the role is ours, and yet the TV started with its own: known by a start of the TV in which no press of Home reached us", sa.urtv.home.RoleBootRule.tookStart(34, true, LX, false, 7, "6") && !sa.urtv.home.RoleBootRule.tookStart(34, true, LX, false, 7, "7")
            && !sa.urtv.home.RoleBootRule.tookStart(34, true, LX, true, 7, "6") && !sa.urtv.home.RoleBootRule.tookStart(34, false, LX, false, 7, "6") && !sa.urtv.home.RoleBootRule.tookStart(34, true, US, false, 7, "6") && !sa.urtv.home.RoleBootRule.tookStart(34, true, LX, false, -1, "6"));
        ok("... and never for a version of ours that has not written a start down yet", !sa.urtv.home.RoleBootRule.tookStart(34, true, LX, false, 7, ""));
        HomeLost.Look l = new HomeLost.Look(); l.trust = passed; l.wanted = "1"; l.ours = true; l.atStart = true;
        boolean said = HomeLost.of(l).equals("start"); l.wanted = "";
        ok("... it is a loss of its own, but not after our wish for Home was ended", said && HomeLost.of(l).equals(HomeLost.UNKNOWN));
    }
}
