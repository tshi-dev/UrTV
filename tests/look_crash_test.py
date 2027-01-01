#!/usr/bin/env python3
"""R-1924 (a beta report, 30 Dec 2026: «an error when changing looks», java.lang.IndexOutOfBoundsException): the look goes from «الملعب» to «رَحب» with «بطاقات على الجنب» while the page of «الملعب»
is still the one there, so there is a card but no home card. The rule in the source always; with URTV_ROBO (tests/home_cards_test.py says what is in that folder) the real home goes through it:
    URTV_ROBO=FOLDER python3 tests/look_crash_test.py"""
import os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
main = (H / "MainActivity.java").read_text(encoding="utf-8")
wire = main[main.index("    private void wireFocus() {"):main.index("\n    }\n", main.index("    private void wireFocus() {"))]
last = [l.strip() for l in wire.splitlines() if "targets.get(targets.size() - 1)" in l]
check("R-1924 the lowest card of the column is asked for only while there is a home card (a card of «الملعب» is none)", len(last) == 1 and "CouchPlan.SIDES.equals(couch.place) && !targets.isEmpty() ? targets.get(targets.size() - 1).getId() : card.getId()" in last[0], last)

cut = lambda head: main[main.index(head):main.index("\n    }\n", main.index(head))]
unseen = cut("    private void unseenLook(")
check("R-1925 the change nobody sees: what it throws is caught, the home is built again in the saved look, once for one look in a process (never a loop), else the look before is put back",
      "unseenLook(apply, cfg, before); return;" in cut("    private void showLook(") and unseen.index("apply.run();") < unseen.index("catch (RuntimeException e)") < unseen.index("if (cleanAsked) return;")
      < unseen.index("if (!look.equals(lookBuiltAgain)) { lookBuiltAgain = look; cleanAsked = true; recreate(); return; }") < unseen.index("updateClock(before)") and "private static String lookBuiltAgain;" in main and main.count("lookBuiltAgain = ") == 1)

robo = Path(os.environ.get("URTV_ROBO") or "/nowhere")
if not shutil.which("javac") or not (robo / "launcher/cls").is_dir():
    print("SKIP the real home: no URTV_ROBO folder here"); sys.exit(1 if failed else 0)
WANT = {"shown": {"shown": "lives couch", "shown-minute": "lives couch"}, "quiet": {"quiet": "lives couch"}, "unseen": {"unseen": "lives true", "unseen-again": "true couch false", "unseen-twice": "lives false couch"}}
for place, cards, up in (("side", 2, 1), ("row", 2, 0), ("one", 2, 0), ("none", 0, -1)):   # ▲ from an app: the column's lowest card, else the first; with no cards the top row
    WANT[place] = {place + "-before": "football true 0", place: "lives", place + "-back": f"couch {cards}", place + "-up": str(up), place + "-again": "lives", place + "-sport": "football"}
for kind in ("clockphotos", "clockscenes"): WANT[kind] = {kind + "-couch": "hidden clock", kind + "-sport": "clock", kind + "-big": "hidden"}   # R-1944
jars = [(robo / "cp").read_text().strip()] if (robo / "cp").is_file() else [str(j) for j in sorted((robo / "jars").glob("*.jar"))]
sdk = Path(os.environ["ANDROID_HOME"]) / "platforms/android-34/android.jar"
offline = ["unshare", "-rn"] if shutil.which("unshare") and subprocess.run(["unshare", "-rn", "true"], capture_output=True).returncode == 0 else []   # nothing in these scenes may ask the internet
with tempfile.TemporaryDirectory() as tmp:
    src = Path(tmp) / "LookCrashKeys.java"
    src.write_text((ROOT / "tests/LookCrashKeys.java.txt").read_text(encoding="utf-8"), encoding="utf-8")
    cp = os.pathsep.join([tmp, str(robo / "launcher/cfg"), str(robo / "launcher/cls"), *jars, str(sdk)])
    subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", cp, "-d", tmp, str(src)], check=True, capture_output=True)
    opens = [x for p in ("lang", "util", "io") for x in ("--add-opens", f"java.base/java.{p}=ALL-UNNAMED")]
    names = list(WANT)
    runs = [subprocess.Popen([*offline, "java", "-Xmx1200m", "-Drobolectric.offline=true", f"-Drobolectric.dependency.dir={robo / 'robo'}", *opens, "-cp", cp, "sa.urtv.home.LookCrashKeys", *names[i::3]],
                             stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace") for i in range(3)]   # three at a time
    out = "\n".join(p.communicate()[0] for p in runs)
said = dict(l.split("\t")[1:3] for l in out.splitlines() if l.startswith("SAY\t"))
for scene, want in WANT.items():
    got = {k: said.get(k) for k in want}
    check(("R-1925" if scene == "unseen" else "R-1944" if scene.startswith("clock") else "R-1924") + " the real home: " + scene, got == want, f"{got} {said.get('threw ' + scene, '')[:300]}")
sys.exit(1 if failed else 0)
