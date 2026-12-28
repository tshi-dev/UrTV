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
        System.out.println(bad == 0 ? "ALL PASS" : bad + " FAILED");
        System.exit(bad == 0 ? 0 : 1);
    }
}
