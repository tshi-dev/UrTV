#!/usr/bin/env python3
"""4.4 «ترتيب الشاشة»: where the cards of «كنبة» are (a row, one big card, a column at the side, none). The places keep clear of the clock, the tray and the notice,
the row is what it was, both apps know the same four, and choosing one is one press on a picture.

    python3 tests/cards_place_test.py      (CouchPlan runs on a JVM: needs javac)"""
import re, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *(str(HOME / f) for f in ("CouchPlan.java", "NightPics.java")), str(ROOT / "tests/CardsPlaceRun.java")], check=True)
    out = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.CardsPlaceRun"], check=True, capture_output=True, encoding="utf-8").stdout
rows = [l.split("\t") for l in out.splitlines()]
get = lambda k: [r[1:] for r in rows if r[0] == k]
box = lambda s: tuple(map(int, s.split(",")))
meet = lambda a, b: a[0] < b[0] + b[2] and b[0] < a[0] + a[2] and a[1] < b[1] + b[3] and b[1] < a[1] + a[3]

LEFT, RIGHT, TRAY_TOP, DIGIT_FOOT = 186, 1920 - 186, 1080 - 54 - 156, 137 + 288
at = [dict(place=r[0], own=int(r[1]), n=int(r[2]), notice=r[3] == "1", rtl=r[4] == "1", page=box(r[5]), panes=[box(b) for b in r[6].split(";") if b], bell=box(r[7]), aside=int(r[8]), over=int(r[9]), words=box(r[10])) for r in get("at")]
check("a place that is not known is the row", dict(get("place")) == {"row": "row", "one": "one", "side": "side", "none": "none", "": "row", "other": "row", "null": "row"}, get("place"))
bad = [d for d in at for b in d["panes"] + ([d["bell"]] if d["notice"] else []) if not (LEFT <= b[0] and b[0] + b[2] <= RIGHT and b[1] >= 200 and b[1] + b[3] <= TRAY_TOP)]
check(f"every card and the notice between the look's two edges and over the tray, in every place ({len(at)} homes)", len(at) == 64 and not bad, bad[:2])
bad = [d for d in at if any(meet(a, b) for i, a in enumerate(d["panes"]) for b in d["panes"][i + 1:]) or d["notice"] and any(meet(a, d["bell"]) for a in d["panes"])]
check("no card over another, none under the notice", not bad, bad[:2])
bad = [d for d in at if d["panes"] and (min(b[0] for b in d["panes"]), min(b[1] for b in d["panes"]), max(b[0] + b[2] for b in d["panes"]), max(b[1] + b[3] for b in d["panes"])) != (d["page"][0], d["page"][1], d["page"][0] + d["page"][2], d["page"][1] + d["page"][3])]
check("the page's box is what its cards' glass covers, no more and no less", not bad, bad[:2])
bad = [d for d in at for b in d["panes"] if meet(b, (560 + d["aside"], 112, 800, DIGIT_FOOT - 112))]
check("no card touches the clock's digits: beside the column the clock has moved over", not bad, bad[:2])
check("the clock moves for a column with a card in it only, and away from it", all((d["aside"] != 0) == (d["place"] == "side" and d["n"] > 0) and (d["aside"] == 0 or (d["aside"] < 0) == d["rtl"]) for d in at))
check("the date goes with the clock", all(d["words"] == (660 + d["aside"], 1260 + d["aside"]) for d in at))
check("none: no card and no glass; the notice still has its place", all(not d["panes"] and d["over"] == int(d["notice"]) for d in at if d["place"] == "none"))
check("the column shows all three cards beside a notice too (seen: three cards' words on two cards' glass)", all(len(d["panes"]) == d["own"] for d in at if d["place"] == "side") and "CouchPlan.pageCards(place, host.cards(), noticeOn())" in (HOME / "CouchHome.java").read_text(encoding="utf-8"))
was = {(int(n), int(i), r == "1"): box(b) for n, i, r, b in get("was")}
row = [d for d in at if d["place"] == "row"]
check("the row is the row it was, card by card, with a notice and without", all(b == was[d["n"] + d["notice"], i, d["rtl"]] for d in row for i, b in enumerate(d["panes"])) and all(d["bell"] == was[d["n"] + 1, d["n"], d["rtl"]] for d in row if d["notice"] and d["n"] < 3), row[:2])
sky = get("sky")
check(f"the digits read beside the column too, over an even sky and over one that is bright on their side only (the least: {min(float(r[4]) for r in sky)})", len(sky) == 24 and all(float(r[4]) >= 3.4 for r in sky), sky)

