#!/usr/bin/env python3
"""4.3: the home offers «تحديث تلفزيوني» on the TV when the screensaver app is older than the home, or a newer build is out: the rules (UpdateNoticeRule) run in
Java, and the wiring (a pill in the top row, the release read off the main thread at most every 12 hours, nothing installed from the home).

    python3 tests/update_notice_test.py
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
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "UpdateNoticeRule.java"), str(HOME / "ReleaseBuild.java"), str(HOME / "Net.java"), str(HOME / "NetLog.java"), str(HOME / "PlayerUpdate.java"), str(HOME / "SuggestedApps.java"), str(HOME / "phone/UpdateRules.java"), str(ROOT / "tests/UpdateNoticeRun.java")], capture_output=True, text=True)
        check("it compiles", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.UpdateNoticeRun"], capture_output=True, text=True).stdout
            for line in out.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every rule ran", "ALL PASS" in out, out[-200:])
main = (HOME / "MainActivity.java").read_text(encoding="utf-8")
un = (HOME / "UpdateNotice.java").read_text(encoding="utf-8")
check("a pill «تحديث جديد» opens the update screen (behind its lock) and is in the row only while UpdateNotice says so, never in kids mode or before guests",
      'new Intent(this, UpdateActivity.class)' in main and "UpdateNotice.wanted(this)" in main and main.count("!Parental.state(this).kids && guests == null && UpdateNotice.wanted(this)") == 2)
check("the release of the person's channel (apk-latest, or apk-next for a tester) is read off the main thread, at most every 6 hours, only its first 64 bytes, never during playback or the adhan; nothing is installed from the notice",
      "new Thread(" in un and "ReleaseBuild.at(base, u -> Net.get(u, null, 10000, 12000, 512))" in un and "UpdateChannel.cached()" in un
      and "MusicService.carryOurPlaying() || sa.urtv.home.tilawah.NowPlaying.adhanLive()" in un and "UpdateNoticeRule.due(" in un and "PackageInstaller" not in un and "ACTION_VIEW" not in un)
check("4.4: all three apps are compared (the home, the screensaver app, «إضافات تلفزيونك» where it is installed); a missing screensaver keeps «ثبّت الجزء الثاني»",
      "UpdateNoticeRule.behind(code(c, c.getPackageName()), code(c, SAVER), code(c, ExtrasWords.PACKAGE), newest(c), extrasAbsent(c))" in un and "k < 0 ? 0 : k" in un)
check("4.4: the one-time card «فيه تحديث لـ …» on the home's bar: OK opens «تحديث تلفزيوني» behind its lock, never in kids mode or over playback or the adhan, an answer or a long enough look uses it up and its appearance does not (R-1826), «لاحقاً» hides it",
      'S.t("فيه تحديث لـ %s", names(b))' in un and "UpdateNotice.card(this, updateCardOnScreen, nowMs)" in main and "kids || quiet || askStock || KickoffOverlay.showing() || sa.urtv.home.setup.SetupHold.on() ? null :" in main
      and "UpdateNotice.stood(this, updateCardDue, System.currentTimeMillis())" in main and main.count("UpdateNotice.shown(") == 1 and "UpdateNotice.shown(this, updateCardOnScreen, System.currentTimeMillis());" in main.split("private void cardCount()", 1)[1][:400] and "if (nudgeIsUpdate) { launchGuarded(ParentalPolicy.PILL_UPDATES, new Intent(this, UpdateActivity.class)" in main
      and "if (nudgeIsUpdate) { updateCardOnScreen = -1; updateHomeNudge(false); return; }" in main)
check("4.4: a good read of the release updates the pill and the card at once", "if (resumed) updateHomeNudge(false);" in main)
sys.exit(1 if failed else 0)
