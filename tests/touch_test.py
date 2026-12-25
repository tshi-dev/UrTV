#!/usr/bin/env python3
"""A finger or a mouse where only the remote's keys worked (a car's screen, the phone's mouse; Professor-uae's idea): the Quran player's buttons, bar and sleep timer, the black
screen, the screensaver's preview, the prayer minutes, the favourites' order and the «يُتلى الآن» card. Nothing new takes the focus: the remote stays as it was.
The bar's arithmetic runs in tests/PlayerLogicRun.java. Run: python3 tests/touch_test.py"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H, A = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
NS = "{http://schemas.android.com/apk/res/android}"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def read(p): return p.read_text(encoding="utf-8")

player, black, home, dock = read(H / "tilawah/PlayerActivity.java"), read(H / "tilawah/BlackScreenActivity.java"), read(H / "MainActivity.java"), read(H / "DockActivity.java")
preview, settings = read(A / "MainActivity.java"), read(A / "SettingsActivity.java")
ids = {e.get(NS + "id", "").split("/")[-1]: e for e in ET.parse(ROOT / "android/launcher/src/main/res/layout/activity_player.xml").iter()}
for i in ("prev", "play", "next", "sleepInfo"):
    check(f"the player: «{i}» is pressed by a finger and never takes the remote's focus", ids[i].get(NS + "clickable") == "true" and ids[i].get(NS + "focusable") == "false" and f"{i}.setOnClickListener(" in player)
check("the player: the bar is tapped or dragged, one seek when the finger lifts, never on a station or an adhan", player.count("MusicService.seekBy(this, SeekTouch.at(") == 1
      and "ACTION_UP" in player.split("MusicService.seekBy(this, SeekTouch.at(")[0][-120:] and "Prefs.SOURCE_RADIO && !adhanPlaying()" in player and ids["progressBlock"].get(NS + "focusable") == "false")
check("the player: a drag left open by a pause does not freeze the bar", "dragging = false;" in player.split("protected void onPause()")[1].split("\n    }\n")[0])
check("the player: «مؤقت النوم» shows with no timer only under a finger or a mouse (the TV's look stays)", "} else if (sleepInfo.isInTouchMode()) {" in player)
for name, s in (("the black screen", black), ("the screensaver's preview", preview)):
    check(f"{name}: a tap closes it, when the finger lifts", re.search(r"dispatchTouchEvent\([^)]*\) \{\s*if \(e\.getActionMasked\(\) == android\.view\.MotionEvent\.ACTION_UP", s))
adj = settings.split("private void adjRow(final int k)")[1].split("\n    }\n")[0]
check("the prayer minutes: the card's halves are the arrows, a long press is zero, and OK after a tap is still zero", "ev.getX() < v.getWidth() / 2f" in adj and "== Dir.forwardKey() ? 1 : -1" in adj
      and "tapped[0] == 0 ? 0 : PrayerAdj.step(a[k], tapped[0])" in adj and adj.count("tapped[0] = 0;") == 4 and "setOnLongClickListener" in adj)
check("a long press by touch leaves its half behind (the finger lifts after it): any key forgets it before the row does its work, so OK is zero, never a minute",
      "tapped[0] = 0;" in adj.split("setOnKeyListener(")[1].split("int d = ")[0])
arrow = dock.split("private View arrow(")[1].split("\n    }\n")[0]
check("the favourites' order: ▲ and ▼ are tapped, the keys and the taps move by one way (shift), and they take no focus", "shift(by)" in arrow and "setFocusable(false)" in arrow and arrow.index("setOnClickListener") < arrow.index("setFocusable(false)")
      and "KEYCODE_DPAD_UP) shift(-1);" in dock and "KEYCODE_DPAD_DOWN) shift(1);" in dock and dock.count("Collections.swap(") == 1)
swipe = home.split("nowCard.setOnTouchListener(")[1].split("        });")[0]
check("«يُتلى الآن»: a swipe is the arrow of its direction (Dir), not on a station, and a short move stays a tap", "== Dir.backKey()) NowPlaying.prev(this); else NowPlaying.next(this);" in swipe and "s.radio" in swipe and "< dp(48)) return false;" in swipe)
print("ALL PASS" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