# ---- both apps, and the way to it
r = lambda p: p.read_text(encoding="utf-8")
prefs, rec, prov, sett = r(APP / "Prefs.java"), r(APP / "SaverReceiver.java"), r(APP / "ConfigProvider.java"), r(APP / "SettingsActivity.java")
main, pick, card, manifest = r(HOME / "MainActivity.java"), r(HOME / "LayoutsActivity.java"), r(HOME / "HomeCard.java"), r(ROOT / "android/launcher/src/main/AndroidManifest.xml")
theirs = re.findall(r'"(\w+)"', re.search(r"CARDS_PLACES = \{([^}]*)\}", prefs)[1])
check("the settings app and the home know the same four, in one order", theirs == get("places")[0][0].split(",") and len(re.findall(r'"[^"]+"', re.search(r"CARD_PLACE_NAMES = \{([^}]*)\}|CARDS_PLACE_NAMES = \{([^}]*)\}", prefs)[0])) == 4, theirs)
check("an unknown place is refused by name, before anything is written", rec.index('return "error: cards_place is one of') < rec.index("p.setCardsPlace("))
check("choosing a place on another look turns to «رَحب» first; one press does it", 0 < rec.index("if ((cardsPlace != null || !room.isEmpty()) && !\"couch\".equals(p.homeLayout())) p.setPreset(\"couch\");") < rec.index("p.setCardsPlace("))
check("the home hears of it (column) and may write it (phone_set)", '"cards_place"' in prov[prov.index("new MatrixCursor("):] and '"cards_place"' in prov[prov.index('"stocks", "markets", "lite"'):][:200])
check("the pictures are the home's own page, behind the settings app's key, and the settings row opens it", "LayoutsActivity" in manifest and "sa.urtv.home.OPEN_CLEAN" in manifest[manifest.index("LayoutsActivity"):][:500] and "ترتيب الشاشة" in sett)
check("a picture chosen writes the place alone: the cards stay the person's", pick.count("write(app, ") == 1 and 'write(app, "cards_place", c.place)' in pick)
check("the home changes places only when the place changed", "moved" in main and "couch.place.equals(cfg.cardsPlace)" in main)
check("no cards: no page is loaded for them", "CouchPlan.NONE" in card)
check("the agent can do it too", "cards-place)" in r(ROOT / "optimize/saver.sh"))
# ---- ▲ from the apps is a card, always (seen: «مركز التحكم»: the cards come after the apps, and until then the apps' ▲ was that button)
early, go, off = (main[main.index(x):][:1900].split("\n    }\n")[0] for x in ("private boolean upEarly(KeyEvent e)", "private void upGo()", "private void offScroll()"))
keys = main[main.index("private boolean dispatchKey(KeyEvent e)"):]
check("▲ pressed before the cards are there waits for them, in «كنبة» only, before anything else reads the key", 0 < keys.index("if (upEarly(e)) return true;") < keys.index("VoiceKeys.is(") and "couch == null || cleanShown" in early and "homeCard.coming()" in early)
check("it waits only while the first cards are being read, and goes when they landed", "web == null && appliedGen != refreshGen" in card and card.index("if (web != before) live.changed();") < card.index("if (gen == refreshGen) live.landed();") and "void landed() { clockByCards(); upGo(); }" in main)
check("another key forgets it, its own release goes nowhere, and it never waits for ever or after the home is left", "if (down) { upFrom = null;" in early and "upHeld = false; return ours;" in early and "postDelayed(upLate, UP_WAIT_MS)" in early and "upFrom = null; upHeld = false; handler.removeCallbacks(upLate);" in main)
check("it goes where ▲ leads now, only from where it was pressed; with no card, the button", "now != from" in go and "getNextFocusUpId()" in go and "to = upPill()" in go)
check("the page itself never keeps the focus: the app that had it, or the first", "if (has) handler.post(this::offScroll);" in main and "couch == null ||" in off and "!scroll.isFocused()" in off and "dockCards.get(0).requestFocus()" in off)
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
