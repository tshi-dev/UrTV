#!/usr/bin/env python3
"""R-757: the opening of the screensaver, the app's side (the page's side and the clock's place: saver_opening.test.mjs). The first frame is a soft picture and the real clock
(SaverOpening), the page is shown only when it says it is finished, a page that never says so is shown once it lives, nothing the opening reads can stop a start, and it is
never a light in a dark room. OpenClock (no Android) on cases, then the wiring.
Run: python3 tests/saver_opening_test.py"""
import re
import shutil
import struct
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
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

start, view, opening, net, bridge, page = src("SaverStart.java"), src("ScreenView.java"), src("SaverOpening.java"), src("SaverNet.java"), src("NowPlayingBridge.java"), (ROOT / "src/template.html").read_text(encoding="utf-8")
show = body(start, "private static void show(")
check("the opening is in the window's first frame, before the page is made; a picture of the last start stands over it only when it has no clock of its own",
      show.index("box.addView(opening") < show.index("host.setContent(box);") < show.index("addPage(") and "coverOn = last != null && !opening.hasClock();" in show)
check("what it reads is read on a thread", "SaverOpening.load(" in body(start, "static void begin(") and "SaverOpening.load(" not in show and "SaverOpening.keep(" in view.split("new Thread(() ->")[1][:80])
check("R-792: the page is told whose soft copy the opening is, only while it is up, and the first start's picture is one of the app's own photos",
      "String openingPhoto() { return SaverOpening.shown(); }" in bridge and 'shown = "";' in body(opening, "void leave(") and 'shown = s.soft == null ? "" : of;' in opening
      and (ROOT / ("assets/backgrounds" + re.search(r'FIRST = "([^"]+)"', opening)[1])).is_file())
check("the page is made under it", "box.addView(page, 0," in start)
check("R-763: the page is made after the second frame (the first one is on the screen then), once, and a window that draws no second one does not keep it waiting",
      show.index("if (++frames == 1) {") < show.index("box.post(opening::invalidate);") < show.index("box.postDelayed(once, SECOND_FRAME_MS);") < show.index("removeOnPreDrawListener(this);") < show.index("once.run();")
      and "if (done) return; done = true; addPage(" in show and "SECOND_FRAME_MS = 1_500" in start)
build = body(view, "private static WebView build(")
check("the page is hidden until it is finished: nothing shows it because it was loaded, or after a second and a half", "w.setAlpha(0f)" in build and "setAlpha(1f)" not in build and "onPageFinished" not in build and view.count("setAlpha(1f)") == 1)
check("one that never says so is shown once its clock ticks (12 s on, after the page's own last word; on a slow TV counted from the page's own start, R-760)",
      "evaluateJavascript(LATE, r -> { if (\"1\".equals(r)) live(w, \"\"); })" in build and "n<16)return 0" in view and int(re.search(r"LATE_MS = ([0-9_]+)", view)[1].replace("_", "")) > int(re.search(r"OPEN_LAST_MS = (\d+)", page)[1]))
check("R-760: a page that was shown before it said it is finished is kept for the next start all the same", "live(w, clock);\n            if (w.getParent() == null) return;" in build)
check("R-760: the opening reads no word table before the first picture", "S.init(" not in opening and "S.t(" not in opening)
live = body(view, "private static boolean live(")
check("the opening goes when the page is drawn under it, or after 1.5 s at most, once", "postVisualStateCallback" in live and "over.postDelayed(() -> over.leave(clock), DRAWN_MS)" in live and "if (leaving) return;" in opening)
check("the page finds the app's part by its method, and the method only hands on", "public void pageReady(String clock, String photo, String dark, boolean veil)" in bridge and "window.UrtvNative && window.UrtvNative.pageReady" in page)
check("a late page: the opening's clock stands, not the plain one on black; with no page at all the plain clock comes over it (it moves, nothing burns in)",
      "if (!stands) cover();" in body(net, "private void judge()") and "o.hasClock()" in body(net, "private void judge()") and "SaverOpening" not in body(net, "private void cover()") + body(net, "void plain()") + body(net, "void noPage("))
check("its clock turns with the minute", "60_000 - System.currentTimeMillis() % 60_000" in body(opening, "private void turn()") and "onDetachedFromWindow() { removeCallbacks(minute);" in opening)
load, keep = body(opening, "static Seen load("), body(opening, "static synchronized void keep(")
check("nothing it reads or writes can stop a start", "catch (Exception | OutOfMemoryError e)" in load and "catch (Exception | OutOfMemoryError e)" in keep)
check("without the letters it shows the picture alone, never the TV's own digits", "if (s.face == null) s.clock = null;" in load)
check("the person's own photo, taken out of the screensaver: its soft copy is not shown any more", 'n[2].startsWith(PhotoCache.OWN) && OpenClock.value(url, "own").isEmpty()' in load)
check("the last picture of the page is not taken while the opening is over it", "SaverOpening.over(page) != null" in src("SaverSnapshot.java"))
check("kept in this app's private cache only", "getCacheDir()" in opening and "getExternal" not in opening)
png = (ROOT / "android/app/src/main/assets/opening.png").read_bytes()
check("the first start's picture is in the app, small", png[:8] == b"\x89PNG\r\n\x1a\n" and struct.unpack(">II", png[16:24]) == (192, 108) and len(png) < 20_000, len(png))
fonts = {p.stem for p in (ROOT / "android/launcher/src/main/assets/fonts").glob("*.otf")}
check("every letter the page can name is in the app", not fonts or {"ThmanyahDisplay-Bold", "Thmanyah-Light", "Thmanyah-Regular", "Thmanyah-Medium"} <= fonts, fonts)

