package sa.urtv.home.setup;

import java.util.ArrayList;
import java.util.List;

/** tests/setup_end_test.py: what the setup's end page says, on a plain JVM (EndFacts, SetupRunner.endOf). */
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
        // R-1385: the page is built by the same rule its once-a-second look asks; {rebuilds in 60 looks at the same facts} for each kind of TV
        StringBuilder loop = new StringBuilder();
        for (int i = 0; i < 32; i++) {
            EndFacts x = f((i & 1) != 0, (i & 2) != 0, (i & 4) != 0, (i & 8) != 0, false).open((i & 16) != 0);
            boolean page = EndFacts.left((i & 16) != 0, (i & 1) != 0, (i & 2) != 0); int other = 0, built = 0;
            for (int n = 0; n < 60; n++) { other = x.other(page, other); if (other >= EndFacts.TWICE) { built++; other = 0; page = x.left(); } }
            loop.append(built);
        }
        System.out.println("loop " + loop);
        EndFacts on = f(true, true, false, true, false).open(true), off = f(true, true, true, true, true).open(false);
        System.out.println("turned " + off.other(true, 0) + " " + off.other(true, off.other(true, 0)) + " " + on.other(true, off.other(true, 0)) + " " + EndFacts.TWICE);
        int m = 9; m = f(true, true, true, true, true).missed(m);
        System.out.println("back " + m);
        System.out.println("webview " + SetupEngine.asksWebView(a[0]) + " " + SetupEngine.asksWebView(a[1]) + " " + SetupEngine.asksWebView(null));   // the engine's own two reasons
        SetupRunner.State ok = SetupRunner.State.DONE, no = SetupRunner.State.FAILED, left = SetupRunner.State.SKIPPED;
        System.out.println("ends " + end(ok, ok, ok) + " " + end(ok, no, ok) + " " + end(no, no, ok) + " " + end(ok, no, no) + " " + end(ok, no, left) + " " + end(ok, left, ok));
    }
}
