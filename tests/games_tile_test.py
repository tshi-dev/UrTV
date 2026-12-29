#!/usr/bin/env python3
"""4.4 «الألعاب» as a tile of the apps row (GamesTile.java): second by default in every look, once on a TV that updates and without moving its apps,
moved, taken out and hidden like any app, gone with the games part and in kids mode, opened as «مركز التحكم» opens the games.
Run: python3 tests/games_tile_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok

src = lambda n: (HOME / n).read_text(encoding="utf-8")
def fn(s, head):
    s = s[s.index(head):]
    depth = 0
    for i, c in enumerate(s):
        depth += (c == "{") - (c == "}")
        if c == "}" and depth == 0:
            return s[:i + 1]
tile, dock, main, allapps, arrange, names = src("GamesTile.java"), src("Dock.java"), src("MainActivity.java"), src("AllAppsActivity.java"), src("DockActivity.java"), src("InputNamesActivity.java")

check("no Android in GamesTile", "import android" not in tile)
check("it is there only while the games are on, the app that has them is on the TV and kids mode is off, and hidden it is not", all(x in fn(dock, "static boolean gamesOn(") for x in
      ('!PartsHome.off(c, "games")', "installed(c, MainActivity.SAVER_PKG)")) and 'gamesOn(c) && !prefSet(c, "hidden").contains(GamesTile.PKG)' in fn(dock, "static boolean gamesListed(")
      and "gamesListed(c) && !Parental.state(c).kids" in fn(dock, "static boolean gamesHere("))
check("the row is read with it: the home's and every other reader of the favourites", "GamesTile.read(" in fn(main, "private String[] loadDock()") and "if (!gamesShown) row.remove(GamesTile.PKG);" in fn(main, "private String[] loadDock()")
      and "GamesTile.read(" in fn(dock, "static List<String> saved("))
put = re.compile(r'putString\("dock",')
check("every way that saves the row goes through Dock.putRow, which marks it as saved with the tile", sum(len(put.findall(f.read_text(encoding="utf-8"))) for f in HOME.rglob("*.java")) == 1
      and '.putBoolean("games_tile", true)' in fn(dock, "static void putRow(") and all("putRow(" in x for x in (fn(dock, "static void save("), fn(dock, "static void saveExact("), fn(dock, "static void saveApps("), fn(main, "private void saveDock("), names)))
check("saved while the person cannot see it (the games off): it keeps its place", "gamesListed(c) ? row : GamesTile.keep(saved(c), row)" in dock)
check("the default order has it second again", '.remove("dock").remove("dock_exact").remove("games_tile")' in fn(dock, "static void reset("))
check("taken out on the row as it was found: saved even though the apps did not change", "|| !Dock.gamesPlaced(this)" in fn(main, "private void saveDock("))
check("OK opens the games as «مركز التحكم» does, behind the same lock", 'GamesTile.is(app.pkg)) card.setOnClickListener(v -> guarded(ParentalPolicy.HOME_GAMES, null, app.label, () -> openOurSettings(false, "games")))' in main
      and '@Override public void openGames() { if (guests != null) guestGames(); else MainActivity.this.openOurSettings(false, "games"); }' in main)
apps = fn(main, "private List<App> loadApps(")
check("in the row where it stands, else with «كل التطبيقات», on the home's grid and in its own page", "if (Dock.gamesHere(this))" in apps and "out.add(calm(gamesApp(), null, pm))" in apps
      and "Dock.gamesHere(this)" in fn(allapps, "private List<Item> items()") and "GamesTile.PKG" in fn(allapps, "private List<Item> items()"))
art, mark, center = fn(main, "private App gamesApp()"), src("GamesMark.java"), src("ControlCenter.java")
check("its own art in every way of the row: the wide tile with its name, the square, the glass's squircle", 'games("games:", a.label, false)' in art and 'games(glass ? "games:g:" + squareArt() + ":" : "games:q:", null, glass)' in art and "GlassArt.appIcon(d" in fn(main, "private Drawable gamesArt(")
      and "GamesMark.tile(new Canvas(tile), w, h, name," in fn(main, "private Drawable gamesArt("))
check("the picture is the language's own: a change of it draws the name again", '(S.en() ? "en" : "ar")' in fn(main, "private Drawable games("))
check("R-1079 (the owner: «the games' characters are good inside the games, but never outside»): the tile and the control centre's block have our joystick, near white behind it on the tile, its stick the word's first letter or beside the word",
      "GROUND = 0xFFF5F5F5, INK = 0xFF26221E;" in mark and re.search(r"static final boolean ALEF = (true|false);", mark) and "decode" not in mark and "R." not in re.sub(r"/\*.*?\*/", "", mark, flags=re.S) and "new GamesMark(" in fn(center, "private void buildLiving()"))
check("R-1079: a screen reader hears the whole name, never the word without its alef", 'a.label = S.t("الألعاب");' in art and "substring" not in art and "setContentDescription" not in mark)
check("R-1079: the same one in «كل التطبيقات», in «ترتيب المفضلة» and on the round button", "GamesMark.icon(this" in allapps and "GamesMark.icon(this" in arrange and 'R.drawable.ic_games, () -> { dismiss(); host.openGames(); }' in center)
check("the joystick is our own drawing and says so", "Our own drawing" in (ROOT / "android/launcher/src/main/res/drawable/ic_games.xml").read_text(encoding="utf-8") and "ic_games" not in (ROOT / "THIRD_PARTY_NOTICES.md").read_text(encoding="utf-8"))
check("R-1079: nothing changes on it with the focus but what changes on every tile (one picture, not two)", "app.lit" not in main and "Drawable lit;" not in main)
hers = [f.name for f in HOME.rglob("*.java") if re.search(r"GamePeople|GameArt|GamesArt|games_wide|games_square|people\.json", f.read_text(encoding="utf-8"))]
kept = [str(f.relative_to(ROOT)) for f in (ROOT / "android/launcher/src/main").rglob("*") if f.name.startswith(("games_", "people."))] + [n for n in ("games/art/make_tile.mjs",) if (ROOT / n).exists()]
check("R-1079: no character of the games is anywhere in the home app: no picture of them, no maker of one, no line that reads one", not hers and not kept, hers + kept)
check("R-1073: the tile asks for «مركز التحكم» as well as for our settings (tests/parental_policy_cases.tsv has the rule), and the games open only behind that question", main.count("openOurSettings(false, \"games\")") == 2 and main.count("ParentalPolicy.HOME_GAMES") == 1)
show = fn(main, "private void showApps(")
check("it never fills a row it was taken out of, and «الوضع البسيط» keeps its few apps", "other.remove(GamesTile.PKG);" in show and "if (simpleApps > 0) rest.add(d);" in show)
check("hidden, it comes back from «المخفية» as an app does", "hiddenFound.put(GamesTile.PKG, null)" in fn(main, "private void startAppsEdit(") and "tile(gamesApp(), false)" in fn(main, "private boolean ensureTile(")
      and 'GamesTile.is(pkg)) return S.t("الألعاب")' in fn(main, "private String appLabel("))
menu = fn(main, "private void showAppMenuNow(")
check("its menu has what a tile has (move, hide, the star), never an app's details, store, uninstall, icon or lock", all(x in menu for x in
      ("app = !games && !source;", "if (app) o.lock", "if (app) o.info", "!app ? null : AppStore.storeIntent", "app && AppStore.canUninstall", "if (!kids && app) o.icon = ")) and "if (s.info != null) small.add(new MenuBox.Line(R.drawable.ic_info, INFO, s.info));" in src("AppOptions.java"))
check("R-1074: the last tile taken out of the row by the star or hidden: the focus is asked of a row that may be empty", menu.count("saveDock(dock, GamesTile.beside(dock, i));") == 2 and "dock.get(" not in menu)
check("R-1075: the row that shows is filled only as far as the person made it, on the home (every look) and in every other reader", "GamesTile.floor(have, java.util.Arrays.asList(wanted), Dock.gamesPlaced(this), MIN_DOCK)" in show
      and "GamesTile.floor(row, saved(c), placed, MIN)" in fn(dock, "static List<String> shown("))
check("R-1076: the hold menu and both editors ask the same two rules (the tile may always come and go, an app keeps the least and the most)", menu.count("GamesTile.mayGo(dock, pkg, MIN_DOCK)") == 2 and "GamesTile.mayCome(dock, pkg, MAX_DOCK)" in menu
      and "GamesTile.mayGo(row, row.get(i), Dock.MIN)" in fn(arrange, "private void remove(") and "GamesTile.mayGo(row, row.get(at), min)" in src("FavEdit.java") and "GamesTile.is(order.get(at))" in src("AppsEdit.java")
      and "row.isEmpty() ? null : row.get(at)" in fn(main, "private void leaveEdit()"))
check("the games turned on or off, or kids mode: the row follows at the next look at the settings", "gearNew |= gamesTurned();" in main and "Dock.gamesHere(this) == gamesShown" in fn(main, "private boolean gamesTurned()"))
check("«ترتيب المفضلة» has it too, beside the ten", 'apps.put(GamesTile.PKG, S.t("الألعاب"))' in arrange and arrange.count("GamesTile.max(row, Dock.MAX)") == 5)
check("the computer names it @games: set, hide and show take it", (ROOT / "optimize/dock.sh").read_text(encoding="utf-8").count("^(@games|") == 2 and "apps.put(GamesTile.PKG" in src("DockReceiver.java"))
tray = fn(main, "final class TraySnap extends")
check("R-1071: the row opens at the focused tile in Arabic (Android mirrors the first place once more)", "boolean first = !isLaidOut();" in tray
      and tray.index("boolean first = !isLaidOut();") < tray.index("super.onLayout(changed, l, t, r, b);") < tray.index("scrollBy(computeScrollDeltaToGetChildRectOnScreen(at), 0);") < tray.rindex("wholeOnly();"))
check("a backup takes the mark with the row", '"b", "dock_exact games_tile ' in src("BackupRule.java"))
check("FEATURES.md and SETTINGS.md say so", "مربع الألعاب" in (ROOT / "docs/FEATURES.md").read_text(encoding="utf-8") and "@games" in (ROOT / "docs/SETTINGS.md").read_text(encoding="utf-8"))
if not shutil.which("javac"):
    print("SKIP games tile: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "-d", tmp, str(HOME / "GamesTile.java"), str(ROOT / "tests/GamesTileRun.java")], check=True, stderr=subprocess.DEVNULL)
    got = dict(l.split("\t") for l in subprocess.run(["java", "-cp", tmp, "sa.urtv.home.GamesTileRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines())
want = {"an update: second, the others in their order": "a,@games,b,c", "an empty row": "@games", "saved with it: where it was left": "a,b,@games,c", "taken out: never again": "a,b,c",
        "read twice": "a,@games,b", "the first app is not on this TV": "b,@games,c", "moved by the person: not touched": "a,b,@games", "saved while it cannot be seen": "b,@games,a",
        "saved while it cannot be seen, a shorter row": "a,@games", "nothing to keep": "b,a", "ten apps and it": "11 10", "the fewest": "6 5 5",
        "R-1074: the row was the tile alone": "null", "R-1074: beside the one that went": "a a b",
        "R-1075: taken out of four and it: four stay": "4", "R-1075: a favourite went from the TV: filled as before": "5", "R-1075: five and it": "5", "R-1075: the games turned off: the four stay": "4",
        "R-1075: never an empty row": "5", "R-1075: not saved with it yet, and saved with it there": "6 5", "R-1076: out at the least, an app not": "true false true", "R-1076: in beside ten, an app not": "true false true"}
for k, v in want.items():
    check(f"games tile: {k}", got.get(k) == v, f"{got.get(k)!r}, wanted {v!r}")
sys.exit(1 if failed else 0)
