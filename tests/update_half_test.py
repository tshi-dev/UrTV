#!/usr/bin/env python3
"""R-1550..R-1556: one update for all of UrTV. A TV must not be left with a new screensaver and an old home (or the other way): the rules run in Java
(tests/UpdateHalfRun.java) and the wiring is read from the source.

    python3 tests/update_half_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def text(p):
    return p.read_text(encoding="utf-8") if p.exists() else ""


if shutil.which("javac") and shutil.which("java"):
    with tempfile.TemporaryDirectory() as tmp:
        stub = Path(tmp) / "src/S.java"   # the words of SaverInstallRule are not asked here
        stub.parent.mkdir()
        stub.write_text("package sa.urtv.home; final class S { static String t(String s) { return s; } }", encoding="utf-8")
        src = [stub, HOME / "SaverInstallRule.java", HOME / "UpdateNoticeRule.java", HOME / "phone/UpdateAsk.java", HOME / "phone/UpdateOrder.java", HOME / "phone/UpdateRules.java", ROOT / "tests/UpdateHalfRun.java"]
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *map(str, src)], capture_output=True, text=True)
        check("the rules compile", r.returncode == 0, r.stderr[-600:])
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.UpdateHalfRun"], capture_output=True, text=True).stdout
            for line in out.splitlines():
                if line.startswith(("PASS ", "FAIL ")):
                    print(line)
                    failed += line.startswith("FAIL ")
            check("every rule ran", "ALL PASS" in out, out[-200:])

us, uc = text(HOME / "phone/UpdateSource.java"), text(HOME / "phone/UpdateChannel.java")   # what they choose is run in tests/update_source_test.py
pu, ua = text(HOME / "phone/PhoneUpdater.java"), text(HOME / "UpdateActivity.java")
main, un, uf = text(HOME / "MainActivity.java"), text(HOME / "UpdateNotice.java"), text(HOME / "UpdateFinish.java")
manifest = text(ROOT / "android/launcher/src/main/AndroidManifest.xml")
body = lambda src, start, end: src.split(start, 1)[1].split(end, 1)[0] if start in src else ""
nxt = body(pu, "private static void installNext", "private static void fail(")
res = body(pu, "static void onResult(", "public static synchronized boolean showConfirm")
prep = body(pu, "private static void prepare(", "private static boolean downloadAndVerify")

check("R-1550 Android 12 and later is asked not to ask, with the permission it wants; an older one never sees the call",
      'android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION"' in manifest
      and "if (UpdateAsk.mayBeSilent(Build.VERSION.SDK_INT)) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);" in nxt)
check("R-1550 Android may ask all the same: its question is still answered to (STATUS_PENDING_USER_ACTION), and every check of the file stays",
      "status == PackageInstaller.STATUS_PENDING_USER_ACTION" in res and "verify(c, pkg, file)" in nxt and "UpdateRules.verify(" in pu)
check("R-1550 nothing is installed that nobody pressed for: the queue starts only from install() and from goOn(), both from a button",
      len(re.findall(r"\bstartQueue\(\)", pu)) == 3 and "PhoneUpdater.goOn(" not in main + un + uf + text(HOME / "phone/PhoneActions.java") and ua.count("PhoneUpdater.goOn(") == 2)
check("R-1551 the box says which app and how many: «١ من ٢: شاشة التوقف»", 'm.put("at",' in pu and 'm.put("of",' in pu and "UpdateText.stepOf(" in ua)
check("R-1553 the lost question is opened by UpdateAsk's rule, only while the page is in front, and stops when it leaves",
      "UpdateAsk.openIn(" in pu and "PhoneUpdater.confirmIn()" in ua and "col.removeCallbacks(opener);" in body(ua, "protected void onPause", "private final Runnable home"))
check("R-1553 the page opened again in the middle of an update goes on with it: the record of the home's step is not read as a failure",
      "PhoneUpdater.midway()" in body(ua, "protected void onCreate", "protected void onResume"))
check("R-1553 a «no»: what is left is named, one button goes on with it, and the home does not ask again that day",
      "goOnButton()" in body(ua, 'case "declined":', 'case "failed":') and "UpdateFinish.quiet(c)" in body(res, "isDeclined(why)", "} else {"))
check("R-1552 the bar on the home: «كمّل» goes straight to what is left; never for kids, guests, in the setup, over a recitation, the adhan or another page",
      "card = finishCard(card, kids || quiet || askStock, nowMs);" in main and "no || KickoffOverlay.showing() || sa.urtv.home.setup.SetupHold.on() ? null : UpdateFinish.line(this, nowMs)" in main
      and '.putExtra("finish", nudgeIsFinish)' in main and 'FINISH = "finish"' in ua and 'nudgeIsFinish ? S.t("كمّل")' in main
      and main.index("if (overHome() != OverHome.HOME) { nudge.setVisibility(View.GONE)") < main.index("if (cleanShown || guests != null) { nudge.setVisibility") < main.index("card = finishCard("))
check("R-1552 «لاحقاً» on it is quiet for the day; the focus goes to «كمّل» when nobody is moving",
      "if (nudgeIsFinish) { UpdateFinish.quiet(this);" in main and "updateHomeNudge(!keyedSinceHome)" in body(main, "UpdateNotice.checkIfDue(", "\n"))
check("R-1552 nothing is downloaded or installed from the bar itself", uf != "" and "PackageInstaller" not in uf and "Net." not in uf)
check("R-1554 a failure that will not get better stops the offer for this build, wherever it is found (the files' checks, the installer, a release with nothing for it)",
      "UpdateFinish.failed(c, build, v.reason)" in pu and "UpdateFinish.failed(c, build, why)" in body(pu, "private static void fail(", "static void onResult(") and 'UpdateFinish.failed(c, newest, "nothing")' in prep)
check("R-1552 the release is read at once after the home came alone (once in a process), and the rescue's file is looked for like the add-on's",
      "UpdateFinish.readNow(app)" in un and '"rescue_absent_" + ch' in un)
check("R-1555 our own replace without a question: the cover first when our page is in front, never over another app, and not in the middle of the adhan",
      "UpdateAsk.selfSilent(" in nxt and "waitsForAdhan(" in nxt and nxt.index("openCover(c)") < nxt.index("session.commit(") and "PhoneUpdater.inFront()" in text(HOME / "UpdateCarry.java"))
check("R-1686 a yes that a slow TV is still working on is not asked again", "if (in == 0 && PhoneUpdater.saidYes(this)) col.postDelayed(opener, 2000);" in ua and "askedProgress = asked;" in pu and "now > at + UpdateAsk.MOVED" in pu)
check("R-1687 the cover under the question the page has just opened is not closed", "if (visible || confirmShown || confirm == null) return true;" in pu)
check("R-1555 Android asks after all: the cover goes and the question is opened from the page, not lost behind it", "uncover(c)" in res and res.index("uncover(c)") < res.index("showConfirm(c)"))
check("R-1553 the last question answered is not waiting any more: «كمّل» works again after it", "confirm = null;" in body(nxt, "if (queue.isEmpty()) {", 'set("done"'))
cp = nxt.index("session.fsync(out)") if "session.fsync(out)" in nxt else 0
check("R-1585 the adhan that begins during the copy or under the cover is waited for as well, inside the one limit, right before the installer gets the file; what the page looked like is written down again after a wait",
      0 < cp < nxt.find("waited = adhanOver(waited);", cp) < nxt.find("openCover(c);", cp) < nxt.find("UpdateAsk.waitsForAdhan(sa.urtv.home.tilawah.NowPlaying.adhanLive(), waited)", cp) < nxt.find("UpdateCarry.before(c, (int) Math.min(target, 999_999_999L));", cp) < nxt.find("session.commit(")
      and "long waited = silentSelf ? adhanOver(0) : 0;" in nxt)
check("R-1586 «كمّل» stands for the beta's question only where one of our apps has this very build", "if (!late.isEmpty() && (goOn && UpdateOrder.has(have(c, gone), newest) || installedCode(c, UpdateOrder.LAUNCHER) == newest)) betaAgreed = newest;" in prep
      and prep.index("betaAgreed = newest;") < prep.index("UpdateFlow.plan(v, download)"))
ver = body(pu, "private static String verify(Context c", "// ---- Android's installer")
check("R-1586 a file older than the release's own build is refused (a release that is still being uploaded), in words of its own", "UpdateRules.ofRelease(" in ver and "build)" in ver)
check("R-1587 the installer's answer counts only for the session that is open now", "UpdateRules.sameSession(sessionId, intent.getIntExtra(\"session\", -1), intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1))" in res
      and '.putExtra("session", id)' in nxt and nxt.index("            sessionId = -1;\n            confirm") < nxt.index("sessionId = id;") < nxt.index("session.commit("))
check("R-1588 a beta that got a «لاحقاً» is not announced on the home either", "UpdateRules.betaOffered(beta, known, declined)" in us and "PhoneUpdater.betaDeclined(c), read);" in uc and "UpdateRules.kept(n, sp.getInt(\"official_beta\", 0), PhoneUpdater.betaDeclined(c))" in un)
due = body(un, "static void checkIfDue(", "new Thread(")
check("R-1588 playback and the adhan are looked at before the one early read is used up", 0 < due.find("carryOurPlaying()") < due.find("UpdateFinish.readNow(app)"))
check("R-1589 the page: the home itself is among what is left: not «your TV has the newest version»; from Android 12 «if Android asks», below it as before",
      "UpdateText.foundWhy(apps, home, S::tv)" in ua and "UpdateAsk.mayBeSilent(android.os.Build.VERSION.SDK_INT) ? UpdateText.AGREE : UpdateText.ASKS" in ua)
pc, si = text(HOME / "PartsChannel.java"), text(HOME / "setup/SetupInstall.java")
check("R-1734 the home alone by the beta's link: the notice and the update both turn to the beta once the official release was read, before anything is compared",
      "UpdateChannel.look(app, look)" in un and "UpdateChannel.look(c, UpdateChannel.wordNow(c)," in prep and prep.index("UpdateChannel.look(") < prep.index("UpdateFlow.versionRead(")
      and us.index('read.build("latest")') < us.index("UpdateRules.byLink(") < us.index('read.build("beta")') < us.index("UpdateRules.betaOffered("))
check("R-1734 it ends by itself when the apps are of one build again", "if (linked) linked = UpdateSource.alive(" in uc and "official = s.official;" in uc and "linked = s.linked;" in uc and "settle(c);\n        return cached();" in uc and "UpdateChannel.settle(c)" in text(HOME / "ConfigSnapshot.java"))
check("R-1734 a failed read is tried again in half an hour on both channels", 'long at = s.again ? UpdateNoticeRule.failedAt(' in un and 'putLong("at_" + asked, at).putLong("at_" + ch, at)' in un)
check("R-1734 a part that is missing comes from the home's own release: its own page, the add-on's page and the setup; the official file when that release has none",
      "UpdateRules.partsFrom(" in pc and "PartsChannel.of(" in text(HOME / "InstallSaverActivity.java") and "PartsChannel.of(" in text(HOME / "ExtrasActivity.java") and "PartsChannel.of(app)" in text(HOME / "setup/SetupApks.java")
      and si.count("String from = apks.base();") == 1 and si.count("from = apks.base()") == 2 and si.count("!from.equals(UpdateRules.BASE)") == 2)
check("R-1734 the setup never puts the test channel's add-on on a person's TV", "NEXT_BASE" not in si)
check("R-1735 the card that now really comes is not used up during the setup or under the kickoff's sheet", "UpdateNotice.Card card = kids || quiet || askStock || KickoffOverlay.showing() || sa.urtv.home.setup.SetupHold.on() ? null :" in main)
check("R-1734 the beta that got a «لاحقاً» and is on the TV all the same is not held back any more", "no <= sa.urtv.home.BuildConfig.VERSION_CODE ? -1 : no" in pu)
yml = text(ROOT / ".github/workflows/android.yml") if "ROOT" in globals() else open(".github/workflows/android.yml", encoding="utf-8").read()
check("R-1837 the release's files go up one after another, version.txt last: a TV never reads the new number beside an old file",
      len(re.findall(r"urtv-rescue\.apk\n +version\.txt\n +preserve_order: true", yml)) == 2 == yml.count("            version.txt\n"))
check("the order stays: the screensaver first, the home last",
      re.search(r"contains\(SAVER\).*contains\(EXTRAS\).*contains\(RESCUE\).*contains\(LAUNCHER\)", text(HOME / "phone/UpdateOrder.java"), re.S) is not None)
sys.exit(1 if failed else 0)
