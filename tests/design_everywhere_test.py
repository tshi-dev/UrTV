#!/usr/bin/env python3
"""R-951 (the owner, 25 Dec 2026: every page and every feature of 4.4 has our design; the games are good as they are): no screen, message or card outside the games
speaks in the TV's own font and bubble or in the old greens. Run: python3 tests/design_everywhere_test.py"""
import pathlib, re, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
H, A = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += 0 if ok else 1


text = lambda p: p.read_text(encoding="utf-8")
java = {p: text(p) for d in (H, A) for p in sorted(d.rglob("*.java"))}

# ---- the short messages
a, b = text(H / "Say.java"), text(A / "Say.java")
check("Say is the same file in both apps", a.split(";", 1)[1] == b.split(";", 1)[1])
check("its face is our own notice's (HomeNotice): the slate, soft white Thmanyah, a small corner, bottom centre",
      all(w in a and w in text(H / "HomeNotice.java") for w in ("0xFFF1EBDD", "0xF02B2E36", "8 * d", "Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL")) and "fonts/Thmanyah-Regular.otf" in a)
check("only a screen of ours that is on the TV uses it; everything else, and any fault, gets the plain message (never nothing)",
      "if (!(c instanceof Activity) || !front((Activity) c)) return plain;" in a and "catch (RuntimeException e)" in a and a.count("return plain;") == 2
      and "getWindowVisibility() != View.VISIBLE" in a and "IMPORTANCE_FOREGROUND" in a)
plain = {}
for p, s in java.items():
    if p.name != "Say.java":
        for m in re.finditer(r"Toast\.makeText\((\w+)", s):
            plain.setdefault(p.name, []).append(m.group(1))
screens = {f: c for f, c in plain.items() if any(x in ("this", "a", "activity") for x in c)}
check("no screen shows the TV's own bubble", not screens, screens)
outside = {"UpdateCarry.java", "SetupHook.java", "ControlCenter.java", "KickoffReceiver.java", "AdhanNotice.java", "IqamaReceiver.java", "ReminderReceiver.java", "MainActivity.java",
           "WatchNotice.java", "RamadanActivity.java"}   # the two of 4.5: the last minutes over another app; a choice whose keeping ends after its page is closed
check("the plain message is left only where no screen of ours is in front (receivers, the setup's notice, what outlives its screen)", set(plain) <= outside, set(plain) - outside)

# ---- every screen takes its ground and its colours from the look; a screen of another kind says why
own = {
    "SafeActivity": "the safe page: it must open when nothing else does (PlainLook)", "NightActivity": "the night's game", "MainActivity": "each app's own first screen",
    "BlackScreenActivity": "the black screen is black", "DoorActivity": "a door with no page of its own", "LookPanelActivity": "over the living home: its own glass",
    "WatchTimeActivity": "the sheet of the watch time over the home or the app in front: its own glass (approved pictures, 24 Dec)",
    "TakkaActivity": "Takka's page (approved)", "ZadhmActivity": "Zadhm's page (approved)", "SupportActivity": "the support page: its own photo and light (approved 27 Dec)", "GameActivity": "the games", "QuizActivity": "the games", "QuizGamesActivity": "the games",
    "GamePacksActivity": "the games", "ChoiceActivity": "the games", "PickActivity": "the games", "PlayPickActivity": "the games: what shall we play, over the family's photo (approved pictures)",
}
bare = []
for p, s in java.items():
    m = re.search(r"class (\w+)(?:<[^>]*>)? extends (?:android\.app\.)?Activity\b", s)
    if m and "setContentView(" in s and m.group(1) not in own and not re.search(r"GlassSource\.|Wide\.|WideBox\.|PlainLook\.|GlassStyle\.|GameLook\.|Ui\.glassPage\(", s):
        bare.append(p.name)
check("every page's ground, words and focus come from the look", not bare, bare)
for f in ("PhotoAddActivity", "MessageActivity", "ReminderCard"):
    s = text(H / (f + ".java"))
    check(f + ": the look's colours and our font, no colour of its own", "GlassSource." in s and "Thmanyah-" in s and "parseColor" not in s and not re.search(r"0x(?!(?:FF|99)000000)[0-9A-Fa-f]{8}", s) and "🔔" not in s)
r = text(H / "ReminderCard.java")
check("the reminder's card: the look of now at every card (paint), solid under the words, the look's own focus on the button OK presses",
      "GlassStyle.over(l.dialog, l.base)" in r and "GlassPaint.focused(c, l, Theme.RADIUS_BUTTON_DP)" in r and "on ? l.onFocus : l.text" in r and "R.drawable.ic_bell" in r)
check("the settings' stage waits for its photo on the look's ground", "stage.setBackgroundColor(look.base)" in text(A / "SettingsActivity.java") and "0xFF07150E" not in text(A / "SettingsActivity.java"))
old = re.compile(r"0x..(?:07150E|FFFDFA|23996B|1F8A5B|0F5C3A)", re.I)
check("no screen has the old green ground, the cream card or its greens", not [p.name for p, s in java.items() if old.search(s)], [p.name for p, s in java.items() if old.search(s)])

# ---- the screensaver's card and the phone's small pages
css = re.search(r"/\* the reminder card.*?\.du-x\{", text(ROOT / "src/template.html"), re.S).group(0)
check("the screensaver's reminder is the same box: slate, soft white, the focused button a solid soft white",
      "background:#25292F;color:#EEF0F2" in css and ".rm-b.on{background:#EEF0F2;border-color:#EEF0F2;color:#1E2126}" in css and not re.search("#(FFFDFA|23996B|1F8A5B|E6F3EC)", css, re.I))
PH = ROOT / "android/launcher/src/main/assets/phone"
main = text(PH / "index.html")
small = {f.name: text(f) for f in PH.glob("*.html") if not f.name.startswith("index")}
bad = [n for n, s in small.items() if "--acc:#d6af6b" not in s or "--acc:#8d6220" not in s or "--bg:#ecedef" not in s or re.search("--acc:#(54c08a|166a45)|#f6f4ef", s)]
check("the phone's small pages have the main page's colours (gold on slate, light by the switch), not the old green", len(small) >= 8 and "--gold:#d6af6b" in main and "--gold:#8d6220" in main and not bad, bad)

SA = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java").read_text(encoding="utf-8")
WB = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/WideBox.java").read_text(encoding="utf-8")
check("R-1039: a list opens on its chosen row with the end of the one above it (never under the edge's fade), so the first UP moves the focus: the picker with a preview (the ready looks are a page now: R-1080), and every plain list of the settings",
      SA.count("WideBox.at(lv, ") == 2 and not re.search(r"\blv\.setSelection\((?!0\))", SA)
      and "if (list && d.getListView() != null) at(d.getListView(), d.getListView().getCheckedItemPosition());" in WB
      and "top = position == 0 ? 0 : Math.max(list.getVerticalFadingEdgeLength(), dp(list.getContext(), 40));" in WB and WB.count("list.setSelectionFromTop(position, top);") == 2 and "list.post(() -> { if (list.getSelectedItemPosition() == position)" in WB)

sys.exit(1 if failed else 0)
