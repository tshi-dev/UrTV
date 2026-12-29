#!/usr/bin/env python3
"""4.4 «أجزاء UrTV», design review S13 and S14 (R-514): a row of a part that is off is not dropped from the settings search: it shows «الجزء مقفل،
فعّله» and OK on it opens the parts; the phone page leaves out the adhan's rows while «المواقيت والأذان» is off (AdhanReceiver plays nothing then).
Parts.withLocked runs for real; the wiring is read in the code. Run: python3 tests/parts_locked_test.py"""
import re, subprocess, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
LAUNCHER = ROOT / "android/launcher/src/main"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def read(p): return Path(p).read_text(encoding="utf-8")

parts, sa = read(APP / "Parts.java"), read(APP / "SettingsActivity.java")
page, acts = read(LAUNCHER / "assets/phone/index.html"), read(LAUNCHER / "java/sa/urtv/home/phone/PhoneActions.java")

# ---- the search, for real: «الأذان» with «المواقيت والأذان» off is kept and marked, with it on it is as before
RUN = """package sa.urtv.screensaver;
import java.util.*;
public class LockedRun { public static void main(String[] a) {
    List<String[]> found = new ArrayList<>(); found.add(new String[] {"الأذان", "pray"}); found.add(new String[] {"مباريات اليوم", "content"});
    List<String[]> off = Parts.withLocked(found, "prayer");
    System.out.println("n=" + off.size() + " first=" + Parts.locked(off.get(0)) + " second=" + Parts.locked(off.get(1)) + " label=" + off.get(0)[0] + " section=" + off.get(0)[1]);
    List<String[]> on = Parts.withLocked(found, "");
    System.out.println("on=" + on.size() + " " + Parts.locked(on.get(0)) + Parts.locked(on.get(1)));
    System.out.println("visible=" + Parts.visible(found, "prayer").size());
} }
"""
with tempfile.TemporaryDirectory() as tmp:
    Path(tmp, "LockedRun.java").write_text(RUN, encoding="utf-8")
    Path(tmp, "S.java").write_text("package sa.urtv.screensaver; final class S { static String n(String s) { return s; } static String t(String s) { return s; } }", encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "Parts.java"), str(APP / "OneLook.java"), str(Path(tmp, "S.java")), str(Path(tmp, "LockedRun.java"))], capture_output=True, text=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.LockedRun"], capture_output=True, text=True).stdout.splitlines() if r.returncode == 0 else []
check("Parts.withLocked compiles", r.returncode == 0, r.stderr[-600:])
check("part off: the adhan's row is kept (not dropped), marked locked and put LAST (review F154: it never pushes a reachable row out of the search's 12), the others are not", out[:1] == ["n=2 first=false second=true label=مباريات اليوم section=content"], out)
check("part on: no row is marked", out[1:2] == ["on=2 falsefalse"], out)
check("the plain filter stays (the rows of a part that is off, taken out)", out[2:3] == ["visible=1"], out)
check("the line says the part is locked and to turn it on", 'static final String LOCKED = "الجزء مقفل، فعّله";' in parts)

# ---- the three searches of the settings show it and open the parts
check("the three searches use withLocked, none the filter that drops the row", sa.count("Parts.withLocked(SettingsHub.search(") == 3 and "Parts.visible(" not in sa, sa.count("Parts.visible("))
check("a result's second half is «الجزء مقفل، فعّله» when locked, its section otherwise",
      "conv(Parts.locked(r) ? Parts.LOCKED : SettingsHub.name(r[1]))" in sa and "tx(Parts.locked(r) ? Parts.LOCKED : SettingsHub.name(r[1]))" in sa)
check("OK on a locked result opens «أجزاء UrTV» (pickParts), a plain one its row, in the dialog, the list and the couch search",
      re.search(r"private void openFound\(String\[\] r\) \{\s*if \(Parts\.locked\(r\)\) \{ pickParts\(\); return; \}", sa) is not None
      and sa.count("openFound(") >= 4 and "if (Parts.locked(r)) { pickParts(); return; } searchIn = null; openFound(r);" in sa)

# ---- the phone page: the adhan's rows go with the part
check("the phone's state says adhan_locked from the same «off=» the home reads (PartsHome)", 'm.put("adhan_locked", sa.urtv.home.PartsHome.off(app, "prayer"));' in acts)
check("the page leaves out the adhan card and «الأذان لكل صلاة» when it is locked, and shows them again when not",
      'id="aCd"' in page and 'id="aRw"' in page
      and "['aCd', 'aRw'].forEach(function (i) { $(i).classList.toggle('hidden', !!s.adhan_locked); });" in page)
check("the way back needs no phone: the line is translated (Words, saver.tsv)",
      'S.n("الجزء مقفل، فعّله")' in read(APP / "Words.java") and "الجزء مقفل، فعّله\t" in read(ROOT / "i18n/en/saver.tsv"))

raise SystemExit(1 if failed else 0)
