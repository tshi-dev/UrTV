#!/usr/bin/env python3
"""R-720 to R-724, the safety net of the screensaver (the owner: if our software does not start or stops, no blank screen). A page that does not come, dies or
stands still gets a plain clock in its place within about 20 s and is made again; a TV with no web view gets it at once; a stuck main thread ends the app; the home
that does not answer never holds the page; a dream that dies at every start gives the plain clock, then ends. The logic runs on a JVM with a made-up main thread and
page (tests/SaverNetRun.java, the times 25 times shorter); the wiring is read from the source; the page's side is tests/saver_net_page.test.mjs. Needs javac.

    python3 tests/saver_net_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def src(n): return (APP / n).read_text(encoding="utf-8")
def body(s, sig):
    b = s.split(sig, 1)[1]
    return b[:b.index("\n    }\n")]

rule, dream, act, start, view = src("SaverNetRule.java"), src("ScreenDream.java"), src("MainActivity.java"), src("SaverStart.java"), src("ScreenView.java")
ms = {k: int(v.replace("_", "")) for k, v in re.findall(r"\b([A-Z]+_MS) = ([0-9_]+)[,;]", rule)}
stuck = int(re.search(r"STUCK = (\d+)", rule)[1])
hold = int(re.search(r"WAIT_MS = (\d+)", src("DreamHold.java"))[1])
# the looks come at 1, 2, 3 ... times LOOK_MS after the start, each judged ANSWER_MS later; the page's own time starts after the launcher's answer
judged = next(k * ms["LOOK_MS"] + ms["ANSWER_MS"] for k in range(1, 99) if k * ms["LOOK_MS"] + ms["ANSWER_MS"] - hold >= ms["LATE_MS"])
check("the plain clock is there within 20 s of the dream's start, whatever the page does", judged <= 20_000, judged)
check("a stuck main thread ends the app within about 20 s", (stuck + 1) * ms["LOOK_MS"] <= 20_000)
check("never asked faster than once a second", ms["LOOK_MS"] >= 1000)

# ---- R-720 no web view
add = body(start, "private static void addPage(")
check("R-720: a web view that cannot be made is caught (also a missing library, no memory) and gives the plain clock",
      "catch (RuntimeException | LinkageError | OutOfMemoryError e) { host.noPage(e); return; }" in add and add.index("host.createPage()") < add.index("catch (RuntimeException"))
check("R-720: the settings' picker opens without its picture then", "return null; }" in body(view, "static WebView createPreview(") and "if (web[0] == null) return;" in src("SettingsActivity.java"))

# ---- the two windows
for name, s in (("ScreenDream", dream), ("MainActivity", act)):
    show = body(s, "private void show(")
    check(f"{name}: the net has the plain clock on top of the window, starts with it, and ends with it",
          "public void put(" in s and "addContentView(plain, new android.view.ViewGroup.LayoutParams(-1, -1));" in s and s.count("net.start();") == 1 and "net.stop();" in s)
    check(f"{name}: each page is told to the net; a new content keeps the plain clock on top; no web view is the net's",
          "net.begins(shownUrl);" in show and show.index("setContentView(v);") < show.index("net.contentSet();") and "net.noPage(why);" in show)
    gone = body(s, "private void gone(WebView dead) {")
    check(f"{name}: a silent page goes the way of a dead renderer; when the guard says no more, the plain clock stays (the screen is not ended)",
          "public void again() { gone(web); }" in s and "net.plain();" in gone and "finish()" not in gone and gone.index("net.dropped(ScreenView.killed(dead));") < gone.index("ScreenView.release(dead);"))
    key = body(s, "public boolean dispatchKeyEvent(KeyEvent e) {")
    check(f"{name}: under the plain clock a key is no card's and no bar's: one press ends it", "cardKeys.took(e, net.covered() ? null : web," in key and "adhanBar() && !net.covered()" in key)
    check(f"{name}: the plain clock is never kept as the page's last picture", re.search(r"!net\.covered\(\) && !NowPlayingBridge\.reminderCard\(\) && !Asleep\.on\(\w+\.this\) && SaverSnapshot\.capture\(", s))

# ---- R-724 the starts that died
att, ans = body(dream, "public void onAttachedToWindow() {"), body(dream, "private void holdAnswer(boolean answered, boolean held) {")
check("R-724: a start is counted on a thread, before the launcher is asked and before anything of ours is shown",
      att.index("new Thread(") < att.index("how = SaverNet.opened(app);") < att.index("NowPlayingBridge.setupWaiting(app)") and "opened(" not in att.split("new Thread(")[0])
check("R-724: four starts that died end the dream (awake on Android 10 and up); two give the plain clock with nothing of the page's",
      re.search(r"how == SaverNetRule\.END\) \{.*?ownEnd = true;.*?wakeUp\(\); else finish\(\);\s*return;", ans, re.S) and "if (how == SaverNetRule.PLAIN) { net.bare(); return; }" in ans
      and ans.index("SaverNetRule.PLAIN") < ans.index("show(true);"))

# ---- R-721 a download that never came up
for f in ("Prefs.java", "Updater.java", "ConfigProvider.java"):
    check(f"R-721: {f}: a downloaded page that never came up is not used", "SaverNet.bad(c, " in src(f))
check("R-721: nothing of the person's is touched: the net keeps one number and one small file", re.findall(r"\.delete\(\)|deleteFile|\.clear\(\)|\.remove\(", src("SaverNet.java")) == [])

# ---- R-722 the welcome page
st = src("StartActivity.java")
check("R-722: the welcome page is watched from its first line until it is gone", "super.onCreate(b);\n        watch.start();" in st and "protected void onStart() { super.onStart(); watch.start(); }" in st
      and "protected void onStop() { watch.stop(); super.onStop(); }" in st)

# ---- R-723 the page's questions to the home
br = src("NowPlayingBridge.java")
ask = [b.split("\n    }\n")[0] for b in br.split("@JavascriptInterface")[1:]]
ask = [re.sub(r"new Thread\(\(\) -> \{.*?\}, \"school-press\"\)\.start\(\);", "", re.sub(r"SCHOOL\.ask\(\(\) -> \{.*?\n        \}, ASK_MS\);", "", b, flags=re.S), flags=re.S) for b in ask]   # «صباح المدرسة»: its question goes through ShortAsk, its press on a thread of its own
check("R-723: no call of the page's asks the home but through ShortAsk", all("adhanState(" not in b.replace("ADHAN.ask(() -> { JSONObject a = adhanState(app);", "") and "getContentResolver" not in b for b in ask)
      and "PLAYING.ask(this::playing, ASK_MS)" in br and int(re.search(r"ASK_MS = (\d+)", br)[1]) <= 1500)

# ---- the plain clock
pc = src("PlainClock.java")
check("the plain clock: no web view, no network, moved every minute, drawn once a minute", "WebView" not in pc.split("*/", 1)[1] and "http" not in pc and "SaverNetRule.shift(now / 60_000)" in pc and "60_000 - now % 60_000" in pc)

if not shutil.which("javac"):
    print("SKIP the JVM part: no javac"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    t = Path(tmp)
    files = []
    for part in (ROOT / "tests/SaverNetStubs.txt").read_text(encoding="utf-8").split("//// ")[1:]:
        name, code = part.split("\n", 1)
        (t / "s" / name).parent.mkdir(parents=True, exist_ok=True)
        (t / "s" / name).write_text(code, encoding="utf-8")
        files.append(str(t / "s" / name))
    fast = re.sub(r"(LOOK_MS|ANSWER_MS|LATE_MS|GONE_MS) = ([0-9_]+)", lambda m: f"{m[1]} = {int(m[2].replace('_', '')) // 25}", rule)
    check("the times could be made shorter", fast != rule)
    (t / "s/sa/urtv/screensaver/SaverNetRule.java").write_text(fast, encoding="utf-8")
    files += [str(t / "s/sa/urtv/screensaver/SaverNetRule.java"), str(APP / "SaverNet.java"), str(APP / "MainWatch.java"), str(APP / "ShortAsk.java"), str(ROOT / "tests/SaverNetRun.java")]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *files], capture_output=True, text=True)
    check("the net compiles with the stubs", r.returncode == 0, r.stderr[-1500:])
    if r.returncode == 0:
        (t / "files").mkdir()
        r = subprocess.run(["java", f"-Dfiles={t / 'files'}", "-cp", tmp, "sa.urtv.screensaver.SaverNetRun"], capture_output=True, text=True, timeout=120)
        print(r.stdout, end="")
        if r.stderr: print(r.stderr[-1500:])
        failed += r.stdout.count("FAIL ") + (r.returncode not in (0, 1))
        want = len(re.findall(r"^        check\(", (ROOT / "tests/SaverNetRun.java").read_text(encoding="utf-8"), re.M))
        check("every check ran", want > 30 and r.stdout.count("PASS ") + r.stdout.count("FAIL ") == want, (r.stdout.count("PASS "), want))
sys.exit(1 if failed else 0)
