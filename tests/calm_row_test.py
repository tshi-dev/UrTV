#!/usr/bin/env python3
"""R-1781: after the calm cure (R-1770: the home's window out and in again) the apps row slid one tile aside at its next building, seconds later (Arabic, the fake TV of Android 14, one-84). The home's
real TraySnap.onLayout runs here over Android's own way of placing a sideways row.   python3 tests/calm_row_test.py"""
import pathlib
import shutil
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parent.parent
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
if not shutil.which("javac"):
    print("SKIP the row after the calm cure: no javac here")
    sys.exit(0)
tray = (H / "MainActivity.java").read_text(encoding="utf-8").split("final class TraySnap extends")[1].split("\n    }\n")[0]
own = tray[tray.index("        @Override protected void onScrollChanged("):].split("\n", 1)[1]   # onLayout and what is beside it, to the scroll delta
with tempfile.TemporaryDirectory() as tmp:
    out, files = pathlib.Path(tmp), []
    for part in (ROOT / "tests/CalmRowTv.txt").read_text(encoding="utf-8").split("//// ")[1:]:
        name, code = part.split("\n", 1)
        f = out / name
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_text(code.replace("@@TRAY@@", own), encoding="utf-8")
        files.append(str(f))
    subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "-d", tmp, *files, str(H / "FavBar.java")], check=True)
    r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.CalmRowTv"], capture_output=True, encoding="utf-8")
print(r.stdout + r.stderr, end="")
sys.exit(1 if r.returncode or "FAIL" in r.stdout or r.stdout.count("ok   ") != 16 else 0)
