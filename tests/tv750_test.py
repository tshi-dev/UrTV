#!/usr/bin/env python3
"""What the real TV showed on build 750 (R-1205 to R-1208) and on 753 (R-1209). Exit 1 on a fault."""
import json, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP, HOME = ROOT / "android/app/src/main/java/sa/urtv/screensaver", ROOT / "android/launcher/src/main/java/sa/urtv/home"
bad = 0


def check(name, ok):
    global bad
    print(("PASS " if ok else "FAIL ") + name)
    bad += not ok


def text(p): return p.read_text(encoding="utf-8")


css = text(ROOT / "src/sports.js")
nm = re.search(r"^#fs \.nm\{([^}]*)\}", css, re.M).group(1)
check("R-1205: a club's name on the football look has room under its line for what hangs there, and takes no more place for it",
      "overflow:hidden" in nm and "padding-bottom:.3em" in nm and "margin-bottom:-.3em" in nm and "padding-bottom:.08em" not in css)
for page in ("sports.js", "sports-en.js"):
    check(f"R-1205: ... in the built {page} too", "#fs .nm{overflow:hidden;box-sizing:border-box;padding-bottom:.3em;margin-bottom:-.3em" in text(ROOT / "dist" / page))
menu = text(HOME / "MenuBox.java").split("private static LinearLayout row(", 1)[1].split("\n    }\n", 1)[0]
check("R-1206: the words of a held card's menu begin where the language begins", "t.setGravity(Gravity.CENTER_VERTICAL | Dir.start());" in menu and "r.setLayoutDirection(Dir.layout());" in menu and "Gravity.END" not in menu)
art = text(APP / "GameArt.java")
k, (dx, dy) = float(re.search(r"BIG = (\.\d+)f", art).group(1)), map(float, re.search(r"if \(large\) \{ c\.translate\((\d+), (\d+)\); c\.scale\(BIG, BIG\); \}", art).groups())
out = []
for name, g in json.loads(text(ROOT / "assets/art/scenes.json"))["games"].items():
    for s in g.get("big", []):
        v = [float(x) for x in re.findall(r"-?[\d.]+", s.get("d", ""))]
        half = s.get("w", 0) / 2 if s.get("s") else 0
        if v and (min(v[1::2]) - half) * k + dy < 0 or v and (max(v[1::2]) + half) * k + dy > 290 or v and (min(v[0::2]) - half) * k + dx < 0 or v and (max(v[0::2]) + half) * k + dx > 720: out.append(name)
check(f"R-1207: every game's big sign stands whole in its 720 x 290 {sorted(set(out)) or ''}", not out)
pick = text(APP / "SettingsActivity.java").split("private void pickPreset(String at) {", 1)[1].split("\n    }\n", 1)[0]
check("R-1208: the ready looks opened from the page of what is new: Back closes the settings under them too", "setOnCancelListener(d -> finish())" in pick)
home = text(HOME / "MainActivity.java")
lead = home.split("private void cardsLeadTo(View tile) {", 1)[1].split("\n    }\n", 1)[0]
check("R-1209: down from a card of the home goes back to the favourite the person was on, also after the row is wired again",
      "lastTileId = tile.getId();" in lead and "card.setNextFocusDownId(lastTileId)" in lead and "if (c.getId() == lastTileId) tile = c;" in home and home.count("cardsLeadTo(v);") == 2)
sys.exit(1 if bad else 0)
