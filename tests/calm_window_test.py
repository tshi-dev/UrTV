#!/usr/bin/env python3
"""R-1770: the cure of the home that stood still (R-1725) without black and without another photo: the picture held over the new window, the same screen in it; not proven, the old way. The real steps
over pretend TVs (CalmAnewRun), and Android's part: the window goes out only under the picture, everything that listened to the old window listens to the new one.   python3 tests/calm_window_test.py"""
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
win, main, side, told = [(H / f"{n}.java").read_text(encoding="utf-8") for n in ("CalmWindow", "MainActivity", "SideCards", "ScreenTold")]
failed = 0


def check(name, ok):
    global failed
    print(("ok   " if ok else "FAIL ") + name)
    failed += not ok


def body(src, head):
    return src.split(head)[1].split("\n    }\n")[0]


sure = main.split("private final Runnable blindSure")[1].split("\n    };\n")[0]
check("the calm way first; where it may not go, the old one", "if (!this.calmWindow.begin()) ScreenTold.anew(this);" in sure and "steps.begin(alone())" in win and "public boolean alone() { return a.hasWindowFocus(); }" in win)
check("the old way is whole: the window out and in, the home built again", "a.recreate();" in body(told, "static void anew(Activity a) {") and "ScreenTold.anew(a);" in body(win, "@Override public void old() {"))
ask = body(win, "@Override public void copy() {")
check("R-1788 a picture that comes when nobody waits for it, or for an older question, is not kept", "final int mine = ++asked;" in ask
      and 0 < ask.find("if (mine != asked || !steps.copying()) return;") < ask.find("picture = ours ? b : null;"))
swap = body(win, "@Override public boolean swap() {")
check("out and in again in one step; out and not in ends the process, as before", 0 < swap.find("home.out();") < swap.find("removeViewImmediate(decor)") < swap.find("wm.addView(decor, a.getWindow().getAttributes())") < swap.find("killProcess(") < swap.find("home.in();") < swap.find("drawn(decor, steps::drew, false)"))
check("the picture stands in a dialog's kind of window, takes no key, and is held against the home's own views", "LayoutParams.TYPE_APPLICATION," in win and "FLAG_NOT_FOCUSABLE" in win and "FLAG_NOT_TOUCHABLE" in win and "SnapshotOwn.same(HomeSnapshot.grid(b), own)" in win)
check("the picture goes at a fade's end that needs no frame, and when the home is left", "ui.postDelayed(() -> gone(v), FADE_MS + 400);" in win and "calmWindow.close();" in body(main, "    protected void onPause() {"))
check("cut off in the middle: the next visit looks at once, not a minute later", "if (calmWindow.left()) blindAt = 0;" in body(main, "    protected void onPause() {"))
ears = [l.strip() for l in main.splitlines() if re.search(r"getViewTreeObserver\(\)\.addOn", l)]
once = [l for l in ears if "onTree(() -> " not in l]
# the one-shot listeners of a row's first layout, and the key's own (drawWatch: listened to again at the next key)
check("every listener of the home's window is said through onTree, so the new window has it too", len(ears) >= 11 and len(once) == 4 and sum("addOnGlobalLayoutListener(new android" in l for l in once) == 2 and sum("lastDrawAt = " in l for l in once) == 2)
out_ = main.split("@Override public void out() {")[1].split("\n        }\n")[0]
check("R-1787 every menu that hangs on the window is let go of as when the home is left, before the window goes", all(x in out_ and x in body(main, "    protected void onPause() {")
      for x in ("inputsPopup.dismiss();", "control.dismiss();", "roomBox.dismiss();", "appOptions.dismiss(); appOptions = null;", "cardPopup.dismiss(); cardPopup = null;")))
into = main.split("@Override public void in() {")[1].split("\n        }\n")[0]
check("they are said again, the key's watch and the side cards' too, and the cards are read again", "for (Runnable listen : treeEars) listen.run();" in into and "drawWatch = false;" in into and "sideCards.anew();" in into and "cardsNow();" in into and "void anew() { if (web != null) parent.getViewTreeObserver().addOnGlobalLayoutListener(fitter); }" in side)
# the judge of the films (tester/auto/ci/matrix/frames.py, scenario 37), over films made here
sys.path.insert(0, str(ROOT / "tester/auto/ci/matrix"))
sys.dont_write_bytecode = True
import frames  # noqa: E402
N = frames.W * frames.H * 3
home, clock, black, sunset, other = bytes([90]) * N, bytes([90]) * (N - 90) + bytes([250]) * 90, bytes(N), bytes([200, 80, 10]) * (N // 3), bytes([30]) * N
fade = [bytes((x * (5 - k) + y * k) // 5 for x, y in zip(home, other)) for k in range(6)]
at = lambda *p: [(i * 0.1, x) for i, x in enumerate(p)]
check("a film: standing still, a clock that went on and a soft change are calm", frames.judge(at(home, home, clock, clock))[0] and frames.judge(at(*fade))[0])
check("a film: black, or another photo for a moment, is not, and it is said for how long", frames.judge(at(home, black, home, home))[:2] == (False, 100) and frames.judge(at(home, sunset, sunset, home))[:2] == (False, 200))
check("a film that begins in another app is looked at from the home's first picture on", frames.judge(at(sunset, home, home), True)[0] and not frames.judge(at(sunset, home, black, home), True)[0])
# scenario 36's own judge: does the picture follow the remote (R-1725)
import struct  # noqa: E402
fake = __import__("types").ModuleType("tvlib"); fake.OUT = ""; sys.modules.setdefault("tvlib", fake)
from s36_blind import answered  # noqa: E402
def screen(light=0, clock=0, photo=60, w=640, h=360):
    """a home of four tiles: the light on one, a clock's number, the photo behind"""
    rows = bytearray(struct.pack("<IIII", w, h, 1, 0))
    for y in range(h):
        for x in range(w):
            v = (240 if (x - 40) // 150 == light else 90) if 200 <= y < 290 and 40 <= x and (x - 40) % 150 < 130 else 250 if y < 40 and x < 60 and x // 20 == clock else photo
            rows += bytes([v, v, v, 255])
    return bytes(rows)
s0, s1, tick_, pale = screen(), screen(1), screen(clock=1), screen(photo=110)
check("36: the light goes with an arrow and comes back: it follows, also when the clock went on meanwhile", answered(s0, s1, s0) and answered(s0, s1, tick_))
check("36: nothing moved, a clock went on, the photo changed, or the screen gave nothing: it does not", not any((answered(s0, s0, s0), answered(s0, tick_, tick_), answered(s0, pale, pale), answered(b"", b"", b""))))
made, door = [(ROOT / f"tester/auto/ci/matrix/{n}.py").read_text(encoding="utf-8") for n in ("s37_blind_made", "blind_door")]
check("the fault can still be made on purpose in this home (blind_door)", all(main.count(x) == 1 for x in ("screenTold = ScreenTold.in(this);", "    private ScreenTold screenTold;\n", "    protected void onDestroy() {\n")))
check("scenario 37 counts the words the home really says", all(x in made and x in win for x in ("calm window: live after", "calm window: not proven", "calm window: no picture to hold")))
if not shutil.which("javac"):
    print("SKIP the steps over pretend TVs: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "CalmAnew.java"), str(ROOT / "tests/CalmAnewRun.java")], check=True)
    r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.CalmAnewRun"], capture_output=True, encoding="utf-8")
print(r.stdout, end="")
check("every pretend TV ran", "ALL PASS" in r.stdout and r.stdout.count("ok   ") == 25)
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
