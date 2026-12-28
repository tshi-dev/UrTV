#!/usr/bin/env python3
"""What the round on the owner's TV found in build 741 (26 Dec 2026), read from the source:
R-1044 a line to type in keeps the focus ink when its box is dressed; R-1046 the photographers are named on the TV, and a box with short words has its button marked;
R-1047 «الدوريات كاملة» says what its page shows, and the page opens with a row marked; R-1048 the markets' wallet always shows where the remote stands;
R-1049 the sleep timer in reading order, no long dash, the player's times in the chosen digits; R-1050 the rescue app is laid out from the right.
(R-1045, the phone page: tests/phone_page.test.mjs.) Run: python3 tests/tv_round3_test.py"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


def src(n):
    return (APP / n).read_text(encoding="utf-8")


st, packs, box, leagues = (src(n) for n in ("SettingsActivity.java", "PhotoPacksActivity.java", "WideBox.java", "LeaguesActivity.java"))

# R-1044: the box is dressed when it already shows, so its line to type in has the focus: a plain colour there wrote white on the white block
dress = st[st.index("private void dressView(View v"):]
dress = dress[:dress.index("private Bitmap photo(")]
check("R-1044: dressing a box never gives a line to type in one plain colour", "setTextColor(look.text)" not in dress, dress[:900])
check("R-1044: it gets the focus ink while focused, as every row", "else t.setTextColor(focusColors(look.text, look.onFocus));" in dress)
check("R-1044: the line itself is dressed as a card, the letters with it (GlassPaint.follow)", "GlassPaint.card(in, look, 14);" in st)

# R-1046: the photographers of the app's own photos, all of them, as the docs list them
own = re.search(r"static final String\[\] OURS = \{(.*?)\};", packs)
names = set(re.findall(r'"([^"]+)"', own.group(1))) if own else set()
doc = (ROOT / "docs/PHOTO-CREDITS.md").read_text(encoding="utf-8")
hosted = doc[doc.index("## Hosted set"):doc.index("## Behind the safe pages")]
want = {re.sub(r"[^\w .'-]", "", row.split("|")[2]).strip() for row in hosted.splitlines() if row.startswith("| `")}
check("R-1046: every photographer of the app's own photos is named in حقوق الصور", names == want and len(want) > 5, (names ^ want))
check("R-1046: no path of the repository is shown to a person", "docs/" not in "".join(re.findall(r'w\("([^"]*)"', packs)))
credits = packs[packs.index("private void creditsDialog("):]
check("R-1046: words that fit do not take the D-pad, so the button is marked (WideBox.reading)", "WideBox.reading(sv, look);" in credits
      and re.search(r"static void reading\(ScrollView s, GlassStyle\.Look look\) \{\s*s\.setFocusable\(false\);", box) is not None)

# R-1047
label = st[st.index("private String leaguesLabel()"):]
label = label[:label.index("\n    }\n")]
check("R-1047: with no league of its own but the big tournaments on, the row says so", 'prefs.tournaments() ? "البطولات الكبرى" : "بدون"' in label, label)
make = leagues[leagues.index("protected void onCreate("):leagues.index("private void refreshCatalogue(")]
check("R-1047: the page opens with its first row marked: the scroll itself never takes the focus", "scroll.setFocusable(false);" in make
      and 'list.findViewWithTag("tour:all").requestFocus();' in make and 'row("tour:all"' in leagues)

HOME = ROOT / "android/launcher/src/main"
markets = (HOME / "java/sa/urtv/home/MarketsActivity.java").read_text(encoding="utf-8")
make = markets[markets.index("protected void onCreate("):markets.index("protected void onResume(")]
check("R-1048: the markets page's scroll never takes the focus itself (an empty wallet has nothing to stand on)", "scroll.setFocusable(false);" in make)
pad = markets[markets.index("private void numberPad("):markets.index("private void focusHolding(")]
check("R-1048: «احفظ» is no solid block while the remote is elsewhere", "save.setBackground(" not in pad)
check("R-1048: the value being typed is the solid block only while the remote stands on it, else the lighter one", "boolean here = boxes[i].hasFocus();" in pad
      and "here ? GlassPaint.focused(this, look, 14) : i == field[0] ? GlassPaint.fill(this, GlassStyle.chosen(look), 14, 0)" in pad and "if (has) field[0] = k; paint.run();" in pad)

player = (HOME / "java/sa/urtv/home/tilawah/PlayerActivity.java").read_text(encoding="utf-8")
sleep = player[player.index("private void showSleep()"):player.index("private void applySleep(")]
check("R-1049: the sleep timer's first choice stands first in the language's direction", "pair.setLayoutDirection(sa.urtv.home.Dir.layout());" in sleep)
check("R-1049: the player's times are in the chosen digits", player.count("Ui.time(") == 3 and player.count("Ui.digits(Ui.time(") == 3, player.count("Ui.time("))
strings = (HOME / "res/values/strings.xml").read_text(encoding="utf-8")
check("R-1049: no long dash in the recitation's words", "\u2014" not in re.sub(r"<!--.*?-->", "", strings, flags=re.S))

for part in ("app", "launcher", "rescue"):
    man = (ROOT / "android" / part / "src/main/AndroidManifest.xml").read_text(encoding="utf-8")
    check(f"R-1050: {part}: Android lays it out from the right in Arabic (without this every setLayoutDirection is nothing)", 'android:supportsRtl="true"' in man)

rescue = (HOME / "java/sa/urtv/home/setup/RescueActivity.java").read_text(encoding="utf-8")
after = rescue[rescue.index("private void after() {"):rescue.index("private void openStock() {")]
check("R-1051: a TV's own home that was off at the press is opened when it is on, once, and only while this page is in front", after.count("openStock();") == 1
      and "if (off == null && front) openStock();" in after and after.index("if (again) { rescue(); return; }") < after.index("if (off == null && front) openStock();"))

print("tv_round3_test: %d failed" % failed)
sys.exit(1 if failed else 0)
