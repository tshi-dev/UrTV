#!/usr/bin/env python3
"""R-1800..R-1807: which release an update comes from while the home came by the beta's link, how often it is asked, and when the bar counts as seen. The home's real classes run on a
JVM over a pretend TV and pretend releases (tests/UpdateSourceRun.java); the pieces inside PhoneUpdater and MainActivity are cut out of the source as they stand.

    python3 tests/update_source_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def method(src, head):
    """a whole method, from its first line to its closing brace"""
    at = src.index(head)
    one = src[at:src.index("\n", at)]
    return one if re.sub(r"\s*//.*$", "", one).endswith("}") and one.count("{") == one.count("}") else src[at:src.index("\n    }\n", at) + 6]


pu = (HOME / "phone/PhoneUpdater.java").read_text(encoding="utf-8")
main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
prep = method(pu, "    private static void prepare(")
pick = prep[prep.index("        clearReady();\n") + len("        clearReady();\n"):prep.index("        releaseBase = base;")]
nudge = method(main, "    private void updateHomeNudge(boolean takeFocus) {")
lines = nudge.split("\n")


def lines_with(*words):
    return "\n".join(next(l for l in lines if w in l) for w in words)


shows = nudge[nudge.index("        nudge.setVisibility(!show"):]
shows = shows[:shows.index("        if (couch != null)")]
STUBS = {
    "android/content/Context": """package android.content; public class Context { public static final int MODE_PRIVATE = 0;
  public SharedPreferences getSharedPreferences(String n, int m) { return new SharedPreferences(n); } public String getPackageName() { return "sa.urtv.home"; }
  public Context getApplicationContext() { return this; } public ContentResolver getContentResolver() { return new ContentResolver(); } }""",
    "android/content/ContentResolver": """package android.content; public class ContentResolver { public android.database.Cursor query(android.net.Uri u, String[] a, String b, String[] c, String d) { return new android.database.Cursor(); } }""",
    "android/database/Cursor": """package android.database; public class Cursor implements AutoCloseable { public boolean moveToFirst() { return true; } public int getColumnIndex(String s) { return 0; }
  public String getString(int i) { return sa.urtv.home.Tv.word; } public void close() { } }""",
    "android/net/Uri": "package android.net; public class Uri { public static Uri parse(String s) { return null; } }",
    "android/os/SystemClock": "package android.os; public class SystemClock { public static long elapsedRealtime() { return sa.urtv.home.Tv.up; } public static long uptimeMillis() { return sa.urtv.home.Tv.up; } }",
    "android/view/View": "package android.view; public class View { public static final int VISIBLE = 0, INVISIBLE = 4, GONE = 8; int v = GONE; public int getVisibility() { return v; } public void setVisibility(int w) { v = w; } }",
    "android/content/SharedPreferences": """package android.content; import sa.urtv.home.Tv; public class SharedPreferences { final String n; SharedPreferences(String n) { this.n = n + "/"; }
  Object of(String k, Object d) { synchronized (Tv.numbers) { Object v = Tv.numbers.get(n + k); return v == null ? d : v; } }
  public long getLong(String k, long d) { return ((Number) of(k, d)).longValue(); } public int getInt(String k, int d) { return ((Number) of(k, d)).intValue(); }
  public boolean getBoolean(String k, boolean d) { return (Boolean) of(k, d); } public String getString(String k, String d) { return (String) of(k, d); } public boolean contains(String k) { return of(k, null) != null; }
  public Editor edit() { return new Editor(); }
  public class Editor { public Editor put(String k, Object v) { synchronized (Tv.numbers) { Tv.numbers.put(n + k, v); } return this; } public Editor remove(String k) { synchronized (Tv.numbers) { Tv.numbers.remove(n + k); } return this; }
    public Editor putLong(String k, long v) { return put(k, v); } public Editor putInt(String k, int v) { return put(k, v); } public Editor putBoolean(String k, boolean v) { return put(k, v); } public void apply() { } } }""",
    "sa/urtv/home/Tv": """package sa.urtv.home; import java.util.*; public class Tv { public static Map<String, Integer> apps = new java.util.concurrent.ConcurrentHashMap<>(); public static Map<String, Object> numbers = new HashMap<>();
  public static String word; public static long up, now; public static volatile int packageAsks;
  static void reset() { apps.clear(); numbers.clear(); word = "latest"; up = 100_000; now = 1_800_000_000_000L; packageAsks = 0; } }""",
    "sa/urtv/home/Hub": """package sa.urtv.home; import java.util.*; public class Hub { public static List<String> asked = Collections.synchronizedList(new ArrayList<>()); static Set<String> files = new HashSet<>(), down = new HashSet<>();
  static Map<String, Integer> builds = new HashMap<>(); static int page, read;
  static void reset() { asked.clear(); files.clear(); down.clear(); builds.clear(); page = 9; read = 0; }
  static void build(String tag, int b) { if (b > 0) builds.put(tag, b); else builds.remove(tag); }
  /** {status, body} or null: no answer */
  public static Object[] get(String url) { String f = url.replaceAll("^.*/download/", ""), tag = f.substring(0, f.indexOf('/')); asked.add(f); if (down.contains(tag)) return null;
    if (f.endsWith("version.txt")) return builds.containsKey(tag) ? new Object[] {200, "3." + builds.get(tag) + "\\n"} : new Object[] {404, "no"};
    return files.contains(f) && builds.containsKey(tag) ? new Object[] {206, "x"} : new Object[] {404, null}; } }""",
    "sa/urtv/home/Net": """package sa.urtv.home; import java.util.*; import java.io.IOException; final class Net {
  static final class Reply { final int status; final byte[] body; final Map<String, String> headers = new HashMap<>(); Reply(int s, String t) { status = s; body = t.getBytes(); } String text() { return new String(body); } }
  static Reply get(String url, Map<String, String> h, int r, int d, int max) throws IOException { Object[] a = Hub.get(url); if (a == null) throw new IOException("down"); String t = a[1] == null ? "x".repeat(Hub.page) : (String) a[1];
    Hub.read += a[1] == null ? t.length() : 0; if (t.length() > max) throw new IOException("too big"); return new Reply((Integer) a[0], t); }
  static int status(String url, Map<String, String> h, int r, int d) throws IOException { Object[] a = Hub.get(url); if (a == null) throw new IOException("down"); return (Integer) a[0]; } }""",
    "sa/urtv/home/S": """package sa.urtv.home; public class S { public static String t(String s, Object... a) { return a.length == 0 ? s : String.format(s, a); } }""",
    "sa/urtv/home/PlayerUpdate": "package sa.urtv.home; class PlayerUpdate { static boolean redirectOk(String s) { return s != null; } }",
    "sa/urtv/home/PhoneApps": "package sa.urtv.home; public class PhoneApps { public static boolean saverIsOurs(android.content.Context c) { return true; } }",
    "sa/urtv/home/ZoneFix": "package sa.urtv.home; class ZoneFix { static java.util.TimeZone tvZone() { return java.util.TimeZone.getTimeZone(\"UTC\"); } }",
    "sa/urtv/home/BuildConfig": "package sa.urtv.home; public class BuildConfig { public static final int VERSION_CODE = 1; }",   # this home's own build is the TV's, as for the others
    "sa/urtv/home/tilawah/MusicService": "package sa.urtv.home.tilawah; public class MusicService { public static boolean carryOurPlaying() { return false; } }",
    "sa/urtv/home/tilawah/NowPlaying": "package sa.urtv.home.tilawah; public class NowPlaying { public static boolean adhanLive() { return false; } }",
}
STUBS["sa/urtv/home/phone/PhoneUpdater"] = """package sa.urtv.home.phone; import android.content.Context; import sa.urtv.home.*; import java.util.*; public class PhoneUpdater {
  static class Version { String text; int code; boolean reached; }
  static Version readVersion(String url) { Version v = new Version(); Object[] a = Hub.get(url); if (a == null) return v; v.reached = true; v.code = (Integer) a[0]; v.text = v.code == 200 ? (String) a[1] : null; return v; }
  static long sizeOf(String url) { Object[] a = Hub.get(url); return a == null ? -1 : (Integer) a[0] == 404 ? UpdateRules.MISSING : 5; }
  public static long installedCode(Context c, String pkg) { Tv.packageAsks++; Integer k = Tv.apps.get(pkg); return k == null ? -1 : k; }
  public static boolean isBusy() { return false; } public static boolean confirmKnown() { return false; }
  public static void say(Context c, int build) { c.getSharedPreferences(BETA_PREFS, 0).edit().putInt("declined", build).apply(); }
  public static void newProcess() { try { for (Object[] f : new Object[][] {{"known", null}, {"linked", false}, {"official", 0}, {"out", Collections.emptySet()}}) try { java.lang.reflect.Field x = UpdateChannel.class.getDeclaredField((String) f[0]); x.setAccessible(true); x.set(null, f[1]); } catch (NoSuchFieldException older) { }
    java.lang.reflect.Field one = Class.forName("sa.urtv.home.UpdateFinish").getDeclaredField("asked"); one.setAccessible(true); one.set(null, false);
    UpdateChannel.read(new Context()); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); } }
  private static final String BETA_PREFS = "beta_update";
