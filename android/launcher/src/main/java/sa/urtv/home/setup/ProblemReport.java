package sa.urtv.home.setup;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 4.4 (the owner, 23 Dec 2026: «have our installer send us any issue that happened in detail so we can fix it… approved first»): when a setup fails, stops or is cut, its details go to our
 * own small service (docs/PROBLEM-REPORTS.md), only after the person said yes to it, once, before the first setup. What it says is SetupReport's own lines (the TV, the steps and their times, the
 * checks), which step went wrong and in which words of ours. Never: a name, an address, the network, a person's apps. No Android in here: tests/ProblemReportRun.java.
 */
final class ProblemReport {
    private ProblemReport() { }

    /** the answer («yes» / «no»; nothing: not asked yet), the one waiting to go (its number, then its text), the last that went («number day what») */
    static final String CHOICE = "report-choice.txt", WAITING = "problem.txt", SENT = "problem-sent.txt";
    static final int MOST = 12_000;

    static boolean asked(SetupEngine.Store s) { String c = s.get(CHOICE); return c != null && c.trim().matches("yes|no"); }
    static boolean allowed(SetupEngine.Store s) { String c = s.get(CHOICE); return c != null && c.trim().equals("yes"); }
    /** «no» also throws away what waits. The choice first; on a full disk the old «yes» goes with its file (R-626) */
    static void choose(SetupEngine.Store s, boolean yes) throws IOException {
        if (yes) { s.put(CHOICE, "yes\n"); return; }
        try { s.put(CHOICE, "no\n"); } catch (IOException full) { s.drop(CHOICE); }
        try { s.put(WAITING, ""); } catch (IOException full) { s.drop(WAITING); }
    }

    /** what went wrong in a run that ended, one line each; empty when nothing did (the person's own «إلغاء» and a plan not started are nothing) */
    static String wrong(SetupRunner.End e, List<SetupRunner.Step> steps, HomeTrust.State trial, String crash) {
        StringBuilder b = new StringBuilder();
        for (SetupRunner.Step s : steps) if (s.state == SetupRunner.State.FAILED) b.append("- failed ").append(s.id).append(": ").append(clean(s.reason)).append('\n');
        if (trial == HomeTrust.State.FAILED) b.append("- the remote's trial did not pass\n");
        if (e != null && e.bad && !SetupRunner.CANCELLED_TEXT.equals(e.text)) {
            String at = "";
            for (SetupRunner.Step s : steps) if (s.state == SetupRunner.State.RUNNING) at = " in " + s.id;
            b.append("- ended").append(at).append(": ").append(clean(e.text)).append('\n');
        }
        if (crash != null && !crash.isEmpty()) b.append("- error: ").append(clean(crash)).append('\n');
        return b.toString();
    }

    /** the step a run was in when our app was closed under it: steps.log ends with its start, and nothing runs now; empty otherwise */
    static String cutIn(SetupEngine.Store s) {
        String log = s.get(SetupReport.STEPS);
        if (log == null || !SetupRunner.resumable(s)) return "";
        String[] l = log.trim().split("\n");
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\S+ \\S+ start ([a-z0-9-]+)").matcher(l[l.length - 1]);
        return m.matches() ? m.group(1) : "";
    }

    /** where our own code broke: the kind of error and our own lines, never its message (it may quote the TV) */
    static String crash(Throwable t) {
        StringBuilder b = new StringBuilder(t.getClass().getName());
        int n = 0;
        for (StackTraceElement x : t.getStackTrace()) if (x.getClassName().startsWith("sa.urtv.") && n++ < 4) b.append(" < ").append(x.getClassName().substring(8)).append('.').append(x.getMethodName()).append(' ').append(x.getLineNumber());
        return b.toString();
    }

    /** one line, without anything that looks like an address, a mail or a file of the person's */
    static String clean(String t) {
        String s = (t == null ? "" : t).replaceAll("[\\r\\n\\t]+", " ")
            .replaceAll("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+", "(mail)")
            .replaceAll("\\b\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?\\b", "(address)")
            .replaceAll("(?i)\\b[0-9a-f]{1,4}(:[0-9a-f]{0,4}){3,7}\\b", "(address)")
            .replaceAll("/(sdcard|storage)/\\S+", "(file)");
        return s.length() > 380 ? s.substring(0, 380) : s;
    }

