#!/usr/bin/env python3
"""R-1851 to R-1855: what the setup's end, the way to USB debugging, the factory page and «ثبّت الجزء الثاني» say. The pieces with a choice in them (how many things did not finish,
which menu, the names of the apps) are cut out of the real files and run.   python3 tests/setup_words_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path
ROOT = Path(__file__).resolve().parent.parent
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok


read = lambda p: (H / p).read_text(encoding="utf-8")
part = lambda s, head: s[s.index(head):].split("\n    }\n")[0] + "\n    }\n"
act, fac, way, inst, trial, run = (read(p) for p in ("setup/SetupActivity.java", "setup/FactoryActivity.java", "setup/DevWay.java", "InstallSaverActivity.java", "setup/TrialActivity.java", "setup/SetupRunner.java"))
shown = lambda src: [x for x in re.findall(r'S\.[tn]\("((?:[^"\\]|\\.)*)"', src)]
facts, details = part(act, "private void facts("), part(act, "private void doneDetails(")
check("R-1851: a setup that stopped at its checks says it did not get to the screensaver, before any other reason", 0 < facts.index("SetupRunner.gate(s.id) && s.state != SetupRunner.State.DONE") < facts.index('before ? S.t("ما وصلنا لها")') < facts.index("asksWebView("))
check("R-1851: the end's path to Developer options is this TV's own menu, by the same rule as the steps at the start", "DevWay.system(DevWay.maker(" in details and "1. الإعدادات ← النظام ← خيارات المطوّر." in details)
check("R-1851: «تحذف تطبيق تلفزيونك» (the app, not the TV), and one gender for it", "تبي تحذف تطبيق تلفزيونك؟" in details and "تلفزيونك هي الشاشة" not in act + run)
check("R-1851: words of an undo that did not start do not send the person to «ابدأ», and the trial is not promised in two minutes", "ثم اضغط ابدأ" not in part(run, "static String friendly(").split("the TV did not come back")[0] and "معك كم دقيقة" in run)
check("R-1851: the trial says whose screen opens", "بتفتح لك شاشة تلفزيونك الجديدة" in trial)
check("R-1852: «كل الطرق» does not begin with the old menu alone", "الإعدادات ← النظام، وفي الأقدم تفضيلات الجهاز" in part(act, "private View usbPanel("))
said = shown(fac)
check("R-1853: no word of the factory page is a developer's", not [x for x in said if re.search(r"\badb\b|تصريحات|قائمة الخصائص", x)], [x for x in said if "adb" in x])
check("R-1853: no word of the setup's own lists on its pages", not [x for x in shown(act) if re.search("القائمة الآمنة|قائمة المجتمع|الميزات المحمية", x)])
check("R-1853: the page's counts are in the person's own digits", "Digits.init(this);" in part(fac, "protected void onCreate("))
pair = part(fac, "private void pairPage(")
check("R-1854: the pairing page says first that the TV is on no network; the network is asked off the screen's thread", 0 < pair.index("if (offline)") < pair.index("if (needAddon)") and "LanAddress" not in pair and fac.index("offline = LanAddress.find() == null") < fac.index("pairPage(needAddon, offline)"))
check("R-1855: «مو الحين» closes the page, beside the install button, which keeps the focus", inst.index("side.addView(button,") < inst.index('S.t("مو الحين")') < inst.index("later.setOnClickListener(v -> finish());") < inst.index("side.addView(later,") < inst.index("box.focusFirst(button);"))
if not shutil.which("javac"):
    print("SKIP the run: no javac here"); sys.exit(1 if failed else 0)
names = part(fac, "private String names(").replace("private String", "static String")
with tempfile.TemporaryDirectory() as tmp:
    t = Path(tmp)
    (t / "W.java").write_text("""package sa.urtv.home.setup;
import java.util.*;
public class W {
  static class S { static String t(String a, Object... o) { return String.format(a, o); } }
  static class PackageManager { static final int MATCH_DISABLED_COMPONENTS = 1; Object getApplicationInfo(String p, int f) throws Exception { if (p.equals("gone.app")) throw new Exception(); return p; }
    CharSequence getApplicationLabel(Object o) { return o.equals("com.a.home") ? "الشاشة الأصلية" : o.equals("com.b.tv") ? "Google TV" : o.equals("com.d.x") ? "com.d.x.Main" : (String) o; } }
  static String num(int n) { return "" + n; }
  static PackageManager getPackageManager() { return new PackageManager(); }
""" + part(act, "private static String leftLine(") + names + """
  public static void main(String[] a) throws Exception { java.io.PrintStream o = new java.io.PrintStream(System.out, true, "UTF-8");
    for (int n : new int[] {1, 2, 3, 10, 11, 12}) o.println(leftLine(n));
    o.println(names(Arrays.asList("com.a.home", "com.c.svc", "com.b.tv", "gone.app", "com.d.x")).replace("\\n", "|"));
    o.println(names(Arrays.asList("com.c.svc")).replace("\\n", "|")); o.println(names(new ArrayList<>()));
    o.println(DevWay.system("TCL", 30, false) + " " + DevWay.system("TCL", 28, false) + " " + DevWay.system("", 29, true));
    o.println(DevWay.NEW[2] + "|" + DevWay.OLD[2]); } }
""", encoding="utf-8")
    c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(t / "W.java"), str(H / "setup/DevWay.java")], capture_output=True, text=True)
    check("the pieces compile on their own", c.returncode == 0, c.stderr[-500:])
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.setup.W"], capture_output=True, text=True, encoding="utf-8").stdout.splitlines() if c.returncode == 0 else []
    if len(out) == 11:
        check("R-1851: the count: «شي واحد», «خطوتين», «٣ أشياء» to «١٠ أشياء», «١١ شي»", all(w in l for w, l in zip(("شي واحد ما تم", "خطوتين", "3 أشياء", "10 أشياء", "11 شي ما تم", "12 شي ما تم"), out)), out[:6])
        check("R-1853: the names are the apps' own; what has none is counted, and no package is shown", out[6] == "الشاشة الأصلية|Google TV|أجزاء من النظام بدون اسم: 3" and out[7] == "أجزاء من النظام بدون اسم: 1" and out[8] == "ما فيه شي يحتاج تعطيل", out[6:9])
        check("the menu's rule is the steps' own", out[9] == "true false true", out[9])
        check("R-1852: after the build number the steps say to go back one step", all(x.startswith("ارجع خطوة") for x in out[10].split("|")), out[10])
    else: check("every piece ran", False, out)
sys.exit(1 if failed else 0)
