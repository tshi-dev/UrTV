#!/usr/bin/env python3
"""4.4 «ألوان الأيقونات»: «لون واحد هادي» (CalmIcon). R-1252: off until chosen; a person's own picture for an app is never touched; the mark is taken from the app's own picture,
nothing of ours is drawn in its place; a picture with no mark to take is the same one without its colours; made on the loader, kept, never on the UI thread.

    python3 tests/calm_icon_test.py      (needs javac)"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H, A = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "CalmIcon.java"), str(ROOT / "tests/CalmIconRun.java")], check=True)
        out = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", tmp, "sa.urtv.home.CalmIconRun", str(ROOT / "android/launcher/src/main/assets/couch-faces")], check=True, capture_output=True, encoding="utf-8").stdout
    r = {l.split("\t")[0]: l.split("\t")[1:] for l in out.splitlines()}
    took = {k: v[0] == "true" for k, v in r.items()}
    dark, white = {k: float(v[1]) for k, v in r.items()}, {k: float(v[2]) for k, v in r.items()}
    marks = ("plain", "dark on light", "gradient", "hole", "bare mark", "bare plate", "two colours", "white on a scene")
    check("a mark on a plain ground, a light or a dark one, a gradient, a shape with nothing round it, white words on a busy ground: the mark is taken, white on the dark tile",
          all(took[k] and white[k] > .04 and dark[k] > .3 for k in marks), {k: r[k] for k in marks})
    check("the mark has the size it had, and the hole in it stays a hole", abs(white["plain"] - 80 * 60 / 57600) < .01 and abs(white["dark on light"] - white["plain"]) < .002 and r["hole"][7].endswith("2b3038") and r["plain"][7] == "fff4f4f2", (white["plain"], r["hole"][7]))
    check("two colours that touch stay two shades: the shape inside is not lost", r["two colours"][7] != "fff4f4f2" and not r["two colours"][7].endswith("2b3038"), r["two colours"][7])
    check("a scene, one flat colour, an empty or a tiny picture has no mark to take: calm() says so and nothing breaks", not any(took[k] for k in ("scene", "one colour", "empty", "small")), took)
    faces = {k: v for k, v in r.items() if k.startswith("face ")}
    check(f"each of the {len(faces)} faces that come with the app keeps its own mark", len(faces) > 20 and all(took[k] and .02 < white[k] < .6 and dark[k] > .3 for k in faces), {k: v for k, v in faces.items() if not (took[k] and .02 < white[k] < .6 and dark[k] > .3)})
    check("no colour is left in any of them", all(int(v[3]) <= 14 for v in r.values()), {k: v[3] for k, v in r.items()})
    check("the app's own picture is read, never written on; the new one has its size", all(v[5] == "true" and v[6] == "true" for v in r.values()))
main, art, grid, mini, prefs = (p.read_text(encoding="utf-8") for p in (H / "MainActivity.java", H / "GlassArt.java", H / "AllAppsActivity.java", H / "HomeMini.java", A / "Prefs.java"))
calm = main[main.index("private App calm("):main.index("private Drawable calmArt(")]
check("off until chosen: without the word in the fragment nothing is made and no picture is touched", 'sp.getString("iconLook", "own")' in prefs and '(iconsCalm() ? "&icons=calm" : "")' in prefs and "if (!iconsCalm" in calm)
check("the picture a person gave an app is theirs, on the home, in «كل التطبيقات» and in the drawn homes", "IconStore.stamp(this, a.pkg) != 0) return a;" in calm and "theirs ? own : GlassArt.calm(" in grid and "own ? b : GlassArt.calm(" in mini)
check("made by the apps' loader only, once an app, kept beside the other art", re.findall(r"calm\((?:app|in|gamesApp\(\)), ", main) and main.count("calm(app, ri, pm)") == 1 and "artCache.put(key, wide)" in calm and "out.add(calm(app, ri, pm));" in main[main.index("private List<App> loadApps("):main.index("private App gamesApp(")])
check("a change of the setting builds the row again at once", "gearNew || calmNew" in main and "iconsCalm != CalmIcon.on(cfg.fragment)" in main)
print("done" if not failed else f"{failed} failed")
sys.exit(1 if failed else 0)
