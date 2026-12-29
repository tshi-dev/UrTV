#!/usr/bin/env python3
"""4.4 «شاشتك»: one place for the home and the screensaver (ScreenRooms, ScreenPage). No row of the settings is lost: every row of the sections «شاشتك» and «شاشة التوقف» stands
in a room, by its own key, with the action SettingsActivity gives it; the search finds every one, and it, a link and the page of what is new land on it; the arrows never get stuck
(ScreenRooms.next walked for real, tests/ScreenRoomsRun.java).   python3 tests/screen_rooms_test.py   (needs javac)"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
read = lambda n: (APP / n).read_text(encoding="utf-8")
fails = 0


def check(name, ok, extra=""):
    global fails
    fails += not ok
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {extra}"))


if not shutil.which("javac"):
    print("SKIP screen rooms: no javac here")
    sys.exit(0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *(str(APP / f) for f in ("ScreenRooms.java", "SettingsHub.java", "FocusKey.java")), str(ROOT / "tests/ScreenRoomsRun.java")], check=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.ScreenRoomsRun"], check=True, capture_output=True).stdout.decode("utf-8")
lines = [x.split("\t") for x in out.split("\n") if x]
rows = [x[1:] for x in lines if x[0] == "row"]
find = {x[1]: x[2:] for x in lines if x[0] == "find"}
walk = next(x for x in lines if x[0] == "walk")

check("two rooms of six rows, in the order and with the names the owner approved, and «مكان جلوسك» (his yes of 26 Dec) under the home's, «زجاج البطاقات» (his yes of 29 Dec, R-1420) after the cards; R-1561: «شكل الشاشة» in the place of that one while the look is «رَحب»",
      [r[2] for r in rows if r[0] == "home"] == ["الشكل", "الخلفية", "الساعة", "البطاقات", "زجاج البطاقات", "شكل الشاشة", "التطبيقات", "الألوان", "مكان جلوسك"]
      and [r[2] for r in rows if r[0] == "saver"] == ["التصميم", "الصور", "الساعة", "الآية والحديث", "حول الساعة", "متى تبدأ"], [r[2] for r in rows])
theirs = {k: v for k, v in find.items() if v[0] in ("look", "saver", "photos")}
check("no old row was lost: every row of the look's, the screensaver's and the photos' sections has its place in a room", len(theirs) >= 65 and all(v[1] != "-" for v in theirs.values()),
      [k for k, v in theirs.items() if v[1] == "-"])
check("a row of a section is found in that section's own room (a search, an old link)", all(v[1].startswith("saver/" if v[0] == "saver" else "home/") for k, v in theirs.items() if v[0] != "photos" and k not in ("تعتيم الليل",)),
      [(k, v) for k, v in theirs.items() if not v[1].startswith("saver/" if v[0] == "saver" else "home/")])
check("the search finds every row of the settings by its name (but its own)", [k for k, v in find.items() if v[2] != "true"] == ["بحث في الإعدادات"], [k for k, v in find.items() if v[2] != "true"])
used = [k for r in rows for k in [r[3], *r[4].split("|"), *r[5].split("|")] if k]
check("every row a room names is a row of the settings (no stale name)", all(k in find for k in used), [k for k in used if k not in find])
inroom = {room: [k for r in rows if r[0] == room for k in [r[3], *r[4].split("|"), *r[5].split("|")] if k and k != "الألوان والإضاءة"] for room in ("home", "saver")}
check("no row stands twice in one room", all(len(v) == len(set(v)) for v in inroom.values()), {r: [k for k in v if v.count(k) > 1] for r, v in inroom.items()})
check("the arrows: every place answers every key with a real place, none leaves the page, every picture and row is reached, Back always gets out", int(walk[1]) > 100000 and not (walk[2:] and walk[2]), walk)

# ---- the wiring: the settings' own source
sa, page, prefs, hub = read("SettingsActivity.java"), read("ScreenPage.java"), read("Prefs.java"), read("SettingsHub.java")
WHATS = read("RoomChoices.java")
check("every old way to a row of the two sections (a search, an old link, what is new) goes through open() or the start, and both hand it to the page",
      re.search(r"void open\(String category\)[^\n]*\n(?:[^\n]*\n){0,14}?[^\n]*roomsFor\(category\)[^\n]*openRooms\(category,", sa) is not None and "openRooms(room, roomWant)" in sa, "open/onCreate")
def many(name):   # how many entries a list of RoomChoices has
    return len(re.search(name + r" = \{([^}]*)\}", WHATS).group(1).split(","))


tiles = {r[1]: len([k for k in r[4].split("|") if k]) for r in rows if r[0] == "saver"}
check("R-1463: every button of «الصور» and «حول الساعة» has its own picture and sign (a sixth button with five pictures closed the settings on every TV)",
      tiles["photos"] == many("PHOTO_PICS") == many("PHOTO_ICONS") and tiles["around"] == many("AROUND_ICONS"), (tiles, many("PHOTO_PICS"), many("PHOTO_ICONS"), many("AROUND_ICONS")))
check("the old lists are left in: a TV where the page cannot be made gets the two sections back, on the row it asked for",
      "catch (RuntimeException | OutOfMemoryError e)" in sa and "noRooms = SettingsHub.apart = true;" in sa and "forceWant = want;" in sa and "!noRooms && roomed(category)" in sa)
check("the page has no action of its own for a row: OK runs what the settings put on that row", "Runnable act = actions.get(key); if (act != null) act.run();" in sa and "if (SettingsHub.isGroup(rare.get(i))) page(rare.get(i), null); else host.run(rare.get(i));" in page and "host.run(c.opens)" in page)
check("the page follows once the settings are drawn again, and closes with them", "rooms.refresh();" in sa and sa.count("if (rooms != null) rooms.close();") >= 2 and "if (rooms != null) rooms.onPause();" in sa)
check("no page runs under another window, behind the settings, on the doors or on a weak TV", all(x in page for x in (
      "else h.postDelayed(away, 300);", "if (!showing() || !root.hasWindowFocus() || mode == ScreenRooms.DOORS) return;", "if (saver && !calm) {", "asked++; dropWeb(); letGo(); SMALL.evictAll(); });")))
check("R-1215: the rare rows past the eighth are drawn, a picture asked for before the page stands is not dropped, and the page never waits for a photo",
      "moreBox.getLayoutParams().height = px(Math.max(1, rare.size()) * PITCH);" in page and "if (closed) return;" in page and "isAttachedToWindow" not in page and "behind.put(b, false)" in page)
check("R-1216: a rare row that goes up is cut at the list's edge, never drawn over the heading, and a heading grows only a little with the TV's large letters",
      "window.setClipBounds(" in page and "face == display ? Math.min(letters, 1.1f) : letters" in page and "* letters);" not in page)
check("a tile of an icon or a word alone is read under the focus too", "sign.setColorFilter(in[0] ? ink : look.text)" in page and "said.setTextColor(in[0] ? ink : look.text)" in page)
check("R-1215: the screensaver's part switched off in the home's room: its door goes at once; a list that empties gives the focus back to its row",
      "doorCount != (prefs.partOff(Parts.SAVER) ? 1 : 2)" in page and page.count("go(ScreenRooms.LIST, row); return; }") >= 2)
check("the arrows are the table's alone: no key goes to Android's own search", "ScreenRooms.next(mode, at, key," in page and "return true;   // an arrow never leaves" in page and "setNextFocus" not in page)
m = re.search(r"String saverPreview\(Context \w+, String change\) \{(.*?)\n    \}", prefs, re.S)
check("the large screen shows the choice before it is saved: its part of the address stands before the saved ones, and nothing is saved by the look", m and "change" in m.group(1) and ".edit()" not in m.group(1) and ".edit()" not in page)
lists = [x[1:] for x in lines if x[0] == "rare"]
flat = {}
for r_, i_, g_, names_ in lists: flat.setdefault((r_, i_), []).extend((n, g_) for n in names_.split("|") if n)
check("4.5 the rare rows of one job are one row, and none is lost: every rare row stands in one list, a group's rows on the group's own, and a group with nothing in it is not there",
      all(sorted(n for n, _ in flat.get((r[0], r[1]), [])) == sorted(x for x in r[5].split("|") if x) for r in rows) and any(g != "-" for v in flat.values() for _, g in v)
      and next(x for x in lines if x[0] == "empty")[1] == "true", flat)
look = [n for n, g in flat[("home", "look")] if g == "-"]
check("4.5 «الشكل ← خيارات أكثر»: the several ways to the same parts are one row, first in the list", look[0] == "رتّب الشاشة بنفسك" and len(look) == 7 and not set(look) & {"التخطيط", "ترتيب الشاشة", "تخصيص", "المظهر على الرئيسية"}, look)
check("4.5 Back in a group's list is the row that opened it, a link to a row inside opens its list, and leaving the rare rows forgets it",
      "if (mode == ScreenRooms.MORE && key == ScreenRooms.BACK && group != null) { page(null, group); return; }" in page and "group = SettingsHub.groupOf(want);" in page and "if (to != ScreenRooms.MORE) group = null;" in page)
app = read("AppearanceActivity.java")
check("4.5 light and dark once: the page of the colours opened from «شاشتك» does not ask it again; opened any other way it still has it",
      'if ("light".equals(c[0]) && getIntent().getBooleanExtra(NO_LIGHT, false)) continue;' in app and "putExtra(AppearanceActivity.NO_LIGHT, rooms != null && rooms.showing())" in sa and 'case "home/colors":' in WHATS and "p.setAppearance(v)" in WHATS)
pics = set(re.findall(r'"savers/([a-z]+)\.jpg"', page + WHATS)) | {"clean", "info", "big", "frame", "dayline", "noayah"}
have = {p.stem: p.stat().st_size for p in (ROOT / "android/app/src/main/assets/savers").glob("*.jpg")}
check("every picture of the screensaver's room is in the app, each under 120 KB", pics <= set(have) and all(v < 120_000 for v in have.values()), (pics - set(have), have))
english = {p.stem: p.stat().st_size for p in (ROOT / "android/app/src/main/assets/savers/en").glob("*.jpg")}
check("R-1479: the same pictures from the English page for an English TV, asked for in the one place that reads them", set(english) == set(have) and all(v < 120_000 for v in english.values())
      and 'if (path.startsWith("savers/") && !path.startsWith("savers/en/") && S.en()) {' in (APP / "ScreenSketch.java").read_text(encoding="utf-8"), (set(have) ^ set(english), english))
check("each design has its picture", set(re.findall(r'\{"(\w+)"', prefs[prefs.index("SAVER_DESIGNS ="):prefs.index("SAVER_DESIGNS =") + 900].split("};")[0])) <= set(have))
check("the pictures are read off the main thread", all("io.execute" in page[page.index(h):page.index(h) + 900] for h in ("private void doorPictures()", "private void small(")))
# the owner, 27 Dec: the look, the parts, the cards, the bar's kind and size, the colours, the clock and the background: a door, then one press
near = {"home": ["أشكال جاهزة", "أجزاء UrTV", "الخلفية", "صوري", "الساعة", "شكل الساعة", "البطاقة الأولى", "البطاقة الثانية", "البطاقة الثالثة", "شكل البطاقة", "حجم البطاقات",
                 "شكل التطبيقات", "حجم الشريط الزجاجي", "تطبيقات في الشريط", "الألوان والإضاءة"],
        "saver": ["تصميم شاشة التوقف", "صور شاشة التوقف", "صوري", "أضف صوري من الجوال", "احذف صورة", "حجم الساعة", "شكل الساعة", "إظهار الآية والحديث", "الآية والحديث", "المحتوى", "الشريط في الوسط", "بدء شاشة التوقف بعد"]}
for room, want in near.items():
    first = [k for r in rows if r[0] == room for k in [r[3], *r[4].split("|")]]
    check(f"{room}: what people change is a door and one press away, never behind «خيارات أكثر»", all(k in first for k in want), [k for k in want if k not in first])
check("no two things of the settings are called «tvOS»: the ready look has the name, its bar has its own, and the old names still find their rows",
      '"مربعات ملونة", "شريط زجاجي"}' in prefs and "شريط tvOS\", LOOK" not in hub and '{"حجم شريط tvOS", "حجم الشريط الزجاجي"}' in hub and "key = today(key);" in hub
      and 'SettingsHub.today(getIntent().getStringExtra("want"))' in sa)
print(f"\n{fails} failed" if fails else "\nall passed")
sys.exit(bool(fails))
