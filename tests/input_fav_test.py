#!/usr/bin/env python3
"""An input as a favourite (InputFav.java): «أسماء المصادر» adds it to or takes it off the favourites, the home draws it as a tile with the
input's name and OK switches to it behind the «المصادر» lock; an input the TV no longer reports keeps its place and draws nothing.
Run: python3 tests/input_fav_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok

src = lambda n: (HOME / n).read_text(encoding="utf-8")
fav, main, names = src("InputFav.java"), src("MainActivity.java"), src("InputNamesActivity.java")
check("no Android in InputFav", "import android" not in fav)
check("the home builds a tile for each favourite input, from the TV's reported inputs", "InputFav.isInput(w) ? inputApp(w) : null" in main and "InputLabels.reported(this)" in main.split("private App inputApp(String entry)")[1][:600])
check("OK on it switches to that input behind the «المصادر» lock (the tuner through openLiveTv)", "openFavouriteInput(app)" in main and "guarded(ParentalPolicy.PILL_INPUTS, null, app.label" in main and "openPassthroughInput(t)" in main.split("private void openFavouriteInput")[1][:700])
menu = main.split("private void showAppMenuNow(")[1].split("\n    }\n", 1)[0]
check("a source's box (a long OK and the Menu key had none before 4.4) offers only what a source has: move, out of the favourites, and open it when the TV starts",
      "source = InputFav.isInput(pkg), app = !games && !source;" in menu and "if (!source) o.hide =" in menu and all(w in menu for w in ("if (app) o.lock =", "if (app) o.info =", "!kids && app && AppStore.canUninstall", "Intent shop = !app ? null", "if (!kids && app) o.icon =")), menu)
check("no box on the guests' tile, and none on a source in kids mode", "if (InputFav.GUESTS.equals(pkg) || InputFav.isInput(pkg) && Parental.state(this).kids) return;" in main.split("private void showAppMenu(")[1][:300])
check("saving the favourites keeps a favourite input (it is not a package)", "isInstalled(p) || InputFav.isInput(p)" in main)
check("«أسماء المصادر» adds or takes it off from the name box, at most Dock.MAX, and tells the home", "InputFav.toggle(before, id, GamesTile.max(before, Dock.MAX))" in names and "new android.content.Intent(Dock.CHANGED)" in names)
en = (ROOT / "i18n/en/home.tsv").read_text(encoding="utf-8")
check("the new texts have their English", all(t in en for t in ("أضفه للمفضلة", "شيله من المفضلة", "انضاف للمفضلة", "انشال من المفضلة", "التلفزيون ما عاد يعرض هذا المصدر")))
check("FEATURES.md says where", "أضفه للمفضلة" in (ROOT / "docs/FEATURES.md").read_text(encoding="utf-8"))
if not shutil.which("javac"):
    print("SKIP input fav: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "InputFav.java"), str(ROOT / "tests/InputFavRun.java")], check=True)
    got = dict(l.split("\t") for l in subprocess.run(["java", "-cp", tmp, "sa.urtv.home.InputFavRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines())
iid = "com.tcl.tvinput/.passthroughinput.TvPassThroughService/HW1413744128"
want = {"token": "@input:" + iid, "isInput token": "true", "isInput app": "false", "isInput bare prefix": "false", "idOf": iid,
        "added": "com.netflix.ninja,net.mbc.shahidTV,@input:" + iid, "has": "true", "removed": "com.netflix.ninja,net.mbc.shahidTV",
        "full": "2", "comma refused": "2", "original untouched": "2",
        "keep inputs": "a,b,@input:" + iid, "keep inputs full": "a,@input:" + iid, "keep inputs none": "a", "unreported": "@input:y | @input:x", "count": "2 0", "full row keeps the input": "a,b,@input:x"}
for k, v in want.items():
    check(f"input fav: {k}", got.get(k) == v, f"{got.get(k)!r}, wanted {v!r}")
main_src = (HOME / "MainActivity.java").read_text(encoding="utf-8"); dock_src = (HOME / "DockActivity.java").read_text(encoding="utf-8")
check("review F100 (second pass): «تعديل المفضلة» keeps a saved input the TV did not report (not one the person removed), and «ترتيب المفضلة» counts the inputs against the room",
      "editStart = new ArrayList<>(row);" in main_src and "InputFav.keepInputs(InputFav.unreported(Dock.saved(this), editStart), row, GamesTile.max(row, Dock.MAX))" in main_src
      and "row.size() + InputFav.count(Dock.saved(this)) >= GamesTile.max(row, Dock.MAX)" in dock_src, "")
sys.exit(1 if failed else 0)
