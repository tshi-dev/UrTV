#!/usr/bin/env python3
"""4.4 «صفوف تحت المفضلة» (a user who compared us with other TV homes): ▼ past the favourites reveals rows of the apps by kind (films and series,
sports, kids, games, sound, news, tools) under «كمّل المشاهدة». The home stays clean: nothing is built before that ▼; ▲ goes back up to the
favourites; the focus is never lost; a setting turns them off. AppKinds runs for real here (tests/AppKindsRun.java); the home's wiring, the lazy
building and the setting are checked in the source. Needs javac.   python3 tests/home_rows_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
main, kinds, snap = read(HOME / "MainActivity.java"), read(HOME / "AppKinds.java"), read(HOME / "ConfigSnapshot.java")
prefs, recv, settings, hub = read(APP / "Prefs.java"), read(APP / "SaverReceiver.java"), read(APP / "SettingsActivity.java"), read(APP / "SettingsHub.java")
fn = lambda src, name: src[src.index(name):].split("\n    }\n")[0]

# ---- AppKinds for real
if not shutil.which("javac"):
    print("SKIP app kinds: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "tests/i18n_home_stub/S.java"), str(HOME / "Tr.java"), str(HOME / "RemoteButtons.java"),
                        str(HOME / "SuggestedApps.java"), str(HOME / "AppKinds.java"), str(ROOT / "tests/AppKindsRun.java")], check=True)
        out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.AppKindsRun"], check=True, capture_output=True).stdout.decode("utf-8")
    v = dict(l.split(" = ", 1) for l in out.splitlines() if " = " in l)
    check("the well-known TV apps by package (the remote's own buttons): YouTube and Netflix are films and series, YouTube Kids is for the kids",
          (v["youtube"], v["netflix"], v["ytkids"]) == ("video", "video", "kids"))
    check("kids and sports, which Android has no category for, from whole words of the package (kids, spacetoon, sports, bein); «tod» inside «today» is nothing",
          (v["kids_word"], v["kids_word2"], v["sports_word"], v["bein"], v["not_a_word"]) == ("kids", "kids", "sports", "sports", "null"))
    check("«تطبيق المباريات» is in «رياضة» (UrTV Player, its default, stays a video app)", (v["match_app"], v["player_not_sports"]) == ("sports", "video"))
    check("then what the app says it is (ApplicationInfo.category): video, game, audio, news, tools; social and no category: no row",
          (v["cat_video"], v["cat_game"], v["cat_audio"], v["cat_news"], v["cat_tools"], v["cat_social"], v["none"], v["null"]) == ("video", "games", "audio", "news", "tools", "null", "null", "null"))
    check("ours and the TV's settings are tools", (v["ours"], v["settings"]) == ("tools", "tools"))
    check("the rows in one fixed order, each with its apps in the home's order, cut to the cells the tray shows; a kind of fewer than three apps has no row of its own",
          v["rows"] == "video,a,c,f | other,g,b,i" and v["rows_wide"] == "video,a,c,f,h | other,g,b,i,e", (v["rows"], v["rows_wide"]))
    check("the kinds with fewer than three go together into «تطبيقات أخرى» when that makes three; never a row of one or two apps",
          v["rows_two"] == "other,a,b,c" and v["other_title"] == "تطبيقات أخرى" and "MIN_APPS = 3" in kinds, (v["rows_two"], v["other_title"]))
    check("at most five rows; nothing for no kinds or a bad list; an app once", (v["rows_cap"], v["rows_none"], v["rows_bad"], v["rows_dup"]) == ("1", "0", "0", "video,a,b,c"))
    check("the rows' names are ours, in Arabic (Saudi, short), English through i18n/en", v["titles"] == "أفلام ومسلسلات,رياضة,للصغار,أدوات", v["titles"])

# ---- the home: lazy, wired, the focus kept
check("the box is its own, after «كمّل المشاهدة» and before «كل التطبيقات», the same sides and padding; empty when the home is built",
      main.index("content.addView(tvRowsBox") < main.index("content.addView(kindRowsBox") < main.index("content.addView(appsLabel")
      and "kindRowsBox.setPadding(bar(FavBar.PAD_SIDE), 0, bar(FavBar.PAD_SIDE), 0);" in main
      and main.count("showKindRows();") == 2 and "if (kindRevealed) showKindRows();" in fn(main, "private void showApps(") and "kindRevealed = true;" in fn(main, "private boolean revealKindRows("))
dispatch = fn(main, "private boolean dispatchKey(KeyEvent e)")
check("built only on ▼ from the favourites (or the last row of «كمّل المشاهدة»), before Android looks for the next focus: the key goes on to them",
      "if (onTray && trayBelow(from)) return false;" in fn(main, "private boolean revealKindRows(") and "allAppsCard.getId() == id" in fn(main, "private boolean trayBelow(")   # R-634: glass in rows, the rest of the tray first
      and "if (!trayBelow(c)) c.setNextFocusDownId(" in main and
      "if (e.getAction() == KeyEvent.ACTION_DOWN && e.getKeyCode() == KeyEvent.KEYCODE_DPAD_DOWN && revealKindRows(getCurrentFocus())) return true;" in dispatch
      and "removeOnGlobalLayoutListener(this);" in fn(main, "private boolean revealKindRows(") and "first.get(Math.min(at, first.size() - 1)).requestFocus();" in fn(main, "private boolean revealKindRows(")
      and dispatch.index("revealKindRows(") < dispatch.rindex("return super.dispatchKeyEvent(e);")
      and "boolean onTray = dockCards.contains(from)" in main and "boolean onLastTv = !tvCards.isEmpty() && tvCards.get(tvCards.size() - 1).contains(from);" in main)
show = fn(main, "private void showKindRows()")
check("from the apps already in memory: no query, no picture fetched, no thread; the same rows are never built again (the focus keeps its card)",
      "getContentResolver" not in show and "execute(" not in show and "new Thread" not in show and "if (sig.toString().equals(kindSig)) return;" in show
      and "cs.newDrawable(getResources())" in fn(main, "private View kindCard("))
check("no card cut, no row that scrolls: at most the cells a tray shows (as «كمّل المشاهدة»), each a favourite's width, the rest empty cells",
      "HorizontalScrollView" not in show and "int n = rowCells();" in show and "stage() != null ? barShown() : Math.min(barShown(), TvRowsPick.cells(dockCards.size(), MIN_DOCK));" in main
      and "line.addView(box, tv != null ? dockCell(i, n) : underCell(i, n));" in show and "line.addView(new View(this), tv != null ? dockCell(i, n) : underCell(i, n));" in show and "if (couch == null) return dockCell(i, n, dockCards.size());" in main)   # «كنبة»'s own cells: tests/couch_rows_test.py
wire = fn(main, "private void wireKindRows()")
check("▲ row by row to the favourites (or «كمّل المشاهدة»), ▼ to the apps; the row above leads down into them and the first apps row up from the last",
      "wireKindRows();" in fn(main, "private void wireFocus()") and fn(main, "private void wireFocus()").index("wireKindRows();") < fn(main, "private void wireFocus()").index("if (edit != null) wireEditFocus();")
      and "d > 0 ? dockCards.get(Math.min(i, d - 1)).getId()" in wire and "above.get(i).setNextFocusDownId(first.get(" in wire
      and "gridCards.get(j).setNextFocusUpId(bottom.get(" in wire and "allAppsCard.setNextFocusDownId(" in wire)
check("«زجاجي» in rows keeps its own ▼ inside the tray", "if (!trayBelow(c)) c.setNextFocusDownId(" in wire and "if (id == View.NO_ID || id == c.getId()) return false;" in fn(main, "private boolean trayBelow(") and "!trayBelow(allAppsCard)" in wire)
check("the focus is never lost: a card built again gets it back at its place, rows that go hand it to the favourites",
      "kindCards.get(hadRow).get(Math.min(hadAt, kindCards.get(hadRow).size() - 1)).requestFocus();" in show
      and "if (had && !dockCards.isEmpty()) dockCards.get(0).requestFocus();" in fn(main, "private void clearKindRows()"))
card = fn(main, "private View kindCard(App app, String kind)")
check("a card is as «كمّل المشاهدة»'s (1.12, the lift, the ring), its row's label is the kind only, OK opens it behind its own lock (as a grid tile)",
      "scaleTo(v, has ? 1.12f : 1f);" in card and "guarded(ParentalPolicy.GRID, pkg, label," in card and "kindNames.get(" not in card
      and "scrollToKindRow(line);" in card)
check("the page slides to a row once it is laid out (a row just built has no place yet)", "if (!line.isLaidOut() || !kindRowsBox.isLaidOut())" in fn(main, "private void scrollToKindRow("))
check("never in «الوضع البسيط» or an edit mode; the look recolours the names; the margins follow the bar", "cleanShown || edit != null || appsEdit != null" in fn(main, "private boolean kindRowsWanted()")
      and "clearKindRows();" in fn(main, "private void applyClean()") and "for (TextView t : kindNames)" in main and "kindRowsBox.setLayoutParams(k);" in main)
check("the inputs (a favourite HDMI) are not apps of a kind", "InputFav.isInput(a.pkg)" in show)
check("the app's own category is read on the loading thread with the rest", "a.kind = ai.applicationInfo.category;" in fn(main, "private App appOf("))
check("«كمّل المشاهدة» is as it was: its own row, its wiring, its loader", "c.setNextFocusDownId(!tvCards.isEmpty() ? tvCards.get(0).get(" in fn(main, "private void wireFocus()")
      and "loadTvRows();   // what one watched since" in main)

# ---- the setting
check("the setting: by the look until chosen (R-933, tests/off_until_yes_test.py), the fragment speaks only of another choice, the home reads it without a query (ConfigSnapshot.known)",
      'boolean homeRows() { return sp.getBoolean("homeRows", rowsByLook(homeLayout())); }' in prefs and "+ rowsPart()" in prefs
      and "rowsByLook(homeLayout)" in fn(snap, "boolean rowsOn()")
      and "ConfigSnapshot s = ConfigSnapshot.known();" in fn(main, "private boolean kindRowsWanted()"))
check("off in the settings: the rows go at the next read, the focus handed back", "if (kindRevealed && !cfg.rowsOn()) clearKindRows();" in main)
check("the settings row «صفوف تحت المفضلة» (SettingsHub ROWS, ORDER, SCOPES), the receiver's homerows, saver.sh homerows, show",
      'row("صفوف تحت المفضلة",' in settings and '{"صفوف تحت المفضلة", LOOK}' in hub and '"كمّل المشاهدة", "صفوف تحت المفضلة", H + "الساعة والنص"' in hub
      and '{"صفوف تحت المفضلة", "home"}' in hub and 'i.getStringExtra("homerows")' in recv and '"\\nhomerows: "' in recv
      and "homerows) set1 homerows" in read(ROOT / "optimize/saver.sh") and "| صفوف تحت المفضلة | `optimize/saver.sh homerows on`" in read(ROOT / "docs/SETTINGS.md"))

print("FAILED: %d" % failed if failed else "all passed")
sys.exit(1 if failed else 0)
