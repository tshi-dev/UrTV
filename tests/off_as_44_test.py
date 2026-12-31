#!/usr/bin/env python3
"""4.5: the home and the screensaver as one screen (R-1450) and «تنظيف التلفزيون» (R-1540) join 4.4. A TV updated from 4.4 where nothing was chosen stays as it was: the move is a
setting that is off (R-1692), the home's cleaning button, the setup's box and the last way are empty. And where the two pieces meet each other and the guests (R-1694, R-1695).
The defaults are taken out of the apps' own code and run on a JVM.   python3 tests/off_as_44_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME, APP = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
read = lambda p: p.read_text(encoding="utf-8")
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def body(s, sig):
    return (s.split(sig, 1) + [""])[1].split("\n    }\n", 1)[0]
def line(s, head):   # a method of one line; "" when it is not there
    m = re.search(r"^    " + re.escape(head) + r"[^\n]*\}$", s, re.M)
    return m[0] if m else ""

ROW, KEY = "حركة فتح شاشة التوقف", "homepass"
main, snap, prefs, opening = read(HOME / "MainActivity.java"), read(HOME / "ConfigSnapshot.java"), read(APP / "Prefs.java"), read(APP / "SaverOpening.java")
st, hub, rcv, rooms, parts, words = (read(APP / f"{n}.java") for n in ("SettingsActivity", "SettingsHub", "SaverReceiver", "ScreenRooms", "Parts", "Words"))
sh, rule, cleaner, pill = read(ROOT / "optimize/saver.sh"), read(HOME / "BackupRule.java"), read(HOME / "setup/TvCleaner.java"), read(HOME / "TvCleanPill.java")

# ---- R-1692: the move from the home to the screensaver is off until it is chosen
get, put, seen = line(prefs, "boolean homePass()"), line(prefs, "void setHomePass("), line(snap, "boolean homePass()")
check("R-1692: there is a setting for it, on both sides", get and put and seen)
way = re.search(r'pill\(Context c\) \{ return prefs\(c\)\.getBoolean\("pill", (\w+)\)', cleaner)
if not shutil.which("javac"): print("SKIP the defaults on a JVM: no javac here")
elif get and put and seen:
    with tempfile.TemporaryDirectory() as tmp:
        (Path(tmp) / "Off.java").write_text("""
import java.util.*;
public class Off {
  static class Sp { Map<String, Boolean> m = new HashMap<>(); boolean getBoolean(String k, boolean d) { return m.getOrDefault(k, d); } Sp edit() { return this; } Sp putBoolean(String k, boolean v) { m.put(k, v); return this; } void apply() { } }
  static class Saver { Sp sp = new Sp();
""" + get + "\n" + put + """
    String part() { return """ + (re.search(r'\(homePass\(\) \? "[^"]*" : ""\)', prefs) or ['"?"'])[0] + """; } }
  static class Home { String fragment; Home(String f) { fragment = f; }
""" + seen + """
  }
  public static void main(String[] a) {
    Saver s = new Saver(); System.out.println(s.homePass() + "[" + s.part() + "]" + new Home("city=x" + s.part()).homePass() + new Home(null).homePass() + new Home("").homePass());
    s.setHomePass(true); System.out.println(s.homePass() + "[" + s.part() + "]" + new Home("city=x" + s.part()).homePass() + new Home("city=x" + s.part() + "&z=1").homePass());
    s.setHomePass(false); System.out.println(s.homePass() + "[" + s.part() + "]");
  }
}""", encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, tmp + "/Off.java"], check=True)
        out = subprocess.run(["java", "-cp", tmp, "Off"], check=True, capture_output=True, text=True).stdout.split()
    check("R-1692: nothing chosen, an older screensaver or no answer: off, and the page's address is 4.4's letter for letter; a yes is on in both apps, a no takes it back",
          out == ["false[]falsefalsefalse", "true[&homepass=1]truetrue", "false[]"], out)
first = lambda s, sig: next((l.strip() for l in body(s, sig).split("\n")[1:] if l.strip()), "")
check("R-1692: off, the home asks the screensaver nothing and starts it as 4.4 does", first(main, "    void askPass()").startswith("if (!passOn)") and first(main, "private SaverPass.Now passNow()").startswith("if (!passOn) return null;")
      and "private boolean passOn;" in main, (first(main, "    void askPass()"), first(main, "private SaverPass.Now passNow()")))
check("R-1692: chosen in the settings: the home asks at once, not only at the next return", re.search(r"if \(passOn != cfg\.homePass\(\)\) \{ passOn = cfg\.homePass\(\); if \(resumed\) askPass\(\); \}", main))
check("R-1692: the screensaver, too, answers no while it is off", first(opening, "static String[] forHome(").startswith("if (!new Prefs(c).homePass()) return null;"), first(opening, "static String[] forHome("))
check("R-1692: its row, command, words and place in a backup", f'row("{ROW}", prefs.homePass() ?' in st and hub.count(f'"{ROW}"') == 3 and f'"{ROW}"' in rooms and f'{{"{ROW}", SAVER}}' in parts and f'S.n("{ROW}")' in words
      and f"\n{ROW}\t" in read(ROOT / "i18n/en/saver.tsv") and f"  {KEY}) set1 {KEY}" in sh and f'{{"{KEY}", homePass}}' in rcv and f'"\\n{KEY}: "' in rcv and rule.count(" homePass") == 2
      and all(f"optimize/saver.sh {KEY}" in read(ROOT / d) for d in ("docs/SETTINGS.md", "docs/FEATURES.md")))

# ---- «تنظيف التلفزيون»: nothing on the home, nothing in the setup, until it is chosen
check("the cleaning: no button on the home, no tick in the setup, no last way", way and way[1] == "false" and "private boolean cleanToo;" in read(HOME / "setup/SetupActivity.java")
      and "        boolean clean;" in read(HOME / "setup/SetupRunner.java") and 'way(prefs(c).getString("how", ""))' in cleaner)
check("…and the setup without its tick returns the step's own result before anything else", first(read(HOME / "setup/SetupClean.java"), "static SetupEngine.Result then(") == "if (!c.options.clean) return r;")
check("…the button joins the row only by the switch", "applyQuickPill(cleanPill, cleanPillWanted()," in main and "return TvCleaner.pill(this) && " in main)

check("R-1698: the kept picture of the home knows the button's name, which changes with the last way", "cleanPillWanted() ? TvCleaner.way(this)" in body(main, "private String snapState()"))

# ---- where they meet
now = body(main, "private SaverPass.Now passNow()")
check("R-1694: the guests' switch pressed a moment ago is waited for, as every start of the screensaver does", "!Guests.told()" in now and re.search(r"static boolean told\(\) \{ synchronized \(WAIT\) \{ return said >= asked; \} \}", read(HOME / "Guests.java")))
check("R-1695: the line of «تنظيف» over the home: the screensaver opens as always, no line stands over the move", "cleaner != null && cleaner.up()" in now and "boolean up() { return line != null; }" in pill)
check("R-1695: the cleaning took the photo files: the home asks again what the screensaver can open with", "home.askPass();" in body(pill, "private void go()") and "\n    void askPass() {" in main)
print("FAILED: %d" % failed if failed else "all passed")
sys.exit(1 if failed else 0)
