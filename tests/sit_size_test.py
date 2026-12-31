#!/usr/bin/env python3
"""4.4 «مكان جلوسك»: one setting for the size of everything of ours, asked as how far the person sits (SitSize). R-1250: at «المعتاد» every number is the old one and the
screen's own context is used as it is; the words never pass 1.3 and never go under the TV's own large letters; at every place the home's rows stand whole on the screen.
The setting reaches the home, the page and the games by the one fragment, a command, the settings file and the backup. The page itself: tests/sit_size.test.mjs.

    python3 tests/sit_size_test.py      (needs javac)"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H, A = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
read = lambda p: (ROOT / p if isinstance(p, str) else p).read_text(encoding="utf-8")
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


check("the two apps read the setting by one rule: SitSize is the same file in both", read(H / "SitSize.java").replace("package sa.urtv.home;", "") == read(A / "SitSize.java").replace("package sa.urtv.screensaver;", ""))
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        t = Path(tmp)
        for f in ("android/content/Context", "android/content/res/Configuration", "android/content/res/Resources"):   # SitSize.fit's own three, as empty classes
            (t / f).parent.mkdir(parents=True, exist_ok=True)
        (t / "android/content/Context.java").write_text("package android.content; public class Context { public android.content.res.Resources getResources() { return null; } public Context createConfigurationContext(android.content.res.Configuration c) { return null; } }")
        (t / "android/content/res/Configuration.java").write_text("package android.content.res; public class Configuration { public float fontScale; public Configuration(Configuration c) { } }")
        (t / "android/content/res/Resources.java").write_text("package android.content.res; public class Resources { public Configuration getConfiguration() { return null; } }")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, t.rglob("*.java")), *(str(H / f) for f in ("SitSize.java", "FavBar.java", "CouchPlan.java", "TvosPlan.java", "NightPics.java", "ScenePlan.java")), str(ROOT / "tests/SitSizeRun.java")], check=True)
        out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.SitSizeRun"], check=True, capture_output=True, encoding="utf-8").stdout
    rows = [l.split("\t") for l in out.splitlines()]
    get = lambda k: [r[1:] for r in rows if r[0] == k]
    num = lambda r: [float(x) for x in r]
    got = {r[0]: r[1] for r in get("from")}
    check("the place is read from the fragment, and only from its own word; an unknown one is «المعتاد»",
          got == {"": "usual", "a=1&sit=far&b=2": "far", "sit=near": "near", "lang=ar&sit=farther": "farther", "x=1&sit=huge": "usual", "visit=far": "usual", "&sit=far": "far", "transit=near&c=1": "usual"}, got)
    w = {r[0]: num(r[1:]) for r in get("words")}
    check("R-1250: «المعتاد» leaves every font scale of the TV as it is", w["usual"] == [1, 1, 1.3, 1.15, 1.5, .85], w["usual"])
    check("the words grow with the distance, never over 1.3, and never under what the person set on the TV itself",
          w["near"][1] < 1 < w["far"][1] < w["farther"][1] <= 1.3 and all(x <= 1.301 for r in w.values() for x in r[1:4]) and all(r[2] == 1.3 and r[4] == 1.5 and r[3] >= 1.15 for r in w.values()), w)
    row = {(r[0], r[1]): num(r[2:]) for r in get("row")}
    src = read(H / "FavBar.java")
    const = lambda n: int(re.search(r"\b" + n + r" = (\d+)", src).group(1))
    check("R-1250: the banners and the icons of «المعتاد» are the old size", row["usual", "1080"] == [const("BANNER_H") + 2 * const("PAD_TOP"), const("ICON") + 2 * const("PAD_TOP"), const("BANNER_W"), const("ICON")], row["usual", "1080"])
    check("they grow with the distance on both screens, and the row stays under a quarter of the screen (the cards keep their room)",
          all(row["near", h][i] < row["usual", h][i] < row["far", h][i] < row["farther", h][i] < int(h) * (1 if i > 1 else .26) for h in ("1080", "720") for i in range(4)), row)
    seat = {(r[0], int(r[1])): int(r[2]) for r in get("seated")}
    check("fewer and larger tiles far from the TV, more near it, always five to ten; «المعتاد» as the person asked", all(seat["usual", n] == n and 5 <= seat["farther", n] <= seat["far", n] <= n <= seat["near", n] <= 10 for n in range(5, 11)), seat)
    g = [(r[0], *num(r[1:])) for r in get("glass")]
    check("the glass bar keeps its own setting under this one, inside the sizes it is made for", all((s != "usual" or a == b) and .5 <= a <= 1.5 for s, _, a, b in g), g)
    couch = [(r[0], *num(r[1:])) for r in get("couch")]
    bad = [c for c in couch if c[1] <= 12 and not (c[3] >= 0 and c[3] + c[4] <= 1920 and c[5] >= 20 and c[8] >= 0 and c[6] * 1.16 / 2 + c[8] + 4 <= 78)]
    check("«كنبة»: at every place the icons stand in the same tray with a gap, and the focused one with its ring stays inside it", not bad, bad[:3])
    tv = {r[0]: num(r[1:]) for r in get("tvos")}
    check("«tvOS»: whole tiles from edge to edge at every place, the focused one inside its tray and off the next", tv["usual"][:4] == [9, 148, 36, 26] and
          all(abs(2 * t[5] + 2 * t[4] + t[0] * t[1] + (t[0] - 1) * t[2] - 1920) <= 5 and t[1] * t[7] <= t[6] and t[1] * t[7] <= t[1] + t[2] and abs(2 * t[3] + t[1] - t[6]) < 1.1 for t in tv.values()), tv)

prefs, s = read(A / "Prefs.java"), {k: read(p / "S.java") for k, p in (("app", A), ("home", H))}
check("R-1250: nothing is sent, and no context is made, at «المعتاد»", '(SitSize.USUAL.equals(sit()) ? "" : "&sit=" + sit())' in prefs and "if (f == now.fontScale) return c;" in read(H / "SitSize.java"))
check("every page of ours gets it in the one place they all pass (S.wrap), after the density and before the language", all("base = ScreenFit.fit(base);" in x and x.index("base = ScreenFit.fit(base);") < x.index("base = SitSize.fit(base, sit);") < x.index("if (!en()) return base;", x.index("static Context wrap")) for x in s.values()))
check("the cards go one step with it, inside their own three", 'SitSize.NEAR.equals(sit()) ? -1 : SitSize.USUAL.equals(sit()) ? 0 : 1' in prefs and '"&csize=" + cardStep()' in prefs)
check("the games' words grow only for who sits far, inside their own boxes", "GameLetters.grow(root, S.sit());" in read(A / "GameActivity.java") and "if (most <= 1f) return;" in read(A / "GameLetters.java"))
check("nothing moves while the person is choosing: the settings are made again when the page is left, not at the choice", "a.sitSeen();" in read(A / "ScreenPage.java").split("setOnDismissListener", 1)[1][:200] and "p.setSit(v); a.redraw();" in read(A / "RoomChoices.java"))
letters, domino = read(A / "GameLetters.java"), read(A / "DominoActivity.java")
group = domino.split("private void group(List<View> g, Runnable build) {")[1].split("\n    }\n")[0]
check("R-1762: after a domino tile the new words grow as the first ones did, and those that stand there do not grow twice",
      "if (!whole) GameLetters.grow(g, S.sit());" in group and group.index("g.add(") < group.index("GameLetters.grow(") and "whole = true; bar(); hand(); row(); whole = false;" in domino and "GameLetters.grow(root" not in domino
      and "static void grow(List<View> fresh, String sit)" in letters and "for (View v : fresh) one(v, rows);" in letters and letters.count("grow(rows, most);") == 2)
page = read(A / "ScreenPage.java")
check("the focused app's name is written for the seat too, on every row of the home", read(H / "MainActivity.java").count("SitSize.words(S.sit())") == 3)
check("R-1254: the largest letters have their room: the names under the pictures, the one line, and a game's word by its ink", "176 + Math.round((letters - 1f) * 47)" in page and "put(room, line, STAGE_W, 62," in page and "whole(v, p.height)) break;" in read(A / "GameLetters.java"))
check("R-1256: the name under a «كنبة» icon gets its whole box, also when that was asked for inside a layout pass", "if (zoomName.getWidth() != zoomName.getLayoutParams().width) zoomName.requestLayout();" in read(H / "MainActivity.java"))
check("R-1255: a picture the strip has passed is not drawn over the rows, and is there again when the focus is", "setAlpha(i < off ? 0f : 1f)" in page and "for (View t : tileViews) t.setAlpha(1f);" in page)
cell = read(H / "MainActivity.java").split("LayoutParams dockCell(int i, int n, int favs, String way) {", 1)[1].split("\n    }", 1)[0]
check("R-1326: an icon of «كنبة» is as wide as its tray is measured for", "couch != null && FavBar.ICONS.equals(way) ? bar(i < n - ownTiles() ? couch.room.cell() : couch.room.icon()) : FavBar.cellW(" in cell and "int cell() { return wide ? Math.round(icon() * 16 / 9f) : icon(); }" in read(H / "RoomPlan.java"))
check("R-1326: «كل التطبيقات» grows its icons with the seat, and a page in a process of its own reads the seat again with the language",
      "dp(56 * SitSize.things(S.sit()))" in read(H / "AllAppsActivity.java") and 'sit = SitSize.of(sp.getString("sit", null));' in read(H / "S.java").split("void reread(", 1)[1].split("\n    }", 1)[0])
sh, mv, rc, bk = read("optimize/saver.sh"), read("optimize/settings_move.py"), read(A / "SaverReceiver.java"), read(H / "BackupRule.java")
check("a command, the settings file and the backup carry both settings", "  sit) case" in sh and "  iconlook) case" in sh and '"sit", "icon_look"' in mv and 'getStringExtra("sit")' in rc and 'getStringExtra("iconlook")' in rc and " sit iconLook " in bk)
print("done" if not failed else f"{failed} failed")
sys.exit(1 if failed else 0)
