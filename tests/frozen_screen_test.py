#!/usr/bin/env python3
"""4.4 beta 3 (the owner's TV, 21 Nov, beta 577: «the remote reached the TV, OK opened an app, nothing moved on the screen»; the tester's
«كل التطبيقات» the same, no ANR): a picture left over the working home. Each cover the home puts over itself ends by a deadline that needs no
frame (a fade's end needs frames, and a TV with its screen off or a stalled start draws none): the look change's cover (HomeLook.HARD_MS),
the start picture (its fade plus a direct removal), the card's page (its own timers). And the watchdog: at a key, a cover past its end, or
nothing drawn for FROZEN_MS after the key, drops every cover, draws again and logs «frozen-screen recovered».   python3 tests/frozen_screen_test.py"""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

H = Path(__file__).resolve().parents[1] / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok):
    global failed
    print(("PASS " if ok else "FAIL ") + name)
    failed += not ok
look, main, card = (H / "HomeLook.java").read_text(encoding="utf-8"), (H / "MainActivity.java").read_text(encoding="utf-8"), (H / "HomeCard.java").read_text(encoding="utf-8")

check("the look change's cover ends by HARD_MS whatever happens to its fade (a plain timer, no frame needed)",
      "static final long HARD_MS = 4000;" in look and "ui.postDelayed(() -> { if (cover == mine) done(mine); }, HARD_MS);" in look)
check("…and can be dropped at once with no fade (drop: the animation cancelled, removed)", "boolean drop() {" in look and "cover.animate().cancel();" in look)
hide = main[main.index("    private void hideSnapshot() {"):main.index("    // ---- 4.4 beta 3, the frozen screen")]
check("the start picture: its fade, and a direct removal a little after it even when the fade never ends",
      "withEndAction(" in hide and "HomeSnapshot.FADE_MS + 400);" in hide and "removeView(v); }" in hide)
check("the card's page hidden until its first frame comes back by its own timer too (B7: 700 ms; a new page: HomeLook.WAIT_MS)",
      "w.postDelayed(new Runnable() { @Override public void run() { w.setAlpha(1f); dropStill(); } }, 700);" in card and "}, HomeLook.WAIT_MS);" in card)   # beta 3: the timer also drops the still (the card is let go, R-313)
w = main[main.index("    // ---- 4.4 beta 3, the frozen screen"):]
w = w[:w.index("    public boolean dispatchKeyEvent") if "    public boolean dispatchKeyEvent" in w else len(w)]
check("every key down (not a repeat) runs the watchdog first", "if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) watchKey();" in main)
check("the watchdog: a cover past its end at a key, or no frame drawn FROZEN_MS (2 s) after the key, recovers",
      "static final long FROZEN_MS = 2000;" in main and "if (coverStuck(now)) { recoverFrozen(" in main and "lastDrawAt < keyAt" in main
      and "addOnDrawListener(() -> lastDrawAt = SystemClock.uptimeMillis())" in main and "handler.postDelayed(frozenCheck, FROZEN_MS);" in main)
rec = main[main.index("    private void recoverFrozen(String why) {"):]
rec = rec[:rec.index("\n    }\n") + 6]
check("recovering drops every cover (the look's and the start picture), draws again, and logs the fixed word «frozen-screen recovered»",
      "homeLook.drop()" in rec and "snapOverlay = null;" in rec and "removeView(v)" in rec and "getDecorView().invalidate();" in rec and '"frozen-screen recovered (' in rec)
check("a recovery with no cover is logged once a run (build 620: a line every few seconds); one that dropped a cover is logged every time; the redraw always runs",
      "if (any || !frozenLogged) android.util.Log.w(" in rec and "if (!any) frozenLogged = true;" in rec
      and rec.index("getDecorView().invalidate();") < rec.index("if (any || !frozenLogged)") and "private boolean drawWatch, frozenLogged;" in main)
# ---- R-1725: Android itself holds the window's screen for off and draws nothing (his TV, 30 Dec: mLastPerformDrawFailedReason=screen_off): a redraw cannot help
told = (H / "ScreenTold.java").read_text(encoding="utf-8")
check("R-1725: the home knows what its window believes: a view of no size in the window's own frame, told by Android, and at a new window the display's state of now",
      "extends View" in told and "@Override public void onScreenStateChanged(int state)" in told and "tell(state == SCREEN_STATE_OFF);" in told and "tell(kept ? last : displayOff());" in told.split("onAttachedToWindow() {")[1][:90]
      and told.index("v.kept = decor.isAttachedToWindow();") < told.index("decor.addView(v,")
      and "decor.addView(v, new ViewGroup.LayoutParams(0, 0));" in told and "instanceof ScreenTold) return (ScreenTold)" in told and "new ScreenTold(a.getApplicationContext())" in told and main.index("setContentView(buildUi());") < main.index("screenTold = ScreenTold.in(this);"))
res, pau = main.split("    protected void onResume() {")[1].split("\n    }\n")[0], main.split("    protected void onPause() {")[1].split("\n    }\n")[0]
check("R-1725: looked at after every return and at a key; two looks agree, then the home is made new; nothing of it waits behind another app",
      "lookBlind();" in res and "if (!blindLooks && screenTold != null && screenTold.blind()) lookBlind();" in main.split("private void watchKey() {")[1].split("\n    }\n")[0]
      and "ScreenTold.anew(this);" in main.split("private final Runnable blindSure")[1].split("\n    };\n")[0] and "BlindRule.anew(blindFirst, screenTold != null && screenTold.blind()" in main
      and "handler.removeCallbacks(blindLook); handler.removeCallbacks(blindSure); blindLooks = false;" in pau)
new = told.split("static void anew(Activity a) {")[1].split("\n    }\n")[0] if "static void anew(Activity a) {" in told else ""
check("R-1725: recreate() alone keeps the window that believes in a dark screen: the window is taken out and put in again first",
      0 <= new.find("wm.removeViewImmediate(decor);") < new.find("wm.addView(decor, a.getWindow().getAttributes());") < new.find("killProcess(") < new.find("a.recreate();") and "if (out) {" in new and "finish()" not in new.split("//")[0])
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "BlindRule.java"), str(Path(__file__).resolve().parent / "BlindRun.java")], check=True)
        out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.BlindRun"], capture_output=True, encoding="utf-8").stdout
    print(out, end="")
    check("R-1725: every case ran", "ALL PASS" in out)
else:
    print("SKIP the rule's cases: no javac here")
sys.exit(1 if failed else 0)