    /** the report's lines that name what is Home and the screensaver: ours, one we know, or «another app» (it may be one the person installed) */
    static String unnamed(String line) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(Home|Home role|Screensaver): ([^;]*)(;.*)?").matcher(line);
        if (!m.matches() || m.group(2).equals("?")) return line;
        String what = m.group(2).trim(), pkg = what.split("/")[0], cls = what.contains("/") ? what.substring(what.indexOf('/') + 1) : null, word;
        if (m.group(1).equals("Screensaver")) word = pkg.equals(SetupEngine.SAVER) ? "ours" : what.isEmpty() || what.equals("null") ? "none" : "another app";
        else word = sa.urtv.home.RoleBootRule.holderWord(pkg, cls == null ? "" : cls.startsWith(".") ? pkg + cls : cls, SetupEngine.SELF);
        return m.group(1) + ": " + word + (m.group(3) == null ? "" : m.group(3));
    }

    /** the whole text: SetupReport's own report when this run reached it, else the TV and the steps; then what went wrong. Every line passes SetupReport.restrict. */
    static String text(SetupEngine.Store s, String wrong, String tv, String appVersion, long now, boolean whole) {
        StringBuilder b = new StringBuilder("UrTV problem report, " + new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date(now)) + ", UrTV " + appVersion + "\n\n");
        String done = whole ? s.get(SetupReport.FILE) : null;
        if (done != null && done.contains("\nTV: ")) for (String l : done.substring(done.indexOf("\nTV: ") + 1).split("\n")) { if (!l.startsWith("Extras: ")) b.append(unnamed(l)).append('\n'); }   // which apps of ours the person took is theirs to say
        else {
            b.append("TV: ").append(clean(tv)).append("\n\nSteps, minutes:seconds:\n");
            for (String l : SetupReport.steps(s.get(SetupReport.STEPS))) b.append(l).append('\n');
            HomeTrust t = HomeTrust.read(s.get(HomeTrust.DEBT), s.get(HomeTrust.FILE), HomeTrust.of(HomeTrust.State.NONE));
            b.append(HomeTrust.reportLine(t, s.get(ShortStarts.FILE))).append('\n').append(HomeLost.parse(s.get(HomeLost.FILE)).reportLine()).append('\n').append(StockState.reportLine(s.get(StockState.FILE))).append('\n');
        }
        String text = SetupReport.restrict(b.append('\n').append(wrong).toString());
        int head = text.indexOf('\n') + 1;   // the service takes nothing without it
        return text.length() > MOST ? text.substring(0, head) + text.substring(text.length() - MOST + head) : text;   // what went wrong is at its end
    }

    /** kept until it is sent; the same trouble of the same day is sent once. False: nothing to send. */
    static boolean keep(SetupEngine.Store s, String wrong, String text, String number, long now) throws IOException {
        if (wrong.isEmpty() || !allowed(s)) return false;
        String mark = now / 86_400_000L + " " + Integer.toHexString(wrong.hashCode()), last = s.get(SENT);
        if (last != null && last.trim().endsWith(" " + mark)) return false;
        s.put(WAITING, number + " " + mark + "\n" + text);
        return true;
    }

    /** the one that waits: {its number, its text, the line kept once it went}; null when none does */
    static String[] waiting(SetupEngine.Store s) {
        String w = s.get(WAITING);
        int i = w == null ? -1 : w.indexOf('\n');
        if (i < 0 || !w.substring(0, i).matches("[0-9]{8} [0-9]+ [0-9a-f]+")) return null;
        return new String[] {w.substring(0, 8), w.substring(i + 1), w.substring(0, i)};
    }

    /** the service's answer: 204 it has it (now or from before), 400 and 413 it never will; anything else waits for the next opening of the setup */
    static void answered(SetupEngine.Store s, String[] sent, int code) throws IOException {
        String[] now = waiting(s);
        if (now == null || !now[2].equals(sent[2]) || code != 204 && code != 400 && code != 413) return;
        if (code == 204) s.put(SENT, sent[2] + "\n");
        s.put(WAITING, "");
    }

    /** the number to tell us, of the last one that arrived; empty when none did */
    static String number(SetupEngine.Store s) { String l = s.get(SENT); return l != null && l.matches("[0-9]{8} [\\s\\S]*") ? l.substring(0, 8) : ""; }

    static String body(String number, String text) {
        StringBuilder b = new StringBuilder("{\"v\":1,\"id\":\"").append(number).append("\",\"t\":\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '\n') b.append("\\n");
            else if (c < ' ' || Character.isSurrogate(c)) b.append(' ');
            else b.append(c);
        }
        return b.append("\"}").toString();
    }
}
