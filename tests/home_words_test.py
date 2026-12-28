#!/usr/bin/env python3
"""R-979: on the home as it always was the date, the weather and «بتوقيت الرياض» could not be read over a pale photo (1.6 to 1), nor in the light look over a dark one. The veil behind
them is a little stronger now where a photo asks for it (WordsPlan, WordsShade); a photo they read on gets none. The sums run in Java, the wiring is pinned.
    python3 tests/home_words_test.py   (needs javac)"""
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
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(HOME / f"{n}.java") for n in ("WordsPlan", "TvosPlan", "CouchPlan", "Look", "GlassStyle", "NightPics")], str(ROOT / "tests/WordsPlanRun.java")], capture_output=True, text=True)
        check("it compiles as plain Java", r.returncode == 0, r.stderr[-600:])
        if r.returncode == 0:
            out = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.WordsPlanRun"], capture_output=True, text=True)
            for line in out.stdout.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every sum ran", "ALL PASS" in out.stdout, (out.stdout + out.stderr)[-300:])
else:
    print("SKIP the sums: no javac here")
main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
shade = (HOME / "WordsShade.java").read_text(encoding="utf-8")
body = main.split("private void shadeWords(long ms)", 1)[1].split("\n    }\n", 1)[0]
check("asked again with another photo, another look or dimming, and when a line comes or goes",
      "shadeWords(nightQuick ? 0 : firstWallpaper ? 600 : 2000);" in main.split("private void showWallpaper(Bitmap bm, String key)", 1)[1][:3500] and "shadeWords(350);" in main.split("private void paintScrim()", 1)[1][:1200]
      and "shadeWords(350);" in main.split("private void applyLook(boolean light)", 1)[1][:5000] and "left.addOnLayoutChangeListener((nv, n1, n2, n3, n4, n5, n6, n7, n8) -> shadeWords(350));" in main)
check("«كنبة», «tvOS», the big glass clock and the scenes keep their own: nothing of it there", "if (stage() != null || bigClockOn || scenesOn ||" in body and "wordsShade.none(); return;" in body)
check("the photo is read on a thread, small, and a late answer for another photo is dropped", 'new Thread(() -> {' in shade and '"words-shade"' in shade and "if (mine == gen) turn(" in shade and "catch (RuntimeException | OutOfMemoryError e)" in shade)
check("R-1016: the photo is known again, never held: a trim that lets the home's photos go lets this one go too; and a scene has nothing of it over it, at once",
      "private java.lang.ref.WeakReference<Bitmap> photo" in shade and "photo == this.photo.get()" in shade and "private Bitmap photo" not in shade
      and main.count("scenesOn = true; wordsShade.none();") == 1 and "wordsShade.none();   // and what the last one asked for" in main)
check("R-1026: the bar before the adhan is painted by those sums, again with the look and with the focus", main.count("paintAdhanBar();") == 2 and "adhanBar.setOnFocusChangeListener((v, focused) -> paintAdhanBar());" in main
      and "paintAdhanBar();" in main.split("private void applyLook(boolean light)", 1)[1].split("\n    }\n", 1)[0])
aside = main.split("private void aside(boolean open)", 1)[1].split("\n    }\n", 1)[0]
check("R-1016: a notice measured while the home was small beside the look panel is measured again once it is whole", "if (!open) { nudgeFitOf = null; keepNudgeClear(); }" in aside and aside.index("root.setScaleY(s); whole.run(); return;") > 0)
market = (HOME / "MarketsActivity.java").read_text(encoding="utf-8")
check("R-1016: Friday is the day in the prices' time, not the prayer", 'k.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) return S.t("الجمعة %s", at);' in market and "الجمعة %s\tFriday %s\n" in (ROOT / "i18n/en/home.tsv").read_text(encoding="utf-8"))
sys.exit(1 if failed else 0)
