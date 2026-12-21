package sa.urtv.home;

import java.util.ArrayList;
import java.util.List;

/** For tests/taught_keys_test.py: TaughtKeys (4.4 «علّم زر») and KeyApps' reference buttons, one "PASS|FAIL name" line per check. */
public final class TaughtKeysRun {
    private static void ok(String name, boolean got) { System.out.println((got ? "PASS " : "FAIL ") + name); }

    private static int no(int code, int scan) { return TaughtKeys.refusal(code, scan, false, false); }

    public static void main(String[] args) {
        // the accept and refuse lists
        for (int c : new int[] {190, 191, 188, 183, 4062, 4065, 131, 176, 178, 165, 172, 233, 85, 166}) ok("can be taught: key " + c, no(c, 0) == TaughtKeys.OK);
        ok("a button with key code 0 is known by its scan code", no(0, 578) == TaughtKeys.OK);
        for (int c : new int[] {3, 4, 23, 66, 160, 111, 19, 20, 21, 22, 24, 25, 164, 91, 26, 223, 224, 177, 82, 7, 16, 144, 153}) ok("never taught: key " + c, no(c, 55) == TaughtKeys.BASIC);
        for (int c : new int[] {84, 219, 231}) ok("never taught, the voice / search key " + c, no(c, 0) == TaughtKeys.VOICE);
        for (int s : new int[] {102, 172, 158, 28, 353, 103, 108, 105, 106, 113, 114, 115, 116, 2, 11, 512, 521}) ok("key code 0, never taught by its scan code " + s, no(0, s) == TaughtKeys.BASIC);
        ok("key code 0, the voice scan codes", no(0, 217) == TaughtKeys.VOICE && no(0, 582) == TaughtKeys.VOICE);
        ok("no number at all", no(0, 0) == TaughtKeys.NO_NUMBER);
        ok("a gamepad's button is never taught", TaughtKeys.refusal(190, 304, true, false) == TaughtKeys.GAMEPAD);
        ok("this TV's own Home key by another number is never taught", TaughtKeys.refusal(4000, 0, false, true) == TaughtKeys.BASIC);
        ok("targets", TaughtKeys.validTarget("@settings") && TaughtKeys.validTarget("@none") && TaughtKeys.validTarget("com.x.y") && !TaughtKeys.validTarget("@rm")
            && !TaughtKeys.validTarget("") && !TaughtKeys.validTarget(null) && !TaughtKeys.validTarget("a b;c") && !TaughtKeys.validTarget("com"));

        // the line: round trip, limits, damage
        List<TaughtKeys.Key> l = new ArrayList<>();
        l = TaughtKeys.with(l, 190, 55, "com.x.y");
        l = TaughtKeys.with(l, 0, 578, "@settings");
        ok("the line", TaughtKeys.line(l).equals("190:55=com.x.y,0:578=@settings"));
        ok("round trip", TaughtKeys.line(TaughtKeys.parse(TaughtKeys.line(l))).equals(TaughtKeys.line(l)));
        ok("found by both numbers only", TaughtKeys.find(l, 190, 55) != null && TaughtKeys.find(l, 190, 56) == null && TaughtKeys.find(l, 0, 55) == null);
        ok("taught again: the same place, the new target", TaughtKeys.line(TaughtKeys.with(l, 190, 55, "@none")).equals("190:55=@none,0:578=@settings"));
        ok("forgotten", TaughtKeys.line(TaughtKeys.without(l, 190, 55)).equals("0:578=@settings"));
        ok("never kept: a refused button, a bad target", TaughtKeys.with(l, 4, 158, "com.x.y") == null && TaughtKeys.with(l, 191, 0, "x") == null);
        for (int i = l.size(); i < TaughtKeys.MAX; i++) l = TaughtKeys.with(l, 300 + i, i, "@home");
        ok("twelve and no more", TaughtKeys.MAX == 12 && l.size() == 12 && TaughtKeys.with(l, 400, 1, "@home") == null && TaughtKeys.with(l, 190, 55, "@home") != null);
        ok("a longer line is cut at twelve", TaughtKeys.parse(TaughtKeys.line(l) + ",400:1=@home").size() == 12);
        ok("damaged parts are left out", TaughtKeys.line(TaughtKeys.parse("x,=,190=com.x.y,190:1=,4:158=com.x.y,24:0=@none,191:0=com.a.b,191:0=@home,9999999:1=@home")).equals("191:0=com.a.b"));
        ok("no line: nothing taught", TaughtKeys.parse(null).isEmpty() && TaughtKeys.parse("").isEmpty());
        ok("KEY_APPS' own line is not read as taught, nor the other way", TaughtKeys.parse("youtube=com.x.y,netflix=").isEmpty() && KeyApps.parse("190:55=com.x.y,0:578=@settings").isEmpty());

        // the names
        List<TaughtKeys.Key> two = TaughtKeys.parse("190:0=@home,191:0=@none");
        java.util.Map<String, String> n = TaughtKeys.names("", two);
        ok("first names: 1, 2", n.get("190:0").equals("#1") && n.get("191:0").equals("#2"));
        n.put("190:0", TaughtKeys.cleanName("  زر\nالأخبار=  "));
        String kept = TaughtKeys.namesLine(n);
        ok("a name round trip, on one line", TaughtKeys.names(kept, two).get("190:0").equals("زر الأخبار"));
        ok("a forgotten button's name goes", TaughtKeys.names(kept, TaughtKeys.parse("191:0=@none")).size() == 1);
        ok("a new button takes the first free number", TaughtKeys.names(kept, TaughtKeys.parse("191:0=@none,192:0=@none")).get("192:0").equals("#1"));
        ok("a long name is cut", TaughtKeys.cleanName(new String(new char[60]).replace('\0', 'x')).length() == TaughtKeys.NAME_MAX);

        // the key filter, TV by TV
        ok("allowed: Android 14", TaughtKeys.filterAllowed(34, true, false));
        ok("not allowed: Android 8 (no filter below 28)", !TaughtKeys.filterAllowed(26, true, false) && TaughtKeys.filterAllowed(28, true, false));
        ok("not allowed: TCL Android 11", !TaughtKeys.filterAllowed(30, RemoteButtons.filterSafe(RemoteButtons.TCL, 30), false) && TaughtKeys.filterAllowed(34, RemoteButtons.filterSafe(RemoteButtons.TCL, 34), false));
        ok("not allowed: any Xiaomi, by its maker or its brand", TaughtKeys.xiaomi("Xiaomi", "x") && TaughtKeys.xiaomi("x", "xiaomi") && TaughtKeys.xiaomi("x", "Redmi") && !TaughtKeys.xiaomi("TCL", "TCL")
            && !TaughtKeys.filterAllowed(34, true, true));
        ok("nothing taught: never a filter", !TaughtKeys.filterWanted(true, false, true, false, false) && !TaughtKeys.filterWanted(true, false, false, false, false) && !TaughtKeys.filterWanted(true, true, true, false, false));
        ok("taught: home and apps", TaughtKeys.filterWanted(true, false, true, true, false) && TaughtKeys.filterWanted(true, false, false, true, false));
        ok("taught on a weak TV: our home only", TaughtKeys.filterWanted(true, true, true, true, false) && !TaughtKeys.filterWanted(true, true, false, true, false));
        ok("teaching: for that time, where a filter may be", TaughtKeys.filterWanted(true, true, false, false, true) && !TaughtKeys.filterWanted(false, false, true, true, true));
        ok("over apps", TaughtKeys.overApps(true, false, false) && !TaughtKeys.overApps(true, true, false) && TaughtKeys.overApps(true, true, true) && !TaughtKeys.overApps(false, false, true));

        // one press
        TaughtKeys.Press p = new TaughtKeys.Press();
        ok("a press acts once, its repeats and release are eaten", p.decide(true, 190, 5, 0, 0, 0, 0) == TaughtKeys.ACT && p.decide(true, 190, 5, 0, 1, 50, 0) == TaughtKeys.EAT && p.holding()
            && p.decide(true, 190, 5, 1, 0, 90, 0) == TaughtKeys.EAT && !p.holding());
        ok("another key passes, held or not", p.decide(false, 21, 105, 0, 0, 100, 0) == TaughtKeys.PASS && p.decide(false, 21, 105, 1, 0, 110, 0) == TaughtKeys.PASS);
        ok("a release alone passes", p.decide(true, 190, 5, 1, 0, 120, 0) == TaughtKeys.PASS);
        ok("the next press acts again", p.decide(true, 190, 5, 0, 0, 200, 0) == TaughtKeys.ACT);
        ok("a burst is one press", p.decide(true, 190, 5, 0, 0, 210, 500) == TaughtKeys.EAT && p.decide(true, 190, 5, 0, 0, 900, 500) == TaughtKeys.ACT);

        // YouTube and Netflix of a remote nobody has read
        ok("BUTTON_3 is YouTube, BUTTON_4 Netflix", "com.google.android.youtube.tv".equals(KeyApps.referenceOwn(true, 190, false)) && "com.netflix.ninja".equals(KeyApps.referenceOwn(true, 191, false)));
        ok("never a gamepad's, never another key, never when off", KeyApps.referenceOwn(true, 190, true) == null && KeyApps.referenceOwn(true, 191, true) == null && KeyApps.referenceOwn(true, 192, false) == null
            && KeyApps.referenceOwn(false, 190, false) == null);
        ok("listened for only on such a TV, our home the person's, no stock home, a safe filter, not weak", KeyApps.referenceWanted(true, true, false, true, false) && !KeyApps.referenceWanted(false, true, false, true, false)
            && !KeyApps.referenceWanted(true, false, false, true, false) && !KeyApps.referenceWanted(true, true, true, true, false) && !KeyApps.referenceWanted(true, true, false, false, false)
            && !KeyApps.referenceWanted(true, true, false, true, true));
    }
}