if not shutil.which("javac"):
    print("SKIP OpenClock: no javac here")
    sys.exit(1 if failed else 0)
good = re.search(r'USUAL_EN = "([^"]*)"', src("OpenClock.java"))[1]
CASES = [
    ("the usual clock is read", f"parse\t{good}", "ThmanyahDisplay-Bold"),
    ("the dial", "parse\th,0.72,0.448,0.305", "dial"),
    ("nothing", "parse\t", "null"),
    ("half a line (a full storage)", f"parse\t{good[:60]}", "null"),
    ("a letter file that is not ours", f"parse\t{good.replace('ThmanyahDisplay-Bold', '../../x')}", "null"),
    ("a clock as large as the wall", f"parse\t{good.replace('0.30222', '30.2')}", "null"),
    ("not a number", f"parse\t{good.replace('0.30222', 'NaN')}", "null"),
    ("noon: no dimming", "dim\t#city=x\t720", "0.0"),
    ("midnight: as dark as the page", "dim\t#city=x\t10", "0.46"),
    ("R-1758: the home's own photo at night with dark photos on: not darkened", "dimpass\t#city=x&nightpics=1\t10", "0.0"),
    ("R-1758: … also with the dimming off", "dimpass\t#city=x&nightdim=0&nightpics=2\t10", "0.0"),
    ("R-1758: … without dark photos as dark as the page", "dimpass\t#city=x\t10", "0.46"),
    ("22:00: half of it", "dim\t#city=x\t1320", "0.23"),
    ("6:00: half of it", "dim\t#city=x\t360", "0.23"),
    ("the person turned the dimming off", "dim\t#city=x&nightdim=0\t10", "0.0"),
    ("…but has dark photos at night: the opening of a day's photo is dimmed", "dim\t#city=x&nightdim=0&nightpics=1\t10", "0.46"),
    ("a new task or another card: the same clock", "look\t#city=x&clocksize=large&tasks=a\t#city=y&clocksize=large&tasks=b&panel=stocks", "true"),
    ("another size: another clock", "look\t#clocksize=large\t#clocksize=small", "false"),
    ("another design: another clock", "look\t#design=info\t#design=big", "false"),
    ("another language: another place", "look\t#a=1\t#a=1&lang=en", "false"),
    ("a first start: the usual clock", "usual\t#city=x&clocksize=large&design=info\t1920\t1080", "true"),
    ("a first start at 720p", "usual\t#city=x\t1280\t720", "true"),
    ("a first start with the dial: the picture alone", "usual\t#city=x&clockface=hands\t1920\t1080", "false"),
    ("a first start of another design: the picture alone", "usual\t#city=x&design=frame\t1920\t1080", "false"),
    ("a screen that is not 16:9: the picture alone", "usual\t#city=x\t1024\t768", "false"),
]
with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "OpenClock.java"), str(ROOT / "tests/OpenClockRun.java")], capture_output=True, text=True)
    check("OpenClock compiles alone", r.returncode == 0, r.stderr[-500:])
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.OpenClockRun"], input="\n".join(c[1] for c in CASES) + "\n", capture_output=True, text=True).stdout.splitlines()
        # R-1523: a time wider than the one the page said its place with («10:00 AM» after «9:41 AM») stands inside the page's own margin, not cut at the screen's side
        WIDE = {"0": .56, "1": .4, "4": .56, "9": .5, ":": .25, "AM": 1.1}
        def ends(hour, minute):
            line = "\t".join(["letters", good, hour, minute, "AM", "1920", "1080", " ".join(f"{k}={v}" for k, v in WIDE.items())])
            got = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.OpenClockRun"], input=line + "\n", capture_output=True, text=True).stdout.strip().split(";")
            first, last = got[0].split(","), got[-1].split(",")
            return float(first[1]), float(last[1]) + WIDE[last[0]] * float(last[3])
        (a, b), (c, d) = ends("10", "40"), ends("9", "41")
        check("R-1523: the opening's widest English time stands on the page's margin (72 of 1920)", abs(a - 72) < 1 and b < 1848, (a, b))
        check("a narrower one stands where the page had it", abs((c + d) / 2 - .27958 * 1920) < 1, (c, d))
        for (name, _, want), got in zip(CASES, out + [""] * len(CASES)):
            check(name, got == want, f"{got!r}, wanted {want!r}")
sys.exit(1 if failed else 0)
