package sa.urtv.home.setup;

import java.util.*;

/** tests/problem_report_test.py */
public final class ProblemReportRun {
    static final class Mem implements SetupEngine.Store {
        final Map<String, String> m = new HashMap<>();
        public String get(String n) { return m.get(n); }
        boolean full;
        public void put(String n, String t) throws java.io.IOException { if (full) throw new java.io.IOException("no space"); m.put(n, t); }
        public void drop(String n) { m.remove(n); }
    }
    static void p(String k, Object v) { System.out.println(k + "=" + String.valueOf(v).replace("\n", "|")); }
    static SetupRunner.Step step(String id, SetupRunner.State s, String why) { SetupRunner.Step x = new SetupRunner.Step(id); x.state = s; x.reason = why; return x; }

    static double lum(int c) { double[] v = new double[3]; for (int i = 0; i < 3; i++) { double x = (c >> (16 - 8 * i) & 255) / 255.0; v[i] = x <= 0.03928 ? x / 12.92 : Math.pow((x + 0.055) / 1.055, 2.4); } return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2]; }
    static double contrast(int a, int b) { double x = lum(a), y = lum(b); return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05); }

    public static void main(String[] a) throws Exception {
        final long now = 1_766_500_000_000L;
        SetupRunner.End good = new SetupRunner.End("تم", false), bad = new SetupRunner.End("انقطع الاتصال بـ 203.0.113.20:5555", true), cancelled = new SetupRunner.End(SetupRunner.CANCELLED_TEXT, true);
        List<SetupRunner.Step> fine = Arrays.asList(step("precheck", SetupRunner.State.DONE, "")), broke = Arrays.asList(step("precheck", SetupRunner.State.DONE, ""), step("grants", SetupRunner.State.FAILED, "رفض\nme@mail.com fe80:1:2:3::4 /sdcard/x.jpg"));
        p("good", ProblemReport.wrong(good, fine, HomeTrust.State.PASSED, null));
        p("cancelled", ProblemReport.wrong(cancelled, fine, HomeTrust.State.NONE, null));
        String wrong = ProblemReport.wrong(bad, broke, HomeTrust.State.FAILED, ProblemReport.crash(new IllegalStateException("secret words")));
        p("wrong", wrong);
        Mem s = new Mem();
        p("asked", ProblemReport.asked(s) + " " + ProblemReport.allowed(s));
        p("notAsked", ProblemReport.keep(s, wrong, "x", "12345678", now) + " " + s.get(ProblemReport.WAITING));
        ProblemReport.choose(s, false);
        p("no", ProblemReport.asked(s) + " " + ProblemReport.allowed(s) + " " + ProblemReport.keep(s, wrong, "x", "12345678", now));
        ProblemReport.choose(s, true);
        s.put(SetupReport.STEPS, "2026-12-23 10:00:00 start precheck\n2026-12-23 10:00:05 done precheck\n2026-12-23 10:00:05 start grants\n2026-12-23 10:00:09 failed grants (رفض)\n");
        String text = ProblemReport.text(s, wrong + "free words of nobody\n", "TCL 55 (g10), Android 11 (SDK 30), firmware X", "4.4 (build 1)", now, false);
        p("text", text);
        s.put(SetupReport.FILE, "UrTV setup report, 2026-12-23, UrTV 4.4\n\nTV: TCL whole\nExtras: TV Bro yes, SmartTube no\nScreensaver: x.person/.Dream\nHome: org.person.home/.Main\nHome switch: none\n");
        p("whole", ProblemReport.text(s, wrong, "TCL", "4.4", now, true));
        p("kept", ProblemReport.keep(s, wrong, text, "12345678", now));
        String[] w = ProblemReport.waiting(s);
        p("waiting", w[0] + " " + w[1].equals(text));
        p("body", ProblemReport.body("12345678", "a\"b\\c\n\u0001d"));
        ProblemReport.answered(s, w, 404); ProblemReport.answered(s, w, 429); p("later", ProblemReport.waiting(s) != null);
        ProblemReport.answered(s, w, 204); p("sent", ProblemReport.waiting(s) + " " + ProblemReport.number(s));
        p("again", ProblemReport.keep(s, wrong, text, "22222222", now) + " " + ProblemReport.keep(s, wrong, text, "22222222", now + 86_400_000L) + " " + ProblemReport.keep(s, wrong + "- more\n", text, "33333333", now));
        ProblemReport.answered(s, w, 204); p("newer", ProblemReport.waiting(s)[0]);
        ProblemReport.choose(s, false); p("off", ProblemReport.waiting(s));
        p("long", ProblemReport.text(s, String.join("", Collections.nCopies(400, "- " + String.join("", Collections.nCopies(100, "x")) + "\n")) + "- last\n", "T", "4", now, false).length());
        p("longHead", ProblemReport.text(s, String.join("", Collections.nCopies(400, "- " + String.join("", Collections.nCopies(100, "x")) + "\n")) + "- last\n", "T", "4", now, false).replaceAll("(?s)^(UrTV problem report, )[^\n]*\n.*(- last\n)$", "$1$2"));
        p("names", String.join(";", ProblemReport.unnamed("Home: sa.urtv.home/.MainActivity"), ProblemReport.unnamed("Home: com.google.android.tvlauncher/.MainActivity"), ProblemReport.unnamed("Home: ?"),
            ProblemReport.unnamed("Screensaver: sa.urtv.screensaver/.ScreenDream"), ProblemReport.unnamed("Screensaver: null"), ProblemReport.unnamed("- Home: free")));
        Mem f = new Mem(); ProblemReport.choose(f, true); ProblemReport.keep(f, wrong, text, "12345678", now); f.full = true; ProblemReport.choose(f, false);
        p("full", ProblemReport.allowed(f) + " " + ProblemReport.waiting(f));
        double box = 99, old = 99;   // the tick box on the focus fill: its line and its tick, over every look's own fill (GlassStyle)
        for (String look : sa.urtv.home.GlassStyle.LOOKS) for (boolean light : new boolean[] {false, true}) {
            sa.urtv.home.GlassStyle.Look l = sa.urtv.home.GlassStyle.of(look, light);
            int fill = sa.urtv.home.GlassStyle.over(l.focus, l.dialog | 0xFF000000);
            box = Math.min(box, Math.min(contrast(l.onFocus, fill), contrast(l.onFocus, l.focus | 0xFF000000))); old = Math.min(old, Math.min(contrast(l.sub, fill), contrast(l.accent, fill)));
        }
        p("box", box >= 3); p("boxOld", old >= 3);
        Mem c = new Mem(); c.put(SetupReport.STEPS, "2026-12-23 10:00:05 start grants\n");
        p("cutNothing", ProblemReport.cutIn(c));
        c.put(SetupRunner.STATE_FILE, "kind=FULL\nat=grants\nphase=started\ntime=" + System.currentTimeMillis() + "\n"); p("cut", ProblemReport.cutIn(c));
        c.put(SetupReport.STEPS, "2026-12-23 10:00:05 start grants\n2026-12-23 10:00:06 done grants\n"); p("cutDone", ProblemReport.cutIn(c));
    }
}
