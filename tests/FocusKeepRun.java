package sa.urtv.home;

/** For tests/home_focus_keep_test.py: FocusKeep.java on a plain JVM. Prints PASS/FAIL lines. */
public final class FocusKeepRun {
    static int failed;
    static void check(String name, boolean ok, String detail) {
        System.out.println((ok ? "PASS " : "FAIL ") + name + (ok ? "" : "  -> " + detail));
        if (!ok) failed++;
    }
    public static void main(String[] args) {
        check("the focused app is kept once the person has moved", "com.netflix.ninja".equals(FocusKeep.keep(true, "com.netflix.ninja", null)), FocusKeep.keep(true, "com.netflix.ninja", null));
        check("after Home (not moved yet): nothing kept, the first favourite as Home wants", FocusKeep.keep(false, "com.netflix.ninja", null) == null, FocusKeep.keep(false, "com.netflix.ninja", null));
        check("an app asked for (an edit, «إضافة إلى المفضلة») wins over the focused one", "com.a".equals(FocusKeep.keep(true, "com.b", "com.a")), FocusKeep.keep(true, "com.b", "com.a"));
        check("the focus on no app (a pill, the clock): nothing kept", FocusKeep.keep(true, null, null) == null, "");
        // R-768: after «تعديل التطبيقات» in a look with no apps grid the asked app has only a hidden tile
        check("an app of the hidden grid is not given the focus: the first favourite", FocusKeep.seen("com.a", false, false) == null, FocusKeep.seen("com.a", false, false));
        check("…with the grid on the home, or its tile in the row, it is", "com.a".equals(FocusKeep.seen("com.a", false, true)) && "com.a".equals(FocusKeep.seen("com.a", true, false)) && FocusKeep.seen(null, false, true) == null, "");
        // R-1023: the bar's question (an update beside the TV's own home: «تبي تلفزيونك يفتح على UrTV؟») and the row built again 3 s later
        check("a question in the bar that has the focus keeps it when the row is built again", FocusKeep.bar(true, false, true) && FocusKeep.bar(true, true, true), "");
        check("…the question about the home keeps it from the very first row too; any other line gives it to the first app of a start", FocusKeep.bar(true, true, false) && !FocusKeep.bar(true, false, false), "");
        check("…and without the focus in the bar nothing changes", !FocusKeep.bar(false, true, true) && !FocusKeep.bar(false, false, false), "");
        System.exit(failed == 0 ? 0 : 1);
    }
}
