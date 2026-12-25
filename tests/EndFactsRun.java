package sa.urtv.home.setup;

import java.util.ArrayList;
import java.util.List;

/** tests/setup_end_test.py: what the setup's end page says, on a plain JVM (EndFacts, SetupRunner.endOf, WatchList.has). */
public final class EndFactsRun {
    private static EndFacts f(boolean named, boolean wanted, boolean bound, boolean extras, boolean on) { return new EndFacts(named, wanted, bound, extras, on, 0); }

    /** ours and stopped after n looks at the same facts */
    private static String after(EndFacts f, int n) { int m = 0; for (int i = 0; i < n; i++) m = f.missed(m); return f.ours(m) + "/" + f.stopped(m); }

    private static SetupRunner.Step step(String id, SetupRunner.State s) { SetupRunner.Step x = new SetupRunner.Step(id); x.state = s; x.reason = ""; return x; }

    private static String end(SetupRunner.State home, SetupRunner.State extras, SetupRunner.State tweaks) {
        List<SetupRunner.Step> l = new ArrayList<>();
        l.add(step("precheck", SetupRunner.State.DONE)); l.add(step("home", home)); l.add(step("extras", extras)); l.add(step("tweaks", tweaks));
        SetupRunner.End e = SetupRunner.endOf(SetupRunner.Kind.FULL, l);
        return (e.bad ? "bad" : "fine") + "/" + SetupRunner.DONE_TEXT.equals(e.text) + "/" + SetupRunner.left(l).size();
    }

    public static void main(String[] a) {
        System.out.println("android8 " + after(f(false, true, true, true, true), 1));
        System.out.println("android8-blink " + after(f(false, true, false, true, true), 3));
        System.out.println("android8-stopped " + after(f(false, true, false, true, true), 12));
        System.out.println("android8-off " + after(f(false, true, false, true, false), 12) + " " + after(f(false, true, false, true, false), 1));
        System.out.println("stock " + after(f(false, false, false, true, false), 60) + " " + after(f(false, false, true, true, true), 60));
        System.out.println("named-blink " + after(f(true, true, false, true, true), 3));
        System.out.println("named-stopped " + after(f(true, true, false, true, true), 12));
        System.out.println("named-not-needed " + after(f(true, true, false, true, false), 60));
        System.out.println("no-addon " + after(f(true, true, false, false, false), 60));
        int m = 9; m = f(true, true, true, true, true).missed(m);
        System.out.println("back " + m);
        System.out.println("webview " + SetupEngine.asksWebView(a[0]) + " " + SetupEngine.asksWebView(a[1]) + " " + SetupEngine.asksWebView(null));   // the engine's own two reasons
        SetupRunner.State ok = SetupRunner.State.DONE, no = SetupRunner.State.FAILED, left = SetupRunner.State.SKIPPED;
        System.out.println("ends " + end(ok, ok, ok) + " " + end(ok, no, ok) + " " + end(no, no, ok) + " " + end(ok, no, no) + " " + end(ok, no, left) + " " + end(ok, left, ok));
        String s = "sa.urtv.extras/sa.urtv.home.ExtrasA11yService", other = "a.b/.C";
        System.out.println("list " + WatchList.has(other + ":" + s, s) + " " + WatchList.has(other, s) + " " + WatchList.has(null, s) + " " + WatchList.has("null", s) + " " + WatchList.has("a.b/a.b.C", other) + " " + WatchList.has("a.b/.C:x.y/.Z", "x.y/x.y.Z"));
    }
}
