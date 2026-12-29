#!/usr/bin/env python3
"""«شكل شاشة الإعدادات: tvOS»: the third style of the settings screen, the 4.3.2 screen's logic (its screens, Back up a screen, the same rows, search
and actions). 22 December 2026 (the owner approved the picture tvos-set.jpg, docs/design/LAYOUT.md §11): one list of plain rows in groups, a name and what is
set now, the focused one white and 1.035 as large; beside it the home as it is now with a title and two short lines (TvosHub), in place of the icon in a
glass square; on a weak TV nothing grows. Read from the code.   python3 tests/settings_tvos_test.py"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
st, prefs, ts, recv = read(APP / "SettingsActivity.java"), read(APP / "Prefs.java"), read(APP / "TvosStyle.java"), read(APP / "SaverReceiver.java")
saver = read(ROOT / "optimize/saver.sh")
th, words = read(APP / "TvosHub.java"), read(APP / "Words.java")
cut = lambda s, a, b: s[s.index(a):s.index(b, s.index(a))]

check("the list and picture (its name was «tvOS» until R-1561) is the third choice of «شكل شاشة الإعدادات» (stored tvos), from the one list the row, the command and the receiver read",
      'SETTINGS_STYLES = {"buttons", "couch", "tvos"};' in prefs and 'SETTINGS_STYLE_NAMES = {"أزرار", OneLook.NAME, "قائمة وصورة"};' in prefs
      and "Prefs.SETTINGS_STYLES" in recv and "settingsstyle buttons|couch|tvos" in saver)
check("an update changes nothing: the style read the first time is the screen the TV shows (never tvOS by itself)",
      'v = couchOn() || sp.getBoolean("uiOneForm", false) || SIDE_FOR_NEW_SETUPS && FreshInstall.is(ctx) ? "couch" : "buttons";' in prefs and "static final boolean SIDE_FOR_NEW_SETUPS = true;" in prefs)   # 4.4 the owner: the side list for new setups (on; R-470)
check("the 4.3.2 logic: classic stays true with tvOS (its screens, Back up a screen, search), TvosStyle only draws",
      'classic = !"couch".equals(prefs.settingsStyle());' in st and 'if ("tvos".equals(prefs.settingsStyle())) ts = new TvosStyle(this);' in st
      and "if (ts != null) { tvosHead(); return; }" in st)
hub = cut(st, "private void tvosHub(", "private View tvosAdd(")
import re  # noqa: E402
column = cut(th, "static void column(", "// ------")
check("one list: a row a line on the first screen, ▲ ▼ along it; at its two ends and to the sides the key ends there", "TvosHub.column(cards);" in hub
      and "t.setNextFocusUpId(first ? View.NO_ID : rows.get(i - 1).getId());" in column and "t.setNextFocusDownId(last ? View.NO_ID : rows.get(i + 1).getId());" in column
      and "t.setNextFocusLeftId(View.NO_ID);" in column and "t.setNextFocusRightId(View.NO_ID);" in column
      and "ends(t);" in column and all(f"code == KeyEvent.KEYCODE_DPAD_{d.upper()} && v.getNextFocus{d}Id() == View.NO_ID" in cut(th, "static void ends(", "// ------") for d in ("Up", "Down", "Left", "Right")))   # the ads: an arrow ends where no way is named, so the line over the settings can be one
def selves(s):   # an arrow to itself: v.setNextFocusUpId(v.getId()), or a neighbour clamped at the list's end
    return [m.group(0) for m in re.finditer(r"(\w+)\.setNextFocus\w+Id\((?:[^;]*[?:] *)?\1\.getId\(\)\)|setNextFocus\w+Id\([^;]*Math\.(?:max\(0, *\w+ - 1|min\([^;]*\.size\(\) - 1)[^;]*;", s)]
LAUNCHER = ROOT / "android/launcher/src/main/java/sa/urtv/home"
new = {p.name: selves(read(p)) for d in (APP, LAUNCHER) for p in sorted(d.glob("Tvos*.java"))}
new["SettingsActivity.tvosHub"] = selves(hub)
new["SettingsActivity.java"], new["SettingsHub.java"] = selves(st), selves(read(APP / "SettingsHub.java"))
old = cut(st, "private void hub(String want", "private View tile(")   # the 4.3.2 buttons: a way comes from SettingsHub.next, which says NONE at an edge, never the button itself
nexts = cut(read(APP / "SettingsHub.java"), "static int next(int i, int n, int dir, boolean wide)", "static final String[] SHORT_KEYS")
new["SettingsActivity.hub"] = re.findall(r"tiles\.get\(SettingsHub\.next\([^;]*;", old) + ([] if old.count("way(tiles, SettingsHub.next(") == 4 and "TvosHub.ends(t);" in old and "to == SettingsHub.NONE ? View.NO_ID" in st else ["the edge key is not ended"])
new["SettingsHub.next"] = re.findall(r"return [^;]*: i;|return i;|: 0;", nexts)
check("no row or card of tvOS ever points at itself (Android 8.0 follows such an arrow for ever once its view is hidden)", len(new) >= 7 and not any(new.values()), {k: v for k, v in new.items() if v})
check("that check sees the lines it is for", all(selves(x) for x in ("t.setNextFocusLeftId(t.getId());", "t.setNextFocusDownId(dock != 0 ? dock : t.getId());", "t.setNextFocusUpId(cards.get(Math.max(0, i - 1)).getId());",
      "t.setNextFocusDownId(cards.get(Math.min(cards.size() - 1, i + 1)).getId());")) and not selves(column))
check("the home's large card too: the wiring all looks share leaves it no arrow to itself", "if (tv != null) for (int dir : new int[] {View.FOCUS_LEFT, View.FOCUS_RIGHT, View.FOCUS_UP, View.FOCUS_DOWN}) if (FocusLoop.id(t, dir) == t.getId()) FocusLoop.id(t, dir, View.NO_ID);" in read(LAUNCHER / "MainActivity.java"))
rows = re.findall(r'new Row\((\S+?), "((?:[^"])*)", SettingsHub\.(\w+), "[^"]*", (true|false), (true|false), "([^"]*)", "([^"]*)"\)', th)
hubjava = read(APP / "SettingsHub.java")
check("the approved ten rows in their order and groups, then the three the picture has no place for", [r[1] for r in rows] == ["الوضع البسيط", "شاشتك", "البطاقات", "صوري والخلفيات", "الصلاة والأذان", "المباريات والأسواق",
      "التطبيقات", "العائلة والجوال", "الريموت والأزرار", "اللغة والموقع", "شاشة التوقف", "حول والتحديث", "بحث في الإعدادات"] and [i for i, r in enumerate(rows) if r[3] == "true"] == [1, 4, 7, 10], rows)   # 4.4 the owner: «الوضع البسيط» is the first row of the settings, in a group of its own
check("4.4: «شاشة التوقف» and «صوري والخلفيات» are inside «شاشتك»: their rows here are left out while that page can be shown, and the row after it begins the group",
      "if (!noRooms && SettingsHub.door(r.key)) { inside |= r.group; continue; }" in hub and "boolean group = r.group || inside;" in hub and "group && !cards.isEmpty()" in hub)
order = set(re.findall(r"^        \{([A-Z]+),", cut(hubjava, "ORDER = {", "\n    };"), re.M))
check("every section of the settings has a way in", len(order) >= 8 and order <= {r[2] for r in rows}, order - {r[2] for r in rows})
check("beside a row: one title and two short lines, each at most 45 letters", all(0 < len(x) <= 45 for r in rows for x in r[5:]), [x for r in rows for x in r[5:] if len(x) > 45])
check("the preview is the home's own last picture, never one of the look before, else the ready look's; read off the main thread", "prefs.previousLookAt()" in cut(st, "private void tvosHead()", "private String tvShown;")
      and "pics.execute(" in cut(st, "private void tvosHead()", "private String tvShown;") and "th.home(this::setAssetPicture, prefs.preset())" in st)
check("a look chosen on this screen: the home's picture of the look before goes, and it is read again (a read still on its way is of the look before: dropped)",
      re.search(r"since = prefs\.previousLookAt\(\);\s+if \(homeAt != since\) \{\s+homeAt = since;\s+th\.keep\(null\);", cut(st, "private void tvosHead()", "private String tvShown;")) and "homeAt != since) return; th.keep(b);" in st)
check("a ready look is seen before it is chosen: the focus shows its picture, OK applies it", "th.asset(this::setAssetPicture, key)" in hub and "() -> pickLook(key)));" in hub and "else applyPreset(pick);" in st)
check("the tvOS colours on every card and dialog of the screen (one Look: white words, glass rows, the focused one white with dark words)",
      "look = ts.look(look);" in st and st.count("GlassSource.page(this, root, couchVeil()); tvosVeil();") == 3 and "0xFFFFFFFF, 0xFF111111, 0x8C000000" in ts)
check("a weak TV by itself: Motion.lite gives the light version: nothing grows (rows and sections)",
      "light = Motion.lite(c);" in ts and "float grow() { return light ? 1f : GROW; }" in ts and "GROW = 1.035f" in ts and "ts.light, font(" in st
      and "if (ts != null && ts.light) { v.animate().cancel(); v.setScaleX(1f); v.setScaleY(1f); v.setTranslationZ(0); }" in st)
check("the picture's numbers: a list of 860 and a preview of 760 between the home's edges, rows of 74; scaled by the screen's height, words at most 1.15 as large",
      "WIDTH = 1676, LIST = 860, PREVIEW = 760" in th and "ROW = 74, GAP = 8, GROUP = 16" in th and "Math.round(v * sh / 1080f)" in th and "Math.min(1.15f," in th)
check("no file, network or provider work added: TvosStyle is colours and numbers only", not any(w in ts for w in ("File", "ContentResolver", "Thread", "http", "query(")))
check("no «·» or «•» in the tvOS words", not any(d in "".join(re.findall(r'"([^"]*)"', ts + th)) for d in "·•"))
pic = cut(st, "private void setAssetPicture(", "\n    /**")
check("the home's own picture is shown again and again: no other picture lets it go (a recycled one drawn again closed the settings), and a slow one that comes late is dropped",
      "(th == null || !th.isHome(was))) was.recycle();" in pic and pic.index("path.equals(v.getTag())") < pic.index("v.setImageBitmap(got)") and th.count("picture.setTag(null)") == 2)
check("R-840: the frame beside a row is never empty: the home's picture on every row, dimmed under the row's white mark where the row changes nothing on the home",
      "th.home(this::setAssetPicture, prefs.preset());\n        th.mark(r.picture ? 0 : TvosHub.REMOTE.equals(key) ? R.drawable.ic_center : classicIcon(key));" in st and "void icon(" not in th
      and "picture.setColorFilter(DIM);" in th and "mark.setColorFilter(0xFFFFFFFF);" in th and "picture.clearColorFilter();" in th)
for f, how in (("StartActivity.java", "S.wrap(ScreenFit.box(b))"), ("LookPanelActivity.java", "S.wrap(b)")):   # R-761: the first one counts in dp
    check(f"{f} knows the language when it is the first screen of its process", f"super.attachBaseContext({how});" in read(APP / f))
sys.exit(1 if failed else 0)
