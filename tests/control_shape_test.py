#!/usr/bin/env python3
"""4.4 «مركز التحكم» as one page: which block stands where, an older version's arrangement read into it (nothing hidden comes back, nothing is lost), the lines that
close up, and the arrows' arithmetic (tests/ControlShapeRun.java, no Android).

    python3 tests/control_shape_test.py
"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "ControlShape.java"), str(ROOT / "tests/ControlShapeRun.java")], capture_output=True, text=True)
        check("it compiles", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.ControlShapeRun"], capture_output=True, text=True).stdout
            for line in out.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every shape rule ran", "ALL PASS" in out, out[-200:])
cc = (HOME / "ControlCenter.java").read_text(encoding="utf-8")
tsv = (ROOT / "i18n/en/home.tsv").read_text(encoding="utf-8")
check("the page is laid by ControlShape, the first page and the second one: the same block and the same line of blocks in both",
      cc.count("ControlShape.lines(keys.size())") == 1 and cc.count("ControlShape.across(") == 2 and "ControlShape.near(c.at, at)" in cc and cc.count("private void grid(") == 1)
check("4.3.1's «شكل اللوحة» (wide or tall) has no meaning on one page: no button for it any more and no words, the stored key is left as it was",
      '"شكل اللوحة"' not in cc and "شكل اللوحة\t" not in tsv and "isWide" not in cc and '"layout"' not in cc)
check("4.4 a large font: the letters grow with the TV's and stay inside their block", "* fs" in cc and "Math.min(1.35f, act.getResources().getConfiguration().fontScale)" in cc)
sys.exit(1 if failed else 0)
