#!/usr/bin/env python3
"""R-1510, the owner's rule: OK held on ANY app shows that app's own menu. In the window «كل التطبيقات» it did nothing. The remote's own keys on the real window (Android's GridView
and popup under Robolectric, tests/AllAppsHoldRun.java.txt): held, repeated, released, Back, the Menu key, a short OK, and a choice that the home does.
That part needs a folder with the launcher's classes and Robolectric's jars; without one it is skipped, and the source is read alone.

    URTV_ROBO=FOLDER python3 tests/all_apps_hold_test.py
      FOLDER/launcher/cls (the launcher's classes), FOLDER/launcher/cfg (com/android/tools/test_config.properties), FOLDER/jars (Robolectric 4.13), FOLDER/robo (android-all, instrumented)"""
import os, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
read = lambda n: (H / n).read_text(encoding="utf-8")
home = read("MainActivity.java")
kind = home.split("private View kindCard(App app, String kind) {")[1].split("\n    }\n")[0]
check("R-1729: an app in the rows under the bar has the same menu at a held OK, and at the Menu key",
      "card.setOnLongClickListener(v -> { optionsHintUsed(); showAppMenu(v, pkg, dockPackages().contains(pkg)); return true; });" in kind and "if (f.getTag() == KIND_TAG) return f.performLongClick();" in home)
cut = lambda s, a, b="\n    }\n": s[s.index(a):s.index(b, s.index(a))] if a in s else ""

window, main, box = read("AllAppsActivity.java"), read("MainActivity.java"), read("AppOptions.java")
check("OK held on an app is its menu, and the Menu key too, at its release as on the home", "grid.setOnItemLongClickListener((p, v, pos, id) -> menu(v, pos));" in window
      and "if (e.getAction() == android.view.KeyEvent.ACTION_UP) menu(grid.getSelectedView(), grid.getSelectedItemPosition());" in cut(window, "public boolean dispatchKeyEvent("))
way = cut(main, "static void menuInWindow(")
check("the family lock asks first, over the window, for the same thing it asks on the home", way.index("guarded(window, ParentalPolicy.MENU,") < way.index("a.showAppMenuNow(cell, pkg, a.dockPackages().contains(pkg), window)") and "{ Parental.guard(window, Parental.adhanFirst(window), name, ParentalPolicy.targets(path, null), go, () -> { }); }" in main if way else False)
menu = cut(main, "private void showAppMenuNow(")
check("one menu, not a second one: the home's own, its choices done by the home once the window has gone", "o.each(r -> () -> { afterWindow = r; window.finish(); });" in menu and "AppOptions.show(this, anchor," in menu
      and "Runnable go = afterWindow; afterWindow = null; handler.post(go); return;" in cut(main, "protected void onActivityResult(") and "AppOptions.show(this, cell," in cut(window, "void options("))
spec = box[box.index("static final class Spec"):box.index("/** Shows the menu over")]
kinds = [w.strip() for l in spec.splitlines() if l.strip().startswith("Runnable ") for w in l.split("Runnable ")[1].split(";")[0].split(",")]
check("no choice is left out of that", len(kinds) == 10 and all(f"{k} = with(f, {k});" in spec for k in kinds), kinds)
check("the menu goes with the window", "options.dismiss();" in cut(window, "protected void onPause()"))

robo = Path(os.environ.get("URTV_ROBO") or "/nowhere")
if not (robo / "launcher/cls").is_dir() or not shutil.which("javac"):
    print("SKIP the real keys: no URTV_ROBO folder here")
else:
    jars = [str(j) for j in sorted((robo / "jars").glob("*.jar"))]
    sdk = next(iter(sorted((Path(os.environ["ANDROID_HOME"]) / "platforms").glob("android-34/android.jar"))))
    with tempfile.TemporaryDirectory() as tmp:
        src = Path(tmp) / "AllAppsHoldRun.java"
        src.write_text((ROOT / "tests/AllAppsHoldRun.java.txt").read_text(encoding="utf-8"), encoding="utf-8")
        cp = os.pathsep.join([tmp, str(robo / "launcher/cfg"), str(robo / "launcher/cls"), *jars, str(sdk)])
        subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", cp, "-d", tmp, str(src)], check=True, capture_output=True)
        opens = [x for p in ("lang", "util", "io") for x in ("--add-opens", f"java.base/java.{p}=ALL-UNNAMED")]
        out = subprocess.run(["java", "-Xmx1500m", "-Dhttps.proxyHost=127.0.0.1", "-Dhttps.proxyPort=9", "-Drobolectric.offline=true", f"-Drobolectric.dependency.dir={robo / 'robo'}", *opens, "-cp", cp,
                              "org.junit.runner.JUnitCore", "sa.urtv.home.AllAppsHoldRun"], capture_output=True, text=True, encoding="utf-8", errors="replace").stdout
    said = dict(l.split("\t")[1:3] for l in out.splitlines() if l.startswith("SAY\t"))
    check("the window came up with an app under the focus", said.get("stands") == "true 2", out[-900:])
    check("held: the menu is there, and neither the repeats nor the release opened the app or closed the window", said.get("held") == "true false nothing", said)
    check("the whole menu is on the screen and its app is seen beside it, also in a middle row", said.get("whole") == "true" and said.get("whole2") == "true", said)
    check("Back: the window again, the focus on the same app", said.get("back") == "true false true true", said)
    check("the Menu key does the same", said.get("menu") == "true false", said)
    check("a short OK opens the app as before", said.get("short") == "true true", said)
    check("a choice («أخفِ») closes the window and the home does it; the app is not opened", said.get("chosen") == "true nothing false true", said)
sys.exit(1 if failed else 0)
