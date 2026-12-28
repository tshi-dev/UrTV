#!/usr/bin/env python3
"""4.5: the iftar's third box and the family's khatma (R-824, R-825). While a khatma runs in the house the box names the next part nobody has read yet and OK opens the khatma's page; without one
it is the day's own part and OK opens the listening page, whose way is made off the UI thread. The rule itself is run part by part (tests/IftarKhatmaRun.java); the screensaver's page is in
tests/iftar_page.test.mjs. Run: python3 tests/iftar_khatma_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H, S = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:500]))
    failed += not ok


def read(p): return p.read_text(encoding="utf-8")


def body(s, head):
    i = s.find(head)
    if i < 0: return ""
    d = 0
    for k in range(s.index("{", i), len(s)):
        d += (s[k] == "{") - (s[k] == "}")
        if d == 0: return s[i:k + 1]
    return ""


home, main, bridge, store, page = read(H / "IftarHome.java"), read(H / "MainActivity.java"), read(S / "NowPlayingBridge.java"), read(S / "KhatmaStore.java"), read(ROOT / "src/iftar.js")
host = body(main, "private IftarHome.Host iftarHost(")
check("OK on the box: the khatma's page while one runs, else the day's surah", "if (khatma() > 0) host.khatma(); else host.wird(" in body(home, "private void open(boolean pressed)") and "public void khatma() { khatmaPage(); }" in host)
check("the khatma has no family lock (its page has its own), the listening keeps its one", "khatma() > 0 || host.canOpen()" in home and home.count("host.canOpen()") == 1 and "ParentalPolicy.PILL_LISTEN" in body(host, "public void wird(int surah)"))
wird = body(host, "public void wird(int surah)")
check("R-824: the reciters' list is read on a thread, and the page opens only while the home is still in front", re.search(r"tvLoader\.execute\(\(\) -> \{[^}]*SurahActivity\.at\(app, surah\);\s*runOnUiThread\(\(\) -> \{ if \(resumed && !isDestroyed\(\)\) launchGuarded\(", wird) is not None, wird)
check("the screensaver asks the app and not its address (a press on a part builds nothing again), and guests see no khatma", 'GuestsMask.on(app) ? "" : KhatmaStore.next(app)' in body(bridge, "public String khatmaNext()") and "KhatmaRule.next(" in body(store, "static String next(Context c)") and "UrtvNative.khatmaNext()" in page)
check("one rule in both apps", read(H / "KhatmaRule.java").split("\n", 1)[1] == read(S / "KhatmaRule.java").split("\n", 1)[1])

if not shutil.which("javac"):
    print("SKIP the box itself: no javac here")
    sys.exit(1 if failed else 0)
STUB = "package sa.urtv.home; public final class S { public static String t(String s, Object... a) { return a.length == 0 ? s : String.format(s, a); } public static String sep() { return \"، \"; } public static String n(String s) { return s; } }"
with tempfile.TemporaryDirectory() as tmp:
    (Path(tmp) / "S.java").write_text(STUB, encoding="utf-8")
    files = [str(H / f"{n}.java") for n in ("IftarText", "IftarPlan", "KhatmaRule", "KhatmaDays", "EidRule", "DigitsText", "ClockText")]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, tmp + "/S.java", str(ROOT / "tests/IftarKhatmaRun.java"), *files], capture_output=True, text=True)
    check("the box's words compile with no Android", r.returncode == 0, r.stderr)
    if r.returncode == 0:
        out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.IftarKhatmaRun"], capture_output=True, text=True)
        print(out.stdout, end="")
        failed += out.returncode != 0
sys.exit(1 if failed else 0)
