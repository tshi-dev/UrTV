#!/usr/bin/env python3
"""R-1826: the home's card «فيه تحديث لـ …» was used up by one press of Home. R-1827: a quick OK opened the report from a note that came by itself.
The rules run here (tests/HomeCardsRun.java), the wiring is read from the source, and the remote's own keys run on the real home (tests/HomeCardsKeys.java.txt under
Robolectric). That last part needs a folder with the launcher's classes and Robolectric's jars; without one it is skipped.

    URTV_ROBO=FOLDER python3 tests/home_cards_test.py
      FOLDER/launcher/cls (the launcher's classes), FOLDER/launcher/cfg (com/android/tools/test_config.properties), FOLDER/jars (Robolectric 4.13 or newer) or FOLDER/cp (one line: their paths with
      «:» between), FOLDER/robo (android-all, instrumented)"""
import os, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
read = lambda n: (H / n).read_text(encoding="utf-8") if (H / n).exists() else ""
cut = lambda s, a, b="\n    }\n": s[s.index(a):s.index(b, s.index(a))] if a in s else ""
main, ask, notes, notice = read("MainActivity.java"), read("Ask.java"), read("BetaNotes.java"), read("UpdateNotice.java")

# ---- R-1826
count, look = cut(main, "private void cardCount()"), cut(main, "private void cardLook()")
check("R-1826 the 3 days start at one place, and only an answer or the long look goes there", main.count("UpdateNotice.shown(") == 1 and "UpdateNotice.shown(" in count and main.count("cardCount();") == 3
      and "if (nudgeIsUpdate) cardCount();" in cut(main, "nudgeCard.setOnClickListener(", "launchGuarded(") and "if (nudgeIsUpdate) cardCount();" in cut(main, "private void snoozeNudge()"))
check("R-1826 the long look: the home in front with the window's focus, the bar on the screen, SEEN_MS of it", "there = hasWindowFocus() && updateStripOn(), seen = there && !nudgeIsFinish;" in look and "UpdateFinish.onScreen(this, there && nudgeIsFinish, now);" in look and "return resumed && nudge != null && nudgeIsUpdate && nudge.getVisibility() == View.VISIBLE && (scroll == null || scroll.getScrollY() <= dp(60));" in main
      and "UpdateNoticeRule.SEEN_MS - cardRead.soFar(now)" in look and look.index("if (left > 0)") < look.index("cardCount();"))
check("R-1826 Home on the home only pauses it: the card stays; another screen over it (a stop) is «passed by»", "if (nudgeIsFinish || cardCounted) updateCardOnScreen = -1;" in cut(main, "protected void onPause()")
      and "if (!isChangingConfigurations()) updateCardOnScreen = -1;" in cut(main, "protected void onStop()") and "UpdateNotice.stood(this, updateCardDue, System.currentTimeMillis())" in main and "UpdateNoticeRule.mayStand(" in notice)
check("R-1826 «وش الجديد» waits for the look, not for ever: then the card makes room", "if (whatsNewPage == null) return;" in look and look.index("cardCount();") < look.index("whatsNewPage") < look.index("updateHomeNudge(false);"))
check("R-1826 the first setup, the kids, our recitation and the adhan still come before it", "kids || quiet || askStock || KickoffOverlay.showing() || sa.urtv.home.setup.SetupHold.on() ? null : UpdateNotice.card(" in main)

# ---- R-1827
check("R-1827 the beta's note and the crash's question start on «تمام» / «لا»", re.search(r'\.answer\(crashed \? S\.t\("لا"\) : S\.t\("تمام"\), null\)\s*\.safe\(\)', notes) is not None)
alone = {"BetaNotes.java": 1, "EidHome.java": 2, "SchoolHome.java": 1, "MainActivity.java": 1}
check("R-1827 every question that comes over the home by itself says so, and starts on its quiet answer", all(read(f).count(".byItself()") == n for f, n in alone.items()) and all(len(re.findall(r"\.safe\(\)", read(f))) >= n for f, n in alone.items()), {f: read(f).count(".byItself()") for f in alone})
others = [str(p.relative_to(H)) for p in H.rglob("*.java") if ".byItself()" in p.read_text(encoding="utf-8") and str(p.relative_to(H)) not in alone]
nudge = main.split("        final String asked = String.valueOf(nudgeCard.getText());")[1]
check("R-1829 another question under the same hand is fresh again: compared after its words are set, before the focus may be asked", 0 < nudge.find("nudgeCard.setText(notice") < nudge.find("if (was && (nudgeCard.hasFocus() || nudgeLater.hasFocus()) && (lostWas != nudgeIsLost || !asked.contentEquals(nudgeCard.getText()))) nudgeFreshAt = SystemClock.uptimeMillis();") < nudge.find("nudgeFocused = true; nudgeCard.requestFocus();"))
check("R-1827 a question that a person opened is not slowed", others == [] and "if (alone) dialog.setOnKeyListener(" in ask, others)