""" + "\n".join(method(pu, h) for h in ("    private static int builtOf(", "    public static int betaDeclined(", "    static void declineOver(", "    private static Set<String> missingOptional(")) + """
  public static String pick(Context c) {
""" + pick + """
    return (UpdateRules.BETA_BASE.equals(base) ? "beta " : UpdateRules.NEXT_BASE.equals(base) ? "next " : "latest ") + builtOf(ver); } }"""
STUBS["sa/urtv/home/Strip"] = """package sa.urtv.home; import android.view.View; import android.os.SystemClock; class Strip extends android.content.Context {
  View nudge = new View(); Object couch; int scrollY; boolean resumed = true, over, nudgeIsUpdate, nudgeIsFinish, nudgeIsLost; int[] nudgeBeside = new int[4]; final HomeNudgeRule.Read lostRead = new HomeNudgeRule.Read();
  class Scroll { int getScrollY() { return scrollY; } } Scroll scroll = new Scroll();
  static int dp(int k) { return k; } void wireNudge() { }
  static class Words { boolean focus; String text = ""; boolean hasFocus() { return focus; } CharSequence getText() { return text; } } final Words nudgeCard = new Words(), nudgeLater = new Words(); long nudgeFreshAt;   // R-1829, R-1835: the bar's two buttons (the rule itself: home_cards_test)
  void lineAway(int y) { }   // R-1755: the cleaning's line, tests/tv_clean_test.py
  public String toString() { return "update " + nudgeIsUpdate + ", finish " + nudgeIsFinish + ", " + nudge.getVisibility(); }
  void scroll(int y) { scrollY = y; nudgeAway(y); }
  Object whatsNewPage; long keyAt; boolean hasWindowFocus() { return true; } void updateHomeNudge(boolean f) { tick(); }
  static class Handler { void removeCallbacks(Runnable r) { } void postDelayed(Runnable r, long ms) { } } final Handler handler = new Handler();   // the time itself: look()
  void look() { cardLook(); }
  void leave() { resumed = false; cardLook(); """ + next(l.strip() for l in main.split("\n") if "UpdateFinish.left(" in l) + """ updateCardOnScreen = -1; }
""" + "\n".join(l.replace("private static long", "private long") for l in main.split("\n") if re.match(r"    private (static long updateCard\w+ = -1|long updateCard\w+ = -1|final HomeNudgeRule.Read cardRead|boolean cardCounted|final Runnable cardLater)\b", l)) + "\n" + "\n".join(method(main, h) for h in ("    private boolean nudgeBelow(", "    private void nudgeAway(", "    private void lostSeen(", "    private boolean updateStripOn(", "    private void updateSeen(", "    private void cardLook(", "    private void cardCount(")) + """
  UpdateNotice.Card finishCard(UpdateNotice.Card card, long nowMs) { String left = UpdateFinish.line(this, nowMs); nudgeIsFinish = left != null; return nudgeIsFinish ? new UpdateNotice.Card(left, updateCardOnScreen) : card; }
  void tick() { resumed = true; long nowMs = Tv.now;
""" + lines_with("boolean was = nudge", "final String asked = ", "final boolean lostWas = ") + "\n" + lines_with("lostRead.look(false", "UpdateFinish.onScreen(this, false", "cardRead.look(false") + """
    if (over) { nudge.setVisibility(View.GONE); return; }
    UpdateNotice.Card card = finishCard(UpdateNotice.card(this, updateCardOnScreen, nowMs), nowMs); boolean askUpdate = card != null, show = askUpdate;
""" + lines_with("updateCardDue = ", "nudgeIsUpdate = askUpdate;") + "\n" + shows + " } }"

REAL = ["UpdateNotice", "UpdateFinish", "UpdateNoticeRule", "ReleaseBuild", "AskOnce", "ExtrasWords", "HomeNudgeRule", "phone/UpdateChannel", "phone/UpdateSource", "phone/UpdateRules", "phone/UpdateOrder"]
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        files = [ROOT / "tests/UpdateSourceRun.java"]
        for name, text in STUBS.items():
            p = Path(tmp) / "src" / (name + ".java")
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(text, encoding="utf-8")
            files.append(p)
        for name in REAL:   # the home's own clock is the pretend TV's
            p = Path(tmp) / "src/sa/urtv/home" / (name + ".java")
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text((HOME / (name + ".java")).read_text(encoding="utf-8").replace("System.currentTimeMillis()", "sa.urtv.home.Tv.now"), encoding="utf-8")
            files.append(p)
        strip = Path(tmp) / "src/sa/urtv/home/Strip.java"
        strip.write_text(strip.read_text(encoding="utf-8").replace("System.currentTimeMillis()", "Tv.now"), encoding="utf-8")
        r = subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-d", tmp + "/out", *map(str, files)], capture_output=True, text=True)
        check("the home's classes compile over the pretend TV", r.returncode == 0, r.stderr[-1800:])
        if r.returncode == 0:
            run = subprocess.run(["java", "-cp", tmp + "/out", "sa.urtv.home.UpdateSourceRun"], capture_output=True, text=True, timeout=60)
            for line in run.stdout.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every case ran", "ALL PASS" in run.stdout or "FAILED " in run.stdout, run.stdout[-300:] + run.stderr[-900:])
else:
    print("SKIP: no javac")
sys.exit(1 if failed else 0)
