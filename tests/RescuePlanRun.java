package sa.urtv.home.setup;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/** tests/rescue_test.py runs this: what «إنقاذ تلفزيونك» sends (RescuePlan). One line per case: «ok …» or «BAD …». */
public final class RescuePlanRun {
    static int bad;
    static void check(String n, boolean ok) { System.out.println((ok ? "ok " : "BAD ") + n); if (!ok) bad++; }
    static Set<String> set(String... a) { return new LinkedHashSet<>(Arrays.asList(a)); }

    public static void main(String[] a) {
        String lx = RescuePlan.LAUNCHERX, wz = RescuePlan.WRAITH, ex = sa.urtv.home.ExtrasWords.SERVICE;
        Set<String> inst = set(lx, wz, "com.tcl.tv", "com.tcl.bi", "com.tcl.tv.tclhome_passive", "sa.urtv.home");
        RescuePlan.Plan p = RescuePlan.plan(inst, set(lx, wz, "com.tcl.bi", "com.tcl.tv.tclhome_passive"), null, "com.x/.Svc:" + ex);
        check("no ledger (the home gone): the TV's own home, the wizard and the helpers on; a package the TV had off itself (com.tcl.bi) untouched",
            p.enabled.equals(Arrays.asList(lx, wz, "com.tcl.tv.tclhome_passive")) && !p.commands.contains("pm enable com.tcl.bi"));
        check("Home to the stock home, by role and home activity", p.commands.contains("cmd role add-role-holder --user 0 android.app.role.HOME " + lx)
            && p.commands.contains("cmd package set-home-activity --user 0 " + RescuePlan.LAUNCHERX_HOME) && p.home.equals(lx));
        check("«إضافات تلفزيونك» leaves the accessibility list, the others stay", p.a11yChanged && p.commands.contains("settings put secure enabled_accessibility_services 'com.x/.Svc'"));
        check("the Home key last; never a removal or a disable", p.commands.get(p.commands.size() - 1).equals("input keyevent KEYCODE_HOME")
            && p.commands.stream().noneMatch(c -> c.contains("uninstall") || c.contains("disable")));
        RescuePlan.Plan q = RescuePlan.plan(inst, set("com.tcl.bi", "com.netflix.ninja"), RescuePlan.ledger("com.netflix.ninja\n# x\nbad name\n"), "null");
        check("with the home's ledger: what our setup turned off comes back too (and only valid names)", q.enabled.equals(Arrays.asList("com.netflix.ninja")) && !q.a11yChanged);
        RescuePlan.Plan r = RescuePlan.plan(inst, set(), null, ex);
        check("ours alone in the list: the list is deleted", r.commands.contains("settings delete secure enabled_accessibility_services"));
        check("the TV did not say its packages: nothing at all", RescuePlan.plan(null, set(), null, "").commands.isEmpty() && RescuePlan.plan(inst, null, null, "").commands.isEmpty());
        check("an Android TV with tvlauncher: Home to it", RescuePlan.plan(set(RescuePlan.TVLAUNCHER), set(), null, "").home.equals(RescuePlan.TVLAUNCHER));
        check("4.4 (R-471): the rescue never touches the screensaver, and says when ours stays",
            p.commands.stream().noneMatch(c -> c.contains("screensaver") || c.contains("dream")) && RescuePlan.keepsOurSaver("sa.urtv.screensaver/.ScreenDream")
            && !RescuePlan.keepsOurSaver("com.google.android.backdrop/.Backdrop") && !RescuePlan.keepsOurSaver("null") && !RescuePlan.keepsOurSaver(null)
            && RescuePlan.SAVER_KEPT.contains("شاشة التوقف بقيت شاشة UrTV"));
        check("a list the shell would read is never sent", !RescuePlan.plan(inst, set(), null, "a/.B;rm:" + ex).a11yChanged);
        String safe = SetupLists.SAFE[0], safe2 = SetupLists.SAFE[1];
        check("#89: an empty record with apps of our list off is said (set up from a computer); what the TV had off outside our list is not counted",
            RescuePlan.unknownOff(RescuePlan.ledger("\n"), set(safe, safe2, "com.maker.own")) == 2 && RescuePlan.unknownOff(RescuePlan.ledger(""), set("com.maker.own")) == 0);
        check("#89: ... never with a record, with a home that did not answer (its own words), or when the TV did not say what is off",
            RescuePlan.unknownOff(RescuePlan.ledger(safe), set(safe2)) == 0 && RescuePlan.unknownOff(null, set(safe)) == 0 && RescuePlan.unknownOff(RescuePlan.ledger(""), null) == 0);
        check("packages(): the end marker is required", RescuePlan.packages("package:a\npackage:b\n") == null && RescuePlan.packages("package:a\r\nEND_OF_LIST").equals(set("a")));
        String held = lx + "/.home.HomeActivity\nON_SCREEN\n", end = "  mResumedActivity: ActivityRecord{1 u0 " + lx + "/.home.HomeActivity t1}\nEND_OF_LOOK";
        check("R-1384: the TV's own home counts as back only when it is on, holds Home and is on the screen", RescuePlan.opened(lx, set("com.x"), held + end)
            && !RescuePlan.opened(lx, set(lx), held + end) && !RescuePlan.opened(lx, null, held + end) && !RescuePlan.opened(lx, set(), held + "END_OF_LOOK")
            && !RescuePlan.opened(lx, set(), "sa.urtv.home/.MainActivity\nON_SCREEN\n" + end) && !RescuePlan.opened(lx, set(), held + end.replace("END_OF_LOOK", "")) && !RescuePlan.opened("", set(), held + end) && !RescuePlan.opened(lx, set(), null));
        // R-1526, R-1527: Home goes to the home that was the TV's own and answers ({@code homes}: RescueHome.HOMES, read before the plan); what the maker had off stays off
        String tvl = RescuePlan.TVLAUNCHER, desk = "com.maker.desk", deskHome = desk + "/.DeskActivity", ours = "sa.urtv.home/.MainActivity\n", wizardHome = wz + "/.RecoveryActivity\n";
        java.util.List<String> none = java.util.Collections.<String>emptyList();
        RescuePlan.Plan m = RescuePlan.plan(set(desk, "sa.urtv.home"), set(), none, "null", ours + deskHome + "\n");
        check("R-1526: a TV with its maker's own home and no Google home: Home goes to that one, by role and by its component", m.home.equals(desk)
            && m.commands.contains("cmd role add-role-holder --user 0 android.app.role.HOME " + desk) && m.commands.contains("cmd package set-home-activity --user 0 " + deskHome));
        check("... ours, the rescue's own screen, the setup wizard and a settings stand-in are never taken for it", RescuePlan.plan(set("sa.urtv.home", wz), set(), none, "null",
            ours + RescueHome.ALIAS + "\n" + wizardHome + "com.android.tv.settings/.system.FallbackHome\n").home.isEmpty());
        RescuePlan.Plan g = RescuePlan.plan(set(lx, tvl, wz, "sa.urtv.home"), set(lx, wz), none, "null", ours + tvl + "/.MainActivity\n");
        check("R-1527: launcherx and the wizard were turned off by the maker and the older Google home is in use: Home goes to that one, the two stay off", g.home.equals(tvl) && g.enabled.isEmpty()
            && g.commands.stream().noneMatch(c -> c.contains(lx) || c.contains(wz)));
        RescuePlan.Plan k = RescuePlan.plan(set(lx, desk, "sa.urtv.home"), set(lx), none, "null", ours + deskHome + "\n");
        check("... the same with a maker's own home beside a Google home that is off", k.home.equals(desk) && k.enabled.isEmpty() && k.commands.stream().noneMatch(c -> c.contains(lx)));
        RescuePlan.Plan w = RescuePlan.plan(set(lx, desk, "sa.urtv.home"), set(lx), RescuePlan.ledger(lx + "\n"), "null", ours + deskHome + "\n");
        check("... but one that OUR setup turned off (it is in the list) comes back and gets Home", w.home.equals(lx) && w.enabled.equals(Arrays.asList(lx)));
        RescuePlan.Plan x = RescuePlan.plan(set(lx, wz, "sa.urtv.home"), set(lx, wz), none, "null", ours + wizardHome);
        check("... and where no home of the TV answers, the Google home is turned on as before: a TV is never left without one", x.home.equals(lx) && x.enabled.contains(lx));
        RescuePlan.Plan y = RescuePlan.plan(set(lx, desk, "sa.urtv.home"), set(), none, "null", ours + deskHome + "\n" + RescuePlan.LAUNCHERX_HOME + "\n");
        check("... a Google home that is on stays the TV's own, as before", y.home.equals(lx));
        check("... a home app's name the shell would read is never sent", RescuePlan.plan(set(desk), set(), none, "null", ours + desk + "/.A;reboot\n").commands.stream().noneMatch(c -> c.contains("reboot")));
        RescuePlan.Plan z = RescuePlan.plan(set(lx, wz), set(wz), none, "null", RescuePlan.LAUNCHERX_HOME + "\n");
        check("... the wizard comes back beside Google's own home, as the give-back of the setup does: a computer may have turned it off", z.home.equals(lx) && z.enabled.equals(Arrays.asList(wz)));
        String both = "com.persons.home/.Main\n" + deskHome + "\n";
        check("R-1526: the TV's own home is one of the TV's system image: a home app the person installed is not taken for it", RescuePlan.own(both, set(desk, lx)).trim().equals(deskHome)
            && RescuePlan.own(both, null).isEmpty() && RescuePlan.own(null, set(desk)).isEmpty() && RescuePlan.own("com.maker.core/com.android.FallbackHome\n", set("com.maker.core")).isEmpty());
        check("... what our setup turned off comes back first, so that a maker's home it turned off answers too", RescuePlan.first(set(desk, lx), RescuePlan.ledger(desk + "\ncom.not.off\n")).equals(Arrays.asList("pm enable " + desk))
            && RescuePlan.first(set(desk), null).isEmpty() && RescuePlan.first(null, none).isEmpty());
        RescuePlan.Plan v = RescuePlan.plan(set(lx, desk), set(lx, desk), RescuePlan.ledger(desk + "\n"), "null", deskHome + "\n");
        check("... then Home goes to it and not to the Google home its maker had off", v.home.equals(desk) && v.enabled.equals(Arrays.asList(desk)));
        // R-1581
        RescuePlan.Plan s = RescuePlan.plan(set(lx, desk, "sa.urtv.home"), set(), none, "null", ours + deskHome + "\n");
        check("R-1581: a Google home that is on and answers nothing beside a maker's home that answers: Home goes to the one that answers", s.home.equals(desk) && s.commands.stream().noneMatch(c -> c.contains(lx)));
        check("... one that our setup turned off stays first; where nothing answers, or the TV does not say, the Google home as before", RescuePlan.plan(set(lx, desk), set(), RescuePlan.ledger(lx + "\n"), "null", deskHome + "\n").home.equals(lx)
            && RescuePlan.plan(set(lx, desk), set(), none, "null", ours).home.equals(lx) && RescuePlan.plan(set(lx, desk), set(), none, "null", null).home.equals(lx));
        check("R-1582: the rescue's own screen is said to be kept on only where it is", RescuePlan.notSeen(true).equals(RescuePlan.NOT_SEEN) && !RescuePlan.notSeen(false).contains("خلّينا") && RescuePlan.notSeen(false).contains("\nلا تحذف شي.\n"));
        String tcl = "com.tcl.cyberui", mi = "com.mitv.tvhome", oursOnly = "sa.urtv.home/.MainActivity\n";
        check("R-1581: the maker's own home was removed for the user: it comes back out of the system image", tcl.equals(RescuePlan.missing(set("sa.urtv.home"), set(tcl), oursOnly)) && mi.equals(RescuePlan.missing(set("sa.urtv.home"), set(mi), oursOnly)));
        check("... Google's three first; never one that is not in the system image or not known; not while another answers or one of them is here",
            lx.equals(RescuePlan.missing(set("sa.urtv.home"), set(tcl, lx), oursOnly)) && RescuePlan.missing(set(), set("com.persons.home"), oursOnly) == null && RescuePlan.missing(set(), set(tcl), deskHome + "\n") == null
            && RescuePlan.missing(set(tcl), set(tcl, mi), oursOnly) == null && RescuePlan.missing(set(tvl), set(tcl, tvl), oursOnly) == null && lx.equals(RescuePlan.missing(set(tcl), set(tcl, lx), oursOnly)) && RescuePlan.missing(null, set(tcl), oursOnly) == null);
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        System.exit(bad == 0 ? 0 : 1);
    }
}