if not shutil.which("javac"):
    print("SKIP the rules: no javac here"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *[str(H / f) for f in ("UpdateNoticeRule.java", "HomeNudgeRule.java", "FreshAsk.java")], str(ROOT / "tests/HomeCardsRun.java")], capture_output=True, text=True)
    check("the rules compile with no Android", r.returncode == 0, r.stderr[-400:])
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.HomeCardsRun"], capture_output=True, text=True).stdout
        print(out.strip())
        check("every rule ran", "ALL PASS" in out, out[-200:])

robo = Path(os.environ.get("URTV_ROBO") or "/nowhere")
if not (robo / "launcher/cls").is_dir():
    print("SKIP the real keys: no URTV_ROBO folder here"); sys.exit(1 if failed else 0)
WANT = {
    "homePressed": {"stands": "true 0", "home1": "true 0", "home2": "true 0", "home-reach": "true"},
    "appOpened": {"app-opens": "app", "app-5min": "false", "app-45min": "false", "app-65min": "true 0"},
    "laterPressed": {"later-focus": "true", "later": "answered nothing true", "later-home": "false", "later-2h": "false", "later-3d": "true"},
    "backPressed": {"back-focus": "true", "back": "answered nothing true", "back-home": "false", "back-2h": "false", "back-3d": "true"},
    "nowPressed": {"now": "answered UpdateActivity true", "now-home": "false", "now-2h": "false", "now-3d": "true"},
    "inView": {"dialog-over": "true 0", "view-5s": "true 0", "view-11s": "true true", "view-home": "false", "view-2h": "false"},
    "whatsNew": {"new-4s": "true nothing", "new-34s": "false WhatsNewActivity"},
    "quickOkOnTheBar": {"bar-before": "false", "bar-focus": "true", "bar-quick": "nothing true 0", "bar-slow": "UpdateActivity"},
    "walkedToTheBar": {"walked": "true UpdateActivity"},
    "betaNote": {"note": "تمام", "note-quick": "true nothing", "note-ok": "false nothing"},
    "crashNote": {"crash": "لا", "crash-quick": "true nothing", "crash-ok": "false nothing"},
    "reportStillOpens": {"report": "أرسل ملاحظة ReportActivity"},
    "ownQuestion": {"own": "true false"},
    "phoneQuestion": {"phone-quick": "ask false", "phone-ok": "yes true"},
}
jars = [(robo / "cp").read_text().strip()] if (robo / "cp").is_file() else [str(j) for j in sorted((robo / "jars").glob("*.jar"))]
sdk = Path(os.environ["ANDROID_HOME"]) / "platforms/android-34/android.jar"
offline = ["unshare", "-rn"] if shutil.which("unshare") and subprocess.run(["unshare", "-rn", "true"], capture_output=True).returncode == 0 else []   # nothing in these scenes may ask the internet
with tempfile.TemporaryDirectory() as tmp:
    src = Path(tmp) / "HomeCardsKeys.java"
    src.write_text((ROOT / "tests/HomeCardsKeys.java.txt").read_text(encoding="utf-8"), encoding="utf-8")
    cp = os.pathsep.join([tmp, str(robo / "launcher/cfg"), str(robo / "launcher/cls"), *jars, str(sdk)])
    subprocess.run(["javac", "-nowarn", "-encoding", "UTF-8", "-cp", cp, "-d", tmp, str(src)], check=True, capture_output=True)
    opens = [x for p in ("lang", "util", "io") for x in ("--add-opens", f"java.base/java.{p}=ALL-UNNAMED")]
    names = list(WANT)
    runs = [subprocess.Popen([*offline, "java", "-Xmx1200m", "-Dhttps.proxyHost=127.0.0.1", "-Dhttps.proxyPort=9", "-Drobolectric.offline=true", f"-Drobolectric.dependency.dir={robo / 'robo'}", *opens, "-cp", cp,
                              "sa.urtv.home.HomeCardsKeys", *names[i::3]], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace") for i in range(3)]   # three at a time
    out = "\n".join(p.communicate()[0] for p in runs)
said = dict(l.split("\t")[1:3] for l in out.splitlines() if l.startswith("SAY\t"))
for scene, want in WANT.items():
    got = {k: said.get(k) for k in want}
    check("the real keys: " + scene, got == want, f"{got} {said.get('threw ' + scene, '')[:300]}")
sys.exit(1 if failed else 0)
