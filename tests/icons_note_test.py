#!/usr/bin/env python3
"""rc8 report 847 («بعد التحديث الاخير بعض التطبيقات لا تظهر»): «أيقونات» (the «كنبة» look, and «كنبة» in «ابدأ بـ», offered once after the 4.4 update) shows only the
favourites on the home; the other apps are in «كل التطبيقات». Nothing said so. The home now says it once, the first time it leaves apps out that way.
    python3 tests/icons_note_test.py"""
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


main = (H / "MainActivity.java").read_text(encoding="utf-8")
show = main.split("private void showApps(")[1].split("private void addGridRows(")[0]
check("«أيقونات» still keeps the grid off the home outside the edit mode (the way the owner approved)",
      "static boolean homeGrid(String appsLook, boolean appsEditOn) { return appsEditOn || !FavBar.ICONS.equals(appsLook); }" in main)
check("showApps asks IconsNote after the grid's place is decided (wireFocus), with the apps left out of the row and whether the home is in front",
      "IconsNote.due(Dock.prefs(this).getBoolean(IconsNote.KEY, false), resumed && !isFinishing(), homeGrid(), rest.size())" in show
      and show.index("wireFocus();") < show.index("IconsNote.due("))
check("it is kept as said before it shows (once), and says where the apps are",
      "putBoolean(IconsNote.KEY, true)" in show and 'S.t("باقي تطبيقاتك في «كل التطبيقات» آخر الصف")' in show)
check("the line has its English entry", "باقي تطبيقاتك في «كل التطبيقات» آخر الصف\t" in (ROOT / "i18n/en/home.tsv").read_text(encoding="utf-8"))
if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "IconsNote.java"), str(ROOT / "tests/IconsNoteRun.java")], capture_output=True, text=True)
        check("IconsNote compiles on a plain JVM", r.returncode == 0, r.stderr[-400:])
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.IconsNoteRun"], capture_output=True, text=True, timeout=60).stdout
            lines = [l.split("\t") for l in out.splitlines() if "\t" in l]
            for n, v in lines:
                check(n, v == "ok")
            check("every case ran", len(lines) == 5, out)
else:
    check("java is installed", False)
sys.exit(1 if failed else 0)
